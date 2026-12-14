// Siobi Monitor backend: terima push dari agent, deteksi heartbeat
// terlewat (OFFLINE), dan stream realtime ke APK lewat WebSocket.
// Hanya pustaka standar Go; satu binary, tanpa database eksternal.
package main

import (
	"archive/tar"
	"bufio"
	"compress/gzip"
	"crypto/rand"
	"crypto/sha1"
	"crypto/subtle"
	"encoding/base64"
	"encoding/binary"
	"encoding/hex"
	"encoding/json"
	"fmt"
	"io"
	"log"
	"net"
	"net/http"
	"net/url"
	"os"
	"path/filepath"
	"regexp"
	"sort"
	"strings"
	"sync"
	"time"
)

type ServerState struct {
	ID       string          `json:"id"`
	Online   bool            `json:"online"`
	LastSeen int64           `json:"lastSeen"`
	Metrics  json.RawMessage `json:"metrics,omitempty"`
	History  []HistoryPoint  `json:"history,omitempty"`
}

type HistoryPoint struct {
	ID         string  `json:"id,omitempty"`
	Ts         int64   `json:"ts"`
	CpuPercent float64 `json:"cpuPercent"`
	RamPercent float64 `json:"ramPercent"`
}

type pairRequest struct {
	ID       string `json:"id"`
	Code     string `json:"code"`
	Device   string `json:"device"`
	Approved bool   `json:"approved"`
	Token    string `json:"-"`
	Created  int64  `json:"created"`
}

type hub struct {
	mu      sync.Mutex
	servers map[string]*ServerState
	clients map[net.Conn]*sync.Mutex
	pairs   map[string]*pairRequest
	tokens  map[string]string // token -> device
}

var (
	h = &hub{servers: map[string]*ServerState{}, clients: map[net.Conn]*sync.Mutex{},
		pairs: map[string]*pairRequest{}, tokens: map[string]string{}}
	agentToken  string
	agentTokens = map[string]string{}
	dataDir     string
)

func main() {
	listen := env("LISTEN", "127.0.0.1:8910")
	agentToken = os.Getenv("AGENT_TOKEN")
	for _, pair := range strings.Split(os.Getenv("AGENT_TOKENS"), ",") {
		if kv := strings.SplitN(pair, ":", 2); len(kv) == 2 {
			agentTokens[kv[0]] = kv[1]
		}
	}
	dataDir = env("DATA_DIR", "/var/lib/siobi-monitor")
	if agentToken == "" {
		log.Fatal("AGENT_TOKEN wajib diisi")
	}
	os.MkdirAll(dataDir, 0o700)
	h.loadTokens()
	h.loadHistory()
	loadRollups()
	loadChecks()
	go checkLoop()
	loadDeadmen()
	go deadmanLoop()
	go backupLoop()

	mux := http.NewServeMux()
	mux.HandleFunc("/api/push", handlePush)
	mux.HandleFunc("/api/state", handleState)
	mux.HandleFunc("/api/report", handleReport)
	mux.HandleFunc("/api/checks", handleChecks)
	mux.HandleFunc("/api/audit", handleAudit)
	mux.HandleFunc("/api/heartbeat", handleHeartbeat)
	mux.HandleFunc("/api/deadmen", handleDeadmen)
	mux.HandleFunc("/api/action", handleActionCreate)
	mux.HandleFunc("/api/actions/poll", handleActionPoll)
	mux.HandleFunc("/api/actions/result", handleActionResult)
	mux.HandleFunc("/api/pair", handlePair)
	mux.HandleFunc("/api/pair/", handlePairStatus)
	mux.HandleFunc("/ws", handleWS)
	mux.HandleFunc("/", handleDashboard)
	mux.HandleFunc("/healthz", func(w http.ResponseWriter, r *http.Request) {
		w.Write([]byte("ok"))
	})

	go heartbeatLoop()
	log.Printf("siobi-monitor backend dengar di %s", listen)
	addrs := strings.Split(listen, ",")
	for _, addr := range addrs[1:] {
		go func(a string) {
			log.Printf("dengar juga di %s", a)
			log.Fatal(http.ListenAndServe(a, rateLimit(mux)))
		}(strings.TrimSpace(addr))
	}
	log.Fatal(http.ListenAndServe(addrs[0], rateLimit(mux)))
}

func env(k, def string) string {
	if v := os.Getenv(k); v != "" {
		return v
	}
	return def
}

func randomHex(n int) string {
	b := make([]byte, n)
	rand.Read(b)
	return hex.EncodeToString(b)
}

// ---------------------------------------------------------------- push agent

func handlePush(w http.ResponseWriter, r *http.Request) {
	body, err := io.ReadAll(io.LimitReader(r.Body, 1<<20))
	if err != nil {
		http.Error(w, "bad body", http.StatusBadRequest)
		return
	}
	var probe struct {
		ID         string  `json:"id"`
		CpuPercent float64 `json:"cpuPercent"`
		RamUsedGb  float64 `json:"ramUsedGb"`
		RamTotalGb float64 `json:"ramTotalGb"`
	}
	json.Unmarshal(body, &probe)
	if !agentAuthorizedFor(r, probe.ID) {
		logAuthFail(r, "push agent "+probe.ID)
		http.Error(w, "unauthorized", http.StatusUnauthorized)
		return
	}
	if json.Unmarshal(body, &probe) != nil || probe.ID == "" {
		http.Error(w, "bad json", http.StatusBadRequest)
		return
	}
	now := time.Now().Unix()
	h.mu.Lock()
	st, ok := h.servers[probe.ID]
	wasOnline := ok && st.Online
	if !ok {
		st = &ServerState{ID: probe.ID}
		h.servers[probe.ID] = st
	}
	st.Online = true
	st.LastSeen = now
	st.Metrics = json.RawMessage(body)
	ramPct := 0.0
	if probe.RamTotalGb > 0 {
		ramPct = probe.RamUsedGb / probe.RamTotalGb * 100
	}
	point := HistoryPoint{probe.ID, now, probe.CpuPercent, ramPct}
	st.History = append(st.History, point)
	appendHistoryFile(point)
	addRollup(probe.ID, now, probe.CpuPercent, ramPct)
	cutoff := now - 24*3600
	for len(st.History) > 0 && st.History[0].Ts < cutoff {
		st.History = st.History[1:]
	}
	snapshot := *st
	if len(snapshot.History) > 1440 {
		down := make([]HistoryPoint, 0, 1440)
		step := len(snapshot.History) / 1440
		for i := 0; i < len(snapshot.History); i += step {
			down = append(down, snapshot.History[i])
		}
		snapshot.History = down
	}
	h.mu.Unlock()

	h.broadcast(map[string]any{"type": "metrics", "server": snapshot})
	if !wasOnline {
		log.Printf("server %s ONLINE", probe.ID)
		appendAudit(auditEntry{Kind: "server", Server: probe.ID,
			Action: "Server kembali LIVE", Success: true})
	}
	w.Write([]byte(`{"ok":true}`))
}

func heartbeatLoop() {
	for {
		time.Sleep(5 * time.Second)
		now := time.Now().Unix()
		var wentOffline []string
		h.mu.Lock()
		for id, st := range h.servers {
			if st.Online && now-st.LastSeen > 20 {
				st.Online = false
				wentOffline = append(wentOffline, id)
			}
		}
		h.mu.Unlock()
		for _, id := range wentOffline {
			log.Printf("server %s OFFLINE (heartbeat terlewat)", id)
			appendAudit(auditEntry{Kind: "server", Server: id,
				Action: "Server OFFLINE (heartbeat terlewat)", Success: false})
			h.broadcast(map[string]any{"type": "status", "id": id, "online": false})
		}
	}
}

// ------------------------------------------------------------------- pairing

func handlePair(w http.ResponseWriter, r *http.Request) {
	if r.Method != http.MethodPost {
		http.Error(w, "method", http.StatusMethodNotAllowed)
		return
	}
	var req struct {
		Device string `json:"device"`
	}
	json.NewDecoder(r.Body).Decode(&req)
	codeBytes := make([]byte, 3)
	rand.Read(codeBytes)
	code := fmt.Sprintf("%06d", int(codeBytes[0])<<16|int(codeBytes[1])<<8|int(codeBytes[2]))
	code = code[len(code)-6:]
	p := &pairRequest{ID: randomHex(8), Code: code, Device: req.Device,
		Created: time.Now().Unix()}
	h.mu.Lock()
	now := time.Now().Unix()
	for id, old := range h.pairs {
		if now-old.Created > 600 {
			delete(h.pairs, id)
		}
	}
	if len(h.pairs) >= 5 {
		h.mu.Unlock()
		appendAudit(auditEntry{Kind: "pairing", Device: req.Device,
			Action:  "Pairing ditolak (terlalu banyak permintaan)",
			Success: false})
		http.Error(w, "terlalu banyak pairing", http.StatusTooManyRequests)
		return
	}
	h.pairs[p.ID] = p
	h.mu.Unlock()
	log.Printf("pairing diminta device=%q", req.Device)
	appendAudit(auditEntry{Kind: "pairing", Device: req.Device,
		Action: "Pairing diminta", Success: true})
	json.NewEncoder(w).Encode(map[string]any{"pairId": p.ID, "code": code})
}

func handlePairStatus(w http.ResponseWriter, r *http.Request) {
	id := strings.TrimPrefix(r.URL.Path, "/api/pair/")
	h.mu.Lock()
	p, ok := h.pairs[id]
	h.mu.Unlock()
	if !ok || time.Now().Unix()-p.Created > 600 {
		if ok {
			appendAudit(auditEntry{Kind: "pairing", Device: p.Device,
				Action: "Pairing kedaluwarsa", Success: false})
			h.mu.Lock()
			delete(h.pairs, id)
			h.mu.Unlock()
		}
		http.Error(w, "not found", http.StatusNotFound)
		return
	}
	// Persetujuan: BOA/Bos membuat berkas approve-<kode> di DATA_DIR.
	approveFile := filepath.Join(dataDir, "approve-"+p.Code)
	if !p.Approved {
		if _, err := os.Stat(approveFile); err == nil {
			p.Approved = true
			p.Token = randomHex(24)
			h.mu.Lock()
			h.tokens[p.Token] = p.Device
			h.mu.Unlock()
			h.saveTokens()
			os.Remove(approveFile)
			log.Printf("pairing disetujui device=%q", p.Device)
			appendAudit(auditEntry{Kind: "pairing", Device: p.Device,
				Action: "Pairing disetujui", Success: true})
		}
	}
	resp := map[string]any{"approved": p.Approved}
	if p.Approved {
		resp["token"] = p.Token
	}
	json.NewEncoder(w).Encode(resp)
}

func (h *hub) loadTokens() {
	raw, err := os.ReadFile(filepath.Join(dataDir, "clients.json"))
	if err == nil {
		json.Unmarshal(raw, &h.tokens)
	}
}

func (h *hub) saveTokens() {
	raw, _ := json.Marshal(h.tokens)
	os.WriteFile(filepath.Join(dataDir, "clients.json"), raw, 0o600)
}

func (h *hub) validClient(r *http.Request) bool {
	tok := r.URL.Query().Get("token")
	if tok == "" {
		tok = strings.TrimPrefix(r.Header.Get("Authorization"), "Bearer ")
	}
	h.mu.Lock()
	defer h.mu.Unlock()
	_, ok := h.tokens[tok]
	return ok && tok != ""
}

func handleState(w http.ResponseWriter, r *http.Request) {
	if !h.validClient(r) {
		logAuthFail(r, "data server")
		http.Error(w, "unauthorized", http.StatusUnauthorized)
		return
	}
	json.NewEncoder(w).Encode(map[string]any{
		"type": "snapshot", "servers": h.snapshot()})
}

func (h *hub) snapshot() []ServerState {
	h.mu.Lock()
	defer h.mu.Unlock()
	out := make([]ServerState, 0, len(h.servers))
	for _, st := range h.servers {
		cp := *st
		if len(cp.History) > 1440 {
			down := make([]HistoryPoint, 0, 1440)
			step := len(cp.History) / 1440
			for i := 0; i < len(cp.History); i += step {
				down = append(down, cp.History[i])
			}
			cp.History = down
		}
		out = append(out, cp)
	}
	return out
}

// ----------------------------------------------------------------- WebSocket

func (h *hub) broadcast(v any) {
	raw, _ := json.Marshal(v)
	h.mu.Lock()
	type target struct {
		conn net.Conn
		mu   *sync.Mutex
	}
	targets := make([]target, 0, len(h.clients))
	for c, m := range h.clients {
		targets = append(targets, target{c, m})
	}
	h.mu.Unlock()
	for _, t := range targets {
		c := t.conn
		t.mu.Lock()
		err := wsWriteText(c, raw)
		t.mu.Unlock()
		if err != nil {
			h.mu.Lock()
			delete(h.clients, c)
			h.mu.Unlock()
			c.Close()
		}
	}
}

func handleWS(w http.ResponseWriter, r *http.Request) {
	if !h.validClient(r) {
		logAuthFail(r, "realtime")
		http.Error(w, "unauthorized", http.StatusUnauthorized)
		return
	}
	key := r.Header.Get("Sec-WebSocket-Key")
	if key == "" {
		http.Error(w, "bukan websocket", http.StatusBadRequest)
		return
	}
	hj, ok := w.(http.Hijacker)
	if !ok {
		http.Error(w, "hijack tidak didukung", http.StatusInternalServerError)
		return
	}
	conn, rw, err := hj.Hijack()
	if err != nil {
		return
	}
	accept := wsAccept(key)
	fmt.Fprintf(rw, "HTTP/1.1 101 Switching Protocols\r\n"+
		"Upgrade: websocket\r\nConnection: Upgrade\r\n"+
		"Sec-WebSocket-Accept: %s\r\n\r\n", accept)
	rw.Flush()

	h.mu.Lock()
	h.clients[conn] = &sync.Mutex{}
	h.mu.Unlock()
	snap, _ := json.Marshal(map[string]any{
		"type": "snapshot", "servers": h.snapshot()})
	wsWriteText(conn, snap)

	// Baca frame klien: jawab ping, tutup saat close.
	reader := bufio.NewReader(conn)
	for {
		op, payload, err := wsReadFrame(reader)
		if err != nil {
			break
		}
		switch op {
		case 0x9: // ping -> pong
			wsWriteFrame(conn, 0xA, payload)
		case 0x8: // close
			wsWriteFrame(conn, 0x8, nil)
			goto done
		}
	}
done:
	h.mu.Lock()
	delete(h.clients, conn)
	h.mu.Unlock()
	conn.Close()
}

func wsAccept(key string) string {
	sum := sha1.Sum([]byte(key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"))
	return base64.StdEncoding.EncodeToString(sum[:])
}

func wsWriteText(conn net.Conn, payload []byte) error {
	return wsWriteFrame(conn, 0x1, payload)
}

var wsMu sync.Mutex

func wsWriteFrame(conn net.Conn, op byte, payload []byte) error {
	wsMu.Lock()
	defer wsMu.Unlock()
	conn.SetWriteDeadline(time.Now().Add(10 * time.Second))
	header := []byte{0x80 | op}
	switch n := len(payload); {
	case n < 126:
		header = append(header, byte(n))
	case n < 65536:
		header = append(header, 126, byte(n>>8), byte(n))
	default:
		header = append(header, 127)
		var b [8]byte
		binary.BigEndian.PutUint64(b[:], uint64(n))
		header = append(header, b[:]...)
	}
	if _, err := conn.Write(header); err != nil {
		return err
	}
	_, err := conn.Write(payload)
	return err
}

func wsReadFrame(r *bufio.Reader) (byte, []byte, error) {
	b0, err := r.ReadByte()
	if err != nil {
		return 0, nil, err
	}
	b1, err := r.ReadByte()
	if err != nil {
		return 0, nil, err
	}
	op := b0 & 0x0F
	masked := b1&0x80 != 0
	length := int64(b1 & 0x7F)
	switch length {
	case 126:
		var b [2]byte
		io.ReadFull(r, b[:])
		length = int64(binary.BigEndian.Uint16(b[:]))
	case 127:
		var b [8]byte
		io.ReadFull(r, b[:])
		length = int64(binary.BigEndian.Uint64(b[:]))
	}
	var mask [4]byte
	if masked {
		io.ReadFull(r, mask[:])
	}
	if length > 1<<20 {
		return 0, nil, fmt.Errorf("frame terlalu besar")
	}
	payload := make([]byte, length)
	if _, err := io.ReadFull(r, payload); err != nil {
		return 0, nil, err
	}
	if masked {
		for i := range payload {
			payload[i] ^= mask[i%4]
		}
	}
	return op, payload, nil
}

func handleDashboard(w http.ResponseWriter, r *http.Request) {
	if r.URL.Path != "/" {
		http.NotFound(w, r)
		return
	}
	w.Header().Set("Content-Type", "text/html; charset=utf-8")
	w.Header().Set("X-Content-Type-Options", "nosniff")
	w.Header().Set("X-Frame-Options", "DENY")
	w.Header().Set("Referrer-Policy", "no-referrer")
	w.Write([]byte(dashboardHTML))
}

const dashboardHTML = `<!doctype html>
<html lang="id"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Siobi Monitor</title>
<style>
:root{--bg:#eef2f6;--card:#fff;--text:#1c2733;--muted:#7a8a99;--track:#e6edf3}
@media(prefers-color-scheme:dark){:root{--bg:#0f141a;--card:#1a222c;--text:#e6edf3;--muted:#9fb0c0;--track:#2a3542}}
body{font-family:system-ui,sans-serif;background:var(--bg);color:var(--text);margin:0;padding:24px}
h1{font-size:22px;margin:0 0 18px}.live{color:#12b76a;font-size:13px}
.grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(340px,1fr));gap:16px}
.card{background:var(--card);border-radius:18px;padding:20px;box-shadow:0 2px 10px rgba(0,0,0,.06)}
.card.off{opacity:.55}.head{display:flex;justify-content:space-between;align-items:center;margin-bottom:14px}
.name{font-size:18px;font-weight:700;text-transform:capitalize}.os{color:var(--muted);font-size:12px;text-transform:capitalize}
.badge{font-size:11px;font-weight:700;color:#12b76a}.badge.off{color:#f04438}
.rings{display:grid;grid-template-columns:repeat(4,1fr);gap:8px;text-align:center}
.ring{position:relative;width:72px;height:72px;margin:0 auto}
.ring svg{transform:rotate(-90deg)}
.ring .val{position:absolute;inset:0;display:flex;align-items:center;justify-content:center;font-weight:700;font-size:15px}
.rlabel{font-size:12px;color:var(--muted);margin-top:4px}
.foot{display:flex;justify-content:space-between;color:var(--muted);font-size:13px;margin-top:14px}
.svc{font-size:13px;margin-top:4px}.bad{color:#f04438}
</style></head><body>
<h1>Siobi Monitor <span class="live" id="conn">menyambung…</span></h1>
<div class="grid" id="grid"></div>
<script>
let token = localStorage.getItem("siobi-token");
async function pair(){
  const r = await fetch("/api/pair", {method:"POST", body: JSON.stringify({device:"dashboard-web"})});
  const p = await r.json();
  document.getElementById("conn").textContent = "kode pairing: " + p.code + " — kirim ke BOA";
  while (true) {
    await new Promise(res=>setTimeout(res,3000));
    const s = await (await fetch("/api/pair/"+p.pairId)).json();
    if (s.approved) { token = s.token; localStorage.setItem("siobi-token", token); connect(); return; }
  }
}
const state = {};
function fmtBps(b){ if(b>=1e6) return (b/1e6).toFixed(1)+" MB/s"; if(b>=1e3) return Math.round(b/1e3)+" KB/s"; return Math.round(b)+" B/s"; }
function ring(pct,label){
  pct = Math.max(0, Math.min(100, pct||0));
  const c = pct>=90 ? "#f04438" : pct>=70 ? "#f79009" : "#12b76a";
  const circ = 2*Math.PI*30;
  return '<div><div class="ring"><svg width="72" height="72">'
    +'<circle cx="36" cy="36" r="30" fill="none" stroke="var(--track)" stroke-width="7"/>'
    +'<circle cx="36" cy="36" r="30" fill="none" stroke="'+c+'" stroke-width="7" stroke-linecap="round" stroke-dasharray="'+circ+'" stroke-dashoffset="'+(circ*(1-pct/100))+'"/>'
    +'</svg><div class="val">'+pct.toFixed(0)+'%</div></div><div class="rlabel">'+label+'</div></div>';
}
function render(){
  const grid = document.getElementById("grid"); grid.innerHTML = "";
  Object.values(state).sort((a,b)=>a.id.localeCompare(b.id)).forEach(s=>{
    const m = s.metrics || {};
    const ramPct = m.ramTotalGb ? m.ramUsedGb/m.ramTotalGb*100 : 0;
    const diskPct = m.diskTotalGb ? m.diskUsedGb/m.diskTotalGb*100 : 0;
    const loadPct = m.cores ? (m.load1||0)/m.cores*100 : 0;
    const svc = (m.services||[]).map(v=>'<div class="svc '+(v.active?"":"bad")+'">'+(v.active?"●":"○")+" "+v.name+"</div>").join("");
    grid.innerHTML += '<div class="card'+(s.online?"":" off")+'">'
      +'<div class="head"><div><div class="name">'+s.id+'</div><div class="os">'+(m.os||"")+(m.hostname?" · "+m.hostname:"")+'</div></div>'
      +'<span class="badge'+(s.online?"":" off")+'">'+(s.online?"● LIVE":"○ OFFLINE")+'</span></div>'
      +'<div class="rings">'
      + ring(loadPct,"Load") + ring(m.cpuPercent,"CPU")
      + ring(ramPct,"RAM") + ring(diskPct,"Disk")
      +'</div>'
      +'<div class="foot"><span>↓ '+fmtBps(m.netRxBps||0)+' ↑ '+fmtBps(m.netTxBps||0)+'</span>'
      +'<span>RAM '+(m.ramUsedGb||0).toFixed(1)+'/'+(m.ramTotalGb||0).toFixed(1)+' GB</span></div>'
      + svc + '</div>';
  });
}
function connect(){
  const ws = new WebSocket("ws://"+location.host+"/ws?token="+token);
  ws.onopen = ()=> document.getElementById("conn").textContent = "● LIVE";
  ws.onclose = ()=>{ document.getElementById("conn").textContent = "putus, menyambung ulang…"; setTimeout(connect, 3000); };
  ws.onmessage = e=>{
    const msg = JSON.parse(e.data);
    if (msg.type==="snapshot") msg.servers.forEach(s=> state[s.id]=s);
    if (msg.type==="metrics") state[msg.server.id]=msg.server;
    if (msg.type==="status" && state[msg.id]) state[msg.id].online = msg.online;
    render();
  };
}
if (token) connect(); else pair();
</script></body></html>`

// ------------------------------------------------------- riwayat persisten

var historyMu sync.Mutex

func appendHistoryFile(point HistoryPoint) {
	historyMu.Lock()
	defer historyMu.Unlock()
	f, err := os.OpenFile(filepath.Join(dataDir, "history.jsonl"),
		os.O_APPEND|os.O_CREATE|os.O_WRONLY, 0o600)
	if err != nil {
		return
	}
	raw, _ := json.Marshal(point)
	f.Write(append(raw, '\n'))
	f.Close()
}

func (h *hub) loadHistory() {
	raw, err := os.ReadFile(filepath.Join(dataDir, "history.jsonl"))
	if err != nil {
		return
	}
	cutoff := time.Now().Unix() - 24*3600
	kept := []HistoryPoint{}
	for _, line := range strings.Split(string(raw), "\n") {
		if line == "" {
			continue
		}
		var point HistoryPoint
		if json.Unmarshal([]byte(line), &point) != nil || point.Ts < cutoff {
			continue
		}
		kept = append(kept, point)
		st, ok := h.servers[point.ID]
		if !ok {
			st = &ServerState{ID: point.ID}
			h.servers[point.ID] = st
		}
		st.History = append(st.History, point)
		if point.Ts > st.LastSeen {
			st.LastSeen = point.Ts
		}
	}
	// Tulis ulang berkas hanya dengan 24 jam terakhir (rotasi).
	var buf strings.Builder
	for _, point := range kept {
		raw, _ := json.Marshal(point)
		buf.Write(raw)
		buf.WriteByte('\n')
	}
	os.WriteFile(filepath.Join(dataDir, "history.jsonl"),
		[]byte(buf.String()), 0o600)
	log.Printf("riwayat dimuat: %d titik", len(kept))
}

// ------------------------------------------------------------ laporan 24 jam

func handleReport(w http.ResponseWriter, r *http.Request) {
	if !h.validClient(r) {
		http.Error(w, "unauthorized", http.StatusUnauthorized)
		return
	}
	now := time.Now().Unix()
	type report struct {
		ID        string       `json:"id"`
		Online    bool         `json:"online"`
		UptimePct float64      `json:"uptimePct"`
		Daily     []daySummary `json:"daily"`
		AvgCpu    float64      `json:"avgCpu"`
		MaxCpu    float64      `json:"maxCpu"`
		AvgRam    float64      `json:"avgRam"`
		MaxRam    float64      `json:"maxRam"`
		Points    int          `json:"points"`
	}
	h.mu.Lock()
	reports := []report{}
	for id, st := range h.servers {
		rep := report{ID: id, Online: st.Online, Points: len(st.History), Daily: dailySummaries(id)}
		if len(st.History) > 0 {
			var sumCpu, sumRam float64
			for _, point := range st.History {
				sumCpu += point.CpuPercent
				sumRam += point.RamPercent
				if point.CpuPercent > rep.MaxCpu {
					rep.MaxCpu = point.CpuPercent
				}
				if point.RamPercent > rep.MaxRam {
					rep.MaxRam = point.RamPercent
				}
			}
			rep.AvgCpu = sumCpu / float64(len(st.History))
			rep.AvgRam = sumRam / float64(len(st.History))
			// Perkiraan uptime: titik diterima vs titik yang diharapkan
			// sejak titik pertama (agent push tiap 5 detik).
			span := now - st.History[0].Ts
			if span > 0 {
				expected := float64(span) / 5
				rep.UptimePct = float64(len(st.History)) / expected * 100
				if rep.UptimePct > 100 {
					rep.UptimePct = 100
				}
			}
		}
		reports = append(reports, rep)
	}
	h.mu.Unlock()
	json.NewEncoder(w).Encode(map[string]any{
		"generatedAt": now, "servers": reports, "backup": backupState})
}

// --- Cek website ala Uptime Kuma: backend mengetuk URL berkala ---

type webCheck struct {
	ID        string `json:"id"`
	Name      string `json:"name"`
	URL       string `json:"url"`
	Up        bool   `json:"up"`
	Status    int    `json:"status"`
	LatencyMs int64  `json:"latencyMs"`
	CertDays  int    `json:"certDays"`
	CheckedAt int64  `json:"checkedAt"`
	Error     string `json:"error,omitempty"`
	Cloaked   bool   `json:"cloaked"`
	OgTitle   string `json:"ogTitle,omitempty"`
}

var (
	checksMu sync.Mutex
	checks   []*webCheck
)

func checksPath() string { return filepath.Join(dataDir, "checks.json") }

func loadChecks() {
	data, err := os.ReadFile(checksPath())
	if err != nil {
		return
	}
	checksMu.Lock()
	json.Unmarshal(data, &checks)
	checksMu.Unlock()
}

func saveChecksLocked() {
	data, _ := json.Marshal(checks)
	os.WriteFile(checksPath(), data, 0o600)
}

func clientAuthorized(r *http.Request) bool {
	token := r.URL.Query().Get("token")
	h.mu.Lock()
	defer h.mu.Unlock()
	_, ok := h.tokens[token]
	return ok && token != ""
}

func handleChecks(w http.ResponseWriter, r *http.Request) {
	if !clientAuthorized(r) {
		http.Error(w, "unauthorized", http.StatusUnauthorized)
		return
	}
	switch r.Method {
	case http.MethodGet:
		checksMu.Lock()
		defer checksMu.Unlock()
		json.NewEncoder(w).Encode(map[string]interface{}{"checks": checks})
	case http.MethodPost:
		var req struct{ Name, URL string }
		if err := json.NewDecoder(io.LimitReader(r.Body, 8192)).Decode(&req); err != nil ||
			!publicURLOnly(req.URL) {
			http.Error(w, "url tidak valid", http.StatusBadRequest)
			return
		}
		checksMu.Lock()
		if len(checks) >= 20 {
			checksMu.Unlock()
			http.Error(w, "maksimal 20", http.StatusTooManyRequests)
			return
		}
		c := &webCheck{ID: randomHex(6), Name: req.Name, URL: req.URL,
			CertDays: -1}
		checks = append(checks, c)
		saveChecksLocked()
		checksMu.Unlock()
		go runCheck(c)
		appendAudit(auditEntry{Kind: "konfigurasi",
			Action: "Cek website ditambah", Target: req.URL, Success: true})
		json.NewEncoder(w).Encode(c)
	case http.MethodDelete:
		id := r.URL.Query().Get("id")
		checksMu.Lock()
		kept := checks[:0]
		for _, c := range checks {
			if c.ID != id {
				kept = append(kept, c)
			}
		}
		checks = kept
		saveChecksLocked()
		checksMu.Unlock()
		appendAudit(auditEntry{Kind: "konfigurasi",
			Action: "Cek website dihapus", Target: id, Success: true})
		w.WriteHeader(http.StatusNoContent)
	default:
		http.Error(w, "method", http.StatusMethodNotAllowed)
	}
}

func runCheck(c *webCheck) {
	client := &http.Client{Timeout: 15 * time.Second,
		CheckRedirect: func(req *http.Request, via []*http.Request) error {
			if len(via) >= 5 || !publicURLOnly(req.URL.String()) {
				return http.ErrUseLastResponse
			}
			return nil
		}}
	start := time.Now()
	resp, err := client.Get(c.URL)
	latency := time.Since(start).Milliseconds()
	cloaked, ogTitle := false, ""
	if err == nil {
		cloaked, ogTitle = checkCloaking(c.URL)
	}
	checksMu.Lock()
	wasUp, hadChecked := c.Up, c.CheckedAt > 0
	wasCloaked := c.Cloaked
	c.Cloaked = cloaked
	c.OgTitle = ogTitle
	c.LatencyMs = latency
	c.CheckedAt = time.Now().Unix()
	c.CertDays = -1
	if err != nil {
		c.Up, c.Status, c.Error = false, 0, "tidak terjangkau"
	} else {
		resp.Body.Close()
		c.Status = resp.StatusCode
		c.Up = resp.StatusCode >= 200 && resp.StatusCode < 400
		c.Error = ""
		if resp.TLS != nil && len(resp.TLS.PeerCertificates) > 0 {
			c.CertDays = int(time.Until(
				resp.TLS.PeerCertificates[0].NotAfter).Hours() / 24)
		}
	}
	up := c.Up
	saveChecksLocked()
	checksMu.Unlock()
	if hadChecked && (wasUp != up || wasCloaked != cloaked) {
		h.broadcast(map[string]interface{}{"type": "check", "check": c})
	}
}

func checkLoop() {
	for {
		checksMu.Lock()
		list := make([]*webCheck, len(checks))
		copy(list, checks)
		checksMu.Unlock()
		for _, c := range list {
			runCheck(c)
		}
		time.Sleep(60 * time.Second)
	}
}

var judolWords = []string{"judol", "togel", "slotgacor", "situsslot",
	"daftarslot", "casino", "bandartogel", "bandarslot", "pokeronline",
	"roulette", "baccarat", "maxwin", "rtpslot", "linkslot", "slot88",
	"slot777", "gacor"}

// normalizeText membongkar samaran leetspeak: t0g3l -> togel.
func normalizeText(text string) string {
	replacer := strings.NewReplacer(
		"0", "o", "1", "i", "3", "e", "4", "a", "5", "s", "7", "t",
		"@", "a", "$", "s", "!", "i")
	lower := replacer.Replace(strings.ToLower(text))
	var b strings.Builder
	for _, r := range lower {
		if (r >= 'a' && r <= 'z') || (r >= '0' && r <= '9') {
			b.WriteRune(r)
		}
	}
	return b.String()
}

func containsJudol(text string) bool {
	normalized := normalizeText(text)
	for _, word := range judolWords {
		if strings.Contains(normalized, word) {
			return true
		}
	}
	return false
}

// checkCloaking meniru perayap WhatsApp/Facebook dan memeriksa judul
// pratinjau tautan; penyerang judol sering menyajikan judul berbeda
// khusus ke perayap ini.
func checkCloaking(url string) (bool, string) {
	req, err := http.NewRequest(http.MethodGet, url, nil)
	if err != nil {
		return false, ""
	}
	req.Header.Set("User-Agent",
		"facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)")
	client := &http.Client{Timeout: 15 * time.Second}
	resp, err := client.Do(req)
	if err != nil {
		return false, ""
	}
	defer resp.Body.Close()
	body, _ := io.ReadAll(io.LimitReader(resp.Body, 512<<10))
	html := string(body)
	extract := func(pattern string) string {
		re := regexp.MustCompile(pattern)
		if m := re.FindStringSubmatch(html); len(m) > 1 {
			return m[1]
		}
		return ""
	}
	title := extract(`(?is)<title[^>]*>([^<]*)</title>`)
	ogTitle := extract(`(?is)property=["']og:title["'][^>]*content=["']([^"']*)["']`)
	if ogTitle == "" {
		ogTitle = extract(`(?is)content=["']([^"']*)["'][^>]*property=["']og:title["']`)
	}
	ogDesc := extract(`(?is)property=["']og:description["'][^>]*content=["']([^"']*)["']`)
	preview := ogTitle
	if preview == "" {
		preview = title
	}
	cloaked := containsJudol(title) || containsJudol(ogTitle) ||
		containsJudol(ogDesc)
	return cloaked, preview
}

// --- Audit trail aksi kontrol dari aplikasi ---

type auditEntry struct {
	Ts      int64  `json:"ts"`
	Kind    string `json:"kind,omitempty"` // pairing|auth|aksi|konfigurasi|server
	Device  string `json:"device"`
	Server  string `json:"server"`
	Action  string `json:"action"`
	Target  string `json:"target"`
	Detail  string `json:"detail,omitempty"`
	Success bool   `json:"success"`
}

// appendAudit mencatat satu kejadian ke catatan aktivitas (audit.jsonl).
// Jangan pernah memasukkan kode pairing/token/kata sandi ke sini.
func appendAudit(e auditEntry) {
	e.Ts = time.Now().Unix()
	raw, _ := json.Marshal(e)
	auditMu.Lock()
	defer auditMu.Unlock()
	path := filepath.Join(dataDir, "audit.jsonl")
	f, err := os.OpenFile(path, os.O_APPEND|os.O_CREATE|os.O_WRONLY, 0o600)
	if err == nil {
		f.Write(append(raw, '\n'))
		f.Close()
	}
	// Pangkas berkala agar tidak tumbuh tanpa batas: simpan 2000 baris terakhir.
	if st, err := os.Stat(path); err == nil && st.Size() > 1<<20 {
		if data, err := os.ReadFile(path); err == nil {
			lines := strings.Split(strings.TrimSpace(string(data)), "\n")
			if len(lines) > 2000 {
				lines = lines[len(lines)-2000:]
				os.WriteFile(path, []byte(strings.Join(lines, "\n")+"\n"), 0o600)
			}
		}
	}
}

var authFailMu sync.Mutex
var authFailLast = map[string]int64{}

// logAuthFail mencatat percobaan akses ditolak, maksimal 1x/menit per IP+jalur.
func logAuthFail(r *http.Request, what string) {
	ip := r.Header.Get("X-Forwarded-For")
	if ip == "" {
		ip = r.RemoteAddr
	}
	if i := strings.LastIndex(ip, ":"); i > 0 {
		ip = ip[:i]
	}
	key := ip + " " + what
	now := time.Now().Unix()
	authFailMu.Lock()
	if now-authFailLast[key] < 60 {
		authFailMu.Unlock()
		return
	}
	authFailLast[key] = now
	authFailMu.Unlock()
	appendAudit(auditEntry{Kind: "auth", Device: ip, Action: "Akses ditolak",
		Target: what, Success: false})
}

var auditMu sync.Mutex

func handleAudit(w http.ResponseWriter, r *http.Request) {
	if !clientAuthorized(r) {
		http.Error(w, "unauthorized", http.StatusUnauthorized)
		return
	}
	path := filepath.Join(dataDir, "audit.jsonl")
	switch r.Method {
	case http.MethodPost:
		var e auditEntry
		if err := json.NewDecoder(io.LimitReader(r.Body, 8192)).
			Decode(&e); err != nil {
			http.Error(w, "bad request", http.StatusBadRequest)
			return
		}
		if e.Kind == "" {
			e.Kind = "aksi"
		}
		appendAudit(e)
		w.WriteHeader(http.StatusNoContent)
	case http.MethodGet:
		raw, _ := os.ReadFile(path)
		lines := strings.Split(strings.TrimSpace(string(raw)), "\n")
		entries := []auditEntry{}
		for i := len(lines) - 1; i >= 0 && len(entries) < 100; i-- {
			var e auditEntry
			if json.Unmarshal([]byte(lines[i]), &e) == nil {
				entries = append(entries, e)
			}
		}
		json.NewEncoder(w).Encode(map[string]interface{}{
			"entries": entries})
	default:
		http.Error(w, "method", http.StatusMethodNotAllowed)
	}
}

// --- Dead man's switch: tugas berkala (backup) wajib melapor ---

type deadman struct {
	Name     string `json:"name"`
	LastSeen int64  `json:"lastSeen"`
	Alerted  bool   `json:"alerted"`
}

var (
	deadmanMu sync.Mutex
	deadmen   = map[string]*deadman{}
)

func deadmanPath() string { return filepath.Join(dataDir, "deadman.json") }

func loadDeadmen() {
	raw, err := os.ReadFile(deadmanPath())
	if err != nil {
		return
	}
	deadmanMu.Lock()
	json.Unmarshal(raw, &deadmen)
	deadmanMu.Unlock()
}

func saveDeadmenLocked() {
	raw, _ := json.Marshal(deadmen)
	os.WriteFile(deadmanPath(), raw, 0o600)
}

func handleHeartbeat(w http.ResponseWriter, r *http.Request) {
	if subtle.ConstantTimeCompare(
		[]byte(r.Header.Get("Authorization")),
		[]byte("Bearer "+agentToken)) != 1 {
		http.Error(w, "unauthorized", http.StatusUnauthorized)
		return
	}
	name := r.URL.Query().Get("name")
	if name == "" || len(name) > 64 {
		http.Error(w, "name wajib", http.StatusBadRequest)
		return
	}
	deadmanMu.Lock()
	d, ok := deadmen[name]
	if !ok {
		d = &deadman{Name: name}
		deadmen[name] = d
	}
	wasAlerted := d.Alerted
	d.LastSeen = time.Now().Unix()
	d.Alerted = false
	saveDeadmenLocked()
	deadmanMu.Unlock()
	if wasAlerted {
		h.broadcast(map[string]interface{}{"type": "deadman",
			"name": name, "ok": true})
		appendAudit(auditEntry{Kind: "server", Action: "Tugas berkala melapor lagi",
			Target: name, Success: true})
	}
	w.WriteHeader(http.StatusNoContent)
}

func handleDeadmen(w http.ResponseWriter, r *http.Request) {
	if !clientAuthorized(r) {
		http.Error(w, "unauthorized", http.StatusUnauthorized)
		return
	}
	deadmanMu.Lock()
	list := make([]*deadman, 0, len(deadmen))
	for _, d := range deadmen {
		list = append(list, d)
	}
	deadmanMu.Unlock()
	json.NewEncoder(w).Encode(map[string]interface{}{"deadmen": list})
}

func deadmanLoop() {
	for {
		time.Sleep(10 * time.Minute)
		now := time.Now().Unix()
		deadmanMu.Lock()
		for _, d := range deadmen {
			if !d.Alerted && now-d.LastSeen > 25*3600 {
				d.Alerted = true
				saveDeadmenLocked()
				h.broadcast(map[string]interface{}{"type": "deadman",
					"name": d.Name, "ok": false})
			}
		}
		deadmanMu.Unlock()
	}
}

// --- Relay aksi allowlist: HP -> backend -> agent (tanpa SSH) ---

type relayAction struct {
	ID      string `json:"id"`
	Server  string `json:"server"`
	Kind    string `json:"kind"`
	Service string `json:"service"`
	Result  string `json:"result,omitempty"`
	Done    bool   `json:"done"`
	Ts      int64  `json:"ts"`
}

var (
	relayMu    sync.Mutex
	relayQueue = map[string][]*relayAction{}
	relayByID  = map[string]*relayAction{}
)

func agentAuthorized(r *http.Request) bool {
	return agentAuthorizedFor(r, "")
}

// agentAuthorizedFor: token per-node bila terdaftar, selain itu token bersama.
func agentAuthorizedFor(r *http.Request, server string) bool {
	expected := agentToken
	if server != "" {
		if t, ok := agentTokens[server]; ok {
			expected = t
		}
	}
	return subtle.ConstantTimeCompare(
		[]byte(r.Header.Get("Authorization")),
		[]byte("Bearer "+expected)) == 1
}

func handleActionCreate(w http.ResponseWriter, r *http.Request) {
	if !clientAuthorized(r) {
		http.Error(w, "unauthorized", http.StatusUnauthorized)
		return
	}
	if r.Method == http.MethodGet {
		relayMu.Lock()
		a := relayByID[r.URL.Query().Get("id")]
		relayMu.Unlock()
		if a == nil {
			http.Error(w, "not found", http.StatusNotFound)
			return
		}
		json.NewEncoder(w).Encode(a)
		return
	}
	var req struct{ Server, Kind, Service string }
	if err := json.NewDecoder(io.LimitReader(r.Body, 8192)).
		Decode(&req); err != nil ||
		(!map[string]bool{"log":true,"restart":true,"files":true,"readfile":true,"cmd":true}[req.Kind]) ||
		!regexp.MustCompile(`^[A-Za-z0-9@._/ -]+$`).MatchString(req.Service) ||
		strings.Contains(req.Service, "..") ||
		!regexp.MustCompile(`^[A-Za-z0-9_-]+$`).MatchString(req.Server) {
		http.Error(w, "aksi tidak valid", http.StatusBadRequest)
		return
	}
	a := &relayAction{ID: randomHex(8), Server: req.Server,
		Kind: req.Kind, Service: req.Service, Ts: time.Now().Unix()}
	relayMu.Lock()
	relayQueue[req.Server] = append(relayQueue[req.Server], a)
	relayByID[a.ID] = a
	relayMu.Unlock()
	label := "Lihat log"
	if req.Kind == "restart" {
		label = "Restart layanan"
	}
	appendAudit(auditEntry{Kind: "aksi", Server: req.Server,
		Action: label, Target: req.Service, Success: true})
	json.NewEncoder(w).Encode(a)
}

func handleActionPoll(w http.ResponseWriter, r *http.Request) {
	if !agentAuthorizedFor(r, r.URL.Query().Get("server")) {
		http.Error(w, "unauthorized", http.StatusUnauthorized)
		return
	}
	server := r.URL.Query().Get("server")
	relayMu.Lock()
	queue := relayQueue[server]
	relayQueue[server] = nil
	relayMu.Unlock()
	if queue == nil {
		queue = []*relayAction{}
	}
	json.NewEncoder(w).Encode(map[string]interface{}{"actions": queue})
}

func handleActionResult(w http.ResponseWriter, r *http.Request) {
	var req struct{ ID, Result, Server string }
	body, _ := io.ReadAll(io.LimitReader(r.Body, 65536))
	if json.Unmarshal(body, &req) != nil {
		http.Error(w, "bad request", http.StatusBadRequest)
		return
	}
	if !agentAuthorizedFor(r, req.Server) && !agentAuthorized(r) {
		http.Error(w, "unauthorized", http.StatusUnauthorized)
		return
	}
	relayMu.Lock()
	var done *relayAction
	if a := relayByID[req.ID]; a != nil && !a.Done {
		a.Result = req.Result
		a.Done = true
		cp := *a
		done = &cp
	}
	relayMu.Unlock()
	if done != nil {
		label := "Log selesai"
		if done.Kind == "restart" {
			label = "Restart selesai"
		}
		ok := !strings.Contains(strings.ToLower(req.Result), "gagal") &&
			!strings.Contains(strings.ToLower(req.Result), "error")
		appendAudit(auditEntry{Kind: "aksi", Server: done.Server,
			Action: label, Target: done.Service, Success: ok})
	}
	w.WriteHeader(http.StatusNoContent)
}

// Rate limit sederhana per IP untuk backend publik.
var (
	rateMu   sync.Mutex
	rateHits = map[string][]int64{}
)

func rateLimit(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		ip := r.Header.Get("X-Forwarded-For")
		if ip == "" {
			ip = r.RemoteAddr
		}
		now := time.Now().Unix()
		rateMu.Lock()
		hits := rateHits[ip][:0]
		for _, t := range rateHits[ip] {
			if now-t < 60 {
				hits = append(hits, t)
			}
		}
		hits = append(hits, now)
		rateHits[ip] = hits
		over := len(hits) > 240
		rateMu.Unlock()
		if over {
			http.Error(w, "terlalu banyak permintaan",
				http.StatusTooManyRequests)
			return
		}
		next.ServeHTTP(w, r)
	})
}

// publicURLOnly menolak URL cek yang menunjuk jaringan privat
// (anti SSRF ke tailnet/LAN dari backend).
func publicURLOnly(raw string) bool {
	u, err := url.Parse(raw)
	if err != nil || (u.Scheme != "https" && u.Scheme != "http") {
		return false
	}
	host := u.Hostname()
	if ip := net.ParseIP(host); ip != nil {
		return !(ip.IsPrivate() || ip.IsLoopback() ||
			ip.IsLinkLocalUnicast() || ip.IsUnspecified())
	}
	ips, err := net.LookupIP(host)
	if err != nil || len(ips) == 0 {
		return false
	}
	for _, ip := range ips {
		if ip.IsPrivate() || ip.IsLoopback() ||
			ip.IsLinkLocalUnicast() || ip.IsUnspecified() {
			return false
		}
	}
	return true
}

// --- Rollup harian 30 hari (ala Resource Monitor RAST) ---

type dayRollup struct {
	Day    string  `json:"day"`
	Count  int     `json:"count"`
	SumCpu float64 `json:"sumCpu"`
	MaxCpu float64 `json:"maxCpu"`
	SumRam float64 `json:"sumRam"`
	MaxRam float64 `json:"maxRam"`
}

var (
	rollupMu sync.Mutex
	rollups  = map[string]map[string]*dayRollup{}
)

func rollupPath() string { return filepath.Join(dataDir, "rollup.json") }

func loadRollups() {
	raw, err := os.ReadFile(rollupPath())
	if err == nil {
		json.Unmarshal(raw, &rollups)
	}
}

func addRollup(id string, ts int64, cpu, ram float64) {
	day := time.Unix(ts, 0).In(time.FixedZone("WIB", 7*3600)).
		Format("2006-01-02")
	rollupMu.Lock()
	defer rollupMu.Unlock()
	if rollups[id] == nil {
		rollups[id] = map[string]*dayRollup{}
	}
	d := rollups[id][day]
	if d == nil {
		d = &dayRollup{Day: day}
		rollups[id][day] = d
	}
	d.Count++
	d.SumCpu += cpu
	d.SumRam += ram
	if cpu > d.MaxCpu {
		d.MaxCpu = cpu
	}
	if ram > d.MaxRam {
		d.MaxRam = ram
	}
	// Simpan berkala saja agar tidak menulis tiap 5 detik.
	if d.Count%60 == 0 {
		cutoff := time.Now().AddDate(0, 0, -35).
			Format("2006-01-02")
		for srv, days := range rollups {
			for day := range days {
				if day < cutoff {
					delete(days, day)
				}
			}
			_ = srv
		}
		raw, _ := json.Marshal(rollups)
		os.WriteFile(rollupPath(), raw, 0600)
	}
}

type daySummary struct {
	Day     string  `json:"day"`
	AvgCpu  float64 `json:"avgCpu"`
	MaxCpu  float64 `json:"maxCpu"`
	AvgRam  float64 `json:"avgRam"`
	UptimeH float64 `json:"uptimeH"`
}

func dailySummaries(id string) []daySummary {
	rollupMu.Lock()
	defer rollupMu.Unlock()
	out := []daySummary{}
	for _, d := range rollups[id] {
		if d.Count == 0 {
			continue
		}
		out = append(out, daySummary{Day: d.Day,
			AvgCpu: d.SumCpu / float64(d.Count), MaxCpu: d.MaxCpu,
			AvgRam:  d.SumRam / float64(d.Count),
			UptimeH: float64(d.Count) * 5 / 3600})
	}
	sort.Slice(out, func(i, j int) bool { return out[i].Day < out[j].Day })
	if len(out) > 30 {
		out = out[len(out)-30:]
	}
	return out
}

// --- Backup Center: arsip harian data backend, retensi 14 ---

var backupState struct {
	LastAt int64 `json:"lastAt"`
	Count  int   `json:"count"`
	Bytes  int64 `json:"bytes"`
}

func backupLoop() {
	for {
		runBackup()
		time.Sleep(6 * time.Hour)
	}
}

func runBackup() {
	dir := filepath.Join(dataDir, "backups")
	os.MkdirAll(dir, 0700)
	today := time.Now().In(time.FixedZone("WIB", 7*3600)).
		Format("20060102")
	target := filepath.Join(dir, "siobi-backend-"+today+".tar.gz")
	if _, err := os.Stat(target); err != nil {
		f, err := os.CreateTemp(dir, ".tmp-*.tar.gz")
		if err == nil {
			gz := gzip.NewWriter(f)
			tw := tar.NewWriter(gz)
			entries, _ := os.ReadDir(dataDir)
			for _, e := range entries {
				if e.IsDir() || strings.HasPrefix(e.Name(), "history-backup") ||
					strings.HasPrefix(e.Name(), "approve-") {
					continue
				}
				raw, err := os.ReadFile(filepath.Join(dataDir, e.Name()))
				if err != nil {
					continue
				}
				tw.WriteHeader(&tar.Header{Name: e.Name(),
					Mode: 0600, Size: int64(len(raw))})
				tw.Write(raw)
			}
			tw.Close()
			gz.Close()
			f.Close()
			os.Chmod(f.Name(), 0600)
			os.Rename(f.Name(), target)
			appendAudit(auditEntry{Kind: "backup",
				Action: "Backup harian dibuat", Success: true})
		}
	}
	// Retensi 14 arsip terakhir.
	files, _ := filepath.Glob(filepath.Join(dir, "siobi-backend-*.tar.gz"))
	sort.Strings(files)
	for len(files) > 14 {
		os.Remove(files[0])
		files = files[1:]
	}
	backupState.Count = len(files)
	if len(files) > 0 {
		if info, err := os.Stat(files[len(files)-1]); err == nil {
			backupState.LastAt = info.ModTime().Unix()
			backupState.Bytes = info.Size()
		}
	}
}

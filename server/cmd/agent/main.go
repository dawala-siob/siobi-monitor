// Siobi Monitor agent: kumpulkan metrik dari /proc dan push ke backend
// tiap 5 detik. Hanya pustaka standar Go; satu binary kecil.
package main

import (
	"bytes"
	"encoding/json"
	"fmt"
	"log"
	"net/http"
	"os"
	"os/exec"
	"path/filepath"
	"sort"
	"strconv"
	"strings"
	"syscall"
	"time"
)

type Service struct {
	Name   string `json:"name"`
	Active bool   `json:"active"`
}

type Process struct {
	Name  string  `json:"name"`
	RssMb float64 `json:"rssMb"`
}

type Security struct {
	BannedIps     int   `json:"bannedIps"`
	ExploitToday  int   `json:"exploitToday"`
	JudolHits     int   `json:"judolHits"`
	IntegrityOk   bool  `json:"integrityOk"`
	ChangedFiles  int   `json:"changedFiles"`
	ScannedAt     int64 `json:"scannedAt"`
}

type Disk struct {
	Mount   string  `json:"mount"`
	UsedGb  float64 `json:"usedGb"`
	TotalGb float64 `json:"totalGb"`
}

type Iface struct {
	Name  string  `json:"name"`
	RxBps float64 `json:"rxBps"`
	TxBps float64 `json:"txBps"`
}

type Metrics struct {
	ID           string    `json:"id"`
	Hostname     string    `json:"hostname"`
	OS           string    `json:"os"`
	Ts           int64     `json:"ts"`
	CpuPercent   float64   `json:"cpuPercent"`
	Cores        int       `json:"cores"`
	Load1        float64   `json:"load1"`
	Load5        float64   `json:"load5"`
	Load15       float64   `json:"load15"`
	RamUsedGb    float64   `json:"ramUsedGb"`
	RamTotalGb   float64   `json:"ramTotalGb"`
	DiskUsedGb   float64   `json:"diskUsedGb"`
	DiskTotalGb  float64   `json:"diskTotalGb"`
	UptimeSec    int64     `json:"uptimeSec"`
	NetRxBps     float64   `json:"netRxBps"`
	NetTxBps     float64   `json:"netTxBps"`
	TempC        float64   `json:"tempC"`
	Services     []Service `json:"services"`
	TopProcesses []Process `json:"topProcesses"`
	Security     *Security `json:"security,omitempty"`
	Disks        []Disk    `json:"disks"`
	Ifaces       []Iface   `json:"ifaces"`
}

var (
	prevCpuTotal, prevCpuIdle uint64
	prevRx, prevTx            uint64
	prevIfaces                = map[string][2]uint64{}
	prevAt                    time.Time
)

func main() {
	backend := os.Getenv("BACKEND_URL")
	token := os.Getenv("AGENT_TOKEN")
	id := os.Getenv("SERVER_ID")
	if backend == "" || token == "" || id == "" {
		log.Fatal("BACKEND_URL, AGENT_TOKEN, SERVER_ID wajib diisi")
	}
	services := []string{}
	if s := os.Getenv("SERVICES"); s != "" {
		services = strings.Split(s, ",")
	}
	hostname, _ := os.Hostname()
	client := &http.Client{Timeout: 8 * time.Second}
	log.Printf("agent %s -> %s", id, backend)

	collect(id, hostname, services) // panaskan delta CPU/network
	for {
		time.Sleep(5 * time.Second)
		m := collect(id, hostname, services)
		raw, _ := json.Marshal(m)
		req, _ := http.NewRequest(http.MethodPost, backend+"/api/push",
			bytes.NewReader(raw))
		req.Header.Set("Authorization", "Bearer "+token)
		req.Header.Set("Content-Type", "application/json")
		resp, err := client.Do(req)
		if err != nil {
			log.Printf("push gagal: %v", err)
			continue
		}
		resp.Body.Close()
		if resp.StatusCode != http.StatusOK {
			log.Printf("push ditolak: %s", resp.Status)
		}
		pollActions(client, backend, token, id, services)
	}
}

// pollActions menjalankan aksi allowlist dari backend: hanya log dan
// restart service yang terdaftar di SERVICES agent ini.
func pollActions(client *http.Client, backend, token, id string,
	services []string) {
	req, _ := http.NewRequest(http.MethodGet,
		backend+"/api/actions/poll?server="+id, nil)
	req.Header.Set("Authorization", "Bearer "+token)
	resp, err := client.Do(req)
	if err != nil {
		return
	}
	defer resp.Body.Close()
	var payload struct {
		Actions []struct{ ID, Kind, Service string }
	}
	if json.NewDecoder(resp.Body).Decode(&payload) != nil {
		return
	}
	allowed := map[string]bool{}
	for _, s := range services {
		allowed[strings.TrimSpace(s)] = true
	}
	for _, a := range payload.Actions {
		result := "Service tidak ada di allowlist agent."
		switch a.Kind {
		case "files":
			result = listFiles(a.Service)
		case "readfile":
			result = readFileTail(a.Service)
		case "cmd":
			result = runPreset(a.Service)
		}
		if a.Kind == "files" || a.Kind == "readfile" || a.Kind == "cmd" {
			// hasil sudah diisi di atas
		} else if allowed[a.Service] {
			switch a.Kind {
			case "log":
				out, _ := exec.Command("sh", "-c",
					"journalctl -u "+a.Service+" -n 50 --no-pager 2>/dev/null"+
						" || logread 2>/dev/null | grep -i "+a.Service+
						" | tail -50").CombinedOutput()
				result = string(out)
			case "restart":
				out, _ := exec.Command("sh", "-c",
					"systemctl restart "+a.Service+" 2>/dev/null"+
						" && sleep 2 && systemctl is-active "+a.Service+
						" || /etc/init.d/"+a.Service+" restart").CombinedOutput()
				result = string(out)
			}
			if strings.TrimSpace(result) == "" {
				result = "Selesai tanpa keluaran."
			}
		}
		raw, _ := json.Marshal(map[string]string{
			"id": a.ID, "result": result, "server": id})
		rreq, _ := http.NewRequest(http.MethodPost,
			backend+"/api/actions/result", bytes.NewReader(raw))
		rreq.Header.Set("Authorization", "Bearer "+token)
		rreq.Header.Set("Content-Type", "application/json")
		if rresp, err := client.Do(rreq); err == nil {
			rresp.Body.Close()
		}
	}
}

var osID = detectOS()

func detectOS() string {
	raw, err := os.ReadFile("/etc/os-release")
	if err != nil {
		return ""
	}
	for _, line := range strings.Split(string(raw), "\n") {
		if strings.HasPrefix(line, "ID=") {
			return strings.Trim(strings.TrimPrefix(line, "ID="), "\"")
		}
	}
	return ""
}

func collect(id, hostname string, services []string) Metrics {
	now := time.Now()
	m := Metrics{ID: id, Hostname: hostname, OS: osID, Ts: now.Unix()}

	// CPU % dari delta /proc/stat
	if raw, err := os.ReadFile("/proc/stat"); err == nil {
		for _, line := range strings.Split(string(raw), "\n") {
			f := strings.Fields(line)
			if len(f) >= 8 && f[0] == "cpu" {
				var total uint64
				for _, v := range f[1:8] {
					n, _ := strconv.ParseUint(v, 10, 64)
					total += n
				}
				idle, _ := strconv.ParseUint(f[4], 10, 64)
				if prevCpuTotal > 0 && total > prevCpuTotal {
					dTotal := float64(total - prevCpuTotal)
					dIdle := float64(idle - prevCpuIdle)
					m.CpuPercent = (1 - dIdle/dTotal) * 100
				}
				prevCpuTotal, prevCpuIdle = total, idle
			}
			if strings.HasPrefix(line, "cpu") && len(line) > 3 &&
				line[3] >= '0' && line[3] <= '9' {
				m.Cores++
			}
		}
	}
	if m.Cores == 0 {
		m.Cores = 1
	}

	if raw, err := os.ReadFile("/proc/loadavg"); err == nil {
		f := strings.Fields(string(raw))
		if len(f) >= 3 {
			m.Load1, _ = strconv.ParseFloat(f[0], 64)
			m.Load5, _ = strconv.ParseFloat(f[1], 64)
			m.Load15, _ = strconv.ParseFloat(f[2], 64)
		}
	}

	if raw, err := os.ReadFile("/proc/meminfo"); err == nil {
		var totalKb, availKb float64
		for _, line := range strings.Split(string(raw), "\n") {
			f := strings.Fields(line)
			if len(f) >= 2 && f[0] == "MemTotal:" {
				totalKb, _ = strconv.ParseFloat(f[1], 64)
			}
			if len(f) >= 2 && f[0] == "MemAvailable:" {
				availKb, _ = strconv.ParseFloat(f[1], 64)
			}
		}
		m.RamTotalGb = totalKb / 1048576
		m.RamUsedGb = (totalKb - availKb) / 1048576
	}

	var st syscall.Statfs_t
	if syscall.Statfs("/", &st) == nil {
		total := float64(st.Blocks) * float64(st.Bsize)
		free := float64(st.Bavail) * float64(st.Bsize)
		m.DiskTotalGb = total / 1e9
		m.DiskUsedGb = (total - free) / 1e9
	}

	if raw, err := os.ReadFile("/proc/uptime"); err == nil {
		f := strings.Fields(string(raw))
		if len(f) >= 1 {
			sec, _ := strconv.ParseFloat(f[0], 64)
			m.UptimeSec = int64(sec)
		}
	}

	// Throughput jaringan dari delta /proc/net/dev (selain loopback)
	if raw, err := os.ReadFile("/proc/net/dev"); err == nil {
		var rx, tx uint64
		for _, line := range strings.Split(string(raw), "\n")[2:] {
			parts := strings.SplitN(line, ":", 2)
			if len(parts) != 2 || strings.TrimSpace(parts[0]) == "lo" {
				continue
			}
			f := strings.Fields(parts[1])
			if len(f) >= 9 {
				r, _ := strconv.ParseUint(f[0], 10, 64)
				t, _ := strconv.ParseUint(f[8], 10, 64)
				rx += r
				tx += t
			}
		}
		if !prevAt.IsZero() {
			dt := now.Sub(prevAt).Seconds()
			for _, line := range strings.Split(string(raw), "\n")[2:] {
				parts := strings.SplitN(line, ":", 2)
				if len(parts) != 2 {
					continue
				}
				name := strings.TrimSpace(parts[0])
				f := strings.Fields(parts[1])
				if name == "lo" || len(f) < 9 {
					continue
				}
				r, _ := strconv.ParseUint(f[0], 10, 64)
				t, _ := strconv.ParseUint(f[8], 10, 64)
				if prev, ok := prevIfaces[name]; ok && dt > 0 &&
					r >= prev[0] && t >= prev[1] {
					m.Ifaces = append(m.Ifaces, Iface{Name: name,
						RxBps: float64(r-prev[0]) / dt,
						TxBps: float64(t-prev[1]) / dt})
				}
				prevIfaces[name] = [2]uint64{r, t}
			}
		}
		if !prevAt.IsZero() && rx >= prevRx && tx >= prevTx {
			dt := now.Sub(prevAt).Seconds()
			if dt > 0 {
				m.NetRxBps = float64(rx-prevRx) / dt
				m.NetTxBps = float64(tx-prevTx) / dt
			}
		}
		prevRx, prevTx, prevAt = rx, tx, now
	}

	// Suhu tertinggi dari thermal zone bila ada
	zones, _ := filepath.Glob("/sys/class/thermal/thermal_zone*/temp")
	for _, z := range zones {
		if raw, err := os.ReadFile(z); err == nil {
			v, _ := strconv.ParseFloat(strings.TrimSpace(string(raw)), 64)
			if v > 1000 {
				v /= 1000
			}
			if v > m.TempC && v < 150 {
				m.TempC = v
			}
		}
	}

	for _, name := range services {
		name = strings.TrimSpace(name)
		if name == "" {
			continue
		}
		active := false
		if out, err := exec.Command("systemctl", "is-active", name).Output(); err == nil {
			state := strings.TrimSpace(string(out))
			active = state == "active" || state == "reloading"
		} else if out, err := exec.Command("rc-service", name, "status").Output(); err == nil {
			active = strings.Contains(string(out), "started")
		} else if _, err := exec.Command("/etc/init.d/"+name, "status").Output(); err == nil {
			// OpenWrt: exit 0 berarti aktif ("running" atau
			// "active with no instances" untuk firewall).
			active = true
		}
		m.Services = append(m.Services, Service{Name: name, Active: active})
	}
	if m.Services == nil {
		m.Services = []Service{}
	}

	m.Disks = disks()
	if m.Ifaces == nil {
		m.Ifaces = []Iface{}
	}
	sort.Slice(m.Ifaces, func(i, j int) bool {
		return m.Ifaces[i].RxBps+m.Ifaces[i].TxBps >
			m.Ifaces[j].RxBps+m.Ifaces[j].TxBps
	})
	if len(m.Ifaces) > 6 {
		m.Ifaces = m.Ifaces[:6]
	}
	m.TopProcesses = topProcesses(5)
	m.Security = readSecurity()
	return m
}

func topProcesses(n int) []Process {
	entries, err := os.ReadDir("/proc")
	if err != nil {
		return []Process{}
	}
	pageKb := float64(os.Getpagesize()) / 1024
	var procs []Process
	for _, e := range entries {
		if !e.IsDir() {
			continue
		}
		if _, err := strconv.Atoi(e.Name()); err != nil {
			continue
		}
		raw, err := os.ReadFile("/proc/" + e.Name() + "/statm")
		if err != nil {
			continue
		}
		f := strings.Fields(string(raw))
		if len(f) < 2 {
			continue
		}
		rssPages, _ := strconv.ParseFloat(f[1], 64)
		nameRaw, _ := os.ReadFile("/proc/" + e.Name() + "/comm")
		name := strings.TrimSpace(string(nameRaw))
		if cmdRaw, err := os.ReadFile("/proc/" + e.Name() + "/cmdline"); err == nil {
			cmd := strings.TrimSpace(strings.ReplaceAll(string(cmdRaw), "\x00", " "))
			if cmd != "" {
				parts := strings.Fields(cmd)
				base := parts[0]
				if i := strings.LastIndex(base, "/"); i >= 0 {
					base = base[i+1:]
				}
				name = base
				for _, a := range parts[1:] {
					if !strings.HasPrefix(a, "-") && len(a) > 2 {
						name += " " + a
						break
					}
				}
				if len(name) > 48 {
					name = name[:48]
				}
			}
		}
		procs = append(procs, Process{
			Name:  name,
			RssMb: rssPages * pageKb / 1024,
		})
	}
	sort.Slice(procs, func(i, j int) bool { return procs[i].RssMb > procs[j].RssMb })
	if len(procs) > n {
		procs = procs[:n]
	}
	if procs == nil {
		procs = []Process{}
	}
	return procs
}

var _ = fmt.Sprintf

func readSecurity() *Security {
	data, err := os.ReadFile("/var/lib/siobi-monitor/security.json")
	if err != nil {
		return nil
	}
	var sec Security
	if json.Unmarshal(data, &sec) != nil {
		return nil
	}
	return &sec
}

// disks: filesystem nyata dari /proc/mounts (bukan tmpfs/proc/dll).
func disks() []Disk {
	raw, err := os.ReadFile("/proc/mounts")
	if err != nil {
		return []Disk{}
	}
	skip := map[string]bool{"tmpfs": true, "proc": true, "sysfs": true,
		"devtmpfs": true, "devpts": true, "cgroup": true, "cgroup2": true,
		"overlay": true, "squashfs": true, "ramfs": true, "mqueue": true,
		"debugfs": true, "tracefs": true, "securityfs": true,
		"pstore": true, "bpf": true, "configfs": true, "fusectl": true,
		"hugetlbfs": true, "autofs": true, "binfmt_misc": true}
	seen := map[string]bool{}
	out := []Disk{}
	for _, line := range strings.Split(string(raw), "\n") {
		f := strings.Fields(line)
		if len(f) < 3 || skip[f[2]] || seen[f[1]] {
			continue
		}
		seen[f[1]] = true
		var st syscall.Statfs_t
		if syscall.Statfs(f[1], &st) != nil || st.Blocks == 0 {
			continue
		}
		total := float64(st.Blocks) * float64(st.Bsize)
		free := float64(st.Bavail) * float64(st.Bsize)
		out = append(out, Disk{Mount: f[1],
			UsedGb: (total - free) / 1e9, TotalGb: total / 1e9})
	}
	sort.Slice(out, func(i, j int) bool {
		return out[i].TotalGb > out[j].TotalGb
	})
	if len(out) > 8 {
		out = out[:8]
	}
	return out
}

// Terminal aman: hanya perintah preset, tanpa shell bebas.
var presets = map[string]string{
	"df":      "df -h -x tmpfs -x devtmpfs -x overlay",
	"free":    "free -h",
	"uptime":  "uptime",
	"ps":      "ps aux --sort=-%mem 2>/dev/null | head -15 || ps w | head -15",
	"ss":      "ss -tlnp 2>/dev/null | head -30 || netstat -tlnp 2>/dev/null | head -30",
	"docker":  "docker ps --format '{{.Names}} {{.Status}}' 2>/dev/null || echo 'Docker tidak ada/tidak jalan'",
	"errors":  "journalctl -p err -n 30 --no-pager 2>/dev/null || logread 2>/dev/null | tail -30",
	"who":     "who; last -n 5 2>/dev/null | head -5",
	"temp":    "cat /sys/class/thermal/thermal_zone*/temp 2>/dev/null || echo 'tidak ada sensor'",
}

func runPreset(name string) string {
	cmd, ok := presets[name]
	if !ok {
		return "Perintah tidak ada di allowlist."
	}
	out, _ := exec.Command("sh", "-c", cmd).CombinedOutput()
	if len(out) > 8000 {
		out = out[:8000]
	}
	if strings.TrimSpace(string(out)) == "" {
		return "Selesai tanpa keluaran."
	}
	return string(out)
}

func cleanPath(p string) (string, bool) {
	if p == "" {
		p = "/"
	}
	clean := filepath.Clean(p)
	if !strings.HasPrefix(clean, "/") {
		return "", false
	}
	// Blokir berkas rahasia yang jelas.
	for _, blocked := range []string{"/proc", "/dev", "/sys", "/run",
		"/root", "/boot"} {
		if clean == blocked || strings.HasPrefix(clean, blocked+"/") {
			return "", false
		}
	}
	allowedRoots := []string{"/var/log", "/opt", "/srv", "/home",
		"/etc", "/var/lib", "/usr/local", "/tmp"}
	inside := clean == "/"
	for _, root := range allowedRoots {
		if clean == root || strings.HasPrefix(clean, root+"/") {
			inside = true
		}
	}
	if !inside {
		return "", false
	}
	lower := strings.ToLower(clean)
	for _, bad := range []string{"/.ssh", "id_rsa", "id_ed25519",
		".env", "shadow", "private", "keystore", ".key", "token",
		"credentials", "passwd"} {
		if strings.Contains(lower, bad) {
			return "", false
		}
	}
	return clean, true
}

func listFiles(p string) string {
	clean, ok := cleanPath(p)
	if !ok {
		return "Path ditolak demi keamanan."
	}
	entries, err := os.ReadDir(clean)
	if err != nil {
		return "Gagal membaca: " + err.Error()
	}
	var lines []string
	for _, e := range entries {
		info, _ := e.Info()
		size := int64(0)
		if info != nil {
			size = info.Size()
		}
		kind := "f"
		if e.IsDir() {
			kind = "d"
		}
		mtime, perm := int64(0), ""
		if info != nil {
			mtime = info.ModTime().Unix()
			perm = info.Mode().Perm().String()
		}
		lines = append(lines, kind+"\t"+e.Name()+"\t"+
			strconv.FormatInt(size, 10)+"\t"+
			strconv.FormatInt(mtime, 10)+"\t"+perm)
		if len(lines) >= 200 {
			break
		}
	}
	sort.Strings(lines)
	return clean + "\n" + strings.Join(lines, "\n")
}

func readFileTail(p string) string {
	clean, ok := cleanPath(p)
	if !ok {
		return "Path ditolak demi keamanan."
	}
	raw, err := os.ReadFile(clean)
	if err != nil {
		return "Gagal membaca: " + err.Error()
	}
	if len(raw) > 8000 {
		raw = raw[len(raw)-8000:]
	}
	return string(raw)
}

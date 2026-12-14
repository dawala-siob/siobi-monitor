package id.mrobis.siobimonitor

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/** Data ekstra dari agent yang tidak ada di jalur SSH. */
data class LiveExtra(
    val cpuPercent: Double,
    val netRxBps: Double,
    val netTxBps: Double,
    val tempC: Double,
    val services: List<Pair<String, Boolean>>,
    val topProcesses: List<Pair<String, Double>>,
    val historyCpu: List<Double> = emptyList(),
    val historyRam: List<Double> = emptyList(),
    val security: SecurityInfo? = null,
    val disks: List<Triple<String, Double, Double>> = emptyList(),
    val ifaces: List<Triple<String, Double, Double>> = emptyList(),
    val os: String = ""
)

data class SecurityInfo(
    val bannedIps: Int, val exploitToday: Int, val judolHits: Int,
    val integrityOk: Boolean, val changedFiles: Int,
    val scannedAt: Long = 0
)

object RealtimeParser {
    /** Ubah JSON metrik agent menjadi [Metrics] + [LiveExtra]. */
    fun parse(m: JSONObject, nowMs: Long, server: JSONObject? = null): Pair<Metrics, LiveExtra> {
        val ramTotalKb = (m.optDouble("ramTotalGb") * 1024 * 1024).toLong()
        val ramUsedKb = (m.optDouble("ramUsedGb") * 1024 * 1024).toLong()
        val diskTotalKb = (m.optDouble("diskTotalGb") * 1000 * 1000).toLong()
        val diskUsedKb = (m.optDouble("diskUsedGb") * 1000 * 1000).toLong()
        val metrics = Metrics(
            online = true,
            hostname = m.optString("hostname"),
            load1 = m.optDouble("load1"),
            load5 = m.optDouble("load5"),
            load15 = m.optDouble("load15"),
            cores = m.optInt("cores", 1).coerceAtLeast(1),
            ramTotalKb = ramTotalKb,
            ramAvailableKb = (ramTotalKb - ramUsedKb).coerceAtLeast(0),
            diskTotalKb = diskTotalKb,
            diskUsedKb = diskUsedKb,
            diskFreeKb = (diskTotalKb - diskUsedKb).coerceAtLeast(0),
            uptimeSec = m.optLong("uptimeSec"),
            latencyMs = 0,
            checkedAtMs = nowMs
        )
        val services = mutableListOf<Pair<String, Boolean>>()
        val svcArr = m.optJSONArray("services")
        if (svcArr != null) {
            for (i in 0 until svcArr.length()) {
                val s = svcArr.optJSONObject(i) ?: continue
                services += s.optString("name") to s.optBoolean("active")
            }
        }
        val procs = mutableListOf<Pair<String, Double>>()
        val procArr = m.optJSONArray("topProcesses")
        if (procArr != null) {
            for (i in 0 until procArr.length()) {
                val p = procArr.optJSONObject(i) ?: continue
                procs += p.optString("name") to p.optDouble("rssMb")
            }
        }
        val histCpu = mutableListOf<Double>()
        val histRam = mutableListOf<Double>()
        val histArr = server?.optJSONArray("history")
        if (histArr != null) {
            for (i in 0 until histArr.length()) {
                val h = histArr.optJSONObject(i) ?: continue
                histCpu += h.optDouble("cpuPercent")
                histRam += h.optDouble("ramPercent")
            }
        }
        val disks = mutableListOf<Triple<String, Double, Double>>()
        m.optJSONArray("disks")?.let { arr ->
            for (i in 0 until arr.length()) {
                val d = arr.optJSONObject(i) ?: continue
                disks += Triple(d.optString("mount"),
                    d.optDouble("usedGb"), d.optDouble("totalGb"))
            }
        }
        val ifaces = mutableListOf<Triple<String, Double, Double>>()
        m.optJSONArray("ifaces")?.let { arr ->
            for (i in 0 until arr.length()) {
                val d = arr.optJSONObject(i) ?: continue
                ifaces += Triple(d.optString("name"),
                    d.optDouble("rxBps"), d.optDouble("txBps"))
            }
        }
        val extra = LiveExtra(
            cpuPercent = m.optDouble("cpuPercent"),
            netRxBps = m.optDouble("netRxBps"),
            netTxBps = m.optDouble("netTxBps"),
            tempC = m.optDouble("tempC"),
            services = services,
            topProcesses = procs,
            historyCpu = histCpu,
            historyRam = histRam,
            security = m.optJSONObject("security")?.let { sec ->
                SecurityInfo(
                    bannedIps = sec.optInt("bannedIps"),
                    exploitToday = sec.optInt("exploitToday"),
                    judolHits = sec.optInt("judolHits"),
                    integrityOk = sec.optBoolean("integrityOk", true),
                    changedFiles = sec.optInt("changedFiles"),
                    scannedAt = sec.optLong("scannedAt")
                )
            },
            disks = disks,
            ifaces = ifaces,
            os = m.optString("os")
        )
        return metrics to extra
    }

    fun formatBps(bps: Double): String = when {
        bps >= 1_000_000 -> String.format(java.util.Locale.US, "%.1f MB/s", bps / 1_000_000)
        bps >= 1_000 -> String.format(java.util.Locale.US, "%.0f KB/s", bps / 1_000)
        else -> "${bps.roundToInt()} B/s"
    }
}

/**
 * Klien WebSocket ke backend Siobi Monitor lewat Tailscale.
 * Agent push tiap 5 detik; backend meneruskan seketika ke sini.
 */
class RealtimeClient(
    private val backendUrl: String,
    private val token: String,
    private val onMetrics: (String, Metrics, LiveExtra) -> Unit,
    private val onOffline: (String) -> Unit,
    private val onCheck: (String, Boolean, Boolean, String) -> Unit =
        { _, _, _, _ -> },
    private val onConnection: (Boolean) -> Unit
) {
    private val client = OkHttpClient.Builder()
        .pingInterval(20, TimeUnit.SECONDS)
        .build()
    @Volatile private var socket: WebSocket? = null
    @Volatile private var closed = false
    private var retryMs = 2_000L

    fun start() {
        closed = false
        connect()
    }

    fun stop() {
        closed = true
        socket?.close(1000, "ditutup")
        socket = null
    }

    private fun connect() {
        if (closed) return
        val wsUrl = backendUrl.replaceFirst("http", "ws") + "/ws?token=" + token
        val request = Request.Builder().url(wsUrl).build()
        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                retryMs = 2_000L
                onConnection(true)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handle(text)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                onConnection(false)
                scheduleRetry()
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                onConnection(false)
                scheduleRetry()
            }
        })
    }

    private fun scheduleRetry() {
        if (closed) return
        val delay = retryMs
        retryMs = (retryMs * 2).coerceAtMost(30_000L)
        Thread {
            Thread.sleep(delay)
            connect()
        }.start()
    }

    private fun handle(text: String) {
        try {
            val root = JSONObject(text)
            when (root.optString("type")) {
                "snapshot" -> {
                    val arr = root.optJSONArray("servers") ?: return
                    for (i in 0 until arr.length()) {
                        val server = arr.optJSONObject(i) ?: continue
                        emit(server)
                    }
                }
                "metrics" -> root.optJSONObject("server")?.let { emit(it) }
                "status" -> {
                    if (!root.optBoolean("online", true)) {
                        onOffline(root.optString("id"))
                    }
                }
            }
        } catch (e: Exception) {
            // Pesan rusak diabaikan; koneksi tetap jalan.
        }
    }

    private fun emit(server: JSONObject) {
        val id = server.optString("id")
        if (id.isEmpty()) return
        if (!server.optBoolean("online", false)) {
            onOffline(id)
            return
        }
        val m = server.optJSONObject("metrics") ?: return
        val (metrics, extra) = RealtimeParser.parse(m, System.currentTimeMillis(), server)
        onMetrics(id, metrics, extra)
    }
}

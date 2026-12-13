package id.mrobis.siobimonitor

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Satu server yang dipantau lewat SSH di jaringan Tailscale. */
data class ServerConfig(
    val id: String,
    val name: String,
    val role: String,
    val host: String,
    val user: String,
    val accent: Int
)

object Servers {
    // Daftar server bawaan sengaja kosong: pengguna menambah servernya
    // sendiri lewat Pengaturan -> Kelola Server, tersimpan hanya di HP.
    val all: List<ServerConfig> = emptyList()

    /** Perintah hanya-baca, kompatibel BusyBox dan Linux biasa. */
    const val METRICS_COMMAND: String =
        "hostname; cat /proc/loadavg; grep -E '^(MemTotal|MemAvailable):' /proc/meminfo; " +
            "df -k / | tail -n 1; cat /proc/uptime; grep -c ^processor /proc/cpuinfo"
}

/** Hasil satu kali pemeriksaan server. */
data class Metrics(
    val online: Boolean,
    val hostname: String = "",
    val load1: Double = 0.0,
    val load5: Double = 0.0,
    val load15: Double = 0.0,
    val cores: Int = 1,
    val ramTotalKb: Long = 0,
    val ramAvailableKb: Long = 0,
    val diskTotalKb: Long = 0,
    val diskUsedKb: Long = 0,
    val diskFreeKb: Long = 0,
    /** Persen Use% dari df (memperhitungkan ruang cadangan); -1 bila tidak ada. */
    val diskPctReported: Int = -1,
    val uptimeSec: Long = 0,
    val latencyMs: Long = 0,
    val checkedAtMs: Long = 0,
    val error: String? = null,
    val isSeed: Boolean = false
) {
    val ramUsedPct: Int
        get() = if (ramTotalKb > 0)
            (((ramTotalKb - ramAvailableKb).toDouble() / ramTotalKb) * 100).roundToInt()
        else 0

    val diskUsedPct: Int
        get() = when {
            diskPctReported >= 0 -> diskPctReported
            diskTotalKb > 0 -> ((diskUsedKb.toDouble() / diskTotalKb) * 100).roundToInt()
            else -> 0
        }

    val loadPerCore: Double
        get() = load1 / max(1, cores)

    /** Skor kesehatan 0-100. Makin tinggi makin sehat. */
    val healthScore: Int
        get() {
            if (!online) return 0
            var score = 100.0
            val disk = diskUsedPct
            score -= when {
                disk <= 70 -> 0.0
                disk <= 85 -> (disk - 70) * 1.2
                else -> 18.0 + (disk - 85) * 2.0
            }
            val ram = ramUsedPct
            if (ram > 75) score -= min(25.0, (ram - 75) * 1.0)
            val lpc = loadPerCore
            score -= when {
                lpc <= 0.7 -> 0.0
                lpc <= 1.5 -> (lpc - 0.7) * 25.0
                else -> min(35.0, 20.0 + (lpc - 1.5) * 10.0)
            }
            if (latencyMs > 2000) score -= 10.0 else if (latencyMs > 800) score -= 5.0
            return min(100.0, max(5.0, score)).roundToInt()
        }

    val statusLabel: String
        get() = when {
            !online -> "Offline"
            healthScore >= 85 -> "Sehat"
            healthScore >= 65 -> "Perlu dipantau"
            else -> "Kritis"
        }
}

object MetricsParser {
    /**
     * Baca keluaran [Servers.METRICS_COMMAND]:
     * baris hostname, loadavg, MemTotal, MemAvailable, df, uptime, jumlah core.
     */
    fun parse(output: String, latencyMs: Long, checkedAtMs: Long): Metrics? {
        val lines = output.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.size < 6) return null
        return try {
            val hostname = lines[0]
            val load = lines[1].split(Regex("\\s+"))
            val memTotal = lines.firstOrNull { it.startsWith("MemTotal:") }
                ?.filter { it.isDigit() }?.toLongOrNull() ?: return null
            val memAvail = lines.firstOrNull { it.startsWith("MemAvailable:") }
                ?.filter { it.isDigit() }?.toLongOrNull() ?: return null
            val dfLine = lines.firstOrNull { it.contains("%") && it.endsWith("/") }
                ?: return null
            val df = dfLine.split(Regex("\\s+"))
            // Kolom df -k: Filesystem 1K-blocks Used Available Use% Mounted
            // Ambil dari kanan supaya nama filesystem yang panjang tidak mengganggu.
            val diskPct = df[df.size - 2].removeSuffix("%").toIntOrNull() ?: -1
            val diskFree = df[df.size - 3].toLong()
            val diskUsed = df[df.size - 4].toLong()
            val diskTotal = df[df.size - 5].toLong()
            val uptimeLine = lines.firstOrNull {
                it.matches(Regex("""\d+(\.\d+)?\s+\d+(\.\d+)?"""))
            } ?: return null
            val uptimeSec = uptimeLine.split(Regex("\\s+"))[0].toDouble().toLong()
            val cores = lines.last().toIntOrNull()?.coerceAtLeast(1) ?: 1
            Metrics(
                online = true,
                hostname = hostname,
                load1 = load[0].toDouble(),
                load5 = load[1].toDouble(),
                load15 = load[2].toDouble(),
                cores = cores,
                ramTotalKb = memTotal,
                ramAvailableKb = memAvail,
                diskTotalKb = diskTotal,
                diskUsedKb = diskUsed,
                diskFreeKb = diskFree,
                diskPctReported = diskPct,
                uptimeSec = uptimeSec,
                latencyMs = latencyMs,
                checkedAtMs = checkedAtMs
            )
        } catch (e: Exception) {
            null
        }
    }
}

/** Insight pintar berbahasa Indonesia dari angka mentah. */
object Insights {
    fun forServer(server: ServerConfig, m: Metrics): String {
        if (!m.online) {
            return "${server.name} tidak menjawab. Periksa Tailscale di HP dan daya/jaringan servernya."
        }
        val notes = mutableListOf<String>()
        when {
            m.diskUsedPct >= 90 -> notes += "disk ${m.diskUsedPct}% — kritis, segera bersihkan"
            m.diskUsedPct >= 80 -> notes += "disk ${m.diskUsedPct}% — mulai sesak, siapkan bersih-bersih"
            m.diskUsedPct >= 65 -> notes += "disk ${m.diskUsedPct}% — pantau trennya"
        }
        when {
            m.ramUsedPct >= 90 -> notes += "RAM ${m.ramUsedPct}% — hampir habis"
            m.ramUsedPct >= 80 -> notes += "RAM ${m.ramUsedPct}% — cukup tinggi"
        }
        when {
            m.loadPerCore >= 1.5 -> notes += "beban ${formatLoad(m.load1)} di ${m.cores} core — server kewalahan"
            m.loadPerCore >= 0.9 -> notes += "beban ${formatLoad(m.load1)} — mendekati batas ${m.cores} core"
        }
        if (m.latencyMs > 1500) notes += "respons lambat (${m.latencyMs} ms)"
        if (notes.isEmpty()) {
            return "${server.name} sehat. Semua angka di zona aman, uptime ${formatUptime(m.uptimeSec)}."
        }
        return "${server.name}: " + notes.joinToString("; ") + "."
    }

    fun global(results: Map<String, Metrics>): String {
        val entries = results.entries.map { (id, m) ->
            ServerConfig(id, id, "", "", "", 0) to m
        }
        if (entries.isEmpty()) return "Menyiapkan pemantauan server Bos…"
        val offline = entries.filter { !it.second.online }
        if (offline.isNotEmpty()) {
            return "Perhatian: " + offline.joinToString(", ") { it.first.name } +
                " offline. Sisanya ${entries.size - offline.size} server menjawab normal."
        }
        val worst = entries.minByOrNull { it.second.healthScore }!!
        val avg = entries.map { it.second.healthScore }.average().roundToInt()
        return if (worst.second.healthScore >= 85) {
            "Semua ${entries.size} server sehat. Skor rata-rata $avg, terendah ${worst.first.name} (${worst.second.healthScore})."
        } else {
            "Skor rata-rata $avg. Yang paling perlu perhatian: " +
                forServer(worst.first, worst.second)
        }
    }

    fun formatLoad(v: Double): String = String.format(java.util.Locale.US, "%.2f", v)

    fun formatUptime(sec: Long): String {
        if (sec <= 0) return "-"
        val days = sec / 86400
        val hours = (sec % 86400) / 3600
        val mins = (sec % 3600) / 60
        return when {
            days > 0 -> "$days hari $hours jam"
            hours > 0 -> "$hours jam $mins menit"
            else -> "$mins menit"
        }
    }

    fun formatGb(kb: Long): String {
        val gb = kb / 1024.0 / 1024.0
        return if (gb >= 100) String.format(java.util.Locale.US, "%.0f GB", gb)
        else String.format(java.util.Locale.US, "%.1f GB", gb)
    }
}

/** Fingerprint SHA256 kunci publik, format sama seperti ssh-keygen -lf. */
object SshFingerprint {
    fun of(publicKeyText: String): String? {
        val parts = publicKeyText.trim().split(Regex("\\s+"))
        if (parts.size < 2) return null
        return try {
            val blob = java.util.Base64.getDecoder().decode(parts[1])
            val digest = java.security.MessageDigest.getInstance("SHA-256").digest(blob)
            "SHA256:" + java.util.Base64.getEncoder().encodeToString(digest).trimEnd('=')
        } catch (e: Exception) {
            null
        }
    }
}

object SeedData {
    val checkedAtMs: Long = 0L // diisi waktu tampil; label teks yang dipakai
    const val LABEL = "Tambah server di Pengaturan untuk mulai memantau"

    fun metrics(): Map<String, Metrics> = emptyMap()

}

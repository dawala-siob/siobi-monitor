package id.mrobis.siobimonitor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Keadaan realtime bersama antara service dan UI. */
object LiveState {
    var metrics by mutableStateOf<Map<String, Metrics>>(emptyMap())
    var extras by mutableStateOf<Map<String, LiveExtra>>(emptyMap())
    var connected by mutableStateOf(false)
    var offlineIds by mutableStateOf<Set<String>>(emptySet())
}

/**
 * Foreground service: menjaga WebSocket tetap hidup walau aplikasi
 * tertutup, dan memberi notifikasi saat server/service bermasalah.
 */
class RealtimeService : Service() {
    private var client: RealtimeClient? = null
    private var clientUrl: String? = null
    private val downServices = mutableSetOf<String>()
    private val thresholdCount = mutableMapOf<String, Int>()
    private val thresholdAlerted = mutableSetOf<String>()
    private val offlineAlerted = mutableSetOf<String>()
    private val handler = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val prefs = getSharedPreferences("realtime", MODE_PRIVATE)
        val token = prefs.getString("token", null)
        val backendUrl = prefs.getString("backendUrl", null)
        if (token == null || backendUrl.isNullOrBlank()) {
            stopSelf()
            return START_NOT_STICKY
        }
        createChannels()
        val notification = statusNotification("Menyambung ke backend…")
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_STATUS, notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIF_STATUS, notification)
        }
        // Alamat/token berubah: buat ulang klien, jangan pakai yang lama.
        if (client != null && clientUrl != backendUrl) {
            client?.stop()
            client = null
            LiveState.connected = false
        }
        if (client == null) {
            clientUrl = backendUrl
            client = RealtimeClient(
                backendUrl = backendUrl,
                token = token,
                onMetrics = { id, metrics, extra ->
                    LiveState.metrics = LiveState.metrics + (id to metrics)
                    LiveState.extras = LiveState.extras + (id to extra)
                    if (id in LiveState.offlineIds) {
                        LiveState.offlineIds = LiveState.offlineIds - id
                        // Pulih hanya dinotifikasi bila offline-nya sempat
                        // dialarmkan; putus singkat (deploy/restart) senyap.
                        if (id in offlineAlerted) {
                            offlineAlerted -= id
                            alert(id, "Server $id pulih",
                                "Agent kembali mengirim data.")
                        }
                    }
                    extra.services.forEach { (name, active) ->
                        val key = "$id/$name"
                        if (!active && key !in downServices) {
                            downServices += key
                            alert(key, "Service berhenti di $id",
                                "$name tidak jalan.")
                        } else if (active && key in downServices) {
                            downServices -= key
                            alert(key, "Service pulih di $id", "$name jalan lagi.")
                        }
                    }
                    extra.security?.let { sec ->
                        if (sec.judolHits > 0) {
                            alert("judol-$id", "Jejak judol di $id",
                                "${sec.judolHits} berkas mengandung kata judol. Periksa segera.")
                        }
                        if (!sec.integrityOk) {
                            alert("integrity-$id", "Berkas web berubah di $id",
                                "${sec.changedFiles} berkas berbeda dari baseline.")
                        }
                    }
                    checkThreshold(id, "disk", metrics.diskUsedPct, 85)
                    checkThreshold(id, "RAM", metrics.ramUsedPct, 90)
                    updateStatus()
                },
                onOffline = { id ->
                    if (id !in LiveState.offlineIds) {
                        LiveState.offlineIds = LiveState.offlineIds + id
                        // Tunggu 90 detik: putus singkat karena restart
                        // agent/backend tidak perlu membangunkan Bos.
                        handler.postDelayed({
                            if (id in LiveState.offlineIds &&
                                id !in offlineAlerted) {
                                offlineAlerted += id
                                if (LiveState.offlineIds.size >= 3) {
                                    alert("group-offline",
                                        "${LiveState.offlineIds.size} server tidak terjangkau",
                                        "Kemungkinan koneksi putus, " +
                                            "bukan semua server mati.")
                                } else {
                                    alert(id, "Server $id OFFLINE",
                                        "Heartbeat agent terlewat >90 detik. " +
                                            "Periksa daya dan jaringannya.")
                                }
                            }
                        }, 90_000)
                    }
                    LiveState.extras = LiveState.extras - id
                    updateStatus()
                },
                onCheck = { name, up, cloaked, ogTitle ->
                    when {
                        cloaked -> alert("cloak-$name",
                            "CLOAKING JUDOL di $name",
                            "Pratinjau WhatsApp menampilkan: $ogTitle")
                        up -> alert("web-$name", "Website pulih",
                            "$name kembali bisa diakses.")
                        else -> alert("web-$name", "Website DOWN",
                            "$name tidak bisa diakses dari luar.")
                    }
                },
                onConnection = { connected ->
                    LiveState.connected = connected
                    updateStatus()
                }
            ).also { it.start() }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        client?.stop()
        client = null
        LiveState.connected = false
        super.onDestroy()
    }

    private fun checkThreshold(id: String, label: String, pct: Int, limit: Int) {
        val key = "$id/$label"
        if (pct > limit) {
            val count = (thresholdCount[key] ?: 0) + 1
            thresholdCount[key] = count
            // Bertahan sekitar 1 menit (12 kiriman x 5 detik).
            if (count >= 12 && key !in thresholdAlerted) {
                thresholdAlerted += key
                alert(key, "$label $id $pct%",
                    "$label di $id melewati $limit% selama semenit. Perlu dibersihkan.")
            }
        } else {
            thresholdCount[key] = 0
            if (key in thresholdAlerted && pct <= limit - 5) {
                thresholdAlerted -= key
                alert(key, "$label $id normal lagi", "$label di $id turun ke $pct%.")
            }
        }
    }

    private fun updateStatus() {
        val live = LiveState.extras.size
        val text = when {
            !LiveState.connected -> "Menyambung ulang ke backend…"
            LiveState.offlineIds.isNotEmpty() ->
                "$live server LIVE · ${LiveState.offlineIds.size} offline"
            else -> "Memantau $live server LIVE"
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIF_STATUS, statusNotification(text))
        val offline = LiveState.offlineIds
        getSharedPreferences("widget", MODE_PRIVATE).edit()
            .putString("body",
                if (offline.isEmpty()) "● $live server LIVE · semua sehat"
                else "● $live LIVE · ${offline.size} offline: " +
                    offline.joinToString(", "))
            .putString("time", "Sinkron " +
                java.text.SimpleDateFormat("HH:mm", java.util.Locale("id"))
                    .format(java.util.Date()))
            .apply()
        StatusWidget.refresh(this)
    }

    private fun statusNotification(text: String): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, CHANNEL_STATUS)
            .setSmallIcon(R.drawable.ic_server)
            .setContentTitle("Siobi Monitor")
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .build()
    }

    private fun alert(key: String, title: String, text: String) {
        // Maintenance/mute per server: alert ditahan sampai waktunya lewat.
        val serverId = key.substringBefore("/")
            .removePrefix("web-").removePrefix("judol-")
            .removePrefix("integrity-").removePrefix("cloak-")
        val mutedUntil = getSharedPreferences("mute", MODE_PRIVATE)
            .getLong(serverId, 0)
        if (System.currentTimeMillis() < mutedUntil) return
        val open = PendingIntent.getActivity(
            this, key.hashCode(), Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE)
        val notification = Notification.Builder(this, CHANNEL_ALERT)
            .setSmallIcon(R.drawable.ic_warning)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        getSystemService(NotificationManager::class.java)
            .notify(key.hashCode(), notification)
    }

    private fun createChannels() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(
            CHANNEL_STATUS, "Status pemantauan",
            NotificationManager.IMPORTANCE_LOW))
        manager.createNotificationChannel(NotificationChannel(
            CHANNEL_ALERT, "Peringatan server",
            NotificationManager.IMPORTANCE_HIGH))
    }

    companion object {
        private const val CHANNEL_STATUS = "status"
        private const val CHANNEL_ALERT = "alert"
        private const val NOTIF_STATUS = 1

        fun start(context: Context) {
            context.startForegroundService(
                Intent(context, RealtimeService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, RealtimeService::class.java))
        }
    }
}

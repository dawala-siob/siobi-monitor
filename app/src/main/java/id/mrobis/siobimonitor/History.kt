package id.mrobis.siobimonitor

import android.content.Context

/** Riwayat skor kesehatan per server, disimpan lokal di HP (maks 48 titik). */
object History {
    private const val PREFS = "siobi-monitor-history"
    private const val MAX_POINTS = 48

    fun record(context: Context, serverId: String, score: Int) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val existing = points(context, serverId).toMutableList()
        existing += score
        val trimmed = existing.takeLast(MAX_POINTS)
        prefs.edit().putString(serverId, trimmed.joinToString(",")).apply()
    }

    fun points(context: Context, serverId: String): List<Int> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(serverId, "") ?: ""
        if (raw.isEmpty()) return emptyList()
        return raw.split(",").mapNotNull { it.toIntOrNull() }
    }
}

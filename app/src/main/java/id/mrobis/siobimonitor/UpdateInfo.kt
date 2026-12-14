package id.mrobis.siobimonitor

/** Informasi versi terbaru dari version.json di release GitHub. */
data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val sha256: String? = null
) {
    fun isNewerThan(currentVersionCode: Int): Boolean = versionCode > currentVersionCode

    companion object {
        /**
         * Alamat version.json release "terbaru".
         * Kalau repo pindah pemilik/nama, cukup ubah baris ini.
         */
        const val UPDATE_INFO_URL =
            "https://github.com/dawala-siob/siobi-monitor/releases/download/terbaru/version.json"

        /** Baca version.json sederhana tanpa pustaka tambahan. */
        fun parse(json: String): UpdateInfo? {
            val code = Regex(""""versionCode"\s*:\s*(\d+)""")
                .find(json)?.groupValues?.get(1)?.toIntOrNull() ?: return null
            val name = Regex(""""versionName"\s*:\s*"([^"]+)"""")
                .find(json)?.groupValues?.get(1) ?: return null
            val url = Regex(""""apkUrl"\s*:\s*"([^"]+)"""")
                .find(json)?.groupValues?.get(1) ?: return null
            val sha = Regex(""""sha256"\s*:\s*"([0-9a-fA-F]{64})"""")
                .find(json)?.groupValues?.get(1)?.lowercase()
            return UpdateInfo(code, name, url, sha)
        }
    }
}

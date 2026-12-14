package id.mrobis.siobimonitor

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Pembaruan di dalam aplikasi: cek versi terbaru di release GitHub,
 * unduh APK-nya, lalu buka pemasang Android. Pengguna cukup mengetuk
 * tombol Perbarui dan menyetujui pemasangan, tanpa unduh manual.
 */
object Updater {

    fun currentVersionCode(context: Context): Int {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return info.longVersionCode.toInt()
    }

    /** Cek versi terbaru. Callback dipanggil dari thread latar. */
    fun check(callback: (UpdateInfo?, String?) -> Unit) {
        Thread {
            try {
                val json = httpGetText(UpdateInfo.UPDATE_INFO_URL)
                val info = UpdateInfo.parse(json)
                if (info == null) callback(null, "Data pembaruan tidak terbaca.")
                else callback(info, null)
            } catch (e: Exception) {
                callback(null, "Belum bisa memeriksa pembaruan: ${e.message}")
            }
        }.apply { isDaemon = true }.start()
    }

    /** Unduh APK pembaruan. Callback dipanggil dari thread latar. */
    fun download(
        context: Context,
        info: UpdateInfo,
        onProgress: (Int) -> Unit,
        onDone: (File?, String?) -> Unit
    ) {
        Thread {
            try {
                val target = ApkProvider.updateFile(context.cacheDir)
                val connection = openConnection(info.apkUrl)
                val total = connection.contentLengthLong
                connection.inputStream.use { input ->
                    target.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var downloaded = 0L
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            output.write(buffer, 0, n)
                            downloaded += n
                            if (total > 0) onProgress((downloaded * 100 / total).toInt())
                        }
                    }
                }
                if (info.sha256 != null && sha256Of(target) != info.sha256) {
                    target.delete()
                    onDone(null, "Checksum APK pembaruan tidak cocok; dibatalkan.")
                    return@Thread
                }
                if (!verifySignature(context, target)) {
                    target.delete()
                    onDone(null, "Tanda tangan APK pembaruan tidak cocok; dibatalkan.")
                    return@Thread
                }
                onDone(target, null)
            } catch (e: Exception) {
                onDone(null, "Unduhan pembaruan gagal: ${e.message}")
            }
        }.apply { isDaemon = true }.start()
    }

    /**
     * Buka pemasang Android untuk APK yang sudah diunduh.
     * Mengembalikan false bila izin pasang aplikasi belum diberikan
     * (pengguna diarahkan ke pengaturan izin).
     */
    fun install(context: Context): Boolean {
        if (!context.packageManager.canRequestPackageInstalls()) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return false
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(ApkProvider.updateUri(), "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return true
    }

    private fun openConnection(url: String): HttpURLConnection {
        var current = url
        repeat(5) {
            val connection = URL(current).openConnection() as HttpURLConnection
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 15000
            connection.readTimeout = 30000
            connection.setRequestProperty("User-Agent", "SiobiMonitor")
            val code = connection.responseCode
            if (code in 300..399) {
                val location = connection.getHeaderField("Location")
                    ?: throw IllegalStateException("Pengalihan tanpa tujuan")
                connection.disconnect()
                current = location
            } else if (code == 200) {
                return connection
            } else {
                connection.disconnect()
                throw IllegalStateException("Server menjawab $code")
            }
        }
        throw IllegalStateException("Terlalu banyak pengalihan")
    }

    private fun httpGetText(url: String): String =
        openConnection(url).inputStream.bufferedReader().use { it.readText() }

    /** SHA-256 berkas, untuk dicocokkan dengan SHA256SUMS rilis. */
    private fun sha256Of(file: File): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /** Pastikan sertifikat penandatangan APK baru sama dengan yang terpasang. */
    private fun verifySignature(context: Context, apk: File): Boolean {
        return try {
            val pm = context.packageManager
            val flags = android.content.pm.PackageManager
                .GET_SIGNING_CERTIFICATES
            val installed = pm.getPackageInfo(context.packageName, flags)
                .signingInfo?.apkContentsSigners
                ?.map { it.toByteArray().contentHashCode() }?.toSet()
            val archive = pm.getPackageArchiveInfo(apk.absolutePath, flags)
                ?.signingInfo?.apkContentsSigners
                ?.map { it.toByteArray().contentHashCode() }?.toSet()
            !installed.isNullOrEmpty() && installed == archive
        } catch (e: Exception) {
            false
        }
    }
}

package id.mrobis.siobimonitor

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileNotFoundException

/**
 * Menyajikan APK hasil unduhan pembaruan ke pemasang Android,
 * tanpa pustaka tambahan.
 */
class ApkProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val name = uri.lastPathSegment ?: throw FileNotFoundException("Nama berkas kosong")
        if (name != APK_NAME) throw FileNotFoundException("Berkas tidak dikenal: $name")
        val file = updateFile(context!!.cacheDir)
        if (!file.exists()) throw FileNotFoundException("APK pembaruan belum diunduh")
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getType(uri: Uri): String = "application/vnd.android.package-archive"
    override fun query(
        uri: Uri, projection: Array<out String>?, selection: String?,
        selectionArgs: Array<out String>?, sortOrder: String?
    ): Cursor? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(
        uri: Uri, values: ContentValues?, selection: String?,
        selectionArgs: Array<out String>?
    ): Int = 0

    companion object {
        const val APK_NAME = "SiobiMonitor.apk"
        const val AUTHORITY = "id.mrobis.siobimonitor.apkprovider"

        fun updateFile(cacheDir: File): File =
            File(File(cacheDir, "updates").apply { mkdirs() }, APK_NAME)

        fun updateUri(): Uri = Uri.parse("content://$AUTHORITY/$APK_NAME")
    }
}

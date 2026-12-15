package id.mrobis.siobimonitor

import android.content.Context
import com.jcraft.jsch.ChannelExec
import com.jcraft.jsch.JSch
import com.jcraft.jsch.KeyPair
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Kunci SSH dibuat di HP ini dan kunci privatnya tidak pernah keluar dari
 * penyimpanan privat aplikasi. Yang dibagikan hanya kunci publik, untuk
 * dipasang BOA ke server atas perintah Bos. APK tidak membawa kunci apa pun.
 *
 * Kunci utama RSA-3072: Dropbear menolak kunci
 * ECDSA, sedangkan RSA diterima semua server. Kunci ECDSA lama dari versi
 * 1.0.0 tetap disimpan sebagai cadangan sampai Bos menghapusnya.
 */
object KeyManager {
    private const val LEGACY_PRIVATE = "siobi-monitor-key"
    private const val LEGACY_PUBLIC = "siobi-monitor-key.pub"
    private const val RSA_PRIVATE = "siobi-monitor-key-rsa"
    private const val RSA_PUBLIC = "siobi-monitor-key-rsa.pub"
    const val COMMENT = "siobi-monitor@hp-bos"

    private fun file(context: Context, name: String) = File(context.filesDir, name)

    fun hasRsaKey(context: Context): Boolean =
        file(context, RSA_PRIVATE).exists() && file(context, RSA_PUBLIC).exists()

    fun hasLegacyKey(context: Context): Boolean =
        file(context, LEGACY_PRIVATE).exists() && file(context, LEGACY_PUBLIC).exists()

    fun hasKey(context: Context): Boolean = hasRsaKey(context) || hasLegacyKey(context)

    /** Kunci publik yang harus dikirim ke BOA: RSA bila ada, selain itu kunci lama. */
    fun publicKeyText(context: Context): String? = when {
        hasRsaKey(context) -> file(context, RSA_PUBLIC).readText().trim()
        hasLegacyKey(context) -> file(context, LEGACY_PUBLIC).readText().trim()
        else -> null
    }

    /** Buat pasangan kunci RSA-3072 baru. Mengembalikan teks kunci publik. */
    fun generateRsa(context: Context): String {
        val jsch = JSch()
        val pair = KeyPair.genKeyPair(jsch, KeyPair.RSA, 3072)
        try {
            val privOut = ByteArrayOutputStream()
            pair.writePrivateKey(privOut)
            file(context, RSA_PRIVATE).writeBytes(privOut.toByteArray())
            val pubOut = ByteArrayOutputStream()
            pair.writePublicKey(pubOut, COMMENT)
            val pubText = pubOut.toString("UTF-8").trim()
            file(context, RSA_PUBLIC).writeText(pubText + "\n")
            return pubText
        } finally {
            pair.dispose()
        }
    }

    fun deleteLegacyKey(context: Context) {
        file(context, LEGACY_PRIVATE).delete()
        file(context, LEGACY_PUBLIC).delete()
    }

    /** Semua identitas yang dicoba saat masuk: RSA dulu, kunci lama cadangan. */
    fun identities(context: Context): List<Pair<ByteArray, ByteArray>> {
        val list = mutableListOf<Pair<ByteArray, ByteArray>>()
        if (hasRsaKey(context)) {
            list += file(context, RSA_PRIVATE).readBytes() to file(context, RSA_PUBLIC).readBytes()
        }
        if (hasLegacyKey(context)) {
            list += file(context, LEGACY_PRIVATE).readBytes() to file(context, LEGACY_PUBLIC).readBytes()
        }
        return list
    }
}

/** Pemeriksaan satu server lewat SSH. Dipanggil dari thread latar. */
object SshClient {
    private const val CONNECT_TIMEOUT_MS = 8000
    private const val READ_TIMEOUT_MS = 10000L

    fun fetch(context: Context, server: ServerConfig): Metrics {
        val start = System.currentTimeMillis()
        if (!KeyManager.hasKey(context)) {
            return Metrics(
                online = false, checkedAtMs = start,
                error = "Kunci SSH belum dibuat. Buka Pengaturan → Kunci SSH."
            )
        }
        var session: com.jcraft.jsch.Session? = null
        var channel: ChannelExec? = null
        return try {
            val jsch = JSch()
            KeyManager.identities(context).forEachIndexed { index, (priv, pub) ->
                jsch.addIdentity("siobi-monitor-$index", priv, pub, null)
            }
            // TOFU: fingerprint host pertama disimpan; berubah = ditolak.
            jsch.hostKeyRepository = TofuHostKeyRepository(context)
            session = jsch.getSession(server.user, server.host, 22)
            session.setConfig("StrictHostKeyChecking", "yes")
            session.setConfig("PreferredAuthentications", "publickey")
            // Algoritma yang diterima OpenSSH dan Dropbear sekaligus.
            // Host key ed25519 sengaja tidak ditawarkan: verifikasinya tidak
            // tersedia di semua Android dan membuat koneksi putus sebelum auth.
            session.setConfig(
                "server_host_key",
                "rsa-sha2-256,rsa-sha2-512,ecdsa-sha2-nistp256," +
                    "ecdsa-sha2-nistp384,ecdsa-sha2-nistp521,ssh-rsa"
            )
            session.setConfig(
                "PubkeyAcceptedAlgorithms",
                "rsa-sha2-256,rsa-sha2-512,ecdsa-sha2-nistp256,ssh-rsa"
            )
            session.setConfig(
                "kex",
                "curve25519-sha256,curve25519-sha256@libssh.org," +
                    "ecdh-sha2-nistp256,ecdh-sha2-nistp384,ecdh-sha2-nistp521," +
                    "diffie-hellman-group14-sha256"
            )
            session.setConfig("cipher.c2s", "aes256-ctr,aes192-ctr,aes128-ctr")
            session.setConfig("cipher.s2c", "aes256-ctr,aes192-ctr,aes128-ctr")
            session.setConfig("mac.c2s", "hmac-sha2-256,hmac-sha2-512")
            session.setConfig("mac.s2c", "hmac-sha2-256,hmac-sha2-512")
            session.connect(CONNECT_TIMEOUT_MS)

            channel = session.openChannel("exec") as ChannelExec
            channel.setCommand(Servers.METRICS_COMMAND)
            val input = channel.inputStream
            channel.connect(CONNECT_TIMEOUT_MS)
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            val deadline = System.currentTimeMillis() + READ_TIMEOUT_MS
            while (true) {
                while (input.available() > 0) {
                    val n = input.read(buffer, 0, buffer.size)
                    if (n < 0) break
                    out.write(buffer, 0, n)
                }
                if (channel.isClosed) {
                    if (input.available() > 0) continue
                    break
                }
                if (System.currentTimeMillis() > deadline) {
                    throw IllegalStateException("Server terlalu lama menjawab")
                }
                Thread.sleep(50)
            }
            val latency = System.currentTimeMillis() - start
            val parsed = MetricsParser.parse(
                out.toString("UTF-8"), latency, System.currentTimeMillis()
            )
            parsed ?: Metrics(
                online = false, latencyMs = latency,
                checkedAtMs = System.currentTimeMillis(),
                error = "Jawaban server tidak terbaca."
            )
        } catch (e: Exception) {
            Metrics(
                online = false,
                latencyMs = System.currentTimeMillis() - start,
                checkedAtMs = System.currentTimeMillis(),
                error = friendlyError(e)
            )
        } finally {
            try { channel?.disconnect() } catch (_: Exception) {}
            try { session?.disconnect() } catch (_: Exception) {}
        }
    }

    /**
     * Aksi allowlist saja: log service (Tier 1) dan restart service
     * terdaftar (Tier 2). Tidak ada shell bebas dari aplikasi.
     */
    fun action(
        context: Context, server: ServerConfig, kind: String, service: String
    ): String {
        if (!service.matches(Regex("[A-Za-z0-9@._-]+"))) {
            return "Nama service tidak valid."
        }
        val command = when (kind) {
            "log" -> "journalctl -u $service -n 50 --no-pager 2>/dev/null " +
                "|| logread 2>/dev/null | grep -i $service | tail -50 " +
                "|| echo 'Log tidak tersedia di server ini.'"
            "restart" -> "systemctl restart $service 2>/dev/null " +
                "&& sleep 2 && systemctl is-active $service " +
                "|| /etc/init.d/$service restart"
            else -> return "Aksi tidak dikenal."
        }
        var session: com.jcraft.jsch.Session? = null
        var channel: ChannelExec? = null
        return try {
            val jsch = JSch()
            KeyManager.identities(context).forEachIndexed { index, (priv, pub) ->
                jsch.addIdentity("siobi-monitor-$index", priv, pub, null)
            }
            jsch.hostKeyRepository = TofuHostKeyRepository(context)
            session = jsch.getSession(server.user, server.host, 22)
            session.setConfig("StrictHostKeyChecking", "yes")
            session.setConfig("PreferredAuthentications", "publickey")
            session.setConfig("server_host_key",
                "rsa-sha2-256,rsa-sha2-512,ecdsa-sha2-nistp256," +
                    "ecdsa-sha2-nistp384,ecdsa-sha2-nistp521,ssh-rsa")
            session.connect(CONNECT_TIMEOUT_MS)
            channel = session.openChannel("exec") as ChannelExec
            channel.setCommand(command)
            val input = channel.inputStream
            channel.connect()
            val out = input.readBytes().toString(Charsets.UTF_8)
            out.ifBlank { "Selesai tanpa keluaran." }.take(8000)
        } catch (e: Exception) {
            "Gagal: ${friendlyError(e)}"
        } finally {
            try { channel?.disconnect() } catch (_: Exception) {}
            try { session?.disconnect() } catch (_: Exception) {}
        }
    }

    private fun friendlyError(e: Exception): String {
        val msg = (e.message ?: e.javaClass.simpleName).lowercase()
        return when {
            "auth fail" in msg || "authentication" in msg ->
                "Kunci publik HP ini belum terpasang di server."
            "algorithm negotiation" in msg || "no matching" in msg ->
                "Algoritma SSH server tidak cocok dengan aplikasi."
            "timeout" in msg || "timed out" in msg ->
                "Tidak menjawab — Tailscale menyala? Server hidup?"
            "connection refused" in msg ->
                "SSH menolak koneksi."
            "network" in msg || "unreachable" in msg || "no route" in msg ->
                "Jaringan tidak terjangkau — nyalakan Tailscale."
            else -> e.message ?: "Gagal terhubung."
        }
    }
}

/** Trust On First Use: host key pertama dipercaya dan disimpan di HP;
 *  koneksi berikutnya wajib cocok, perubahan ditolak (anti MITM). */
private class TofuHostKeyRepository(
    private val context: Context
) : com.jcraft.jsch.HostKeyRepository {
    private val prefs = context.getSharedPreferences(
        "hostkeys", Context.MODE_PRIVATE)

    override fun check(host: String?, key: ByteArray?): Int {
        if (host == null || key == null) return com.jcraft.jsch.HostKeyRepository.CHANGED
        val fingerprint = android.util.Base64.encodeToString(
            java.security.MessageDigest.getInstance("SHA-256").digest(key),
            android.util.Base64.NO_WRAP)
        val stored = prefs.getString(host, null)
        return when {
            stored == null -> {
                prefs.edit().putString(host, fingerprint).apply()
                com.jcraft.jsch.HostKeyRepository.OK
            }
            stored == fingerprint -> com.jcraft.jsch.HostKeyRepository.OK
            else -> com.jcraft.jsch.HostKeyRepository.CHANGED
        }
    }

    override fun add(hostkey: com.jcraft.jsch.HostKey?, ui: com.jcraft.jsch.UserInfo?) {}
    override fun remove(host: String?, type: String?) {}
    override fun remove(host: String?, type: String?, key: ByteArray?) {}
    override fun getHostKey(): Array<com.jcraft.jsch.HostKey> = emptyArray()
    override fun getHostKey(host: String?, type: String?):
        Array<com.jcraft.jsch.HostKey> = emptyArray()
    override fun getKnownHostsRepositoryID(): String = "siobi-tofu"
}

/**
 * SFTP langsung HP -> server, hanya lewat alamat privat/Tailscale.
 * Alamat publik ditolak mentah-mentah: tidak ada yang dibuka ke internet.
 * Hanya-baca dari sisi aplikasi; folder sistem sensitif dan berkas rahasia
 * diblokir sebelum permintaan dikirim.
 */
object SftpClient {
    private var cachedSession: com.jcraft.jsch.Session? = null
    private var cachedKey: String = ""

    private fun isPrivateHost(host: String): Boolean {
        val parts = host.split(".").mapNotNull { it.toIntOrNull() }
        if (parts.size != 4) return false
        val (a, b) = parts[0] to parts[1]
        return a == 10 || a == 127 ||
            (a == 172 && b in 16..31) ||
            (a == 192 && b == 168) ||
            (a == 100 && b in 64..127) // CGNAT Tailscale
    }

    private val allowedRoots = listOf("/var/log", "/opt", "/srv",
        "/home", "/etc", "/var/lib", "/usr/local", "/tmp")
    private val blocked = listOf("/proc", "/dev", "/sys", "/run",
        "/root", "/boot", "/.ssh", ".env", "shadow", "id_rsa",
        "id_ed25519", "private", "keystore", ".key", "token",
        "credentials", "passwd")

    fun guard(path: String): String? {
        val clean = java.io.File(path).canonicalPath
        if (blocked.any { clean == it || clean.startsWith("$it/") ||
                clean.lowercase().contains(it) }) return null
        if (allowedRoots.none { clean == it ||
                clean.startsWith("$it/") }) return null
        return clean
    }

    @Synchronized
    private fun session(context: Context,
        server: ServerConfig): com.jcraft.jsch.Session {
        require(isPrivateHost(server.host)) {
            "SFTP hanya untuk alamat Tailscale/privat, bukan publik." }
        val key = "${server.user}@${server.host}"
        cachedSession?.let {
            if (cachedKey == key && it.isConnected) return it
            runCatching { it.disconnect() }
        }
        val jsch = JSch()
        KeyManager.identities(context).forEachIndexed { i, (priv, pub) ->
            jsch.addIdentity("siobi-sftp-$i", priv, pub, null)
        }
        jsch.hostKeyRepository = TofuHostKeyRepository(context)
        val s = jsch.getSession(server.user, server.host, 22)
        s.setConfig("StrictHostKeyChecking", "yes")
        s.setConfig("PreferredAuthentications", "publickey")
        s.setConfig("server_host_key",
            "rsa-sha2-256,rsa-sha2-512,ecdsa-sha2-nistp256," +
                "ecdsa-sha2-nistp384,ecdsa-sha2-nistp521,ssh-rsa")
        s.setConfig("PubkeyAcceptedAlgorithms",
            "rsa-sha2-256,rsa-sha2-512,ecdsa-sha2-nistp256,ssh-rsa")
        s.connect(8000)
        cachedSession = s
        cachedKey = key
        return s
    }

    /** Daftar isi folder: baris "d/f\tnama\tukuran\tmtime". */
    fun list(context: Context, server: ServerConfig,
        path: String): List<String> {
        val clean = guard(path)
            ?: throw Exception("Path ditolak demi keamanan.")
        val channel = session(context, server)
            .openChannel("sftp") as com.jcraft.jsch.ChannelSftp
        channel.connect(8000)
        try {
            @Suppress("UNCHECKED_CAST")
            val entries = channel.ls(clean) as
                java.util.Vector<com.jcraft.jsch.ChannelSftp.LsEntry>
            return entries.filter {
                it.filename != "." && it.filename != ".."
            }.map { e ->
                val kind = if (e.attrs.isDir) "d" else "f"
                "$kind\t${e.filename}\t${e.attrs.size}\t${e.attrs.mTime}\t${e.attrs.permissions}"
            }
        } finally {
            channel.disconnect()
        }
    }

    fun readFull(context: Context, server: ServerConfig,
        path: String): ByteArray {
        val clean = guard(path)
            ?: throw Exception("Path ditolak demi keamanan.")
        val channel = session(context, server)
            .openChannel("sftp") as com.jcraft.jsch.ChannelSftp
        channel.connect(8000)
        try {
            val size = channel.stat(clean).size
            require(size <= 5_000_000) {
                "Berkas lebih dari 5 MB, tidak dibuka di aplikasi." }
            val input = channel.get(clean)
            try {
                return input.readBytes()
            } finally {
                input.close()
            }
        } finally {
            channel.disconnect()
        }
    }

    fun write(context: Context, server: ServerConfig,
        path: String, bytes: ByteArray) {
        val clean = guard(path)
            ?: throw Exception("Path ditolak demi keamanan.")
        val channel = session(context, server)
            .openChannel("sftp") as com.jcraft.jsch.ChannelSftp
        channel.connect(8000)
        try {
            channel.put(java.io.ByteArrayInputStream(bytes), clean)
        } finally {
            channel.disconnect()
        }
    }

    private fun channel(context: Context, server: ServerConfig):
        com.jcraft.jsch.ChannelSftp {
        val ch = session(context, server)
            .openChannel("sftp") as com.jcraft.jsch.ChannelSftp
        ch.connect(8000)
        return ch
    }

    fun mkdir(context: Context, server: ServerConfig, path: String) {
        val clean = guard(path)
            ?: throw Exception("Path ditolak demi keamanan.")
        val ch = channel(context, server)
        try { ch.mkdir(clean) } finally { ch.disconnect() }
    }

    fun rename(context: Context, server: ServerConfig,
        from: String, to: String) {
        val a = guard(from) ?: throw Exception("Path ditolak.")
        val b = guard(to) ?: throw Exception("Path ditolak.")
        val ch = channel(context, server)
        try { ch.rename(a, b) } finally { ch.disconnect() }
    }

    fun delete(context: Context, server: ServerConfig,
        path: String, isDir: Boolean) {
        val clean = guard(path)
            ?: throw Exception("Path ditolak demi keamanan.")
        val ch = channel(context, server)
        try {
            if (isDir) ch.rmdir(clean) else ch.rm(clean)
        } finally { ch.disconnect() }
    }

    fun chmod(context: Context, server: ServerConfig,
        path: String, mode: Int) {
        val clean = guard(path)
            ?: throw Exception("Path ditolak demi keamanan.")
        val ch = channel(context, server)
        try { ch.chmod(mode, clean) } finally { ch.disconnect() }
    }

    fun backup(context: Context, server: ServerConfig, path: String) {
        val bytes = readFull(context, server, path)
        write(context, server, "$path.bak", bytes)
    }

    private fun exec(context: Context, server: ServerConfig,
        command: String): String {
        val ch = session(context, server)
            .openChannel("exec") as ChannelExec
        ch.setCommand(command)
        val input = ch.inputStream
        ch.connect(8000)
        val out = StringBuilder()
        val buf = ByteArray(4096)
        while (!ch.isClosed || input.available() > 0) {
            while (input.available() > 0) {
                val n = input.read(buf)
                if (n < 0) break
                out.append(String(buf, 0, n))
            }
            Thread.sleep(50)
        }
        val status = ch.exitStatus
        ch.disconnect()
        if (status != 0) throw Exception(
            "Perintah gagal ($status): $out")
        return out.toString()
    }

    private fun quote(path: String) =
        "'" + path.replace("'", "'\\''") + "'"

    fun compress(context: Context, server: ServerConfig,
        dir: String, name: String) {
        val cleanDir = guard(dir)
            ?: throw Exception("Path ditolak.")
        exec(context, server, "cd " + quote(cleanDir) +
            " && tar -czf " + quote("$name.tar.gz") +
            " -- " + quote(name))
    }

    fun extract(context: Context, server: ServerConfig,
        dir: String, name: String) {
        val cleanDir = guard(dir)
            ?: throw Exception("Path ditolak.")
        val cmd = when {
            name.endsWith(".tar.gz") || name.endsWith(".tgz") ->
                "tar -xzf " + quote(name)
            name.endsWith(".zip") -> "unzip -o " + quote(name)
            else -> throw Exception("Format tidak didukung.")
        }
        exec(context, server, "cd " + quote(cleanDir) + " && " + cmd)
    }

    fun copy(context: Context, server: ServerConfig,
        from: String, toDir: String) {
        val a = guard(from) ?: throw Exception("Path ditolak.")
        val b = guard(toDir) ?: throw Exception("Path ditolak.")
        exec(context, server, "cp -a -- " + quote(a) + " " +
            quote(b + "/"))
    }

    fun move(context: Context, server: ServerConfig,
        from: String, toDir: String) {
        val a = guard(from) ?: throw Exception("Path ditolak.")
        val b = guard(toDir) ?: throw Exception("Path ditolak.")
        exec(context, server, "mv -- " + quote(a) + " " +
            quote(b + "/"))
    }

    fun openShell(context: Context, server: ServerConfig): SshShell {
        val ch = session(context, server)
            .openChannel("shell") as com.jcraft.jsch.ChannelShell
        ch.setPtyType("xterm-256color", 100, 40, 800, 600)
        val input = ch.inputStream
        val output = ch.outputStream
        ch.connect(8000)
        return SshShell(ch, input, output)
    }

    fun readTail(context: Context, server: ServerConfig,
        path: String): String {
        val clean = guard(path)
            ?: throw Exception("Path ditolak demi keamanan.")
        val channel = session(context, server)
            .openChannel("sftp") as com.jcraft.jsch.ChannelSftp
        channel.connect(8000)
        try {
            val size = channel.stat(clean).size
            val skip = maxOf(0L, size - 8000)
            val input = channel.get(clean)
            try {
                input.skip(skip)
                return input.readBytes().toString(Charsets.UTF_8)
            } finally {
                input.close()
            }
        } finally {
            channel.disconnect()
        }
    }
}

class SshShell(
    private val channel: com.jcraft.jsch.ChannelShell,
    val input: java.io.InputStream,
    private val output: java.io.OutputStream
) {
    @Volatile var open = true
        private set

    fun send(text: String) {
        output.write(text.toByteArray(Charsets.UTF_8))
        output.flush()
    }

    fun close() {
        open = false
        runCatching { channel.disconnect() }
    }
}

/** Warna ANSI dasar untuk terminal: kode SGR -> rentang berwarna. */
fun ansiSpans(text: String): List<Pair<String, Int>> {
    val out = mutableListOf<Pair<String, Int>>()
    var color = 0xFFE6EDF3.toInt()
    var i = 0
    val buf = StringBuilder()
    fun flush() {
        if (buf.isNotEmpty()) {
            out.add(buf.toString() to color)
            buf.clear()
        }
    }
    while (i < text.length) {
        if (text[i] == '\u001B' && i + 1 < text.length &&
            text[i + 1] == '[') {
            val end = text.indexOfAny(charArrayOf('m', 'K', 'H', 'J'),
                i)
            if (end > i) {
                flush()
                if (text[end] == 'm') {
                    val codes = text.substring(i + 2, end)
                        .split(';').mapNotNull { it.toIntOrNull() }
                    for (c in codes.ifEmpty { listOf(0) }) {
                        color = when (c) {
                            0 -> 0xFFE6EDF3.toInt()
                            30 -> 0xFF6E7681.toInt()
                            31 -> 0xFFF85149.toInt()
                            32 -> 0xFF3FB950.toInt()
                            33 -> 0xFFD29922.toInt()
                            34 -> 0xFF58A6FF.toInt()
                            35 -> 0xFFBC8CFF.toInt()
                            36 -> 0xFF39C5CF.toInt()
                            37 -> 0xFFE6EDF3.toInt()
                            90 -> 0xFF8B949E.toInt()
                            91 -> 0xFFFF7B72.toInt()
                            92 -> 0xFF56D364.toInt()
                            93 -> 0xFFE3B341.toInt()
                            94 -> 0xFF79C0FF.toInt()
                            95 -> 0xFFD2A8FF.toInt()
                            96 -> 0xFF56D4DD.toInt()
                            97 -> 0xFFFFFFFF.toInt()
                            else -> color
                        }
                    }
                }
                i = end + 1
                continue
            }
        }
        if (text[i] != '\u001B') buf.append(text[i])
        i++
    }
    flush()
    return out
}

/** Penangkap keyboard terminal ala Termius: commit langsung ke SSH. */
class TerminalInputView(context: android.content.Context) :
    android.view.View(context) {
    var onText: ((String) -> Unit)? = null

    init {
        isFocusable = true
        isFocusableInTouchMode = true
    }

    override fun onCheckIsTextEditor(): Boolean = true

    override fun onCreateInputConnection(
        outAttrs: android.view.inputmethod.EditorInfo
    ): android.view.inputmethod.InputConnection {
        outAttrs.inputType =
            android.text.InputType.TYPE_NULL
        outAttrs.imeOptions =
            android.view.inputmethod.EditorInfo.IME_FLAG_NO_FULLSCREEN or
                android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI
        return object : android.view.inputmethod.BaseInputConnection(
            this, false) {
            override fun commitText(
                text: CharSequence?, newCursorPosition: Int
            ): Boolean {
                if (!text.isNullOrEmpty()) onText?.invoke(text.toString())
                return true
            }

            override fun deleteSurroundingText(
                beforeLength: Int, afterLength: Int
            ): Boolean {
                repeat(beforeLength.coerceAtLeast(1)) {
                    onText?.invoke("\u007F")
                }
                return true
            }

            override fun sendKeyEvent(
                event: android.view.KeyEvent
            ): Boolean {
                if (event.action ==
                    android.view.KeyEvent.ACTION_DOWN) {
                    when (event.keyCode) {
                        android.view.KeyEvent.KEYCODE_DEL ->
                            onText?.invoke("\u007F")
                        android.view.KeyEvent.KEYCODE_ENTER ->
                            onText?.invoke("\n")
                        android.view.KeyEvent.KEYCODE_TAB ->
                            onText?.invoke("\t")
                        else -> {
                            val ch = event.unicodeChar
                            if (ch != 0) {
                                onText?.invoke(ch.toChar().toString())
                            }
                        }
                    }
                }
                return true
            }
        }
    }

    fun showKeyboard() {
        requestFocus()
        val imm = context.getSystemService(
            android.content.Context.INPUT_METHOD_SERVICE)
            as android.view.inputmethod.InputMethodManager
        imm.showSoftInput(this,
            android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
    }
}

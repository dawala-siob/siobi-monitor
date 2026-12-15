package id.mrobis.siobimonitor

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.roundToInt

// Token desain Material 3 Expressive, warna brand mrobis Studio (teal + ungu).
// Warna dipakai lewat peran (primary, surfaceContainer, onSurfaceVariant, ...),
// bukan hex acak di tiap komponen.

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF4FD8B4),
    onPrimary = Color(0xFF00382A),
    primaryContainer = Color(0xFF00513E),
    onPrimaryContainer = Color(0xFFB9F2DF),
    secondary = Color(0xFFB8C7DB),
    onSecondary = Color(0xFF22303F),
    secondaryContainer = Color(0xFF35485E),
    onSecondaryContainer = Color(0xFFD6E4F5),
    tertiary = Color(0xFFD0BCFF),
    onTertiary = Color(0xFF381E72),
    tertiaryContainer = Color(0xFF4F378B),
    onTertiaryContainer = Color(0xFFEADDFF),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF5C1D18),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0F141A),
    onBackground = Color(0xFFE2E8F0),
    surface = Color(0xFF0F141A),
    onSurface = Color(0xFFE2E8F0),
    surfaceVariant = Color(0xFF242F3D),
    onSurfaceVariant = Color(0xFFA7B4C2),
    surfaceContainerLowest = Color(0xFF0A0E13),
    surfaceContainerLow = Color(0xFF151C24),
    surfaceContainer = Color(0xFF1A232E),
    surfaceContainerHigh = Color(0xFF242F3D),
    surfaceContainerHighest = Color(0xFF2F3C4D),
    outline = Color(0xFF8494A7),
    outlineVariant = Color(0xFF2A3542)
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF006B54),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF9CF2D8),
    onPrimaryContainer = Color(0xFF002117),
    secondary = Color(0xFF4C6076),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD6E4F5),
    onSecondaryContainer = Color(0xFF0E1D2C),
    tertiary = Color(0xFF6750A4),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFEADDFF),
    onTertiaryContainer = Color(0xFF21005D),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF4F7FA),
    onBackground = Color(0xFF161D24),
    surface = Color(0xFFF4F7FA),
    onSurface = Color(0xFF161D24),
    surfaceVariant = Color(0xFFDCE4ED),
    onSurfaceVariant = Color(0xFF414C58),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEDF2F7),
    surfaceContainer = Color(0xFFE7EEF5),
    surfaceContainerHigh = Color(0xFFE0E9F2),
    surfaceContainerHighest = Color(0xFFD9E3EE),
    outline = Color(0xFF717D8C),
    outlineVariant = Color(0xFFC2CDD9)
)

private enum class Tab { HOME, SERVERS, REPORT, SETTINGS }
private enum class SettingsPage { NONE, KEY, UPDATE, ABOUT, SERVERS, REALTIME, BACKUP, CHECKS }

class MainActivity : ComponentActivity() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val executor = Executors.newFixedThreadPool(6)

    private var results by mutableStateOf<Map<String, Metrics>>(emptyMap())
    private var refreshing by mutableStateOf(false)
    private var lastUpdatedMs by mutableStateOf(0L)
    private var hasRsa by mutableStateOf(false)
    private var hasLegacy by mutableStateOf(false)
    private var publicKey by mutableStateOf<String?>(null)
    private var updateInfo by mutableStateOf<UpdateInfo?>(null)
    private var updateStatus by mutableStateOf("Belum diperiksa")
    private var downloading by mutableStateOf(false)
    private var showUpdateDialog by mutableStateOf(false)
    private var servers by mutableStateOf<List<ServerConfig>>(Servers.all)
    private var liveExtras by mutableStateOf<Map<String, LiveExtra>>(emptyMap())
    private var realtimeConnected by mutableStateOf(false)
    private var realtimePaired by mutableStateOf(false)
    private var pairingCode by mutableStateOf<String?>(null)
    private var reportData by mutableStateOf<List<ReportEntry>>(emptyList())
    private var backupInfo by mutableStateOf("")
    private var webChecks by mutableStateOf<List<WebCheck>>(emptyList())
    private var realtimeClient: RealtimeClient? = null

    private val autoRefresh = object : Runnable {
        override fun run() {
            refresh()
            mainHandler.postDelayed(this, 60_000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        results = SeedData.metrics()
        servers = loadServers()
        reloadKeyState()
        startRealtime()
        setContent {
            val dark = isSystemInDarkTheme()
            MaterialTheme(colorScheme = if (dark) DarkScheme else LightScheme) {
                AppRoot()
            }
        }
        checkUpdate(silent = true)
    }

    override fun onResume() {
        super.onResume()
        mainHandler.removeCallbacks(autoRefresh)
        mainHandler.post(autoRefresh)
    }

    override fun onPause() {
        super.onPause()
        mainHandler.removeCallbacks(autoRefresh)
    }

    private fun reloadKeyState() {
        hasRsa = KeyManager.hasRsaKey(this)
        hasLegacy = KeyManager.hasLegacyKey(this)
        publicKey = KeyManager.publicKeyText(this)
    }

    private fun refresh() {
        if (refreshing) return
        // Realtime terhubung: data sudah mengalir tiap 5 detik,
        // SSH polling hanya membuat spinner lama (apalagi tanpa
        // Tailscale, tiap koneksi menunggu timeout).
        if (LiveState.connected && LiveState.metrics.isNotEmpty()) {
            lastUpdatedMs = System.currentTimeMillis()
            return
        }
        if (!KeyManager.hasKey(this)) return
        refreshing = true
        val collected = HashMap<String, Metrics>()
        var remaining = servers.size
        for (server in servers) {
            executor.execute {
                val metrics = try {
                    SshClient.fetch(this, server)
                } catch (e: Exception) {
                    Metrics(online = false, error = e.message ?: "Gagal terhubung",
                        checkedAtMs = System.currentTimeMillis())
                }
                synchronized(collected) {
                    collected[server.id] = metrics
                    remaining--
                    if (remaining == 0) {
                        val snapshot = HashMap(collected)
                        mainHandler.post {
                            // Data realtime menang atas SSH gagal
                            // (mode tanpa Tailscale di HP).
                            results = snapshot + LiveState.metrics
                                .filterValues { it.online }
                                .mapKeys { (id, _) ->
                                    servers.firstOrNull { srv ->
                                        srv.id == id || srv.name.lowercase()
                                            .replace(Regex("[^a-z0-9]+"), "-")
                                            .trim('-') == id
                                    }?.id ?: id
                                }
                            refreshing = false
                            lastUpdatedMs = System.currentTimeMillis()
                            recordHistory(snapshot)
                        }
                    }
                }
            }
        }
    }

    private fun recordHistory(snapshot: Map<String, Metrics>) {
        val prefs = getSharedPreferences("history", Context.MODE_PRIVATE)
        val editor = prefs.edit()
        for ((id, m) in snapshot) {
            if (!m.online) continue
            val old = prefs.getString(id, "") ?: ""
            val points = (old.split(",").filter { it.isNotBlank() } + m.healthScore.toString())
                .takeLast(40)
            editor.putString(id, points.joinToString(","))
        }
        editor.apply()
    }

    private fun historyFor(id: String): List<Int> {
        val raw = getSharedPreferences("history", Context.MODE_PRIVATE).getString(id, "") ?: ""
        return raw.split(",").mapNotNull { it.trim().toIntOrNull() }
    }

    private fun copyToClipboard(label: String, text: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(this, "Tersalin", Toast.LENGTH_SHORT).show()
    }

    private fun generateRsa() {
        Toast.makeText(this, "Membuat kunci RSA…", Toast.LENGTH_SHORT).show()
        executor.execute {
            try {
                val pub = KeyManager.generateRsa(this)
                mainHandler.post {
                    reloadKeyState()
                    copyToClipboard("Kunci publik Siobi Monitor", pub)
                    Toast.makeText(this, "Kunci RSA dibuat dan tersalin. Kirim ke BOA.",
                        Toast.LENGTH_LONG).show()
                    refresh()
                }
            } catch (e: Exception) {
                mainHandler.post {
                    Toast.makeText(this, "Gagal membuat kunci: ${e.message}",
                        Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun deleteLegacy() {
        KeyManager.deleteLegacyKey(this)
        reloadKeyState()
        Toast.makeText(this, "Kunci lama dihapus", Toast.LENGTH_SHORT).show()
    }

    private fun checkUpdate(silent: Boolean) {
        if (!silent) updateStatus = "Memeriksa pembaruan…"
        Updater.check { info, error ->
            mainHandler.post {
                when {
                    info != null && info.versionCode > Updater.currentVersionCode(this) -> {
                        updateInfo = info
                        updateStatus = "Versi ${info.versionName} tersedia"
                        if (silent) showUpdateDialog = true
                        else startUpdate()
                    }
                    info != null -> {
                        updateInfo = null
                        updateStatus = "Sudah versi terbaru"
                    }
                    !silent -> updateStatus = error ?: "Gagal memeriksa pembaruan"
                }
            }
        }
    }

    private fun startUpdate() {
        val info = updateInfo ?: return
        if (downloading) return
        downloading = true
        updateStatus = "Mengunduh versi ${info.versionName}…"
        Updater.download(this, info,
            onProgress = { pct ->
                mainHandler.post { updateStatus = "Mengunduh… $pct%" }
            },
            onDone = { file, error ->
                mainHandler.post {
                    downloading = false
                    updateStatus = error ?: "Unduhan selesai, membuka pemasang…"
                    if (file != null) Updater.install(this)
                }
            })
    }

    private fun subtitleLine(): String {
        val online = servers.count { results[it.id]?.online == true }
        val time = if (lastUpdatedMs > 0)
            SimpleDateFormat("HH:mm", Locale("id")).format(Date(lastUpdatedMs))
        else "data contoh"
        return "$online dari ${servers.size} server online · $time" +
            if (LiveState.connected) " · LIVE" else " · SSH"
    }

    // Kerangka: top app bar + navigation bar 3 tujuan + konten.
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun AppRoot() {
        var tab by remember { mutableStateOf(Tab.HOME) }
        var detailId by remember { mutableStateOf<String?>(null) }
        var settingsPage by remember { mutableStateOf(SettingsPage.NONE) }
        LaunchedEffect(LiveState.metrics, LiveState.extras,
            LiveState.connected, LiveState.offlineIds) {
            // Cocokkan ID agent ke entri server lewat slug nama,
            // agar entri lama tetap menempel ke data LIVE.
            fun remapId(agentId: String): String =
                servers.firstOrNull { srv ->
                    srv.id == agentId ||
                        srv.name.lowercase()
                            .replace(Regex("[^a-z0-9]+"), "-")
                            .trim('-') == agentId
                }?.id ?: agentId
            if (LiveState.metrics.isNotEmpty()) {
                results = results + LiveState.metrics
                    .mapKeys { (id, _) -> remapId(id) }
            }
            liveExtras = LiveState.extras
                .mapKeys { (id, _) -> remapId(id) }
            realtimeConnected = LiveState.connected
            LiveState.offlineIds.forEach { id ->
                results[id]?.let { old ->
                    if (old.online) {
                        results = results + (id to old.copy(
                            online = false,
                            error = "Agent berhenti mengirim heartbeat. " +
                                "Server kemungkinan mati atau jaringannya putus."))
                    }
                }
            }
        }

        val inDetail = detailId != null
        val inSettingsSub = settingsPage != SettingsPage.NONE

        BackHandler(enabled = inDetail || inSettingsSub) {
            if (inDetail) detailId = null else settingsPage = SettingsPage.NONE
        }

        if (showUpdateDialog && updateInfo != null) {
            AlertDialog(
                onDismissRequest = { showUpdateDialog = false },
                icon = {
                    Icon(painterResource(R.drawable.ic_update), contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary)
                },
                title = { Text("Pembaruan tersedia") },
                text = {
                    Text("Siobi Monitor ${updateInfo!!.versionName} sudah terbit. " +
                        "Unduh dan pasang sekarang? Data server dan kunci " +
                        "tetap aman.")
                },
                confirmButton = {
                    Button(onClick = {
                        showUpdateDialog = false
                        startUpdate()
                    }) { Text("Perbarui sekarang") }
                },
                dismissButton = {
                    TextButton(onClick = { showUpdateDialog = false }) {
                        Text("Nanti")
                    }
                }
            )
        }

        val title = when {
            inDetail -> servers.firstOrNull { it.id == detailId }?.name ?: "Server"
            settingsPage == SettingsPage.KEY -> "Kunci SSH"
            settingsPage == SettingsPage.UPDATE -> "Pembaruan"
            settingsPage == SettingsPage.ABOUT -> "Tentang"
            settingsPage == SettingsPage.SERVERS -> "Kelola Server"
            settingsPage == SettingsPage.REALTIME -> "Realtime"
            settingsPage == SettingsPage.BACKUP -> "Cadangan"
            settingsPage == SettingsPage.CHECKS -> "Cek Website"
            tab == Tab.HOME -> "Siobi Monitor"
            tab == Tab.SERVERS -> "Server"
            tab == Tab.REPORT -> "Laporan"
            else -> "Pengaturan"
        }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(title, style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold)
                            if (!inDetail && !inSettingsSub && tab == Tab.HOME) {
                                Text(subtitleLine(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    },
                    navigationIcon = {
                        if (inDetail || inSettingsSub) {
                            IconButton(onClick = {
                                if (inDetail) detailId = null
                                else settingsPage = SettingsPage.NONE
                            }) {
                                Icon(painterResource(R.drawable.ic_arrow_back), "Kembali")
                            }
                        }
                    },
                    actions = {
                        if (!inDetail && !inSettingsSub && tab != Tab.SETTINGS) {
                            if (refreshing) {
                                CircularProgressIndicator(
                                    Modifier.size(22.dp), strokeWidth = 2.5.dp)
                                Spacer(Modifier.width(14.dp))
                            } else {
                                IconButton(onClick = { refresh() }) {
                                    Icon(painterResource(R.drawable.ic_refresh),
                                        "Perbarui data")
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
                    )
                )
            },
            bottomBar = {
                if (!inDetail && !inSettingsSub) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        NavigationBarItem(
                            selected = tab == Tab.HOME,
                            onClick = { tab = Tab.HOME },
                            icon = { Icon(painterResource(R.drawable.ic_home), null) },
                            label = { Text("Beranda") }
                        )
                        NavigationBarItem(
                            selected = tab == Tab.SERVERS,
                            onClick = { tab = Tab.SERVERS },
                            icon = { Icon(painterResource(R.drawable.ic_server), null) },
                            label = { Text("Server") }
                        )
                        NavigationBarItem(
                            selected = tab == Tab.REPORT,
                            onClick = { tab = Tab.REPORT },
                            icon = { Icon(painterResource(R.drawable.ic_chart), null) },
                            label = { Text("Laporan") }
                        )
                        NavigationBarItem(
                            selected = tab == Tab.SETTINGS,
                            onClick = { tab = Tab.SETTINGS },
                            icon = { Icon(painterResource(R.drawable.ic_settings), null) },
                            label = { Text("Pengaturan") }
                        )
                    }
                }
            }
        ) { padding ->
            Box(
                Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(Modifier.fillMaxSize().widthIn(max = 640.dp)) {
                    AnimatedContent(
                        targetState = Triple(tab, detailId, settingsPage),
                        transitionSpec = {
                            (fadeIn() + slideInHorizontally { it / 12 }) togetherWith
                                (fadeOut() + slideOutHorizontally { -it / 12 })
                        },
                        label = "layar"
                    ) { (t, d, s) ->
                        when {
                            d != null && servers.any { it.id == d } -> DetailScreen(
                                servers.first { it.id == d }, results[d])
                            s == SettingsPage.KEY -> KeyScreen()
                            s == SettingsPage.UPDATE -> UpdateScreen()
                            s == SettingsPage.ABOUT -> AboutScreen()
                            s == SettingsPage.SERVERS -> ManageServersScreen()
                            s == SettingsPage.REALTIME -> RealtimeScreen()
                            s == SettingsPage.BACKUP -> BackupScreen()
                            s == SettingsPage.CHECKS -> ChecksScreen()
                            t == Tab.HOME -> HomeScreen { detailId = it }
                            t == Tab.SERVERS -> ServersScreen { detailId = it }
                            t == Tab.REPORT -> ReportScreen()
                            else -> SettingsScreen { settingsPage = it }
                        }
                    }
                }
            }
        }
    }

    // -----------------------------------------------------------------------
    // Beranda: satu metrik hero, peringatan bila ada, lalu daftar server.
    // -----------------------------------------------------------------------

    /** Triase 3 detik: offline dulu, lalu skor terendah. */
    private fun sortedServers(): List<ServerConfig> =
        servers.sortedWith(compareBy(
            { s: ServerConfig ->
                val m = results[s.id]
                when {
                    m == null || !m.online -> 0
                    m.healthScore < 65 -> 1
                    m.healthScore < 85 -> 2
                    else -> 3
                }
            },
            { s: ServerConfig -> results[s.id]?.healthScore ?: 0 },
            { s: ServerConfig -> s.name.lowercase() }
        ))

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun HomeScreen(onOpen: (String) -> Unit) {
        val online = servers.mapNotNull { results[it.id] }.filter { it.online }
        val avgScore = if (online.isEmpty()) 0
            else online.map { it.healthScore }.average().toInt() // floor: 100 hanya bila semua sempurna
        val attention = servers.filter { s ->
            val m = results[s.id]
            m == null || !m.online || m.healthScore < 85
        }
        PullToRefreshBox(isRefreshing = refreshing, onRefresh = { refresh() }) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item { HeroCard(avgScore, online.size) }
                if (!hasRsa) {
                    item {
                        NoticeCard(
                            title = "Kunci RSA belum dibuat",
                            body = "Router OpenWrt hanya menerima kunci RSA. " +
                                "Buat di Pengaturan → Kunci SSH, lalu kirim kunci " +
                                "publiknya ke BOA untuk dipasang.",
                            actionLabel = null
                        )
                    }
                }
                if (attention.isNotEmpty() && lastUpdatedMs > 0) {
                    item {
                        NoticeCard(
                            title = "Perlu perhatian",
                            body = attention.joinToString(" · ") { s ->
                                val m = results[s.id]
                                if (m == null || !m.online) "${s.name} offline"
                                else "${s.name} skor ${m.healthScore}"
                            },
                            actionLabel = null
                        )
                    }
                }
                item {
                    Text("Semua server",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp))
                }
                items(sortedServers(),
                    key = { it.id }) { server ->
                    ServerRow(server, results[server.id]) { onOpen(server.id) }
                }
                item {
                    Text(
                        if (lastUpdatedMs > 0)
                            "Tarik ke bawah untuk memperbarui · otomatis tiap 60 detik"
                        else
                            "Menampilkan data contoh 13 Des 2026 20:12 WIB, " +
                                "bukan data langsung",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
    }

    @Composable
    private fun HeroCard(avgScore: Int, onlineCount: Int) {
        val scheme = MaterialTheme.colorScheme
        Card(
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent)
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            listOf(scheme.primaryContainer, scheme.tertiaryContainer)
                        )
                    )
                    .padding(20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Kondisi server",
                            style = MaterialTheme.typography.labelLarge,
                            color = scheme.onPrimaryContainer.copy(alpha = 0.8f))
                        Text(
                            when {
                                onlineCount == 0 -> "Belum ada data"
                                avgScore >= 85 -> "Semua sehat"
                                avgScore >= 65 -> "Perlu dipantau"
                                else -> "Ada yang kritis"
                            },
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onPrimaryContainer
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(Insights.global(results, servers),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onPrimaryContainer.copy(alpha = 0.85f))
                    }
                }
            }
        }
    }

    @Composable
    private fun ScoreRing(score: Int, size: androidx.compose.ui.unit.Dp, color: Color,
        suffix: String = "dari 100") {
        val track = color.copy(alpha = 0.18f)
        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = size.toPx() * 0.09f
                drawArc(track, -90f, 360f, false,
                    topLeft = Offset(stroke / 2, stroke / 2),
                    size = androidx.compose.ui.geometry.Size(
                        this.size.width - stroke, this.size.height - stroke),
                    style = Stroke(stroke, cap = StrokeCap.Round))
                drawArc(color, -90f, 360f * score / 100f, false,
                    topLeft = Offset(stroke / 2, stroke / 2),
                    size = androidx.compose.ui.geometry.Size(
                        this.size.width - stroke, this.size.height - stroke),
                    style = Stroke(stroke, cap = StrokeCap.Round))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(score.toString(),
                    fontSize = (size.value * 0.34f).sp,
                    fontWeight = FontWeight.Bold, color = color)
                Text(suffix, style = MaterialTheme.typography.labelSmall,
                    color = color.copy(alpha = 0.75f))
            }
        }
    }

    @Composable
    private fun NoticeCard(title: String, body: String, actionLabel: String?) {
        val scheme = MaterialTheme.colorScheme
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = scheme.errorContainer)
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
                Icon(painterResource(R.drawable.ic_warning), null,
                    tint = scheme.onErrorContainer, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold, color = scheme.onErrorContainer)
                    Spacer(Modifier.height(2.dp))
                    Text(body, style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onErrorContainer.copy(alpha = 0.9f))
                }
            }
        }
    }

    @Composable
    private fun statusColor(m: Metrics?): Color {
        val scheme = MaterialTheme.colorScheme
        return when {
            m == null || !m.online -> scheme.error
            m.healthScore >= 85 -> scheme.primary
            m.healthScore >= 65 -> Color(0xFFE0A93E)
            else -> scheme.error
        }
    }

    @Composable
    private fun ServerAvatar(server: ServerConfig, m: Metrics?) {
        Box {
            Surface(
                shape = CircleShape,
                color = Color(server.accent).copy(alpha = 0.18f),
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    val osName = (liveExtras[server.id] ?: liveExtras.entries
                        .firstOrNull { (k, _) ->
                            k == server.name.lowercase()
                                .replace(Regex("[^a-z0-9]+"), "-").trim('-')
                        }?.value)?.os?.lowercase()
                    val osIcon = when (osName) {
                        "ubuntu" -> R.drawable.ic_os_ubuntu
                        "debian" -> R.drawable.ic_os_debian
                        "openwrt" -> R.drawable.ic_os_openwrt
                        "centos" -> R.drawable.ic_os_centos
                        "almalinux" -> R.drawable.ic_os_almalinux
                        "rocky" -> R.drawable.ic_os_rocky
                        "arch", "archlinux" -> R.drawable.ic_os_arch
                        "fedora" -> R.drawable.ic_os_fedora
                        "alpine" -> R.drawable.ic_os_alpine
                        "postmarketos", "nura" -> R.drawable.ic_os_postmarketos
                        "windows" -> R.drawable.ic_os_windows
                        "android" -> R.drawable.ic_os_android
                        "oracle", "ol" -> R.drawable.ic_os_oracle
                        "raspbian" -> R.drawable.ic_os_raspbian
                        "" , null -> null
                        else -> R.drawable.ic_os_linux
                    }
                    if (osIcon != null) {
                        Icon(painterResource(osIcon), null,
                            tint = Color.Unspecified,
                            modifier = Modifier.size(28.dp))
                    } else {
                        Text(server.name.take(1),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(server.accent))
                    }
                }
            }
            Box(
                Modifier
                    .size(13.dp)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(statusColor(m))
            )
        }
    }

    @Composable
    private fun ServerRow(server: ServerConfig, m: Metrics?, onClick: () -> Unit) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth().clickable { onClick() }
        ) {
            Row(
                Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ServerAvatar(server, m)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(server.name, style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold)
                    val staleSec = if (m != null && m.checkedAtMs > 0)
                        (System.currentTimeMillis() - m.checkedAtMs) / 1000
                    else 0
                    Text(server.role,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (m != null && m.online) {
                        val cpu = liveExtras[server.id]?.cpuPercent
                        Text("CPU ${cpu?.roundToInt() ?: 0}% · " +
                            "RAM ${m.ramUsedPct}% · Disk ${m.diskUsedPct}%",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1)
                    } else if (m != null) {
                        Text(m.error ?: "Offline",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                liveExtras[server.id]?.let { live ->
                    if (live.historyCpu.size >= 2) {
                        val sparkColor = MaterialTheme.colorScheme.primary
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Canvas(Modifier.size(width = 44.dp, height = 22.dp)) {
                            val values = live.historyCpu.takeLast(40)
                            val stepX = size.width / (values.size - 1)
                            var prev: Offset? = null
                            values.forEachIndexed { i, v ->
                                val point = Offset(i * stepX,
                                    size.height * (1f - (v / 100.0)
                                        .coerceIn(0.0, 1.0).toFloat()))
                                prev?.let {
                                    drawLine(sparkColor, it, point,
                                        strokeWidth = 2.5f)
                                }
                                prev = point
                            }
                        }
                        }
                        Spacer(Modifier.width(10.dp))
                    }
                }
                if (m != null && m.online) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(if (m.healthScore >= 85) "Sehat"
                            else if (m.healthScore >= 65) "Peringatan"
                            else "Kritis",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold, color = statusColor(m))
                        val stale = if (m.checkedAtMs > 0)
                            (System.currentTimeMillis() - m.checkedAtMs) / 1000
                        else 0
                        Text(when {
                                m.healthScore < 85 -> m.statusLabel
                                stale > 90 -> "${stale}d lalu"
                                LiveState.connected -> "LIVE"
                                else -> "SSH"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (stale > 90)
                                Color(0xFFE0A93E)
                            else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.width(6.dp))
                }
                Icon(painterResource(R.drawable.ic_chevron_right), null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    // -----------------------------------------------------------------------
    // Tab Server: kartu lengkap dengan bar metrik.
    // -----------------------------------------------------------------------

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun ServersScreen(onOpen: (String) -> Unit) {
        PullToRefreshBox(isRefreshing = refreshing, onRefresh = { refresh() }) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(sortedServers(), key = { it.id }) { server ->
                    ServerCard(server, results[server.id]) { onOpen(server.id) }
                }
            }
        }
    }

    @Composable
    private fun ServerCard(server: ServerConfig, m: Metrics?, onClick: () -> Unit) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth().clickable { onClick() }
        ) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ServerAvatar(server, m)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(server.name, style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold)
                        Text(server.role, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    StatusChip(m)
                }
                Spacer(Modifier.height(14.dp))
                if (m != null && m.online) {
                    MetricBar("RAM", m.ramUsedPct,
                        "${Insights.formatGb(m.ramTotalKb - m.ramAvailableKb)} / " +
                            Insights.formatGb(m.ramTotalKb))
                    Spacer(Modifier.height(10.dp))
                    MetricBar("Disk", m.diskUsedPct,
                        "${Insights.formatGb(m.diskUsedKb)} / " +
                            Insights.formatGb(m.diskTotalKb))
                    Spacer(Modifier.height(10.dp))
                    MetricBar("Load average",
                        (m.loadPerCore * 100).roundToInt().coerceIn(0, 100),
                        "load ${Insights.formatLoad(m.load1)} · ${m.cores} core")
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Uptime ${Insights.formatUptime(m.uptimeSec)} · " +
                            "latensi ${m.latencyMs} ms",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(m?.error ?: "Belum ada data",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    @Composable
    private fun StatusChip(m: Metrics?) {
        val color = statusColor(m)
        Surface(shape = RoundedCornerShape(50), color = color.copy(alpha = 0.15f)) {
            Row(
                Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(color))
                Spacer(Modifier.width(6.dp))
                Text(
                    if (m != null && m.online) m.statusLabel
                    else "Offline",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold, color = color
                )
            }
        }
    }

    @Composable
    private fun MetricBar(label: String, pct: Int, detail: String,
        baseColor: Color? = null, maxPct: Int = -1) {
        val scheme = MaterialTheme.colorScheme
        val color = when {
            pct >= 90 -> scheme.error
            pct >= 75 -> Color(0xFFE0A93E)
            else -> baseColor ?: scheme.primary
        }
        Column {
            Row(Modifier.fillMaxWidth()) {
                Text(label, style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f))
                Text("$pct% · $detail", style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(5.dp))
            Box(Modifier.fillMaxWidth().height(8.dp)) {
                LinearProgressIndicator(
                    progress = { pct.coerceIn(0, 100) / 100f },
                    modifier = Modifier.fillMaxSize()
                        .clip(RoundedCornerShape(50)),
                    color = color,
                    trackColor = scheme.surfaceContainerHighest,
                    strokeCap = StrokeCap.Round,
                    drawStopIndicator = {}
                )
                if (maxPct in 0..100) {
                    Box(Modifier.fillMaxWidth(maxPct / 100f).height(8.dp),
                        contentAlignment = Alignment.CenterEnd) {
                        Box(Modifier.width(2.dp).height(8.dp)
                            .background(color.copy(alpha = 0.55f)))
                    }
                }
            }
        }
    }

    // -----------------------------------------------------------------------
    // Detail server.
    // -----------------------------------------------------------------------

    @Composable
    @OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
    private fun DetailScreen(server: ServerConfig, m: Metrics?) {
        var actionOutput by remember { mutableStateOf<String?>(null) }
        var detailTab by remember { mutableStateOf(0) }
        var confirmRestart by remember { mutableStateOf<String?>(null) }
                                var fabMenu by remember { mutableStateOf(false) }
                                var newFolder by remember { mutableStateOf(false) }
                                var pendingUpload by remember {
                                    mutableStateOf<android.net.Uri?>(null) }
                                val uploadLauncher = androidx.activity.compose
                                    .rememberLauncherForActivityResult(
                                        androidx.activity.result.contract
                                            .ActivityResultContracts
                                            .OpenDocument()) { uri ->
                                        pendingUpload = uri
                                    }
        var filePath by remember { mutableStateOf("/var/log") }
        var clipPath by remember { mutableStateOf<String?>(null) }
        var clipMove by remember { mutableStateOf(false) }
        var transferring by remember { mutableStateOf(false) }
        var newFile by remember { mutableStateOf(false) }
        var newFileName by remember { mutableStateOf("") }
        var propsFor by remember { mutableStateOf<List<String>?>(null) }
        var gridMode by remember { mutableStateOf(false) }
        var deleteConfirmName by remember { mutableStateOf("") }
        var termShell by remember { mutableStateOf<SshShell?>(null) }
        var termOut by remember { mutableStateOf("") }
        var termInput by remember { mutableStateOf("") }
        var termConfirm by remember { mutableStateOf(false) }
        var termHistory by remember { mutableStateOf(listOf<String>()) }
        var termHistIdx by remember { mutableStateOf(-1) }
        var termKeys by remember { mutableStateOf("") }
        var termSearch by remember { mutableStateOf("") }
        var savedCmds by remember {
            mutableStateOf(
                getSharedPreferences("terminal", MODE_PRIVATE)
                    .getString("saved", "")!!.split("\n")
                    .filter { it.isNotBlank() }) }
        val termFocus = remember {
            androidx.compose.ui.focus.FocusRequester() }
        var fileList by remember { mutableStateOf<List<String>>(emptyList()) }
        fun runRelay(kind: String, target: String,
            onResult: (String) -> Unit = { actionOutput = it }) {
            actionOutput = "Menjalankan…"
            Thread {
                try {
                    val token = realtimeToken() ?: throw Exception("belum pairing")
                    val agentId = server.name.lowercase()
                        .replace(Regex("[^a-z0-9]+"), "-").trim('-')
                    fun conn(path: String, method: String) =
                        (java.net.URL("$backendUrl$path" + (if ("?" in path) "&" else "?") + "token=$token")
                            .openConnection() as java.net.HttpURLConnection)
                            .apply {
                                requestMethod = method
                                connectTimeout = 8000
                                readTimeout = 8000
                            }
                    val post = conn("/api/action", "POST").apply {
                        doOutput = true
                        setRequestProperty("Content-Type", "application/json")
                    }
                    post.outputStream.write(org.json.JSONObject()
                        .put("Server", agentId).put("Kind", kind)
                        .put("Service", target).toString().toByteArray())
                    val created = org.json.JSONObject(
                        post.inputStream.bufferedReader().readText())
                    val id = created.optString("ID").ifBlank {
                        created.optString("id") }
                    var result = "Agent belum menjawab. Coba lagi."
                    repeat(20) {
                        Thread.sleep(700)
                        val got = org.json.JSONObject(
                            conn("/api/action?id=$id&x=1".replace("?x=1", ""),
                                "GET").inputStream.bufferedReader()
                                .readText())
                        if (got.optBoolean("Done") || got.optBoolean("done")) {
                            result = got.optString("Result")
                                .ifBlank { got.optString("result") }
                            return@repeat
                        }
                    }
                    mainHandler.post { onResult(result) }
                } catch (e: Exception) {
                    mainHandler.post {
                        onResult("Gagal: ${e.message}")
                    }
                }
            }.start()
        }
        fun runAction(kind: String, service: String) {
            actionOutput = "Menjalankan…"
            Thread {
                val out = SshClient.action(this, server, kind, service)
                sendAudit(server.name, kind, service,
                    !out.startsWith("Gagal"))
                mainHandler.post { actionOutput = out }
            }.start()
        }
        confirmRestart?.let { service ->
            AlertDialog(
                onDismissRequest = { confirmRestart = null },
                title = { Text("Restart $service?") },
                text = { Text("Service $service di ${server.name} akan " +
                    "dimulai ulang. Layanan bisa terputus beberapa detik.") },
                confirmButton = {
                    TextButton(onClick = {
                        confirmRestart = null
                        runAction("restart", service)
                    }, colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFF79009))) { Text("Restart") }
                },
                dismissButton = {
                    TextButton(onClick = { confirmRestart = null }) {
                        Text("Batal")
                    }
                }
            )
        }
        Column {
        TabRow(selectedTabIndex = detailTab) {
            listOf("Ringkasan", "Kontrol", "Berkas", "Info")
                .forEachIndexed { i, label ->
                    Tab(selected = detailTab == i,
                        onClick = { detailTab = i },
                        text = { Text(label) })
                }
        }
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (detailTab == 0) item {
                Card(
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        ScoreRing(m?.healthScore ?: 0, 128.dp, statusColor(m))
                        Spacer(Modifier.height(10.dp))
                        StatusChip(m)
                        Spacer(Modifier.height(8.dp))
                        Text(server.role, style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val mutePrefs = getSharedPreferences("mute",
                            Context.MODE_PRIVATE)
                        var mutedUntil by remember {
                            mutableStateOf(mutePrefs.getLong(server.id, 0))
                        }
                        Spacer(Modifier.height(8.dp))
                        if (System.currentTimeMillis() < mutedUntil) {
                            val sisa = ((mutedUntil -
                                System.currentTimeMillis()) / 60000)
                                .coerceAtLeast(1)
                            OutlinedButton(onClick = {
                                mutePrefs.edit().remove(server.id).apply()
                                mutedUntil = 0
                            }) { Text("🔕 Maintenance aktif · sisa $sisa mnt · akhiri") }
                        } else {
                            Row(horizontalArrangement =
                                Arrangement.spacedBy(8.dp)) {
                                listOf(30 to "30m", 60 to "1j",
                                    120 to "2j").forEach { (mnt, label) ->
                                    OutlinedButton(onClick = {
                                        val until =
                                            System.currentTimeMillis() +
                                                mnt * 60 * 1000L
                                        mutePrefs.edit()
                                            .putLong(server.id, until)
                                            .apply()
                                        mutedUntil = until
                                    }) { Text("🔕 $label") }
                                }
                            }
                            Text("Maintenance: bisu alert server ini",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant)
                        }
                        if (m != null && m.online) {
                            Spacer(Modifier.height(6.dp))
                            Text(Insights.forServer(server, m),
                                style = MaterialTheme.typography.bodyMedium)
                        } else if (m?.error != null) {
                            Spacer(Modifier.height(6.dp))
                            Text(m.error, style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
            if (m != null && m.online) {
                if (detailTab == 0) item {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                    ) {
                        Column(Modifier.padding(18.dp)) {
                            Text("Pemakaian", style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(14.dp))
                            MetricBar("RAM", m.ramUsedPct,
                                "${Insights.formatGb(m.ramTotalKb - m.ramAvailableKb)} / " +
                                    Insights.formatGb(m.ramTotalKb))
                            Spacer(Modifier.height(12.dp))
                            MetricBar("Disk", m.diskUsedPct,
                                "${Insights.formatGb(m.diskUsedKb)} / " +
                                    Insights.formatGb(m.diskTotalKb))
                            Spacer(Modifier.height(12.dp))
                            MetricBar("Load average",
                                (m.loadPerCore * 100).roundToInt().coerceIn(0, 100),
                                "load ${Insights.formatLoad(m.load1)} · ${m.cores} core")
                        }
                    }
                }
                liveExtras[server.id]?.let { live ->
                    item {
                        Card(
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                        ) {
                            Column(Modifier.padding(18.dp)) {
                                if (detailTab == 0) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Realtime dari agent",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.width(8.dp))
                                    AssistChip(onClick = {}, label = { Text("LIVE") })
                                }
                                Spacer(Modifier.height(14.dp))
                                MetricBar("CPU realtime", live.cpuPercent.roundToInt().coerceIn(0, 100),
                                    String.format(Locale("id"), "%.1f%%", live.cpuPercent))
                                }
                                if (detailTab == 0 && live.historyCpu.size >= 2) {
                                    Spacer(Modifier.height(12.dp))
                                    Text("Riwayat 1 jam — CPU (hijau) · RAM (ungu)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.height(6.dp))
                                    val cpuColor = MaterialTheme.colorScheme.primary
                                    val ramColor = MaterialTheme.colorScheme.tertiary
                                    Canvas(Modifier.fillMaxWidth().height(90.dp)) {
                                        fun line(values: List<Double>, color: Color) {
                                            if (values.size < 2) return
                                            val stepX = size.width / (values.size - 1)
                                            var prev: Offset? = null
                                            values.forEachIndexed { i, v ->
                                                val point = Offset(
                                                    i * stepX,
                                                    size.height * (1f - (v / 100.0)
                                                        .coerceIn(0.0, 1.0).toFloat()))
                                                prev?.let {
                                                    drawLine(color, it, point,
                                                        strokeWidth = 3f)
                                                }
                                                prev = point
                                            }
                                        }
                                        line(live.historyRam, ramColor)
                                        line(live.historyCpu, cpuColor)
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                Text("Jaringan  ↓ ${RealtimeParser.formatBps(live.netRxBps)}" +
                                    "   ↑ ${RealtimeParser.formatBps(live.netTxBps)}" +
                                    if (live.tempC > 0) "   ·   Suhu ${live.tempC.roundToInt()}°C" else "",
                                    style = MaterialTheme.typography.bodyMedium)
                                if (detailTab == 1 && live.services.isNotEmpty()) {
                                    Spacer(Modifier.height(12.dp))
                                    Text("Service", style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold)
                                    live.services.forEach { (name, active) ->
                                        Row(verticalAlignment =
                                            Alignment.CenterVertically) {
                                            Text(
                                                if (active) "🟢 $name — jalan"
                                                else "🔴 $name — BERHENTI",
                                                style = MaterialTheme.typography
                                                    .bodyMedium,
                                                color = if (active)
                                                    MaterialTheme.colorScheme
                                                        .onSurface
                                                else MaterialTheme.colorScheme
                                                    .error,
                                                modifier = Modifier.weight(1f))
                                            TextButton(onClick = {
                                                runAction("log", name)
                                            }) { Text("Log") }
                                            TextButton(onClick = {
                                                confirmRestart = name
                                            }) { Text("Restart") }
                                        }
                                    }
                                }
                                if (detailTab == 1) {
                                Spacer(Modifier.height(16.dp))
                                Text("Terminal aman",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold)
                                Text("Perintah preset hanya-baca, tanpa shell bebas.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme
                                        .onSurfaceVariant)
                                Row(horizontalArrangement =
                                    Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.horizontalScroll(
                                        androidx.compose.foundation
                                            .rememberScrollState())) {
                                    listOf("df" to "Disk", "free" to "RAM",
                                        "uptime" to "Uptime", "ps" to "Proses",
                                        "ss" to "Port", "docker" to "Docker",
                                        "errors" to "Error log",
                                        "who" to "Login").forEach { (cmd, label) ->
                                        AssistChip(onClick = {
                                            runRelay("cmd", cmd)
                                        }, label = { Text(label, color = Color(0xFFE6EDF3)) })
                                    }
                                }
                                actionOutput?.let { output ->
                                    Spacer(Modifier.height(10.dp))
                                    Surface(shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFF101418),
                                        modifier = Modifier.fillMaxWidth()) {
                                        Column(Modifier.padding(12.dp)) {
                                            Row {
                                                Text("Keluaran",
                                                    color = Color(0xFF9FB0C0),
                                                    style = MaterialTheme
                                                        .typography.labelMedium,
                                                    modifier = Modifier
                                                        .weight(1f))
                                                TextButton(onClick = {
                                                    val cm = getSystemService(
                                                        Context.CLIPBOARD_SERVICE)
                                                        as android.content
                                                            .ClipboardManager
                                                    cm.setPrimaryClip(
                                                        android.content.ClipData
                                                            .newPlainText(
                                                                "keluaran",
                                                                output))
                                                }) { Text("Salin") }
                                                TextButton(onClick = {
                                                    actionOutput = null
                                                }) { Text("Tutup") }
                                            }
                                            Text(output,
                                                style = MaterialTheme
                                                    .typography.bodySmall
                                                    .copy(fontFamily =
                                                        androidx.compose.ui
                                                            .text.font
                                                            .FontFamily
                                                            .Monospace),
                                                color = Color(0xFFE6EDF3),
                                                modifier = Modifier
                                                    .horizontalScroll(
                                                        androidx.compose
                                                            .foundation
                                                            .rememberScrollState()))
                                        }
                                    }
                                }
                                Spacer(Modifier.height(20.dp))
                                Text("Terminal SSH",
                                    style = MaterialTheme.typography
                                        .titleSmall,
                                    fontWeight = FontWeight.SemiBold)
                                Text("Sesi shell penuh seperti Termius. " +
                                    "Hanya alamat Tailscale/privat, " +
                                    "kunci SSH HP, tercatat di Catatan " +
                                    "aktivitas.",
                                    style = MaterialTheme.typography
                                        .bodySmall,
                                    color = MaterialTheme.colorScheme
                                        .onSurfaceVariant)
                                if (termConfirm) {
                                    AlertDialog(
                                        onDismissRequest = {
                                            termConfirm = false },
                                        title = {
                                            Text("Buka terminal " +
                                                server.name + "?") },
                                        text = {
                                            Text("Perintah bebas sebagai " +
                                                server.user + ". HP ini " +
                                                "menjadi kunci penuh ke " +
                                                "server selama sesi " +
                                                "terbuka.") },
                                        confirmButton = {
                                            Button(onClick = {
                                                termConfirm = false
                                                termOut = "Menyambung…\n"
                                                Thread {
                                                    try {
                                                        val shell =
                                                            SftpClient
                                                                .openShell(
                                                                    this@MainActivity,
                                                                    server)
                                                        mainHandler.post {
                                                            termShell = shell
                                                        }
                                                        sendAudit(
                                                            server.name,
                                                            "terminal",
                                                            "sesi dibuka",
                                                            true)
                                                        val buf =
                                                            ByteArray(4096)
                                                        while (shell.open) {
                                                            val n = shell
                                                                .input
                                                                .read(buf)
                                                            if (n < 0) {
                                                                break
                                                            }
                                                            val text = String(
                                                                buf, 0, n,
                                                                Charsets.UTF_8)
                                                                .replace(
                                                                    Regex(
                                                                        "\u001B\\][^\u0007\u001B]*(\u0007|\u001B\\\\)"),
                                                                    "")
                                                                .replace(
                                                                    Regex(
                                                                        "\u001B\\[[0-9;?]*[A-Za-km-z]"),
                                                                    "")
                                                                .replace(
                                                                    "\r", "")
                                                            mainHandler.post {
                                                                termOut = if (
                                                                    text.contains(
                                                                        "[2J") ||
                                                                    text.contains(
                                                                        "[3J")) {
                                                                    text.substringAfterLast(
                                                                        "[3J")
                                                                        .substringAfterLast(
                                                                            "[2J")
                                                                } else {
                                                                    termOut +
                                                                        text
                                                                }.takeLast(
                                                                    30000)
                                                            }
                                                        }
                                                    } catch (
                                                        e: Exception) {
                                                        mainHandler.post {
                                                            termOut +=
                                                                "\nGagal: " +
                                                                    e.message
                                                        }
                                                    }
                                                }.start()
                                            }) { Text("Buka terminal") }
                                        },
                                        dismissButton = {
                                            TextButton(onClick = {
                                                termConfirm = false }) {
                                                Text("Batal") }
                                        })
                                }
                                if (termShell == null) {
                                    Button(onClick = {
                                        termConfirm = true }) {
                                        Text("Buka terminal SSH")
                                    }
                                } else {
                                    androidx.compose.ui.window.Dialog(
                                        onDismissRequest = {},
                                        properties = androidx.compose.ui
                                            .window.DialogProperties(
                                                usePlatformDefaultWidth =
                                                    false)) {
                                    Surface(color = Color(0xFF0B0F14),
                                        modifier = Modifier
                                            .fillMaxSize()) {
                                    Column(Modifier.fillMaxSize()
                                        .imePadding()
                                        .padding(12.dp)) {
                                    Row(verticalAlignment =
                                        Alignment.CenterVertically) {
                                        Text(server.name + " — " +
                                            server.user,
                                            color = Color(0xFFE6EDF3),
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f))
                                        TextButton(onClick = {
                                            termShell?.close()
                                            termShell = null
                                            sendAudit(server.name,
                                                "terminal", "sesi ditutup",
                                                true)
                                        }) { Text("Putuskan") }
                                    }
                                    Box(Modifier.weight(1f)) {
                                    androidx.compose.foundation.text
                                        .BasicTextField(termKeys,
                                            { new ->
                                                val old = termKeys
                                                Thread {
                                                    runCatching {
                                                        when {
                                                            new.length >
                                                                old.length ->
                                                                termShell
                                                                    ?.send(
                                                                        new.substring(
                                                                            old.length))
                                                            new.length <
                                                                old.length ->
                                                                termShell
                                                                    ?.send(
                                                                        "\u007F")
                                                        }
                                                    }
                                                }.start()
                                                termKeys = new
                                            },
                                            keyboardOptions =
                                                androidx.compose.foundation
                                                    .text.KeyboardOptions(
                                                        autoCorrectEnabled =
                                                            false,
                                                        keyboardType =
                                                            androidx.compose.ui
                                                                .text.input
                                                                .KeyboardType
                                                                .Ascii,
                                                        imeAction =
                                                            androidx.compose.ui
                                                                .text.input
                                                                .ImeAction.None),
                                            modifier = Modifier
                                                .size(1.dp)
                                                .focusRequester(termFocus)
                                                .onPreviewKeyEvent { ev ->
                                                    if (ev.type ==
                                                        androidx.compose.ui
                                                            .input.key
                                                            .KeyEventType
                                                            .KeyDown) {
                                                        val seq = when (
                                                            ev.key) {
                                                            androidx.compose
                                                                .ui.input
                                                                .key.Key
                                                                .Backspace ->
                                                                "\u007F"
                                                            androidx.compose
                                                                .ui.input
                                                                .key.Key
                                                                .Enter ->
                                                                "\n"
                                                            androidx.compose
                                                                .ui.input
                                                                .key.Key
                                                                .Tab ->
                                                                "\t"
                                                            else -> null
                                                        }
                                                        if (seq != null) {
                                                            Thread {
                                                                runCatching {
                                                                    termShell
                                                                        ?.send(
                                                                            seq)
                                                                }
                                                            }.start()
                                                            if (seq ==
                                                                "\u007F" &&
                                                                termKeys
                                                                    .isNotEmpty()) {
                                                                termKeys =
                                                                    termKeys
                                                                        .dropLast(
                                                                            1)
                                                            }
                                                            true
                                                        } else false
                                                    } else false
                                                },
                                            textStyle = androidx.compose.ui
                                                .text.TextStyle(
                                                    color = Color
                                                        .Transparent))
                                    Surface(onClick = {
                                        termFocus.requestFocus()
                                    }, shape =
                                        RoundedCornerShape(12.dp),
                                        color = Color(0xFF101418),
                                        modifier = Modifier
                                            .fillMaxSize()) {
                                        Text(androidx.compose.ui.text
                                            .buildAnnotatedString {
                                                val shown = if (
                                                    termSearch.isBlank())
                                                    termOut else termOut
                                                    .lines().filter {
                                                        it.contains(
                                                            termSearch,
                                                            true) }
                                                    .joinToString("\n")
                                                ansiSpans(shown.ifEmpty {
                                                    "…" }).forEach {
                                                        (chunk, col) ->
                                                    pushStyle(
                                                        androidx.compose.ui
                                                            .text.SpanStyle(
                                                                color = Color(
                                                                    col)))
                                                    append(chunk)
                                                    pop()
                                                }
                                            },
                                            style = MaterialTheme
                                                .typography.bodySmall
                                                .copy(fontSize = 11.sp,
                                                    lineHeight = 14.sp,
                                                    fontFamily =
                                                    androidx.compose.ui
                                                        .text.font
                                                        .FontFamily
                                                        .Monospace),
                                            color = Color(0xFFE6EDF3),
                                            modifier = Modifier
                                                .padding(12.dp)
                                                .verticalScroll(
                                                    androidx.compose
                                                        .foundation
                                                        .rememberScrollState()))
                                    }
                                    }
                                    Row(verticalAlignment =
                                        Alignment.CenterVertically) {
                                        OutlinedTextField(termSearch,
                                            { termSearch = it },
                                            placeholder = {
                                                Text("Cari di terminal",
                                                    color = Color(
                                                        0xFF8B949E)) },
                                            singleLine = true,
                                            textStyle = androidx.compose
                                                .ui.text.TextStyle(
                                                    color = Color(
                                                        0xFFE6EDF3)),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp))
                                    }
                                    Row(horizontalArrangement =
                                        Arrangement.spacedBy(6.dp),
                                        modifier = Modifier
                                            .horizontalScroll(
                                                androidx.compose.foundation
                                                    .rememberScrollState())) {
                                        savedCmds.forEach { cmd ->
                                            AssistChip(onClick = {
                                                Thread {
                                                    runCatching {
                                                        termShell?.send(
                                                            cmd + "\n")
                                                    }
                                                }.start()
                                            }, label = { Text(cmd, color = Color(0xFFE6EDF3)) })
                                        }
                                        AssistChip(onClick = {
                                            val last = termHistory
                                                .lastOrNull()
                                            if (last != null &&
                                                last !in savedCmds) {
                                                savedCmds = savedCmds + last
                                                getSharedPreferences(
                                                    "terminal", MODE_PRIVATE)
                                                    .edit().putString(
                                                        "saved",
                                                        savedCmds
                                                            .joinToString(
                                                                "\n"))
                                                    .apply()
                                            }
                                        }, label = {
                                            Text("+ Simpan perintah", color = Color(0xFFE6EDF3)) })
                                    }
                                    Text("Ketuk terminal lalu ketik " +
                                        "langsung. Enter menjalankan.",
                                        style = MaterialTheme.typography
                                            .bodySmall,
                                        color = MaterialTheme.colorScheme
                                            .onSurfaceVariant)
                                    Row(horizontalArrangement =
                                        Arrangement.spacedBy(6.dp),
                                        modifier = Modifier
                                            .horizontalScroll(
                                                androidx.compose.foundation
                                                    .rememberScrollState())) {
                                        listOf("Ctrl+C" to "\u0003",
                                            "Tab" to "\t",
                                            "Esc" to "\u001B",
                                            "↑" to "\u001B[A",
                                            "↓" to "\u001B[B",
                                            "Ctrl+L" to "\u000C")
                                            .forEach { (label, seq) ->
                                                AssistChip(onClick = {
                                                    Thread {
                                                        runCatching {
                                                            termShell?.send(
                                                                seq)
                                                        }
                                                    }.start()
                                                }, label = { Text(label, color = Color(0xFFE6EDF3)) })
                                            }
                                        AssistChip(onClick = {
                                            termShell?.close()
                                            termShell = null
                                            sendAudit(server.name,
                                                "terminal", "sesi ditutup",
                                                true)
                                        }, label = { Text("Putuskan") })
                                    }
                                    }
                                    }
                                    }
                                }
                                }
                                if (detailTab == 2) {
                                Spacer(Modifier.height(12.dp))
                                var fileSearch by remember {
                                    mutableStateOf("") }
                                var fileSort by remember {
                                    mutableStateOf("Nama") }
                                var newFolderName by remember {
                                    mutableStateOf("") }
                                var menuFor by remember {
                                    mutableStateOf<List<String>?>(null) }
                                var renameFor by remember {
                                    mutableStateOf<List<String>?>(null) }
                                var renameName by remember {
                                    mutableStateOf("") }
                                var deleteFor by remember {
                                    mutableStateOf<List<String>?>(null) }
                                var showHidden by remember {
                                    mutableStateOf(false) }
                                var sortAsc by remember {
                                    mutableStateOf(true) }
                                var chmodFor by remember {
                                    mutableStateOf<List<String>?>(null) }
                                var chmodText by remember {
                                    mutableStateOf("0644") }
                                var editMode by remember {
                                    mutableStateOf(false) }
                                var selected by remember {
                                    mutableStateOf(setOf<String>()) }
                                LaunchedEffect(pendingUpload) {
                                    val uri = pendingUpload
                                    if (uri != null) {
                                        pendingUpload = null
                                        transferring = true
                                            Thread {
                                                try {
                                                    var name = "berkas"
                                                    contentResolver.query(uri,
                                                        null, null, null,
                                                        null)?.use { c ->
                                                        if (c.moveToFirst()) {
                                                            val i = c
                                                                .getColumnIndex(
                                                                    android.provider
                                                                        .OpenableColumns
                                                                        .DISPLAY_NAME)
                                                            if (i >= 0) {
                                                                name = c
                                                                    .getString(i)
                                                            }
                                                        }
                                                    }
                                                    val bytes =
                                                        contentResolver
                                                            .openInputStream(
                                                                uri)?.readBytes()
                                                            ?: ByteArray(0)
                                                    SftpClient.write(
                                                        this@MainActivity,
                                                        server,
                                                        filePath.trimEnd(
                                                            '/') + "/" +
                                                            name, bytes)
                                                    val lines = SftpClient
                                                        .list(
                                                            this@MainActivity,
                                                            server, filePath)
                                                    mainHandler.post {
                                                        fileList = lines
                                                        transferring = false
                                                        actionOutput =
                                                            "Terunggah: " +
                                                                name
                                                    }
                                                } catch (e: Exception) {
                                                    mainHandler.post {
                                                        transferring = false
                                                        actionOutput =
                                                            "Unggah gagal: " +
                                                                e.message
                                                    }
                                                }
                                            }.start()
                                        }
                                    }
                                fun openDir(path: String) {
                                    filePath = path
                                    actionOutput = "Memuat…"
                                    Thread {
                                        try {
                                            val lines = SftpClient.list(
                                                this@MainActivity, server,
                                                path)
                                            mainHandler.post {
                                                fileList = lines
                                                actionOutput = null
                                            }
                                        } catch (e: Exception) {
                                            // Cadangan relay agent bila
                                            // SFTP tidak tersedia.
                                            mainHandler.post {
                                                runRelay("files", path) {
                                                    out ->
                                                    fileList = out.lines()
                                                        .drop(1)
                                                    actionOutput = null
                                                }
                                            }
                                        }
                                    }.start()
                                }
                                var editPath by remember {
                                    mutableStateOf<String?>(null) }
                                var editText by remember {
                                    mutableStateOf("") }
                                var editBusy by remember {
                                    mutableStateOf(false) }
                                fun openFile(path: String) {
                                    actionOutput = "Memuat…"
                                    Thread {
                                        try {
                                            val bytes = if (
                                                path.endsWith(".log")) {
                                                SftpClient.readTail(
                                                    this@MainActivity,
                                                    server, path)
                                                    .toByteArray()
                                            } else {
                                                SftpClient.readFull(
                                                    this@MainActivity,
                                                    server, path)
                                            }
                                            mainHandler.post {
                                                editPath = path
                                                editMode = !(path
                                                    .endsWith(".conf") ||
                                                    path.endsWith(".yml") ||
                                                    path.endsWith(".yaml") ||
                                                    path.endsWith(".json") ||
                                                    path.endsWith(".ini"))
                                                editText = bytes.toString(
                                                    Charsets.UTF_8)
                                                actionOutput = null
                                            }
                                        } catch (e: Exception) {
                                            mainHandler.post {
                                                actionOutput =
                                                    "Gagal membuka: " +
                                                        e.message
                                            }
                                        }
                                    }.start()
                                }
                                editPath?.let { path ->
                                    AlertDialog(
                                        onDismissRequest = {
                                            if (!editBusy) editPath = null },
                                        title = {
                                            Text(path
                                                .substringAfterLast('/')) },
                                        text = {
                                            Column {
                                                Text(path,
                                                    style = MaterialTheme
                                                        .typography
                                                        .bodySmall,
                                                    color = MaterialTheme
                                                        .colorScheme
                                                        .onSurfaceVariant)
                                                Spacer(Modifier.height(8.dp))
                                                if (!editMode) {
                                                    TextButton(onClick = {
                                                        editMode = true }) {
                                                        Text("✏️ Edit") }
                                                }
                                                OutlinedTextField(editText,
                                                    { editText = it },
                                                    readOnly = !editMode,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(320.dp),
                                                    textStyle = MaterialTheme
                                                        .typography.bodySmall
                                                        .copy(fontFamily =
                                                            FontFamily
                                                                .Monospace))
                                            }
                                        },
                                        confirmButton = {
                                            Row {
                                                TextButton(enabled = !editBusy,
                                                    onClick = {
                                                    editBusy = true
                                                    Thread {
                                                        try {
                                                            val bytes =
                                                                SftpClient
                                                                    .readFull(
                                                                        this@MainActivity,
                                                                        server,
                                                                        path)
                                                            val values =
                                                                android
                                                                    .content
                                                                    .ContentValues()
                                                                    .apply {
                                                                        put(
                                                                            android.provider.MediaStore.Downloads.DISPLAY_NAME,
                                                                            path.substringAfterLast('/'))
                                                                        put(
                                                                            android.provider.MediaStore.Downloads.MIME_TYPE,
                                                                            "application/octet-stream")
                                                                    }
                                                            val uri =
                                                                contentResolver
                                                                    .insert(
                                                                        android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                                                                        values)
                                                            uri?.let {
                                                                contentResolver
                                                                    .openOutputStream(it)
                                                                    ?.use { out ->
                                                                        out.write(bytes)
                                                                    }
                                                            }
                                                            mainHandler.post {
                                                                editBusy =
                                                                    false
                                                                actionOutput =
                                                                    "Terunduh ke folder Download HP."
                                                            }
                                                        } catch (e: Exception) {
                                                            mainHandler.post {
                                                                editBusy =
                                                                    false
                                                                actionOutput =
                                                                    "Unduh gagal: " +
                                                                        e.message
                                                            }
                                                        }
                                                    }.start()
                                                }) { Text("Unduh") }
                                                Button(enabled = !editBusy,
                                                    onClick = {
                                                    editBusy = true
                                                    Thread {
                                                        try {
                                                            if (path
                                                                .startsWith(
                                                                    "/etc/")) {
                                                                runCatching {
                                                                    SftpClient
                                                                        .backup(
                                                                            this@MainActivity,
                                                                            server,
                                                                            path)
                                                                }
                                                            }
                                                            SftpClient.write(
                                                                this@MainActivity,
                                                                server, path,
                                                                editText
                                                                    .toByteArray(
                                                                        Charsets
                                                                            .UTF_8))
                                                            sendAudit(
                                                                server.name,
                                                                "edit",
                                                                path, true)
                                                            mainHandler.post {
                                                                editBusy =
                                                                    false
                                                                editPath = null
                                                                actionOutput =
                                                                    "Tersimpan ke server."
                                                            }
                                                        } catch (e: Exception) {
                                                            mainHandler.post {
                                                                editBusy =
                                                                    false
                                                                actionOutput =
                                                                    "Simpan gagal: " +
                                                                        e.message
                                                            }
                                                        }
                                                    }.start()
                                                }) { Text("Simpan") }
                                            }
                                        },
                                        dismissButton = {
                                            TextButton(enabled = !editBusy,
                                                onClick = {
                                                    editPath = null }) {
                                                Text("Tutup") }
                                        })
                                }
                                Row(verticalAlignment =
                                    Alignment.CenterVertically) {
                                    Text(filePath.substringAfterLast('/')
                                        .ifBlank { "Berkas" },
                                        style = MaterialTheme.typography
                                            .titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f))
                                    IconButton(onClick = {
                                        openDir(filePath) }) {
                                        Icon(painterResource(
                                            R.drawable.ic_refresh),
                                            "Muat ulang") }
                                }
                                Row(modifier = Modifier.horizontalScroll(
                                    androidx.compose.foundation
                                        .rememberScrollState()),
                                    verticalAlignment =
                                        Alignment.CenterVertically) {
                                    var acc = ""
                                    filePath.split("/").filter {
                                        it.isNotEmpty() }.forEach { part ->
                                        acc += "/$part"
                                        val target = acc
                                        Text("› ", color = MaterialTheme
                                            .colorScheme.onSurfaceVariant)
                                        TextButton(onClick = {
                                            openDir(target) },
                                            contentPadding =
                                                PaddingValues(4.dp)) {
                                            Text(part) }
                                    }
                                    if (filePath.startsWith("/etc")) {
                                        Spacer(Modifier.width(8.dp))
                                        Surface(shape =
                                            RoundedCornerShape(50),
                                            color = Color(0xFFF79009)
                                                .copy(alpha = 0.18f)) {
                                            Text("Area Konfigurasi",
                                                Modifier.padding(
                                                    horizontal = 8.dp,
                                                    vertical = 3.dp),
                                                style = MaterialTheme
                                                    .typography.labelSmall,
                                                color = Color(0xFFF79009),
                                                fontWeight =
                                                    FontWeight.Bold)
                                        }
                                    }
                                    Spacer(Modifier.weight(1f))
                                    IconButton(onClick = {
                                        showHidden = !showHidden }) {
                                        Text(if (showHidden) "👁"
                                            else "🙈") }
                                    IconButton(onClick = {
                                        openDir(filePath) }) {
                                        Text("↻", style = MaterialTheme
                                            .typography.titleLarge) }
                                    IconButton(onClick = {
                                        gridMode = !gridMode }) {
                                        Text(if (gridMode) "☰" else "▦",
                                            style = MaterialTheme
                                                .typography.titleLarge) }
                                    FilledIconButton(onClick = {
                                        fabMenu = !fabMenu }) {
                                        Text("+", style = MaterialTheme
                                            .typography.titleLarge)
                                    }
                                }
                                if (fabMenu) {
                                    Row(horizontalArrangement =
                                        Arrangement.spacedBy(8.dp),
                                        modifier = Modifier
                                            .horizontalScroll(
                                                androidx.compose.foundation
                                                    .rememberScrollState())) {
                                        AssistChip(onClick = {
                                            fabMenu = false
                                            uploadLauncher.launch(
                                                arrayOf("*/*")) },
                                            label = {
                                                Text("Unggah Berkas") })
                                        AssistChip(onClick = {
                                            fabMenu = false
                                            newFolder = true },
                                            label = { Text("Buat Folder") })
                                        AssistChip(onClick = {
                                            fabMenu = false
                                            newFile = true },
                                            label = {
                                                Text("Buat Berkas Baru") })
                                        if (clipPath != null) {
                                            AssistChip(onClick = {
                                                fabMenu = false
                                                val src = clipPath!!
                                                val move = clipMove
                                                clipPath = null
                                                transferring = true
                                                Thread {
                                                    try {
                                                        if (move) {
                                                            SftpClient.move(
                                                                this@MainActivity,
                                                                server, src,
                                                                filePath)
                                                        } else {
                                                            SftpClient.copy(
                                                                this@MainActivity,
                                                                server, src,
                                                                filePath)
                                                        }
                                                        val lines =
                                                            SftpClient.list(
                                                                this@MainActivity,
                                                                server,
                                                                filePath)
                                                        mainHandler.post {
                                                            fileList = lines
                                                            transferring =
                                                                false
                                                        }
                                                    } catch (e: Exception) {
                                                        mainHandler.post {
                                                            transferring =
                                                                false
                                                            actionOutput =
                                                                "Tempel gagal: " +
                                                                    e.message
                                                        }
                                                    }
                                                }.start()
                                            }, label = {
                                                Text("Tempel di sini") })
                                        }
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                OutlinedTextField(fileSearch,
                                    { fileSearch = it },
                                    placeholder = {
                                        Text("Cari berkas di folder ini") },
                                    leadingIcon = { Text("🔍") },
                                    trailingIcon = {
                                        if (fileSearch.isNotEmpty()) {
                                            IconButton(onClick = {
                                                fileSearch = "" }) {
                                                Text("✕") }
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true)
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement =
                                    Arrangement.spacedBy(4.dp),
                                    verticalAlignment =
                                        Alignment.CenterVertically,
                                    modifier = Modifier.horizontalScroll(
                                        androidx.compose.foundation
                                            .rememberScrollState())) {
                                    listOf("/var/log" to "Log",
                                        "/opt" to "Opt",
                                        "/srv" to "Srv",
                                        "/home" to "Home",
                                        "/etc" to "Etc").forEach {
                                        (path, label) ->
                                        TextButton(onClick = {
                                            openDir(path) }) {
                                            Text(label,
                                                fontWeight = if (
                                                    filePath == path)
                                                    FontWeight.Bold
                                                else FontWeight.Normal)
                                        }
                                    }
                                }
                                Row(horizontalArrangement =
                                    Arrangement.spacedBy(8.dp),
                                    verticalAlignment =
                                        Alignment.CenterVertically) {
                                    Text("Urut:",
                                        style = MaterialTheme.typography
                                            .bodySmall,
                                        color = MaterialTheme.colorScheme
                                            .onSurfaceVariant)
                                    listOf("Nama", "Ukuran", "Tanggal")
                                        .forEach { mode ->
                                            FilterChip(
                                                selected = fileSort == mode,
                                                onClick = {
                                                    if (fileSort == mode) {
                                                        sortAsc = !sortAsc
                                                    } else {
                                                        fileSort = mode
                                                        sortAsc = true
                                                    } },
                                                label = {
                                                    Text(mode + if (
                                                        fileSort == mode)
                                                        if (sortAsc) " ↑"
                                                        else " ↓" else "") })
                                        }
                                }
                                if (newFolder) {
                                    AlertDialog(
                                        onDismissRequest = {
                                            newFolder = false },
                                        title = { Text("Folder baru") },
                                        text = {
                                            OutlinedTextField(newFolderName,
                                                { newFolderName = it },
                                                label = {
                                                    Text("Nama folder") },
                                                singleLine = true)
                                        },
                                        confirmButton = {
                                            Button(onClick = {
                                                val name = newFolderName
                                                    .trim()
                                                newFolder = false
                                                if (name.isNotEmpty()) {
                                                    Thread {
                                                        try {
                                                            SftpClient.mkdir(
                                                                this@MainActivity,
                                                                server,
                                                                filePath
                                                                    .trimEnd('/') +
                                                                    "/" + name)
                                                            mainHandler.post {
                                                                openDir(
                                                                    filePath)
                                                            }
                                                        } catch (e: Exception) {
                                                            mainHandler.post {
                                                                actionOutput =
                                                                    "Gagal: " +
                                                                        e.message
                                                            }
                                                        }
                                                    }.start()
                                                }
                                            }) { Text("Buat") }
                                        },
                                        dismissButton = {
                                            TextButton(onClick = {
                                                newFolder = false }) {
                                                Text("Batal") }
                                        })
                                }
                                menuFor?.let { parts ->
                                    AlertDialog(
                                        onDismissRequest = {
                                            menuFor = null },
                                        title = { Text(parts[1]) },
                                        text = {
                                            Column {
                                                TextButton(onClick = {
                                                    renameFor = parts
                                                    renameName = parts[1]
                                                    menuFor = null
                                                }) { Text("Ganti nama") }
                                                TextButton(onClick = {
                                                    menuFor = null
                                                    if (parts[0] == "f") {
                                                        openFile(filePath
                                                            .trimEnd('/') +
                                                            "/" + parts[1])
                                                    }
                                                }) { Text("Edit teks") }
                                                TextButton(onClick = {
                                                    chmodFor = parts
                                                    chmodText = parts
                                                        .getOrNull(4)
                                                        ?.toIntOrNull()
                                                        ?.let { "0" +
                                                            Integer
                                                                .toOctalString(
                                                                    it and
                                                                        0x1FF)
                                                                .padStart(
                                                                    3, '0') }
                                                        ?: "0644"
                                                    menuFor = null
                                                }) { Text("Ubah izin (chmod)") }
                                                TextButton(onClick = {
                                                    menuFor = null
                                                    Thread {
                                                        try {
                                                            if (parts[1]
                                                                .endsWith(
                                                                    ".tar.gz") ||
                                                                parts[1]
                                                                    .endsWith(
                                                                        ".zip")) {
                                                                SftpClient
                                                                    .extract(
                                                                        this@MainActivity,
                                                                        server,
                                                                        filePath,
                                                                        parts[1])
                                                            } else {
                                                                SftpClient
                                                                    .compress(
                                                                        this@MainActivity,
                                                                        server,
                                                                        filePath,
                                                                        parts[1])
                                                            }
                                                            mainHandler.post {
                                                                openDir(
                                                                    filePath)
                                                            }
                                                        } catch (
                                                            e: Exception) {
                                                            mainHandler.post {
                                                                actionOutput =
                                                                    "Gagal: " +
                                                                        e.message
                                                            }
                                                        }
                                                    }.start()
                                                }) {
                                                    Text(if (parts[1]
                                                        .endsWith(".tar.gz") ||
                                                        parts[1].endsWith(
                                                            ".zip"))
                                                        "Ekstrak di sini"
                                                    else "Kompres .tar.gz")
                                                }
                                                TextButton(onClick = {
                                                    clipPath = filePath
                                                        .trimEnd('/') + "/" +
                                                        parts[1]
                                                    clipMove = false
                                                    menuFor = null
                                                    actionOutput =
                                                        "Disalin: " +
                                                            parts[1] +
                                                            ". Buka folder " +
                                                            "tujuan lalu " +
                                                            "Tempel dari +."
                                                }) { Text("Salin") }
                                                TextButton(onClick = {
                                                    clipPath = filePath
                                                        .trimEnd('/') + "/" +
                                                        parts[1]
                                                    clipMove = true
                                                    menuFor = null
                                                    actionOutput =
                                                        "Dipindah: " +
                                                            parts[1] +
                                                            ". Buka folder " +
                                                            "tujuan lalu " +
                                                            "Tempel dari +."
                                                }) { Text("Pindah") }
                                                TextButton(onClick = {
                                                    propsFor = parts
                                                    menuFor = null
                                                }) { Text("Properti") }
                                                TextButton(onClick = {
                                                    deleteFor = parts
                                                    menuFor = null
                                                }) {
                                                    Text("Hapus",
                                                        color = MaterialTheme
                                                            .colorScheme
                                                            .error)
                                                }
                                            }
                                        },
                                        confirmButton = {},
                                        dismissButton = {
                                            TextButton(onClick = {
                                                menuFor = null }) {
                                                Text("Tutup") }
                                        })
                                }
                                renameFor?.let { parts ->
                                    AlertDialog(
                                        onDismissRequest = {
                                            renameFor = null },
                                        title = { Text("Ganti nama") },
                                        text = {
                                            OutlinedTextField(renameName,
                                                { renameName = it },
                                                singleLine = true)
                                        },
                                        confirmButton = {
                                            Button(onClick = {
                                                val from = filePath
                                                    .trimEnd('/') + "/" +
                                                    parts[1]
                                                val to = filePath
                                                    .trimEnd('/') + "/" +
                                                    renameName.trim()
                                                renameFor = null
                                                Thread {
                                                    try {
                                                        SftpClient.rename(
                                                            this@MainActivity,
                                                            server, from, to)
                                                        mainHandler.post {
                                                            openDir(filePath)
                                                        }
                                                    } catch (e: Exception) {
                                                        mainHandler.post {
                                                            actionOutput =
                                                                "Gagal: " +
                                                                    e.message
                                                        }
                                                    }
                                                }.start()
                                            }) { Text("Simpan") }
                                        },
                                        dismissButton = {
                                            TextButton(onClick = {
                                                renameFor = null }) {
                                                Text("Batal") }
                                        })
                                }
                                deleteFor?.let { parts ->
                                    AlertDialog(
                                        onDismissRequest = {
                                            deleteFor = null },
                                        title = {
                                            Text("Hapus ${parts[1]}?") },
                                        text = {
                                            Column {
                                                Text("Tindakan ini tidak " +
                                                    "bisa dibatalkan.")
                                                if (filePath.startsWith(
                                                        "/etc")) {
                                                    Spacer(Modifier
                                                        .height(8.dp))
                                                    Text("Area konfigurasi: " +
                                                        "ketik nama berkas " +
                                                        "untuk konfirmasi.",
                                                        color = Color(
                                                            0xFFF79009))
                                                    OutlinedTextField(
                                                        deleteConfirmName,
                                                        {
                                                            deleteConfirmName =
                                                                it },
                                                        label = {
                                                            Text(parts[1]) },
                                                        singleLine = true)
                                                }
                                            }
                                        },
                                        confirmButton = {
                                            Button(enabled =
                                                !filePath.startsWith("/etc") ||
                                                    deleteConfirmName ==
                                                        parts[1],
                                                onClick = {
                                                deleteConfirmName = ""
                                                val target = filePath
                                                    .trimEnd('/') + "/" +
                                                    parts[1]
                                                val isDir = parts[0] == "d"
                                                deleteFor = null
                                                Thread {
                                                    try {
                                                        SftpClient.delete(
                                                            this@MainActivity,
                                                            server, target,
                                                            isDir)
                                                        sendAudit(
                                                            server.name,
                                                            "hapus", target,
                                                            true)
                                                        mainHandler.post {
                                                            openDir(filePath)
                                                        }
                                                    } catch (e: Exception) {
                                                        mainHandler.post {
                                                            actionOutput =
                                                                "Gagal: " +
                                                                    e.message
                                                        }
                                                    }
                                                }.start()
                                            }) { Text("Hapus") }
                                        },
                                        dismissButton = {
                                            TextButton(onClick = {
                                                deleteFor = null }) {
                                                Text("Batal") }
                                        })
                                }
                                chmodFor?.let { parts ->
                                    AlertDialog(
                                        onDismissRequest = {
                                            chmodFor = null },
                                        title = {
                                            Text("Izin ${parts[1]}") },
                                        text = {
                                            OutlinedTextField(chmodText,
                                                { chmodText = it },
                                                label = {
                                                    Text("Oktal, mis. 0644") },
                                                singleLine = true)
                                        },
                                        confirmButton = {
                                            Button(onClick = {
                                                val mode = chmodText.trim()
                                                    .toIntOrNull(8)
                                                val target = filePath
                                                    .trimEnd('/') + "/" +
                                                    parts[1]
                                                chmodFor = null
                                                if (mode != null) Thread {
                                                    try {
                                                        SftpClient.chmod(
                                                            this@MainActivity,
                                                            server, target,
                                                            mode)
                                                        mainHandler.post {
                                                            openDir(filePath)
                                                        }
                                                    } catch (e: Exception) {
                                                        mainHandler.post {
                                                            actionOutput =
                                                                "Gagal: " +
                                                                    e.message
                                                        }
                                                    }
                                                }.start()
                                            }) { Text("Terapkan") }
                                        },
                                        dismissButton = {
                                            TextButton(onClick = {
                                                chmodFor = null }) {
                                                Text("Batal") }
                                        })
                                }
                                val shown = fileList.map {
                                    it.split("\t") }
                                    .filter { it.size >= 2 &&
                                        (showHidden ||
                                            !it[1].startsWith(".")) &&
                                        it[1].contains(fileSearch, true) }
                                    .sortedWith(when (fileSort) {
                                        "Ukuran" -> compareBy(
                                            { it[0] != "d" },
                                            { -(it.getOrNull(2)
                                                ?.toLongOrNull() ?: 0) })
                                        "Tanggal" -> compareBy(
                                            { it[0] != "d" },
                                            { -(it.getOrNull(3)
                                                ?.toLongOrNull() ?: 0) })
                                        else -> compareBy(
                                            { it[0] != "d" },
                                            { it[1].lowercase() })
                                    })
                                if (fileSearch.isNotEmpty()) {
                                    Text("${shown.size} hasil di folder ini",
                                        style = MaterialTheme.typography
                                            .bodySmall,
                                        color = MaterialTheme.colorScheme
                                            .onSurfaceVariant)
                                }
                                if (fileList.isEmpty()) {
                                    Spacer(Modifier.height(24.dp))
                                    Text("Folder kosong atau belum dimuat. " +
                                        "Ketuk tombol muat ulang di atas.",
                                        style = MaterialTheme.typography
                                            .bodyMedium,
                                        color = MaterialTheme.colorScheme
                                            .onSurfaceVariant)
                                }
                                if (selected.isNotEmpty()) {
                                    Row(verticalAlignment =
                                        Alignment.CenterVertically) {
                                        Text("${selected.size} dipilih",
                                            Modifier.weight(1f),
                                            fontWeight = FontWeight.Bold)
                                        TextButton(onClick = {
                                            val targets = selected
                                            selected = emptySet()
                                            Thread {
                                                targets.forEach { name ->
                                                    runCatching {
                                                        SftpClient.delete(
                                                            this@MainActivity,
                                                            server,
                                                            filePath.trimEnd(
                                                                '/') + "/" +
                                                                name, false)
                                                    }
                                                }
                                                mainHandler.post {
                                                    openDir(filePath)
                                                }
                                            }.start()
                                        }) {
                                            Text("Hapus",
                                                color = MaterialTheme
                                                    .colorScheme.error)
                                        }
                                        TextButton(onClick = {
                                            selected = emptySet() }) {
                                            Text("Batal") }
                                    }
                                }
                                if (transferring) {
                                    LinearProgressIndicator(
                                        Modifier.fillMaxWidth())
                                    Text("Mentransfer…",
                                        style = MaterialTheme.typography
                                            .bodySmall,
                                        color = MaterialTheme.colorScheme
                                            .onSurfaceVariant)
                                }
                                if (newFile) {
                                    AlertDialog(
                                        onDismissRequest = {
                                            newFile = false },
                                        title = { Text("Berkas baru") },
                                        text = {
                                            OutlinedTextField(newFileName,
                                                { newFileName = it },
                                                label = {
                                                    Text("Nama berkas") },
                                                singleLine = true)
                                        },
                                        confirmButton = {
                                            Button(onClick = {
                                                val name = newFileName.trim()
                                                newFile = false
                                                if (name.isNotEmpty()) {
                                                    Thread {
                                                        try {
                                                            SftpClient.write(
                                                                this@MainActivity,
                                                                server,
                                                                filePath
                                                                    .trimEnd(
                                                                        '/') +
                                                                    "/" + name,
                                                                ByteArray(0))
                                                            mainHandler.post {
                                                                openDir(
                                                                    filePath)
                                                            }
                                                        } catch (
                                                            e: Exception) {
                                                            mainHandler.post {
                                                                actionOutput =
                                                                    "Gagal: " +
                                                                        e.message
                                                            }
                                                        }
                                                    }.start()
                                                }
                                            }) { Text("Buat") }
                                        },
                                        dismissButton = {
                                            TextButton(onClick = {
                                                newFile = false }) {
                                                Text("Batal") }
                                        })
                                }
                                propsFor?.let { parts ->
                                    AlertDialog(
                                        onDismissRequest = {
                                            propsFor = null },
                                        title = { Text(parts[1]) },
                                        text = {
                                            val size = parts.getOrNull(2)
                                                ?.toLongOrNull() ?: 0
                                            val mtime = parts.getOrNull(3)
                                                ?.toLongOrNull() ?: 0
                                            val perm = parts.getOrNull(4)
                                                ?.toIntOrNull()?.let {
                                                    "0" + Integer
                                                        .toOctalString(
                                                            it and 0x1FF)
                                                        .padStart(3, '0')
                                                } ?: "-"
                                            Text("Jenis: " + (if (
                                                parts[0] == "d") "Folder"
                                            else "Berkas") +
                                                "\nUkuran: " + size +
                                                " byte\nDiubah: " +
                                                if (mtime > 0)
                                                    java.text
                                                        .SimpleDateFormat(
                                                            "dd MMM yyyy HH:mm",
                                                            java.util.Locale(
                                                                "id")).format(
                                                            java.util.Date(
                                                                mtime * 1000))
                                                else "-" +
                                                "\nIzin: " + perm +
                                                "\nPath: " + filePath
                                                    .trimEnd('/') + "/" +
                                                parts[1])
                                        },
                                        confirmButton = {
                                            TextButton(onClick = {
                                                propsFor = null }) {
                                                Text("Tutup") }
                                        })
                                }
                                val shownSorted = if (sortAsc) shown
                                    else shown.reversed()
                                AnimatedContent(targetState = filePath,
                                    transitionSpec = {
                                        (fadeIn() + slideInHorizontally {
                                            it / 4 }) togetherWith
                                            (fadeOut() +
                                                slideOutHorizontally {
                                                    -it / 4 })
                                    }, label = "folder") { _ ->
                                Column {
                                if (gridMode) {
                                    shownSorted.take(100).chunked(3)
                                        .forEach { rowItems ->
                                            Row(Modifier.fillMaxWidth(),
                                                horizontalArrangement =
                                                    Arrangement.spacedBy(
                                                        8.dp)) {
                                                rowItems.forEach { parts ->
                                                    val isDir =
                                                        parts[0] == "d"
                                                    Surface(onClick = {
                                                        val next = filePath
                                                            .trimEnd('/') +
                                                            "/" + parts[1]
                                                        if (isDir) {
                                                            openDir(next)
                                                        } else {
                                                            openFile(next)
                                                        }
                                                    }, shape =
                                                        RoundedCornerShape(
                                                            16.dp),
                                                        color = MaterialTheme
                                                            .colorScheme
                                                            .surfaceVariant,
                                                        modifier = Modifier
                                                            .weight(1f)) {
                                                        Column(Modifier
                                                            .padding(12.dp),
                                                            horizontalAlignment =
                                                                Alignment
                                                                    .CenterHorizontally) {
                                                            Icon(
                                                                painterResource(
                                                                    if (isDir)
                                                                        R.drawable.ic_folder
                                                                    else
                                                                        R.drawable.ic_file),
                                                                null,
                                                                tint = Color
                                                                    .Unspecified,
                                                                modifier =
                                                                    Modifier
                                                                        .size(40.dp))
                                                            Text(parts[1],
                                                                maxLines = 2,
                                                                style =
                                                                    MaterialTheme
                                                                        .typography
                                                                        .bodySmall)
                                                        }
                                                    }
                                                }
                                                repeat(3 - rowItems.size) {
                                                    Spacer(Modifier
                                                        .weight(1f))
                                                }
                                            }
                                            Spacer(Modifier.height(8.dp))
                                        }
                                } else {
                                shownSorted.take(100).forEach { parts ->
                                    val isDir = parts[0] == "d"
                                    val size = parts.getOrNull(2)
                                        ?.toLongOrNull() ?: 0
                                    val mtime = parts.getOrNull(3)
                                        ?.toLongOrNull() ?: 0
                                    val sizeText = when {
                                        isDir -> "Folder"
                                        size >= 1_000_000 ->
                                            String.format(Locale("id"),
                                                "%.1f MB", size / 1e6)
                                        size >= 1_000 ->
                                            String.format(Locale("id"),
                                                "%.1f KB", size / 1e3)
                                        else -> "$size B"
                                    }
                                    val dateText = if (mtime > 86400)
                                        java.text.SimpleDateFormat(
                                            "dd MMM yyyy",
                                            java.util.Locale("id"))
                                            .format(java.util.Date(
                                                mtime * 1000)) else ""
                                    Surface(onClick = {
                                        if (selected.isNotEmpty()) {
                                            selected = if (parts[1] in
                                                selected) selected -
                                                parts[1]
                                            else selected + parts[1]
                                        } else {
                                            val next = filePath
                                                .trimEnd('/') + "/" +
                                                parts[1]
                                            if (isDir) openDir(next)
                                            else openFile(next)
                                        }
                                    }, color = if (parts[1] in selected)
                                        MaterialTheme.colorScheme
                                            .primaryContainer
                                    else Color.Transparent,
                                        modifier = Modifier.fillMaxWidth()
                                            .combinedClickable(
                                                onClick = {},
                                                onLongClick = {
                                                    selected = selected +
                                                        parts[1]
                                                })) {
                                        Row(Modifier.padding(
                                            vertical = 10.dp),
                                            verticalAlignment =
                                                Alignment.CenterVertically) {
                                            Icon(painterResource(
                                                if (isDir)
                                                    R.drawable.ic_folder
                                                else R.drawable.ic_file),
                                                null,
                                                tint = Color.Unspecified,
                                                modifier = Modifier
                                                    .size(34.dp))
                                            Spacer(Modifier.width(14.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(parts[1],
                                                    style = MaterialTheme
                                                        .typography
                                                        .bodyLarge,
                                                    maxLines = 1,
                                                    overflow = androidx
                                                        .compose.ui.text
                                                        .style.TextOverflow
                                                        .Ellipsis)
                                                val perm = parts
                                                    .getOrNull(4)
                                                    ?.toIntOrNull()?.let {
                                                        "0" + Integer
                                                            .toOctalString(
                                                                it and 0x1FF)
                                                            .padStart(3, '0')
                                                    } ?: ""
                                                Text(listOf(sizeText,
                                                    dateText, perm)
                                                    .filter { it.isNotEmpty() }
                                                    .joinToString(" · "),
                                                    style = MaterialTheme
                                                        .typography.bodySmall,
                                                    color = MaterialTheme
                                                        .colorScheme
                                                        .onSurfaceVariant)
                                            }
                                            IconButton(onClick = {
                                                menuFor = parts }) {
                                                Text("⋮", style =
                                                    MaterialTheme.typography
                                                        .titleLarge) }
                                        }
                                    }
                                    HorizontalDivider(
                                        Modifier.padding(start = 48.dp),
                                        color = MaterialTheme.colorScheme
                                            .outlineVariant.copy(
                                                alpha = 0.5f))
                                }
                                }
                                }
                                }
                                }
                                if (detailTab == 0 && live.disks.isNotEmpty()) {
                                    Spacer(Modifier.height(12.dp))
                                    Text("Disk per mount",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold)
                                    live.disks.forEach { (mount, used, total) ->
                                        val pct = if (total > 0)
                                            (used / total * 100).roundToInt() else 0
                                        Text("$mount — " +
                                            String.format(Locale("id"),
                                                "%.1f/%.1f GiB (%d%%)",
                                                used / 1.073741824,
                                                total / 1.073741824, pct),
                                            style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                                if (detailTab == 0 && live.ifaces.isNotEmpty()) {
                                    Spacer(Modifier.height(12.dp))
                                    Text("Jaringan per antarmuka",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold)
                                    live.ifaces.filter { it.second > 0 || it.third > 0 }.forEach { (name, rx, tx) ->
                                        Text("$name — turun " +
                                            "${RealtimeParser.formatBps(rx)} · naik " +
                                            RealtimeParser.formatBps(tx),
                                            style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                                if (detailTab == 0 && live.topProcesses.isNotEmpty()) {
                                    Spacer(Modifier.height(12.dp))
                                    Text("Proses teratas (RAM)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold)
                                    live.topProcesses.forEach { (name, rssMb) ->
                                        Text("$name — ${rssMb.roundToInt()} MB",
                                            style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                }
                if (detailTab == 3) item {
                    val history = historyFor(server.id) + listOfNotNull(m?.healthScore)
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                    ) {
                        Column(Modifier.padding(18.dp)) {
                            Text("Riwayat skor", style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(6.dp))
                            if (history.size >= 2) {
                                Sparkline(history, statusColor(m))
                                Text("${history.size} pemeriksaan terakhir · " +
                                    "terendah ${history.min()} · tertinggi ${history.max()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                Text("Riwayat terkumpul setiap pemeriksaan. " +
                                    "Buka lagi nanti untuk melihat trennya.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                if (detailTab == 3) item {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                    ) {
                        Column(Modifier.padding(vertical = 6.dp)) {
                            InfoRow("Hostname", m.hostname.ifBlank { "-" })
                            InfoRow("Alamat Tailscale", "${server.user}@${server.host}")
                            InfoRow("Load 1 / 5 / 15 menit",
                                "${Insights.formatLoad(m.load1)} / " +
                                    "${Insights.formatLoad(m.load5)} / " +
                                    "${Insights.formatLoad(m.load15)}")
                            InfoRow("Uptime", Insights.formatUptime(m.uptimeSec))
                            InfoRow("Latensi SSH", if (m.latencyMs > 0) "${m.latencyMs} ms" else "— (mode agent)")
                            InfoRow("Terakhir diperiksa",
                                if (m.isSeed) "Data contoh"
                                else SimpleDateFormat("HH:mm:ss", Locale("id"))
                                    .format(Date(m.checkedAtMs)))
                        }
                    }
                }
            }
        }
        }
    }

    @Composable
    private fun InfoRow(label: String, value: String) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f))
            Text(value, style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium)
        }
    }

    @Composable
    private fun Sparkline(points: List<Int>, color: Color) {
        val fill = color.copy(alpha = 0.14f)
        Canvas(Modifier.fillMaxWidth().height(72.dp)) {
            val minV = (points.min() - 5).coerceAtLeast(0).toFloat()
            val maxV = (points.max() + 5).coerceAtMost(100).toFloat()
            val range = (maxV - minV).coerceAtLeast(1f)
            val stepX = size.width / (points.size - 1).coerceAtLeast(1)
            fun y(v: Int) = size.height - (v - minV) / range * size.height
            val line = Path()
            points.forEachIndexed { i, v ->
                val x = i * stepX
                if (i == 0) line.moveTo(x, y(v)) else line.lineTo(x, y(v))
            }
            val area = Path().apply {
                addPath(line)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(area, fill)
            drawPath(line, color, style = Stroke(3f, cap = StrokeCap.Round))
            drawCircle(color, 5f, Offset(size.width, y(points.last())))
        }
    }

    // -----------------------------------------------------------------------
    // Pengaturan: daftar berkelompok, tiap baris membuka sub-layar sendiri.
    // -----------------------------------------------------------------------

    @Composable
    private fun SettingsScreen(onOpen: (SettingsPage) -> Unit) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                SettingsGroup {
                    SettingsRow(
                        icon = R.drawable.ic_server,
                        title = "Kelola Server",
                        subtitle = "${servers.size} server dipantau"
                    ) { onOpen(SettingsPage.SERVERS) }
                    HorizontalDivider(
                        Modifier.padding(start = 72.dp),
                        color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsRow(
                        icon = R.drawable.ic_refresh,
                        title = "Realtime",
                        subtitle = when {
                            realtimeConnected -> "Terhubung · agent push tiap 5 detik"
                            realtimePaired -> "Terdaftar · menyambung ulang…"
                            else -> "Belum terhubung ke backend"
                        }
                    ) { onOpen(SettingsPage.REALTIME) }
                    HorizontalDivider(
                        Modifier.padding(start = 72.dp),
                        color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsRow(
                        icon = R.drawable.ic_copy,
                        title = "Cadangan",
                        subtitle = "Ekspor/impor daftar server"
                    ) { onOpen(SettingsPage.BACKUP) }
                    HorizontalDivider(
                        Modifier.padding(start = 72.dp),
                        color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsRow(
                        icon = R.drawable.ic_info,
                        title = "Cek Website",
                        subtitle = "Pantau website dari luar ala Uptime Kuma"
                    ) { onOpen(SettingsPage.CHECKS) }
                }
            }
            item {
                SettingsGroup {
                    SettingsRow(
                        icon = R.drawable.ic_key,
                        title = "Kunci SSH",
                        subtitle = when {
                            hasRsa -> "RSA aktif · siap untuk semua server"
                            hasLegacy -> "Kunci lama aktif · buat RSA untuk semua server"
                            else -> "Belum dibuat"
                        }
                    ) { onOpen(SettingsPage.KEY) }
                }
            }
            item {
                SettingsGroup {
                    SettingsRow(
                        icon = R.drawable.ic_update,
                        title = "Pembaruan",
                        subtitle = updateInfo?.let { "Versi ${it.versionName} tersedia" }
                            ?: "Versi ${versionName()} terpasang"
                    ) { onOpen(SettingsPage.UPDATE) }
                    HorizontalDivider(
                        Modifier.padding(start = 72.dp),
                        color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsRow(
                        icon = R.drawable.ic_info,
                        title = "Tentang",
                        subtitle = "Siobi Monitor · mrobis Studio"
                    ) { onOpen(SettingsPage.ABOUT) }
                }
            }
        }
    }

    @Composable
    private fun SettingsGroup(content: @Composable () -> Unit) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
            Column(Modifier.padding(vertical = 6.dp)) { content() }
        }
    }

    @Composable
    private fun SettingsRow(
        icon: Int, title: String, subtitle: String, onClick: () -> Unit
    ) {
        ListItem(
            headlineContent = {
                Text(title, style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium)
            },
            supportingContent = {
                Text(subtitle, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            },
            leadingContent = {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(painterResource(icon), null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(20.dp))
                    }
                }
            },
            trailingContent = {
                Icon(painterResource(R.drawable.ic_chevron_right), null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
            },
            colors = ListItemDefaults.colors(
                containerColor = Color.Transparent),
            modifier = Modifier.clickable { onClick() }
        )
    }

    @Composable
    private fun KeyScreen() {
        val scheme = MaterialTheme.colorScheme
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = scheme.surfaceContainerLow)
                ) {
                    Column(Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(painterResource(R.drawable.ic_shield), null,
                                tint = if (hasRsa) scheme.primary else scheme.error,
                                modifier = Modifier.size(26.dp))
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    when {
                                        hasRsa -> "Kunci RSA aktif"
                                        hasLegacy -> "Kunci lama (ECDSA) aktif"
                                        else -> "Belum ada kunci"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold)
                                Text(
                                    when {
                                        hasRsa -> "Diterima semua server, termasuk " +
                                            "router OpenWrt."
                                        hasLegacy -> "OpenWrt menolak kunci ECDSA. " +
                                            "Buat kunci RSA agar semua server bisa dipantau."
                                        else -> "Buat kunci RSA, lalu kirim kunci " +
                                            "publiknya ke BOA untuk dipasang " +
                                            "di server."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = scheme.onSurfaceVariant)
                            }
                        }
                        val pub = publicKey
                        if (pub != null) {
                            Spacer(Modifier.height(16.dp))
                            Text("Sidik jari", style = MaterialTheme.typography.labelLarge,
                                color = scheme.onSurfaceVariant)
                            Text(SshFingerprint.of(pub) ?: "-",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace)
                            Spacer(Modifier.height(12.dp))
                            Text("Kunci publik", style = MaterialTheme.typography.labelLarge,
                                color = scheme.onSurfaceVariant)
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = scheme.surfaceContainerHighest,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(pub,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier.padding(12.dp),
                                    maxLines = 4, overflow = TextOverflow.Ellipsis)
                            }
                            Spacer(Modifier.height(12.dp))
                            FilledTonalButton(
                                onClick = { copyToClipboard("Kunci publik", pub) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(painterResource(R.drawable.ic_copy), null,
                                    Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Salin kunci publik")
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = { generateRsa() },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(painterResource(R.drawable.ic_key), null,
                                Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (hasRsa) "Buat ulang kunci RSA"
                                 else "Buat kunci RSA")
                        }
                        if (hasRsa && hasLegacy) {
                            Spacer(Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = { deleteLegacy() },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(painterResource(R.drawable.ic_delete), null,
                                    Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Hapus kunci lama")
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("Kunci privat dibuat dan disimpan hanya di HP ini, " +
                            "tidak pernah dikirim ke mana pun. Yang dikirim ke BOA " +
                            "hanya kunci publik di atas.",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    @Composable
    private fun UpdateScreen() {
        val scheme = MaterialTheme.colorScheme
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = scheme.surfaceContainerLow)
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = scheme.primaryContainer,
                            modifier = Modifier.size(64.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(painterResource(R.drawable.ic_update), null,
                                    tint = scheme.onPrimaryContainer,
                                    modifier = Modifier.size(30.dp))
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Text("Siobi Monitor ${versionName()}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text(updateStatus, style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant)
                        Spacer(Modifier.height(18.dp))
                        if (updateInfo != null) {
                            Button(
                                onClick = { startUpdate() },
                                enabled = !downloading,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (downloading) {
                                    CircularProgressIndicator(
                                        Modifier.size(18.dp), strokeWidth = 2.dp,
                                        color = scheme.onPrimary)
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text("Perbarui ke versi ${updateInfo!!.versionName}")
                            }
                            Spacer(Modifier.height(8.dp))
                        }
                        OutlinedButton(
                            onClick = { checkUpdate(silent = false) },
                            enabled = !downloading,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Periksa pembaruan") }
                    }
                }
            }
        }
    }

    @Composable
    private fun AboutScreen() {
        val scheme = MaterialTheme.colorScheme
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = scheme.surfaceContainerLow)
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = scheme.primaryContainer,
                            modifier = Modifier.size(72.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(painterResource(R.drawable.ic_server), null,
                                    tint = scheme.onPrimaryContainer,
                                    modifier = Modifier.size(36.dp))
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Text("Siobi Monitor",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold)
                        Text("Versi ${versionName()} · mrobis Studio",
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant)
                        Spacer(Modifier.height(12.dp))
                        Text("Memantau server Bos Obi langsung lewat SSH di " +
                            "jaringan Tailscale. Semua perintah hanya-baca; " +
                            "aplikasi ini tidak mengubah apa pun di server.",
                            style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            item {
                SettingsGroup {
                    servers.forEachIndexed { index, server ->
                        if (index > 0) {
                            HorizontalDivider(
                                Modifier.padding(start = 72.dp),
                                color = scheme.outlineVariant)
                        }
                        ListItem(
                            headlineContent = { Text(server.name) },
                            supportingContent = {
                                Text("${server.user}@${server.host}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant)
                            },
                            leadingContent = { ServerAvatar(server, results[server.id]) },
                            colors = ListItemDefaults.colors(
                                containerColor = Color.Transparent)
                        )
                    }
                }
            }
            item {
                Text("Pastikan Tailscale di HP ini terhubung agar server " +
                    "dapat dijangkau.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant)
            }
        }
    }

    // -----------------------------------------------------------------------
    // Kelola server: daftar tersimpan di HP, bawaan enam server Bos.
    // -----------------------------------------------------------------------

    private fun loadServers(): List<ServerConfig> {
        val raw = getSharedPreferences("servers", Context.MODE_PRIVATE)
            .getString("list", null) ?: return Servers.all
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ServerConfig(
                    o.getString("id"), o.getString("name"), o.optString("role"),
                    o.getString("host"), o.getString("user"), o.getInt("accent")
                )
            }
        } catch (e: Exception) {
            Servers.all
        }
    }

    private fun persistServers() {
        val arr = JSONArray()
        for (server in servers) {
            arr.put(JSONObject()
                .put("id", server.id).put("name", server.name)
                .put("role", server.role).put("host", server.host)
                .put("user", server.user).put("accent", server.accent))
        }
        getSharedPreferences("servers", Context.MODE_PRIVATE).edit()
            .putString("list", arr.toString()).apply()
    }

    private fun saveServer(config: ServerConfig, isNew: Boolean) {
        servers = if (isNew) servers + config
            else servers.map { if (it.id == config.id) config else it }
        persistServers()
        refresh()
    }

    private fun deleteServer(id: String) {
        servers = servers.filter { it.id != id }
        results = results - id
        persistServers()
    }

    @Composable
    private fun ManageServersScreen() {
        var editing by remember { mutableStateOf<ServerConfig?>(null) }
        var adding by remember { mutableStateOf(false) }
        var deleting by remember { mutableStateOf<ServerConfig?>(null) }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Text("Server yang dipantau lewat SSH di jaringan Tailscale. " +
                    "Server baru memakai kunci RSA yang sama; pasang kunci " +
                    "publik dari menu Kunci SSH ke server tersebut.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(servers, key = { it.id }) { server ->
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth().clickable { editing = server }
                ) {
                    Row(
                        Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ServerAvatar(server, results[server.id])
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(server.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold)
                            Text("${server.user}@${server.host}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { editing = server }) {
                            Icon(painterResource(R.drawable.ic_settings),
                                "Ubah ${server.name}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { deleting = server }) {
                            Icon(painterResource(R.drawable.ic_delete),
                                "Hapus ${server.name}",
                                tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
            item {
                Button(onClick = { adding = true },
                    modifier = Modifier.fillMaxWidth()) {
                    Text("Tambah server")
                }
            }
        }

        if (adding || editing != null) {
            ServerFormDialog(
                initial = editing,
                onDismiss = { adding = false; editing = null },
                onSave = { config ->
                    saveServer(config, isNew = adding)
                    adding = false; editing = null
                }
            )
        }

        deleting?.let { server ->
            AlertDialog(
                onDismissRequest = { deleting = null },
                title = { Text("Hapus ${server.name}?") },
                text = { Text("Server ini tidak lagi dipantau. " +
                    "Tidak ada perubahan di servernya.") },
                confirmButton = {
                    TextButton(onClick = {
                        deleteServer(server.id); deleting = null
                    }) { Text("Hapus") }
                },
                dismissButton = {
                    TextButton(onClick = { deleting = null }) { Text("Batal") }
                }
            )
        }
    }

    @Composable
    private fun ServerFormDialog(
        initial: ServerConfig?,
        onDismiss: () -> Unit,
        onSave: (ServerConfig) -> Unit
    ) {
        var name by remember { mutableStateOf(initial?.name ?: "") }
        var role by remember { mutableStateOf(initial?.role ?: "") }
        var host by remember { mutableStateOf(initial?.host ?: "") }
        var user by remember { mutableStateOf(initial?.user ?: "root") }
        val valid = name.isNotBlank() && host.isNotBlank() &&
            !host.contains(" ") && user.isNotBlank() && !user.contains(" ")

        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(if (initial == null) "Tambah server" else "Ubah server") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Nama") },
                        singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(role, { role = it },
                        label = { Text("Peran (boleh kosong)") },
                        singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(host, { host = it },
                        label = { Text("Alamat Tailscale / host") },
                        singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(user, { user = it },
                        label = { Text("User SSH") },
                        singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(
                    enabled = valid,
                    onClick = {
                        val palette = listOf(
                            0xFF5B8DEF, 0xFF9A7BDB, 0xFF3FB68B,
                            0xFFD9A441, 0xFF4AA8C7, 0xFFD97BA6
                        )
                        onSave(ServerConfig(
                            id = initial?.id ?: name.trim().lowercase()
                                .replace(Regex("[^a-z0-9]+"), "-")
                                .trim('-')
                                .ifBlank { "srv-${System.currentTimeMillis()}" },
                            name = name.trim(),
                            role = role.trim(),
                            host = host.trim(),
                            user = user.trim(),
                            accent = initial?.accent
                                ?: palette[servers.size % palette.size].toInt()
                        ))
                    }
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text("Batal") }
            }
        )
    }


    // -----------------------------------------------------------------------
    // Realtime: agent push ke backend, APK menerima via WebSocket.
    // -----------------------------------------------------------------------

    private val backendUrl: String
        get() = getSharedPreferences("realtime", Context.MODE_PRIVATE)
            .getString("backendUrl", "") ?: ""

    private fun startRealtime() {
        val prefs = getSharedPreferences("realtime", Context.MODE_PRIVATE)
        val token = prefs.getString("token", null)
        realtimePaired = token != null
        if (token == null || backendUrl.isBlank()) return
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
                android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 7)
        }
        RealtimeService.start(this)
    }

    private fun pairRealtime() {
        Thread {
            try {
                val conn = (java.net.URL("$backendUrl/api/pair")
                    .openConnection() as java.net.HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 8000
                    readTimeout = 8000
                }
                conn.outputStream.write(
                    """{"device":"${android.os.Build.MODEL}"}""".toByteArray())
                val resp = org.json.JSONObject(
                    conn.inputStream.bufferedReader().readText())
                val pairId = resp.getString("pairId")
                val code = resp.getString("code")
                mainHandler.post { pairingCode = code }
                // Tunggu persetujuan BOA di backend, maks 5 menit.
                repeat(100) {
                    Thread.sleep(3000)
                    val check = (java.net.URL("$backendUrl/api/pair/$pairId")
                        .openConnection() as java.net.HttpURLConnection).apply {
                        connectTimeout = 8000
                        readTimeout = 8000
                    }
                    val status = org.json.JSONObject(
                        check.inputStream.bufferedReader().readText())
                    if (status.optBoolean("approved")) {
                        getSharedPreferences("realtime", Context.MODE_PRIVATE)
                            .edit().putString("token", status.getString("token"))
                            .apply()
                        mainHandler.post {
                            pairingCode = null
                            startRealtime()
                        }
                        return@Thread
                    }
                }
                mainHandler.post { pairingCode = null }
            } catch (e: Exception) {
                mainHandler.post { pairingCode = null }
            }
        }.start()
    }

    private fun unpairRealtime() {
        RealtimeService.stop(this)
        realtimeConnected = false
        realtimePaired = false
        getSharedPreferences("realtime", Context.MODE_PRIVATE)
            .edit().remove("token").apply()
    }

    @Composable
    private fun RealtimeScreen() {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Column(Modifier.padding(18.dp)) {
                        Text(
                            when {
                                realtimeConnected -> "Terhubung realtime"
                                realtimePaired -> "Terdaftar, menyambung ulang…"
                                else -> "Belum terhubung"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(8.dp))
                        Text("Agent di server yang dipasang mengirim " +
                            "metrik ke backend tiap 5 detik. Aplikasi menerima " +
                            "seketika lewat WebSocket di jaringan Tailscale. " +
                            "Server tanpa agent tetap lewat SSH.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        Text("Server LIVE sekarang: " +
                            if (liveExtras.isEmpty()) "belum ada"
                            else liveExtras.keys.joinToString(", "),
                            style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            item {
                var urlInput by remember { mutableStateOf(backendUrl) }
                Column {
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text("Alamat backend (Tailscale)") },
                        placeholder = { Text("http://100.x.x.x:8910") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            getSharedPreferences("realtime", Context.MODE_PRIVATE)
                                .edit().putString("backendUrl", urlInput.trim())
                                .apply()
                            startRealtime()
                        },
                        enabled = urlInput.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Simpan alamat backend") }
                }
            }
            item {
                when {
                    pairingCode != null -> Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Column(Modifier.padding(18.dp)) {
                            Text("Kode pairing: $pairingCode",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            Text("Kirim kode ini ke BOA untuk disetujui di backend. " +
                                "Aplikasi menunggu otomatis.",
                                style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    !realtimePaired -> Button(
                        onClick = { pairRealtime() },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Hubungkan realtime") }
                    else -> OutlinedButton(
                        onClick = { unpairRealtime() },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Putuskan realtime") }
                }
            }
        }
    }


    // -----------------------------------------------------------------------
    // Cadangan daftar server + laporan 24 jam.
    // -----------------------------------------------------------------------

    private fun exportBackupJson(): String {
        val arr = org.json.JSONArray()
        for (server in servers) {
            arr.put(org.json.JSONObject()
                .put("id", server.id).put("name", server.name)
                .put("role", server.role).put("host", server.host)
                .put("user", server.user).put("accent", server.accent))
        }
        return org.json.JSONObject()
            .put("app", "siobi-monitor")
            .put("servers", arr)
            .put("backendUrl", backendUrl)
            .toString(2)
    }

    private fun importBackupJson(text: String): Boolean {
        return try {
            val root = org.json.JSONObject(text)
            val arr = root.getJSONArray("servers")
            val imported = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ServerConfig(o.getString("id"), o.getString("name"),
                    o.optString("role"), o.getString("host"),
                    o.getString("user"), o.optInt("accent", 0xFF5B8DEF.toInt()))
            }
            servers = imported
            persistServers()
            val url = root.optString("backendUrl")
            if (url.isNotBlank()) {
                getSharedPreferences("realtime", Context.MODE_PRIVATE)
                    .edit().putString("backendUrl", url).apply()
            }
            refresh()
            true
        } catch (e: Exception) {
            false
        }
    }

    @Composable
    private fun BackupScreen() {
        var status by remember { mutableStateOf<String?>(null) }
        val exportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts
                .CreateDocument("application/json")
        ) { uri ->
            if (uri != null) {
                try {
                    contentResolver.openOutputStream(uri)?.use {
                        it.write(exportBackupJson().toByteArray())
                    }
                    status = "Cadangan tersimpan: ${servers.size} server."
                } catch (e: Exception) {
                    status = "Gagal menyimpan cadangan."
                }
            }
        }
        val importLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                try {
                    val text = contentResolver.openInputStream(uri)
                        ?.bufferedReader()?.readText() ?: ""
                    status = if (importBackupJson(text))
                        "Impor berhasil: ${servers.size} server dimuat."
                    else "Berkas cadangan tidak dikenali."
                } catch (e: Exception) {
                    status = "Gagal membaca berkas cadangan."
                }
            }
        }
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Column(Modifier.padding(18.dp)) {
                        Text("Cadangan daftar server",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(8.dp))
                        Text("Ekspor menyimpan ${servers.size} server dan alamat " +
                            "backend ke berkas JSON. Kunci SSH privat dan token " +
                            "tidak ikut diekspor. Impor mengganti daftar server " +
                            "saat ini dengan isi berkas.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        status?.let {
                            Spacer(Modifier.height(8.dp))
                            Text(it, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            item {
                Button(
                    onClick = { exportLauncher.launch("siobi-monitor-cadangan.json") },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Ekspor cadangan") }
            }
            item {
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Impor cadangan") }
            }
        }
    }


    private data class WebCheck(
        val id: String, val name: String, val url: String, val up: Boolean,
        val status: Int, val latencyMs: Long, val certDays: Int,
        val cloaked: Boolean = false, val ogTitle: String = ""
    )

    private fun realtimeToken(): String? =
        getSharedPreferences("realtime", Context.MODE_PRIVATE)
            .getString("token", null)

    private fun fetchChecks() {
        val token = realtimeToken() ?: return
        if (backendUrl.isBlank()) return
        Thread {
            try {
                val conn = (java.net.URL("$backendUrl/api/checks?token=$token")
                    .openConnection() as java.net.HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 8000
                }
                val arr = org.json.JSONObject(
                    conn.inputStream.bufferedReader().readText())
                    .getJSONArray("checks")
                val list = (0 until arr.length()).map { i ->
                    val c = arr.getJSONObject(i)
                    WebCheck(c.getString("id"), c.optString("name"),
                        c.optString("url"), c.optBoolean("up"),
                        c.optInt("status"), c.optLong("latencyMs"),
                        c.optInt("certDays", -1),
                        c.optBoolean("cloaked"),
                        c.optString("ogTitle"))
                }
                mainHandler.post { webChecks = list }
            } catch (e: Exception) {
            }
        }.start()
    }

    private fun mutateCheck(method: String, body: String?, id: String?) {
        val token = realtimeToken() ?: return
        Thread {
            try {
                val url = "$backendUrl/api/checks?token=$token" +
                    if (id != null) "&id=$id" else ""
                val conn = (java.net.URL(url)
                    .openConnection() as java.net.HttpURLConnection).apply {
                    requestMethod = method
                    connectTimeout = 8000
                    readTimeout = 8000
                    if (body != null) {
                        doOutput = true
                        setRequestProperty("Content-Type", "application/json")
                        outputStream.write(body.toByteArray())
                    }
                }
                conn.inputStream?.readBytes()
            } catch (e: Exception) {
            }
            Thread.sleep(1500)
            fetchChecks()
        }.start()
    }

    @Composable
    private fun ChecksScreen() {
        LaunchedEffect(Unit) { fetchChecks() }
        var name by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("https://") }
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Text("Backend mengetuk alamat ini tiap menit dari luar, " +
                    "seperti Uptime Kuma. Mati atau hidup lagi memicu notifikasi.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(webChecks, key = { it.id }) { check ->
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme
                            .surfaceContainerLow)
                ) {
                    Row(
                        Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(check.name.ifBlank { check.url },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold)
                            Text(check.url,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant)
                            Text(
                                (if (check.up) "UP ${check.status} · " +
                                    "${check.latencyMs} ms" else "DOWN") +
                                    if (check.certDays >= 0)
                                        " · sertifikat ${check.certDays} hari"
                                    else "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (check.up)
                                    MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.error)
                        }
                        TextButton(onClick = {
                            mutateCheck("DELETE", null, check.id)
                        }) { Text("Hapus") }
                    }
                }
            }
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme
                            .surfaceContainerLow)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Tambah website",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(name, { name = it },
                            label = { Text("Nama") },
                            modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(url, { url = it },
                            label = { Text("Alamat (https://…)") },
                            modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = {
                                val body = org.json.JSONObject()
                                    .put("name", name.trim())
                                    .put("url", url.trim()).toString()
                                mutateCheck("POST", body, null)
                                name = ""
                                url = "https://"
                            },
                            enabled = url.startsWith("http"),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Tambah") }
                    }
                }
            }
        }
    }

    private data class ReportEntry(
        val id: String, val name: String, val online: Boolean,
        val uptimePct: Double, val avgCpu: Double, val maxCpu: Double,
        val avgRam: Double, val maxRam: Double,
        val daily: List<Triple<String, Double, Double>> = emptyList()
    )

    private fun sendAudit(
        server: String, action: String, target: String, success: Boolean
    ) {
        val token = realtimeToken() ?: return
        if (backendUrl.isBlank()) return
        try {
            val conn = (java.net.URL("$backendUrl/api/audit?token=$token")
                .openConnection() as java.net.HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 8000
                setRequestProperty("Content-Type", "application/json")
            }
            val body = org.json.JSONObject()
                .put("device", android.os.Build.MODEL ?: "HP")
                .put("server", server).put("action", action)
                .put("target", target).put("success", success)
            conn.outputStream.write(body.toString().toByteArray())
            conn.inputStream?.readBytes()
        } catch (e: Exception) {
        }
    }

    private var auditLines by mutableStateOf<List<String>>(emptyList())
    private var showAllAudit by mutableStateOf(false)
    private var reportFilter by mutableStateOf("Semua")
    private var deadmanLines by mutableStateOf<List<String>>(emptyList())

    private fun fetchAuditAndDeadmen() {
        val token = realtimeToken() ?: return
        if (backendUrl.isBlank()) return
        Thread {
            try {
                fun get(path: String) = org.json.JSONObject(
                    (java.net.URL("$backendUrl$path" + (if ("?" in path) "&" else "?") + "token=$token")
                        .openConnection() as java.net.HttpURLConnection)
                        .apply { connectTimeout = 8000 }
                        .inputStream.bufferedReader().readText())
                val fmt = java.text.SimpleDateFormat(
                    "dd MMM HH:mm", java.util.Locale("id"))
                val entries = get("/api/audit").getJSONArray("entries")
                val rawAudit = (0 until entries.length()).map { i ->
                    val e = entries.getJSONObject(i)
                    val parts = mutableListOf(
                        fmt.format(java.util.Date(e.optLong("ts") * 1000)),
                        e.optString("action"))
                    if (e.optString("target").isNotBlank())
                        parts += e.optString("target")
                    if (e.optString("server").isNotBlank())
                        parts += "di " + (servers.firstOrNull { srv -> srv.id == e.optString("server") || srv.name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-') == e.optString("server") }?.name ?: e.optString("server").replaceFirstChar { it.uppercase() })
                    if (e.optString("device").isNotBlank())
                        parts += "(${e.optString("device")})"
                    Triple(e.optLong("ts"), e.optString("action"),
                        parts.joinToString(" · ") +
                            if (e.optBoolean("success")) " ✓" else " ✗")
                }
                // Kelompokkan "kembali LIVE" serentak (restart backend)
                val audit = mutableListOf<String>()
                var i = 0
                while (i < rawAudit.size) {
                    val (ts, action, line) = rawAudit[i]
                    if ("kembali LIVE" in action) {
                        var j = i
                        while (j < rawAudit.size &&
                            "kembali LIVE" in rawAudit[j].second &&
                            kotlin.math.abs(rawAudit[j].first - ts) <= 60) j++
                        if (j - i >= 3) {
                            audit += line.substringBefore(" · ") +
                                " · ${j - i} server terhubung kembali ✓"
                            i = j
                            continue
                        }
                    }
                    audit += line
                    i++
                }
                val dead = get("/api/deadmen").getJSONArray("deadmen")
                val now = System.currentTimeMillis() / 1000
                val deadLines = (0 until dead.length()).map { i ->
                    val d = dead.getJSONObject(i)
                    val hours = (now - d.optLong("lastSeen")) / 3600
                    "${d.optString("name")} · laporan terakhir " +
                        if (hours < 1) "baru saja" else "$hours jam lalu" +
                        if (hours > 25) " — TERLAMBAT" else ""
                }
                mainHandler.post {
                    auditLines = audit
                    deadmanLines = deadLines
                }
            } catch (e: Exception) {
            }
        }.start()
    }

    private fun fetchReport() {
        val token = getSharedPreferences("realtime", Context.MODE_PRIVATE)
            .getString("token", null) ?: return
        if (backendUrl.isBlank()) return
        Thread {
            try {
                val conn = (java.net.URL("$backendUrl/api/report?token=$token")
                    .openConnection() as java.net.HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 8000
                }
                val root = org.json.JSONObject(
                    conn.inputStream.bufferedReader().readText())
                val arr = root.getJSONArray("servers")
                val entries = (0 until arr.length()).map { i ->
                    val r = arr.getJSONObject(i)
                    ReportEntry(
                        id = r.getString("id"),
                        name = servers.firstOrNull { srv ->
                            srv.id == r.getString("id") || srv.name.lowercase()
                                .replace(Regex("[^a-z0-9]+"), "-").trim('-') ==
                                r.getString("id")
                        }?.name ?: r.getString("id")
                            .replaceFirstChar { it.uppercase() },
                        online = r.optBoolean("online"),
                        uptimePct = r.optDouble("uptimePct"),
                        daily = run {
                            val out = mutableListOf<Triple<String, Double, Double>>()
                            r.optJSONArray("daily")?.let { arr ->
                                for (i in 0 until arr.length()) {
                                    val d = arr.optJSONObject(i) ?: continue
                                    out += Triple(d.optString("day"),
                                        d.optDouble("avgCpu"),
                                        d.optDouble("uptimeH"))
                                }
                            }
                            out
                        },
                        avgCpu = r.optDouble("avgCpu"),
                        maxCpu = r.optDouble("maxCpu"),
                        avgRam = r.optDouble("avgRam"),
                        maxRam = r.optDouble("maxRam")
                    )
                }.sortedBy { it.name.lowercase() }
                val backup = root.optJSONObject("backup")
                val backupText = if (backup != null &&
                    backup.optLong("lastAt") > 0) {
                    val jam = SimpleDateFormat("dd MMM HH:mm", Locale("id"))
                        .format(Date(backup.optLong("lastAt") * 1000))
                    "Backup backend terakhir $jam · " +
                        "${backup.optInt("count")} arsip · " +
                        String.format(Locale.US, "%.1f MB",
                            backup.optLong("bytes") / 1_000_000.0)
                } else ""
                mainHandler.post { reportData = entries; backupInfo = backupText }
            } catch (e: Exception) {
                // Laporan gagal diambil; halaman menampilkan keadaan terakhir.
            }
        }.start()
    }

    @Composable
    private fun ReportScreen() {
        LaunchedEffect(Unit) { fetchReport(); fetchChecks(); fetchAuditAndDeadmen() }
        val scheme = MaterialTheme.colorScheme
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(
                        androidx.compose.foundation.rememberScrollState())) {
                    listOf("Semua", "Aktivitas", "Keamanan", "Website",
                        "Server").forEach { f ->
                        FilterChip(selected = reportFilter == f,
                            onClick = { reportFilter = f },
                            label = { Text(f) })
                    }
                }
            }
            item {
                Card(
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                ) {
                    Box(
                        Modifier.fillMaxWidth()
                            .background(Brush.linearGradient(
                                listOf(scheme.primaryContainer,
                                    scheme.tertiaryContainer)))
                            .padding(20.dp)
                    ) {
                        Column {
                            Text("24 jam terakhir",
                                style = MaterialTheme.typography.labelLarge,
                                color = scheme.onPrimaryContainer.copy(alpha = 0.8f))
                            val avgUptime = if (reportData.isEmpty()) 0.0
                                else reportData.map { it.uptimePct }.average()
                            Text(
                                if (reportData.isEmpty()) "Menyiapkan laporan…"
                                else String.format(Locale.US,
                                    "Uptime rata-rata %.0f%%", avgUptime),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = scheme.onPrimaryContainer)
                            if (backupInfo.isNotEmpty()) {
                                Text(backupInfo,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onPrimaryContainer
                                        .copy(alpha = 0.85f))
                            }
                            Text("${reportData.count { it.online }} dari " +
                                "${reportData.size} server LIVE sekarang",
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onPrimaryContainer.copy(alpha = 0.85f))
                        }
                    }
                }
            }
            if (reportData.isEmpty()) {
                item {
                    NoticeCard(
                        title = "Laporan belum tersedia",
                        body = "Hubungkan realtime di Pengaturan agar backend " +
                            "mengumpulkan riwayat 24 jam.",
                        actionLabel = null)
                }
            }
            if (deadmanLines.isNotEmpty()) {
                item {
                    Text("Backup / tugas berkala",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold)
                }
                itemsIndexed(deadmanLines, key = { i, _ -> "dm-$i" }) { _, line ->
                    Text(line, style = MaterialTheme.typography.bodyMedium,
                        color = if ("TERLAMBAT" in line) scheme.error
                            else scheme.onSurface)
                }
            }
            if (auditLines.isNotEmpty() && reportFilter in listOf("Semua", "Aktivitas")) {
                item {
                    Text("Catatan aktivitas",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold)
                }
                itemsIndexed(auditLines.take(if (showAllAudit) 20 else 5),
                    key = { i, _ -> "au-$i" }) { _, line ->
                    Text(line, style = MaterialTheme.typography.bodySmall,
                        color = if (line.endsWith("✗")) scheme.error
                            else scheme.onSurfaceVariant,
                        fontWeight = if (line.endsWith("✗"))
                            FontWeight.Bold else FontWeight.Normal)
                }
                if (auditLines.size > 5) {
                    item {
                        TextButton(onClick = { showAllAudit = !showAllAudit }) {
                            Text(if (showAllAudit) "Tampilkan lebih sedikit"
                                else "Lihat semua (${auditLines.size})")
                        }
                    }
                }
            }
            val secured = liveExtras.entries
                .filter { it.value.security != null }
            val certWarnings = webChecks.filter {
                it.certDays in 0..30 }
            if ((secured.isNotEmpty() || certWarnings.isNotEmpty()) && reportFilter in listOf("Semua", "Keamanan")) {
                item {
                    Text("Keamanan",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold)
                }
                items(certWarnings, key = { "cert-" + it.id }) { check ->
                    Text(
                        "Sertifikat ${check.name.ifBlank { check.url }} " +
                            "tinggal ${check.certDays} hari lagi",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = scheme.error)
                }
                items(secured, key = { "sec-" + it.key }) { (id, live) ->
                    val sec = live.security!!
                    val danger = sec.judolHits > 0 || !sec.integrityOk
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (danger)
                                scheme.errorContainer
                            else scheme.surfaceContainerLow)
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text(
                                servers.firstOrNull { it.id == id }?.name
                                    ?: id,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(6.dp))
                            Row(Modifier.fillMaxWidth()) {
                                Column(Modifier.weight(1f)) {
                                    Text(sec.exploitToday.toString(),
                                        style = MaterialTheme.typography
                                            .headlineSmall,
                                        fontWeight = FontWeight.Bold)
                                    Text("Percobaan eksploitasi hari ini",
                                        style = MaterialTheme.typography
                                            .bodySmall,
                                        color = scheme.onSurfaceVariant)
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(sec.bannedIps.toString(),
                                        style = MaterialTheme.typography
                                            .headlineSmall,
                                        fontWeight = FontWeight.Bold)
                                    Text("IP terblokir fail2ban",
                                        style = MaterialTheme.typography
                                            .bodySmall,
                                        color = scheme.onSurfaceVariant)
                                }
                            }
                            if (sec.scannedAt > 0) {
                                val ageH = (System.currentTimeMillis() / 1000 -
                                    sec.scannedAt) / 3600
                                Text(
                                    "Pindaian keamanan terakhir: " +
                                        if (ageH < 1) "baru saja"
                                        else "$ageH jam lalu",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (ageH > 25) scheme.error
                                        else scheme.onSurfaceVariant)
                            }
                            Text(
                                when {
                                    sec.judolHits > 0 ->
                                        "PERINGATAN: ${sec.judolHits} berkas " +
                                            "mengandung kata judol!"
                                    !sec.integrityOk ->
                                        "PERINGATAN: ${sec.changedFiles} " +
                                            "berkas web berubah dari baseline!"
                                    else ->
                                        "Berkas web utuh · tidak ada jejak judol"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (danger)
                                    FontWeight.Bold else FontWeight.Normal,
                                color = if (danger) scheme.error
                                    else scheme.primary)
                        }
                    }
                }
            }
            if (webChecks.isNotEmpty() && reportFilter in listOf("Semua", "Website")) {
                item {
                    Text("Website",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold)
                }
                items(webChecks, key = { "web-" + it.id }) { check ->
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = scheme.surfaceContainerLow)
                    ) {
                        Row(
                            Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier.size(12.dp).background(
                                    if (check.up) scheme.primary
                                    else scheme.error,
                                    RoundedCornerShape(6.dp)))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(check.name.ifBlank { check.url },
                                    style = MaterialTheme.typography
                                        .titleMedium,
                                    fontWeight = FontWeight.SemiBold)
                                Text(check.url,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant)
                                if (check.cloaked) {
                                    Text("PERINGATAN CLOAKING JUDOL: " +
                                        "pratinjau WhatsApp menampilkan \"" +
                                        check.ogTitle + "\"",
                                        style = MaterialTheme.typography
                                            .bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = scheme.error)
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(if (check.up)
                                        "${check.status} · ${check.latencyMs} ms"
                                    else "DOWN",
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (check.up) scheme.primary
                                        else scheme.error)
                                if (check.certDays >= 0) {
                                    Text("TLS ${check.certDays} hari",
                                        style = MaterialTheme.typography
                                            .bodySmall,
                                        color = when {
                                            check.certDays < 7 -> scheme.error
                                            check.certDays < 14 ->
                                                Color(0xFFE0A93E)
                                            else -> scheme.onSurfaceVariant
                                        })
                                }
                            }
                        }
                    }
                }
                item {
                    Text("Server",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold)
                }
            }
            items(if (reportFilter in listOf("Semua", "Server")) reportData else emptyList(), key = { it.id }) { entry ->
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = scheme.surfaceContainerLow)
                ) {
                    Column(Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(entry.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold)
                                Text((if (entry.online) "LIVE" else "OFFLINE") +
                                    " · uptime terpantau 24 jam",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (entry.online) scheme.primary
                                        else scheme.error)
                            }
                            ScoreRing(entry.uptimePct.roundToInt(), 64.dp,
                                when {
                                    entry.uptimePct >= 99 -> scheme.primary
                                    entry.uptimePct >= 95 -> Color(0xFFE0A93E)
                                    else -> scheme.error
                                }, suffix = "%")
                        }
                        Spacer(Modifier.height(14.dp))
                        MetricBar("CPU rata-rata",
                            entry.avgCpu.roundToInt().coerceIn(0, 100),
                            String.format(Locale.US, "maks %.0f%%", entry.maxCpu),
                            maxPct = entry.maxCpu.roundToInt())
                        Spacer(Modifier.height(12.dp))
                        MetricBar("RAM rata-rata",
                            entry.avgRam.roundToInt().coerceIn(0, 100),
                            String.format(Locale.US, "maks %.0f%%", entry.maxRam),
                            baseColor = scheme.tertiary,
                            maxPct = entry.maxRam.roundToInt())
                        if (entry.daily.size >= 2) {
                            Spacer(Modifier.height(12.dp))
                            val avg30 = entry.daily.map { it.second }.average()
                            Text("30 hari terakhir: CPU rata-rata " +
                                "${"%.0f".format(avg30)}% · " +
                                "${entry.daily.size} hari tercatat",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant)
                        }
                        (liveExtras[entry.id] ?: liveExtras.entries.firstOrNull { (k, _) ->
                            servers.firstOrNull { it.id == k }?.name?.lowercase()
                                ?.replace(Regex("[^a-z0-9]+"), "-")?.trim('-') ==
                                entry.id
                        }?.value)?.let { live ->
                            if (live.historyCpu.size >= 2) {
                                Spacer(Modifier.height(14.dp))
                                Text("● CPU   ● RAM   (garis putus-putus 80/90%)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = scheme.onSurfaceVariant)
                                Spacer(Modifier.height(6.dp))
                                val cpuColor = scheme.primary
                                val ramColor = scheme.tertiary
                                var scrub by remember { mutableStateOf<Int?>(null) }
                                scrub?.let { idx ->
                                    val cpu = live.historyCpu
                                        .getOrNull(idx) ?: 0.0
                                    val ram = live.historyRam
                                        .getOrNull(idx) ?: 0.0
                                    Text(String.format(Locale.US,
                                        "Titik %d/%d · CPU %.0f%% · RAM %.0f%%",
                                        idx + 1, live.historyCpu.size,
                                        cpu, ram),
                                        style = MaterialTheme.typography
                                            .labelMedium,
                                        color = scheme.primary)
                                }
                                Canvas(
                                    Modifier.fillMaxWidth().height(80.dp)
                                        .pointerInput(live.historyCpu.size) {
                                            detectDragGestures(
                                                onDragEnd = { scrub = null },
                                                onDragCancel = { scrub = null }
                                            ) { change, _ ->
                                                val fraction = (change.position.x /
                                                    size.width).coerceIn(0f, 1f)
                                                scrub = (fraction *
                                                    (live.historyCpu.size - 1))
                                                    .roundToInt()
                                            }
                                        }
                                ) {
                                    fun line(values: List<Double>, color: Color) {
                                        if (values.size < 2) return
                                        val stepX = size.width / (values.size - 1)
                                        var prev: Offset? = null
                                        values.forEachIndexed { i, v ->
                                            val point = Offset(i * stepX,
                                                size.height * (1f - (v / 100.0)
                                                    .coerceIn(0.0, 1.0).toFloat()))
                                            prev?.let {
                                                drawLine(color, it, point,
                                                    strokeWidth = 3f)
                                            }
                                            prev = point
                                        }
                                    }
                                    listOf(0.8f, 0.9f).forEach { level ->
                                        val y = size.height * (1f - level)
                                        var x = 0f
                                        while (x < size.width) {
                                            drawLine(ramColor.copy(alpha = 0.35f),
                                                Offset(x, y),
                                                Offset(minOf(x + 12f, size.width), y),
                                                strokeWidth = 1.5f)
                                            x += 24f
                                        }
                                    }
                                    line(live.historyRam, ramColor)
                                    line(live.historyCpu, cpuColor)
                                }
                                Row(Modifier.fillMaxWidth()) {
                                    Text("24j lalu",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f))
                                    Text("12j",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.onSurfaceVariant)
                                    Text("Sekarang",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f),
                                        textAlign = androidx.compose.ui.text
                                            .style.TextAlign.End)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun versionName(): String = try {
        packageManager.getPackageInfo(packageName, 0).versionName ?: "-"
    } catch (e: Exception) {
        "-"
    }
}

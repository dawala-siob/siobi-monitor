package id.mrobis.siobimonitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MonitorTest {

    private val linuxOutput = """
        server-uji
        0.52 1.04 1.08 1/537 2950155
        MemTotal:       12211396 kB
        MemAvailable:    9190432 kB
        /dev/sda1       152043520 44040192 108003328  29% /
        2175960.00 8000000.00
        4
    """.trimIndent()

    private val openWrtOutput = """
        router-uji
        0.14 0.10 0.09 1/277 30315
        MemTotal:        1844156 kB
        MemAvailable:     936956 kB
        /dev/mmcblk2p2          983040    605696    294912  67% /
        894240.00 3000000.00
        4
    """.trimIndent()

    @Test
    fun parseLinux() {
        val m = MetricsParser.parse(linuxOutput, latencyMs = 120, checkedAtMs = 1L)
        assertNotNull(m)
        m!!
        assertTrue(m.online)
        assertEquals("server-uji", m.hostname)
        assertEquals(25, m.ramUsedPct)
        assertEquals(29, m.diskUsedPct)
        assertEquals(4, m.cores)
        assertTrue(m.healthScore >= 90)
    }

    @Test
    fun parseOpenWrt() {
        val m = MetricsParser.parse(openWrtOutput, latencyMs = 80, checkedAtMs = 1L)
        assertNotNull(m)
        m!!
        assertEquals(49, m.ramUsedPct)
        assertEquals(67, m.diskUsedPct)
        assertTrue(m.healthScore in 80..100)
    }

    @Test
    fun parseGarbageReturnsNull() {
        assertNull(MetricsParser.parse("halo dunia", 0, 0))
    }

    @Test
    fun offlineScoreIsZero() {
        assertEquals(0, Metrics(online = false).healthScore)
    }

    @Test
    fun fullDiskLowersScore() {
        val m = Metrics(
            online = true,
            ramTotalKb = 100, ramAvailableKb = 50,
            diskTotalKb = 100, diskUsedKb = 95, diskFreeKb = 5,
            load1 = 0.1, cores = 4
        )
        assertTrue(m.healthScore < 70)
        assertEquals("Kritis", m.statusLabel)
    }

    @Test
    fun noBundledServers() {
        assertEquals(0, SeedData.metrics().size)
        assertEquals(0, Servers.all.size)
        assertTrue(Servers.all.none { it.name.contains("Tencent", ignoreCase = true) })
    }

    @Test
    fun fingerprintMatchesSshKeygen() {
        val pub = "ecdsa-sha2-nistp256 AAAAE2VjZHNhLXNoYTItbmlzdHAyNTYAAAAIbmlzdHAyNTYAAABBBHSbDeZzYw3C1BToN/cmTTAGY3ygUHTmHjvaJUGoCeWDb+Rhe7ktIGLs28qfLK49Y2FUKNAcfYwwmV91gHI6zrE= siobi-monitor@hp-bos"
        assertEquals(
            "SHA256:PO7qeIeLpIIPC+APPLSfttoSsVZc0J2UEaifT/3/jzw",
            SshFingerprint.of(pub)
        )
        assertNull(SshFingerprint.of("bukan kunci"))
    }

    @Test
    fun updateInfoParses() {
        val info = UpdateInfo.parse(
            """{"versionCode": 2, "versionName": "1.1.0", "apkUrl": "https://example.com/SiobiMonitor.apk"}"""
        )
        assertNotNull(info)
        assertTrue(info!!.isNewerThan(1))
        assertNull(info.sha256)
    }

    @Test
    fun updateInfoParsesSha256() {
        val sha = "a".repeat(64)
        val info = UpdateInfo.parse(
            "{\"versionCode\": 30, \"versionName\": \"2.15.0\", " +
                "\"apkUrl\": \"https://example.com/SiobiMonitor.apk\", " +
                "\"sha256\": \"$sha\"}"
        )
        assertNotNull(info)
        assertTrue(info!!.sha256 == sha)
    }
}

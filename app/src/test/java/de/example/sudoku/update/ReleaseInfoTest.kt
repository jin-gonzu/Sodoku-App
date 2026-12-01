package de.example.sudoku.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseInfoTest {

    private val sampleJson = """
        {"tag":"v0.5","versionName":"0.5","versionCode":500,
         "sha256":"ABCDEF0123456789","apk":"app-release.apk"}
    """.trimIndent()

    @Test
    fun parse_readsAllFields() {
        val info = ReleaseInfo.parse(sampleJson)
        assertEquals("v0.5", info.tag)
        assertEquals("0.5", info.versionName)
        assertEquals(500L, info.versionCode)
        assertEquals("app-release.apk", info.apkName)
    }

    @Test
    fun parse_normalizesSha256ToLowercase() {
        val info = ReleaseInfo.parse(sampleJson)
        assertEquals("abcdef0123456789", info.sha256)
    }

    @Test
    fun urls_pointAtLatestReleaseDownload() {
        assertEquals(
            "https://github.com/jin-gonzu/Sodoku-App/releases/latest/download/version.json",
            ReleaseInfo.VERSION_JSON_URL
        )
        assertEquals(
            "https://github.com/jin-gonzu/Sodoku-App/releases/latest/download/app-release.apk",
            ReleaseInfo.apkUrl("app-release.apk")
        )
    }

    @Test
    fun isNewer_onlyWhenRemoteVersionCodeIsHigher() {
        assertTrue(ReleaseInfo.isNewer(501, 500))
        assertFalse(ReleaseInfo.isNewer(500, 500))
        assertFalse(ReleaseInfo.isNewer(499, 500))
    }

    @Test
    fun sha256Hex_matchesKnownVector() {
        // Bekannter SHA256-Testvektor für "abc".
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            ReleaseInfo.sha256Hex("abc".toByteArray())
        )
    }
}

package dev.tvhome.remote.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GithubReleaseParserTest {
    @Test
    fun parsesTagAndFirstApkAsset() {
        val json = """
            {
              "tag_name": "v1.1.0",
              "name": "VioTV Remote v1.1.0",
              "assets": [
                {
                  "name": "notes.txt",
                  "browser_download_url": "https://example.test/notes.txt"
                },
                {
                  "name": "viotv-remote-v1.1.0.apk",
                  "browser_download_url": "https://github.com/elicondigital/viotv-remote/releases/download/v1.1.0/viotv-remote-v1.1.0.apk"
                }
              ]
            }
        """.trimIndent()
        val parsed = GithubReleaseParser.parse(json)
        assertNotNull(parsed)
        assertEquals("v1.1.0", parsed!!.tagName)
        assertEquals("1.1.0", parsed.versionName)
        assertEquals(
            "https://github.com/elicondigital/viotv-remote/releases/download/v1.1.0/viotv-remote-v1.1.0.apk",
            parsed.apkDownloadUrl,
        )
    }

    @Test
    fun missingApkAssetYieldsNullUrl() {
        val json = """{"tag_name":"v1.2.0","assets":[{"browser_download_url":"https://example.test/app.zip"}]}"""
        val parsed = GithubReleaseParser.parse(json)
        assertNotNull(parsed)
        assertNull(parsed!!.apkDownloadUrl)
    }

    @Test
    fun invalidJsonReturnsNull() {
        assertNull(GithubReleaseParser.parse("{}"))
        assertNull(GithubReleaseParser.parse("not json"))
    }

    @Test
    fun checkerReportsNewerReleaseOnly() {
        val newer = """
            {"tag_name":"v1.1.0","assets":[{"browser_download_url":"https://example.test/viotv-remote-v1.1.0.apk"}]}
        """.trimIndent()
        val same = """
            {"tag_name":"v1.0.2","assets":[{"browser_download_url":"https://example.test/viotv-remote-v1.0.2.apk"}]}
        """.trimIndent()
        val found = UpdateChecker("1.0.2", fetch = { newer }).check()
        assertNotNull(found)
        assertEquals("1.1.0", found!!.versionName)
        assertTrue(found.apkDownloadUrl.endsWith(".apk"))
        assertNull(UpdateChecker("1.0.2", fetch = { same }).check())
        assertNull(UpdateChecker("1.0.2", fetch = { null }).check())
        assertNull(UpdateChecker("1.0.2", fetch = { throw RuntimeException("offline") }).check())
    }
}

package com.cairn.meshcore

import com.cairn.meshcore.data.update.GitHubUpdater
import com.cairn.meshcore.data.update.UpdateCheckResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class GitHubUpdaterTest {

    @Test
    fun comparesSemanticVersions() {
        assertTrue(GitHubUpdater.isNewerVersion("v0.0.46", "0.0.45"))
        assertTrue(GitHubUpdater.isNewerVersion("v0.1.0", "0.0.99"))
        assertTrue(GitHubUpdater.isNewerVersion("1.0.0", "0.9.9"))
        assertFalse(GitHubUpdater.isNewerVersion("v0.0.45", "0.0.45"))
        assertFalse(GitHubUpdater.isNewerVersion("v0.0.44", "0.0.45"))
    }

    @Test
    fun parsesLatestReleaseWithApkAsset() {
        val sample = """
            {
              "tag_name": "v0.0.46",
              "name": "cairn-android v0.0.46",
              "body": "### Dodano\n- Auto-updater z GitHub.",
              "html_url": "https://github.com/avn3r90/cairn-android/releases/tag/v0.0.46",
              "assets": [
                {
                  "name": "notes.txt",
                  "browser_download_url": "https://example.com/notes.txt",
                  "size": 120
                },
                {
                  "name": "cairn-android-0.0.46.apk",
                  "browser_download_url": "https://github.com/avn3r90/cairn-android/releases/download/v0.0.46/cairn-android-0.0.46.apk",
                  "size": 15000000
                }
              ]
            }
        """.trimIndent()

        val result = GitHubUpdater.parseLatestRelease(sample, "0.0.45")
        assertTrue(result is UpdateCheckResult.Available)
        val release = (result as UpdateCheckResult.Available).release
        assertEquals("v0.0.46", release.tagName)
        assertEquals("cairn-android-0.0.46.apk", release.apkName)
        assertEquals(15_000_000L, release.apkSizeBytes)
    }

    @Test
    fun returnsUpToDateWhenSameVersion() {
        val sample = """
            {
              "tag_name": "v0.0.45",
              "name": "cairn-android v0.0.45",
              "assets": []
            }
        """.trimIndent()

        val result = GitHubUpdater.parseLatestRelease(sample, "0.0.45")
        assertTrue(result is UpdateCheckResult.UpToDate)
    }
}

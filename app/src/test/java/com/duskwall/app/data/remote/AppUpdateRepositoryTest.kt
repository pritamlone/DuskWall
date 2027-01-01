package com.duskwall.app.data.remote

import com.duskwall.app.domain.model.UpdateSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateRepositoryTest {

    @Test
    fun `compareSemanticVersions handles v prefixes and multi-part versions`() {
        assertTrue(AppUpdateRepository.compareSemanticVersions("v2.0.1", "2.0.0") > 0)
        assertTrue(AppUpdateRepository.compareSemanticVersions("v2.0.0", "1.0.0") > 0)
        assertEquals(0, AppUpdateRepository.compareSemanticVersions("v2.0.0", "2.0.0"))
        assertTrue(AppUpdateRepository.compareSemanticVersions("1.9.9", "2.0.0") < 0)
    }

    @Test
    fun `parseGitHubReleases extracts non-draft releases and release APK asset`() {
        val sampleJson = """
            [
              {
                "tag_name": "v2.1.0",
                "name": "DuskWall v2.1.0",
                "body": "- Dedicated Settings tab\n- About & Updates card",
                "draft": false,
                "prerelease": false,
                "published_at": "2026-12-24T12:00:00Z",
                "html_url": "https://github.com/pritamlone/DuskWall/releases/tag/v2.1.0",
                "assets": [
                  {
                    "name": "DuskWall-v2.1.0-release.apk",
                    "size": 4800000,
                    "browser_download_url": "https://github.com/pritamlone/DuskWall/releases/download/v2.1.0/DuskWall-v2.1.0-release.apk"
                  }
                ]
              },
              {
                "tag_name": "v2.0.0",
                "name": "DuskWall v2.0.0",
                "body": "Looping video previews",
                "draft": false,
                "prerelease": false,
                "published_at": "2026-12-16T03:00:00Z",
                "html_url": "https://github.com/pritamlone/DuskWall/releases/tag/v2.0.0",
                "assets": []
              }
            ]
        """.trimIndent()

        val (status, entries) = AppUpdateRepository.parseGitHubReleases(sampleJson, "2.0.0")
        assertEquals(UpdateSource.GITHUB, status.source)
        assertEquals("2.1.0", status.latestVersion)
        assertTrue(status.hasUpdate)
        assertEquals("DuskWall-v2.1.0-release.apk", status.assetName)
        assertEquals(2, entries.size)
        assertTrue(entries[0].isNewerThanInstalled)
        assertTrue(entries[1].isInstalledVersion)
    }

    @Test
    fun `parsePhonePeMarkdown reads live version, date, and Whats New notes`() {
        val sampleMd = """
            # DuskWall
            ## Details
            - Version: 2.0.0
            - Download size: 5 MB
            - Updated: 2026-12-14
            ## Description
            > What's New & Fixed in v2.0.0
            > • Looping Live Card Previews
            > • High-Res Thumbnail Fix
        """.trimIndent()

        val (status, entries) = AppUpdateRepository.parsePhonePeMarkdown(sampleMd, "2.0.0")
        assertEquals("2.0.0", status.latestVersion)
        assertEquals("2026-12-14", status.releaseDate)
        assertFalse(status.hasUpdate)
        assertEquals(1, entries.size)
        assertTrue(entries[0].isInstalledVersion)
        assertTrue(entries[0].changelog.contains("Looping Live Card Previews"))
    }
}

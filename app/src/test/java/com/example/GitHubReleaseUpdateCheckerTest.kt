package com.example

import com.example.util.GitHubReleaseParser
import com.example.util.GitHubUpdateResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubReleaseUpdateCheckerTest {

    @Test
    fun isNewerVersion_comparesSemanticTagsAccurately() {
        assertTrue(GitHubReleaseParser.isNewerVersion("v2.0.0", "1.0"))
        assertTrue(GitHubReleaseParser.isNewerVersion("v2.1.10", "2.1.2"))
        assertTrue(GitHubReleaseParser.isNewerVersion("1.1.0-beta", "1.0.9"))
        assertFalse(GitHubReleaseParser.isNewerVersion("v1.0.0", "1.0"))
        assertFalse(GitHubReleaseParser.isNewerVersion("v1.0", "1.2.0"))
        assertFalse(GitHubReleaseParser.isNewerVersion("invalid-tag", "1.0"))
    }

    @Test
    fun parseLatestRelease_prefersApkAssetUrlOverHtmlUrl() {
        val sampleJson = """
            {
              "tag_name": "v2.1.0",
              "name": "NEXORA v2.1.0 — Local Music & Polish",
              "body": "- Added offline local music player\n- Refined UI alignment",
              "draft": false,
              "html_url": "https://github.com/abishekoffical3-droid/NEXORA/releases/tag/v2.1.0",
              "assets": [
                {
                  "name": "checksums.txt",
                  "browser_download_url": "https://github.com/abishekoffical3-droid/NEXORA/releases/download/v2.1.0/checksums.txt"
                },
                {
                  "name": "nexora-v2.1.0-release.apk",
                  "browser_download_url": "https://github.com/abishekoffical3-droid/NEXORA/releases/download/v2.1.0/nexora-v2.1.0-release.apk"
                }
              ]
            }
        """.trimIndent()

        val result = GitHubReleaseParser.parseLatestRelease(sampleJson, "1.0")
        assertTrue(result is GitHubUpdateResult.UpdateAvailable)
        val available = result as GitHubUpdateResult.UpdateAvailable
        assertEquals("v2.1.0", available.latestVersion)
        assertEquals("NEXORA v2.1.0 — Local Music & Polish", available.releaseTitle)
        assertTrue(available.isDirectApkAsset)
        assertEquals(
            "https://github.com/abishekoffical3-droid/NEXORA/releases/download/v2.1.0/nexora-v2.1.0-release.apk",
            available.downloadUrl
        )
    }

    @Test
    fun parseLatestRelease_returnsUpToDateWhenVersionMatchesOrLower() {
        val sampleJson = """
            {
              "tag_name": "v1.0.0",
              "name": "NEXORA v1.0.0",
              "draft": false,
              "html_url": "https://github.com/abishekoffical3-droid/NEXORA/releases/tag/v1.0.0",
              "assets": []
            }
        """.trimIndent()

        val result = GitHubReleaseParser.parseLatestRelease(sampleJson, "1.0")
        assertTrue(result is GitHubUpdateResult.UpToDate)
    }

    @Test
    fun parseLatestRelease_ignoresDraftReleases() {
        val draftJson = """
            {
              "tag_name": "v9.9.9",
              "draft": true,
              "html_url": "https://github.com/abishekoffical3-droid/NEXORA/releases/tag/v9.9.9"
            }
        """.trimIndent()

        val result = GitHubReleaseParser.parseLatestRelease(draftJson, "1.0")
        assertEquals(GitHubUpdateResult.NoReleasePublished, result)
    }
}

package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.Keep
import com.example.BuildConfig
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

@Keep
@JsonClass(generateAdapter = true)
data class GitHubReleaseAssetDto(
    val name: String = "",
    @param:Json(name = "browser_download_url") val browserDownloadUrl: String = ""
)

@Keep
@JsonClass(generateAdapter = true)
data class GitHubReleaseDto(
    @param:Json(name = "tag_name") val tagName: String = "",
    val name: String? = null,
    val body: String? = null,
    val draft: Boolean = false,
    @param:Json(name = "html_url") val htmlUrl: String = "",
    val assets: List<GitHubReleaseAssetDto> = emptyList()
)

sealed class GitHubUpdateResult {
    data class UpdateAvailable(
        val latestVersion: String,
        val releaseTitle: String,
        val releaseNotes: String,
        val downloadUrl: String,
        val isDirectApkAsset: Boolean
    ) : GitHubUpdateResult()

    data class UpToDate(val latestVersion: String) : GitHubUpdateResult()
    data object NoReleasePublished : GitHubUpdateResult()
    data class Error(val message: String) : GitHubUpdateResult()
}

/**
 * Pure JVM helper for semantic version comparison and GitHub Releases JSON parsing.
 */
object GitHubReleaseParser {

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    private val releaseAdapter by lazy {
        moshi.adapter(GitHubReleaseDto::class.java)
    }

    fun normalizeVersionSegments(rawVersion: String): List<Int> {
        val cleaned = rawVersion.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
            .trim()
        if (cleaned.isBlank()) return emptyList()
        return cleaned.split('.')
            .mapNotNull { part -> part.filter { it.isDigit() }.toIntOrNull() }
    }

    fun isNewerVersion(remoteTag: String, currentVersionName: String): Boolean {
        val remote = normalizeVersionSegments(remoteTag)
        val current = normalizeVersionSegments(currentVersionName)
        if (remote.isEmpty() || current.isEmpty()) return false

        val maxLen = maxOf(remote.size, current.size)
        for (i in 0 until maxLen) {
            val r = remote.getOrElse(i) { 0 }
            val c = current.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }

    fun parseLatestRelease(
        jsonBody: String,
        currentVersionName: String
    ): GitHubUpdateResult {
        return try {
            val dto = releaseAdapter.fromJson(jsonBody) ?: return GitHubUpdateResult.NoReleasePublished
            if (dto.draft) {
                return GitHubUpdateResult.NoReleasePublished
            }

            val tagName = dto.tagName.trim()
            if (tagName.isBlank()) {
                return GitHubUpdateResult.NoReleasePublished
            }

            val releaseName = dto.name?.takeIf { it.isNotBlank() } ?: tagName
            val notes = dto.body?.trim()?.takeIf { it.isNotBlank() }
                ?: "New features, UI refinements, and performance improvements."
            val htmlUrl = dto.htmlUrl.ifBlank {
                "https://github.com/abishekoffical3-droid/NEXORA/releases/latest"
            }

            val apkAssetUrl = dto.assets.firstOrNull { asset ->
                asset.name.endsWith(".apk", ignoreCase = true) &&
                    asset.browserDownloadUrl.startsWith("https://")
            }?.browserDownloadUrl

            if (isNewerVersion(tagName, currentVersionName)) {
                GitHubUpdateResult.UpdateAvailable(
                    latestVersion = tagName,
                    releaseTitle = releaseName,
                    releaseNotes = notes,
                    downloadUrl = apkAssetUrl ?: htmlUrl,
                    isDirectApkAsset = apkAssetUrl != null
                )
            } else {
                GitHubUpdateResult.UpToDate(latestVersion = tagName)
            }
        } catch (e: Exception) {
            GitHubUpdateResult.Error("Could not parse release info: ${e.localizedMessage ?: "Invalid response"}")
        }
    }
}

/**
 * Checks GitHub Releases API for abishekoffical3-droid/NEXORA in the background.
 * Opens the direct APK release asset or release page via Android's standard Intent.ACTION_VIEW
 * so no restricted REQUEST_INSTALL_PACKAGES permission or dynamic code execution is needed.
 */
class GitHubReleaseUpdateChecker(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    suspend fun checkLatestRelease(
        currentVersionName: String = BuildConfig.VERSION_NAME
    ): GitHubUpdateResult = withContext(ioDispatcher) {
        val request = Request.Builder()
            .url(LATEST_RELEASE_API_URL)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "NEXORA-Android/${BuildConfig.VERSION_NAME}")
            .get()
            .build()

        try {
            client.newCall(request).execute().use { response ->
                when {
                    response.code == 404 -> GitHubUpdateResult.NoReleasePublished
                    !response.isSuccessful -> GitHubUpdateResult.Error(
                        "Update server returned HTTP ${response.code}"
                    )
                    else -> {
                        val body = response.body?.string().orEmpty()
                        if (body.isBlank()) {
                            GitHubUpdateResult.NoReleasePublished
                        } else {
                            GitHubReleaseParser.parseLatestRelease(body, currentVersionName)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            GitHubUpdateResult.Error("Check your internet connection (${e.localizedMessage ?: "offline"})")
        }
    }

    companion object {
        const val REPO_OWNER = "abishekoffical3-droid"
        const val REPO_NAME = "NEXORA"
        const val LATEST_RELEASE_API_URL =
            "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"
        const val RELEASES_FALLBACK_URL =
            "https://github.com/$REPO_OWNER/$REPO_NAME/releases/latest"

        fun openDownloadUrl(context: Context, url: String) {
            val safeUrl = if (url.startsWith("https://")) url else RELEASES_FALLBACK_URL
            try {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            } catch (_: Exception) {
            }
        }
    }
}

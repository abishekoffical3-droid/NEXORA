package com.example.util

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import com.google.android.play.core.review.ReviewManagerFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

sealed class UpdateCheckState {
    data object Idle : UpdateCheckState()
    data object Checking : UpdateCheckState()
    data class Available(val availableVersionCode: Int, val appUpdateInfo: AppUpdateInfo) : UpdateCheckState()
    data class GitHubUpdateAvailable(
        val versionTag: String,
        val releaseTitle: String,
        val releaseNotes: String,
        val downloadUrl: String,
        val isDirectApkAsset: Boolean
    ) : UpdateCheckState()
    data object DownloadedReadyToRestart : UpdateCheckState()
    data object UpToDate : UpdateCheckState()
    data class GitHubUpToDate(val currentVersion: String) : UpdateCheckState()
    data class UnavailableOrSideloaded(val note: String) : UpdateCheckState()
}

class PlayStoreIntegrationManager(context: Context) {

    private val appContext = context.applicationContext
    private val appUpdateManager: AppUpdateManager by lazy {
        AppUpdateManagerFactory.create(appContext)
    }
    private val prefs = appContext.getSharedPreferences("nexora_play_core", Context.MODE_PRIVATE)

    private var activeInstallListener: InstallStateUpdatedListener? = null

    fun checkForUpdate(onResult: (UpdateCheckState) -> Unit) {
        onResult(UpdateCheckState.Checking)
        try {
            appUpdateManager.appUpdateInfo
                .addOnSuccessListener { info ->
                    when {
                        info.installStatus() == InstallStatus.DOWNLOADED -> {
                            onResult(UpdateCheckState.DownloadedReadyToRestart)
                        }
                        info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
                            info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) -> {
                            onResult(UpdateCheckState.Available(info.availableVersionCode(), info))
                        }
                        else -> {
                            onResult(UpdateCheckState.UpToDate)
                        }
                    }
                }
                .addOnFailureListener { err ->
                    Log.i(TAG, "Play In-App Update check unavailable (sideload/debug): ${err.message}")
                    onResult(
                        UpdateCheckState.UnavailableOrSideloaded(
                            "Play Store update service active only for Play Store builds."
                        )
                    )
                }
        } catch (e: Throwable) {
            onResult(
                UpdateCheckState.UnavailableOrSideloaded(
                    "Play Store update check unavailable: ${e.localizedMessage ?: "Sideload build"}"
                )
            )
        }
    }

    fun checkForPlayOrGitHubUpdate(
        scope: CoroutineScope,
        githubChecker: GitHubReleaseUpdateChecker = GitHubReleaseUpdateChecker(),
        onResult: (UpdateCheckState) -> Unit
    ) {
        checkForUpdate { playResult ->
            when (playResult) {
                is UpdateCheckState.UnavailableOrSideloaded,
                UpdateCheckState.UpToDate -> {
                    scope.launch {
                        onResult(UpdateCheckState.Checking)
                        when (val gh = githubChecker.checkLatestRelease()) {
                            is GitHubUpdateResult.UpdateAvailable -> onResult(
                                UpdateCheckState.GitHubUpdateAvailable(
                                    versionTag = gh.latestVersion,
                                    releaseTitle = gh.releaseTitle,
                                    releaseNotes = gh.releaseNotes,
                                    downloadUrl = gh.downloadUrl,
                                    isDirectApkAsset = gh.isDirectApkAsset
                                )
                            )
                            is GitHubUpdateResult.UpToDate -> onResult(
                                UpdateCheckState.GitHubUpToDate(gh.latestVersion)
                            )
                            GitHubUpdateResult.NoReleasePublished -> onResult(
                                UpdateCheckState.UnavailableOrSideloaded(
                                    "Running latest build (no newer GitHub release yet)"
                                )
                            )
                            is GitHubUpdateResult.Error -> onResult(
                                UpdateCheckState.UnavailableOrSideloaded(gh.message)
                            )
                        }
                    }
                }
                else -> onResult(playResult)
            }
        }
    }

    fun startFlexibleUpdate(
        activity: Activity,
        launcher: ActivityResultLauncher<IntentSenderRequest>,
        appUpdateInfo: AppUpdateInfo,
        onDownloaded: () -> Unit
    ) {
        unregisterListener()
        val listener = InstallStateUpdatedListener { state ->
            if (state.installStatus() == InstallStatus.DOWNLOADED) {
                onDownloaded()
            }
        }
        activeInstallListener = listener
        appUpdateManager.registerListener(listener)

        try {
            appUpdateManager.startUpdateFlowForResult(
                appUpdateInfo,
                launcher,
                AppUpdateOptions.newBuilder(AppUpdateType.FLEXIBLE).build()
            )
        } catch (e: Exception) {
            Log.w(TAG, "startUpdateFlowForResult failed", e)
            unregisterListener()
        }
    }

    fun completeUpdate() {
        try {
            appUpdateManager.completeUpdate()
        } catch (e: Exception) {
            Log.w(TAG, "completeUpdate failed", e)
        }
    }

    fun unregisterListener() {
        activeInstallListener?.let {
            runCatching { appUpdateManager.unregisterListener(it) }
        }
        activeInstallListener = null
    }

    /**
     * Triggers Google Play In-App Review flow automatically once per 30 days
     * after reaching a 3-day or higher streak milestone.
     */
    fun requestInAppReviewIfEligible(activity: Activity, currentStreak: Int) {
        if (currentStreak < 3) return
        val lastPromptMs = prefs.getLong("last_review_prompt_ms", 0L)
        val thirtyDaysMs = 30L * 24L * 60L * 60L * 1000L
        if (System.currentTimeMillis() - lastPromptMs < thirtyDaysMs) return

        launchInAppReview(activity, openPlayFallbackOnError = false) { prompted ->
            if (prompted) {
                prefs.edit().putLong("last_review_prompt_ms", System.currentTimeMillis()).apply()
            }
        }
    }

    fun launchInAppReview(
        activity: Activity,
        openPlayFallbackOnError: Boolean = true,
        onFinished: (Boolean) -> Unit = {}
    ) {
        try {
            val manager = ReviewManagerFactory.create(appContext)
            manager.requestReviewFlow()
                .addOnCompleteListener { request ->
                    if (request.isSuccessful) {
                        val reviewInfo = request.result
                        manager.launchReviewFlow(activity, reviewInfo)
                            .addOnCompleteListener {
                                prefs.edit().putLong("last_review_prompt_ms", System.currentTimeMillis()).apply()
                                onFinished(true)
                            }
                    } else {
                        if (openPlayFallbackOnError) openPlayStorePage(activity)
                        onFinished(false)
                    }
                }
        } catch (e: Throwable) {
            Log.w(TAG, "In-App Review failed", e)
            if (openPlayFallbackOnError) openPlayStorePage(activity)
            onFinished(false)
        }
    }

    fun openPlayStorePage(context: Context) {
        try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${context.packageName}")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        } catch (_: Exception) {
            try {
                context.startActivity(
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://play.google.com/store/apps/details?id=${context.packageName}")
                    ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                )
            } catch (_: Exception) {}
        }
    }

    companion object {
        private const val TAG = "PlayStoreManager"
    }
}

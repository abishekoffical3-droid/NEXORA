package com.example.util

import android.content.Context
import androidx.annotation.Keep
import com.example.BuildConfig
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

@Keep
@IgnoreExtraProperties
data class AppBroadcastUpdate(
    val versionTag: String = "",
    val title: String = "",
    val message: String = "",
    val downloadUrl: String = "",
    val broadcastNonce: String = "",
    val senderEmail: String = "",
    val updatedAt: Timestamp? = null
)

class AppUpdateBroadcastManager(
    context: Context,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.applicationContext.getString(R.string.firestore_database_id)
    )
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isVerifiedBroadcastAdmin(): Boolean {
        val user = Firebase.auth.currentUser ?: return false
        return user.isEmailVerified && user.email.equals(ADMIN_BROADCAST_EMAIL, ignoreCase = true)
    }

    fun observeLatestBroadcast(): Flow<AppBroadcastUpdate?> = flow {
        if (Firebase.auth.currentUser == null) {
            emit(null)
            return@flow
        }
        val docRef = db.collection(COLLECTION_APP_CONFIG).document(DOC_LATEST_RELEASE)
        emitAll(
            docRef.snapshots()
                .map { snapshot -> parseBroadcast(snapshot) }
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(null)
                }
        )
    }

    fun shouldTriggerForDevice(
        update: AppBroadcastUpdate,
        currentVersionName: String = BuildConfig.VERSION_NAME
    ): Boolean {
        if (update.broadcastNonce.isBlank() || update.downloadUrl.isBlank()) return false
        val alreadySeen = prefs.getString(KEY_LAST_SEEN_NONCE, null) == update.broadcastNonce
        if (alreadySeen) return false

        val isNotice = update.versionTag.equals("NOTICE", ignoreCase = true)
        return isNotice || GitHubReleaseParser.isNewerVersion(update.versionTag, currentVersionName)
    }

    fun markBroadcastSeen(broadcastNonce: String) {
        if (broadcastNonce.isNotBlank()) {
            prefs.edit().putString(KEY_LAST_SEEN_NONCE, broadcastNonce).apply()
        }
    }

    suspend fun publishBroadcast(
        versionTag: String,
        title: String,
        message: String,
        downloadUrl: String
    ): Result<String> {
        val user = Firebase.auth.currentUser
        if (user == null || !user.isEmailVerified || !user.email.equals(ADMIN_BROADCAST_EMAIL, ignoreCase = true)) {
            return Result.failure(IllegalAccessException("Signed-in verified owner account required."))
        }

        val cleanTag = versionTag.trim().take(32)
        val cleanTitle = title.trim().take(120)
        val cleanMessage = message.trim().take(1000)
        val cleanUrl = downloadUrl.trim().take(512)

        if (cleanTag.isEmpty() || cleanTitle.isEmpty() || cleanMessage.isEmpty()) {
            return Result.failure(IllegalArgumentException("Version, title, and message are required."))
        }
        if (!cleanUrl.startsWith("https://")) {
            return Result.failure(IllegalArgumentException("Download link must start with https://"))
        }

        val nonce = "bc_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        val payload = hashMapOf<String, Any>(
            "versionTag" to cleanTag,
            "title" to cleanTitle,
            "message" to cleanMessage,
            "downloadUrl" to cleanUrl,
            "broadcastNonce" to nonce,
            "senderEmail" to (user.email ?: ADMIN_BROADCAST_EMAIL),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        return try {
            db.collection(COLLECTION_APP_CONFIG)
                .document(DOC_LATEST_RELEASE)
                .set(payload)
                .await()
            Result.success(nonce)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$COLLECTION_APP_CONFIG/$DOC_LATEST_RELEASE")
            Result.failure(e)
        }
    }

    private fun parseBroadcast(snapshot: DocumentSnapshot): AppBroadcastUpdate? {
        if (!snapshot.exists()) return null
        val versionTag = snapshot.getString("versionTag")?.trim().orEmpty()
        val title = snapshot.getString("title")?.trim().orEmpty()
        val message = snapshot.getString("message")?.trim().orEmpty()
        val downloadUrl = snapshot.getString("downloadUrl")?.trim().orEmpty()
        val nonce = snapshot.getString("broadcastNonce")?.trim().orEmpty()
        if (versionTag.isBlank() || title.isBlank() || downloadUrl.isBlank() || nonce.isBlank()) {
            return null
        }
        return AppBroadcastUpdate(
            versionTag = versionTag,
            title = title,
            message = message,
            downloadUrl = downloadUrl,
            broadcastNonce = nonce,
            senderEmail = snapshot.getString("senderEmail").orEmpty(),
            updatedAt = snapshot.getTimestamp("updatedAt")
        )
    }

    companion object {
        const val ADMIN_BROADCAST_EMAIL = "rebatibhusal3@gmail.com"
        const val COLLECTION_APP_CONFIG = "appConfig"
        const val DOC_LATEST_RELEASE = "latestRelease"
        private const val PREFS_NAME = "nexora_broadcast_prefs"
        private const val KEY_LAST_SEEN_NONCE = "last_seen_broadcast_nonce"
    }
}

package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.example.R
import com.example.data.model.PostComment
import com.example.data.model.ProfileViewEntry
import com.example.data.model.PublicUserProfile
import com.example.data.model.SocialMediaType
import com.example.data.model.SocialPost
import com.example.data.model.StoryItem
import com.example.util.OperationType
import com.example.util.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

class SocialFeedRepository(
    val db: FirebaseFirestore,
    private val storage: FirebaseStorage = FirebaseStorage.getInstance()
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        storage = FirebaseStorage.getInstance()
    )

    private val auth = Firebase.auth

    private fun requireUid(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in before accessing NEXORA Reels & Social.")

    // -------------------------------------------------------------
    // USERNAME + CREATOR PROFILE SETUP & BANNER / SOCIAL LINKS
    // -------------------------------------------------------------

    suspend fun claimUsernameAndSetupProfile(
        displayName: String,
        rawUsername: String,
        phoneNumber: String,
        email: String,
        appLockHash: String,
        photoUrl: String,
        bio: String
    ): Result<PublicUserProfile> {
        return try {
            val uid = requireUid()
            val normalizedHandle = normalizeUsername(rawUsername)
            if (normalizedHandle.isNotBlank()) {
                val usernameRef = db.collection("usernames").document(normalizedHandle)
                val existing = usernameRef.get().await()
                if (existing.exists() && existing.getString("userId") != uid) {
                    return Result.failure(IllegalArgumentException("@$normalizedHandle is already taken. Try another username."))
                }
                if (!existing.exists()) {
                    usernameRef.set(
                        mapOf(
                            "username" to normalizedHandle,
                            "userId" to uid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            val existingPublic = db.collection("publicProfiles").document(uid).get().await()
            val currentFollowers = (existingPublic.get("followersCount") as? Number)?.toInt() ?: 0
            val currentFollowing = (existingPublic.get("followingCount") as? Number)?.toInt() ?: 0
            val currentLikes = (existingPublic.get("totalLikesReceived") as? Number)?.toInt() ?: 0
            val promoted = currentFollowers >= 100

            val userUpdates = mutableMapOf<String, Any>(
                "userId" to uid,
                "displayName" to displayName.ifBlank { "Achiever" }.take(100),
                "email" to email,
                "level" to "Beginner",
                "xp" to 0,
                "streak" to 1,
                "bestStreak" to 1,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (normalizedHandle.isNotBlank()) userUpdates["username"] = normalizedHandle
            if (phoneNumber.isNotBlank()) userUpdates["phoneNumber"] = phoneNumber.take(30)
            if (appLockHash.isNotBlank()) userUpdates["appLockHash"] = appLockHash.take(128)
            if (photoUrl.isNotBlank()) userUpdates["photoUrl"] = photoUrl.take(2048)
            if (bio.isNotBlank()) userUpdates["bio"] = bio.take(300)

            val userSnap = db.collection("users").document(uid).get().await()
            if (!userSnap.exists()) {
                userUpdates["createdAt"] = FieldValue.serverTimestamp()
                db.collection("users").document(uid).set(userUpdates).await()
            } else {
                // Keep existing xp/streak/level intact on partial update
                userUpdates.remove("level")
                userUpdates.remove("xp")
                userUpdates.remove("streak")
                userUpdates.remove("bestStreak")
                db.collection("users").document(uid).set(userUpdates, SetOptions.merge()).await()
            }

            val publicPayload = mutableMapOf<String, Any>(
                "userId" to uid,
                "displayName" to displayName.ifBlank { "Achiever" }.take(100),
                "followersCount" to currentFollowers,
                "followingCount" to currentFollowing,
                "totalLikesReceived" to currentLikes,
                "promotedCreator" to promoted,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (normalizedHandle.isNotBlank()) publicPayload["username"] = normalizedHandle
            if (photoUrl.isNotBlank()) publicPayload["photoUrl"] = photoUrl.take(2048)
            if (bio.isNotBlank()) publicPayload["bio"] = bio.take(300)
            if (!existingPublic.exists()) {
                publicPayload["createdAt"] = FieldValue.serverTimestamp()
                db.collection("publicProfiles").document(uid).set(publicPayload).await()
            } else {
                db.collection("publicProfiles").document(uid).set(publicPayload, SetOptions.merge()).await()
            }

            val resultSnap = db.collection("publicProfiles").document(uid).get().await()
            val profile = resultSnap.toObject(PublicUserProfile::class.java)
                ?: PublicUserProfile(
                    id = uid,
                    userId = uid,
                    username = normalizedHandle,
                    displayName = displayName.ifBlank { "Achiever" },
                    photoUrl = photoUrl,
                    bio = bio,
                    followersCount = currentFollowers,
                    followingCount = currentFollowing,
                    totalLikesReceived = currentLikes,
                    promotedCreator = promoted
                )
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "publicProfiles")
            Result.failure(e)
        }
    }

    suspend fun ensurePublicProfileExists(
        displayName: String,
        level: String = "Beginner",
        xp: Int = 0,
        streak: Int = 0
    ): Result<PublicUserProfile> {
        return try {
            val uid = requireUid()
            val docRef = db.collection("publicProfiles").document(uid)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val parsed = snap.toObject(PublicUserProfile::class.java)
                if (parsed != null) return Result.success(parsed)
            }
            val safeName = displayName.ifBlank { auth.currentUser?.displayName ?: "Creator" }.take(100)
            val autoHandle = "nx_${uid.take(6).lowercase()}"
            val payload = mapOf(
                "userId" to uid,
                "username" to autoHandle,
                "displayName" to safeName,
                "level" to level,
                "xp" to xp.coerceAtLeast(0),
                "streak" to streak.coerceAtLeast(0),
                "followersCount" to 0,
                "followingCount" to 0,
                "totalLikesReceived" to 0,
                "promotedCreator" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload, SetOptions.merge()).await()
            Result.success(
                PublicUserProfile(
                    id = uid,
                    userId = uid,
                    username = autoHandle,
                    displayName = safeName,
                    level = level,
                    xp = xp,
                    streak = streak
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "publicProfiles")
            Result.failure(e)
        }
    }

    fun observePublicProfile(userId: String): Flow<PublicUserProfile?> = flow {
        requireUid()
        if (userId.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "publicProfiles/$userId"
        emitAll(
            db.collection("publicProfiles").document(userId)
                .snapshots(com.google.firebase.firestore.MetadataChanges.INCLUDE)
                .map { snap -> snap.toObject(PublicUserProfile::class.java) }
                .catch { e ->
                    if (e is Exception) handleFirestoreError(e, OperationType.GET, path)
                    throw e
                }
        )
    }

    fun observePromotedCreators(): Flow<List<PublicUserProfile>> = flow {
        requireUid()
        val path = "publicProfiles"
        emitAll(
            db.collection(path)
                .whereEqualTo("promotedCreator", true)
                .orderBy("followersCount", Query.Direction.DESCENDING)
                .limit(20)
                .snapshots()
                .map { snap -> snap.documents.mapNotNull { it.toObject(PublicUserProfile::class.java) } }
                .catch { e ->
                    if (e is Exception) handleFirestoreError(e, OperationType.LIST, path)
                    throw e
                }
        )
    }

    suspend fun updateUserPasscodeHash(passcodeHash: String): Result<Unit> {
        return try {
            val uid = requireUid()
            if (passcodeHash.isBlank()) return Result.failure(IllegalArgumentException("Empty passcode hash"))
            db.collection("users").document(uid).set(
                mapOf(
                    "appLockHash" to passcodeHash.take(128),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Customizes user profile while strictly enforcing:
     * - 21-day cooldown between @username changes
     * - 7-day cooldown between displayName (nickname) changes
     */
    suspend fun customizeProfileWithCooldowns(
        newDisplayName: String?,
        newRawUsername: String?,
        bio: String? = null,
        photoUrl: String? = null,
        bannerUrl: String? = null,
        bannerMediaType: String? = null,
        profileAccentTheme: String? = null,
        socialLinks: Map<String, String>? = null
    ): Result<PublicUserProfile> {
        return try {
            val uid = requireUid()
            val nowMs = System.currentTimeMillis()
            val publicRef = db.collection("publicProfiles").document(uid)
            val snap = publicRef.get().await()
            val currentProfile = snap.toObject(PublicUserProfile::class.java)
                ?: ensurePublicProfileExists(auth.currentUser?.displayName ?: "Creator").getOrThrow()

            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val userUpdates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )

            // 1. Check 7-day nickname (displayName) cooldown
            val cleanName = newDisplayName?.trim()?.take(100)
            if (!cleanName.isNullOrBlank() && cleanName != currentProfile.displayName) {
                val lastNickMs = currentProfile.nicknameLastChangedAtMs
                if (lastNickMs > 0L) {
                    val elapsed = nowMs - lastNickMs
                    if (elapsed < NICKNAME_COOLDOWN_MS) {
                        val remainDays = ((NICKNAME_COOLDOWN_MS - elapsed) / DAY_MS) + 1
                        return Result.failure(
                            IllegalStateException("Nickname (Display Name) can be changed every 7 days ($remainDays days left).")
                        )
                    }
                }
                updates["displayName"] = cleanName
                updates["nicknameLastChangedAtMs"] = nowMs
                userUpdates["displayName"] = cleanName
                userUpdates["nicknameLastChangedAtMs"] = nowMs
            }

            // 2. Check 21-day @username cooldown + uniqueness reservation
            val cleanHandle = newRawUsername?.let { normalizeUsername(it) }
            if (!cleanHandle.isNullOrBlank() && cleanHandle != currentProfile.username) {
                if (cleanHandle.length < 3) {
                    return Result.failure(IllegalArgumentException("Username must be at least 3 characters."))
                }
                val lastUserMs = currentProfile.usernameLastChangedAtMs
                if (lastUserMs > 0L) {
                    val elapsed = nowMs - lastUserMs
                    if (elapsed < USERNAME_COOLDOWN_MS) {
                        val remainDays = ((USERNAME_COOLDOWN_MS - elapsed) / DAY_MS) + 1
                        return Result.failure(
                            IllegalStateException("@username can be changed every 21 days ($remainDays days left).")
                        )
                    }
                }
                val newHandleRef = db.collection("usernames").document(cleanHandle)
                val handleSnap = newHandleRef.get().await()
                if (handleSnap.exists() && handleSnap.getString("userId") != uid) {
                    return Result.failure(IllegalArgumentException("@$cleanHandle is already taken. Try another handle."))
                }
                newHandleRef.set(
                    mapOf(
                        "username" to cleanHandle,
                        "userId" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                if (currentProfile.username.isNotBlank() && currentProfile.username != cleanHandle) {
                    runCatching { db.collection("usernames").document(currentProfile.username).delete().await() }
                }
                updates["username"] = cleanHandle
                updates["usernameLastChangedAtMs"] = nowMs
                userUpdates["username"] = cleanHandle
                userUpdates["usernameLastChangedAtMs"] = nowMs
            }

            if (bio != null) {
                val safeBio = bio.trim().take(300)
                updates["bio"] = safeBio
                userUpdates["bio"] = safeBio
            }
            if (photoUrl != null) {
                val safePhoto = photoUrl.take(2048)
                updates["photoUrl"] = safePhoto
                userUpdates["photoUrl"] = safePhoto
            }
            if (bannerUrl != null) {
                val safeBanner = bannerUrl.take(2048)
                updates["bannerUrl"] = safeBanner
                userUpdates["bannerUrl"] = safeBanner
            }
            if (bannerMediaType != null) {
                updates["bannerMediaType"] = bannerMediaType
                userUpdates["bannerMediaType"] = bannerMediaType
            }
            if (profileAccentTheme != null) {
                val safeTheme = profileAccentTheme.take(30)
                updates["profileAccentTheme"] = safeTheme
                userUpdates["profileAccentTheme"] = safeTheme
            }
            if (socialLinks != null) {
                val cleanLinks = socialLinks.filterValues { it.isNotBlank() }.mapValues { it.value.trim().take(300) }
                updates["socialLinks"] = cleanLinks
                userUpdates["socialLinks"] = cleanLinks
            }

            publicRef.set(updates, SetOptions.merge()).await()
            db.collection("users").document(uid).set(userUpdates, SetOptions.merge()).await()
            val refreshed = publicRef.get().await().toObject(PublicUserProfile::class.java) ?: currentProfile
            Result.success(refreshed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "publicProfiles")
            Result.failure(e)
        }
    }

    suspend fun updateCreatorBannerAndLinks(
        bio: String? = null,
        photoUrl: String? = null,
        bannerUrl: String? = null,
        bannerMediaType: String? = null,
        socialLinks: Map<String, String>? = null
    ): Result<Unit> {
        return try {
            val uid = requireUid()
            ensurePublicProfileExists(auth.currentUser?.displayName ?: "Creator")
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (bio != null) updates["bio"] = bio.take(300)
            if (photoUrl != null) updates["photoUrl"] = photoUrl.take(2048)
            if (bannerUrl != null) updates["bannerUrl"] = bannerUrl.take(2048)
            if (bannerMediaType != null) updates["bannerMediaType"] = bannerMediaType
            if (socialLinks != null) {
                updates["socialLinks"] = socialLinks
                    .filterValues { it.isNotBlank() }
                    .mapValues { it.value.trim().take(300) }
            }
            db.collection("publicProfiles").document(uid).update(updates).await()
            db.collection("users").document(uid).set(updates, SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "publicProfiles")
            Result.failure(e)
        }
    }

    suspend fun searchProfilesByUsername(rawQuery: String): Result<List<PublicUserProfile>> {
        return try {
            requireUid()
            val clean = normalizeUsername(rawQuery)
            if (clean.isBlank()) {
                val top = db.collection("publicProfiles")
                    .orderBy("followersCount", Query.Direction.DESCENDING)
                    .limit(20)
                    .get()
                    .await()
                return Result.success(top.documents.mapNotNull { it.toObject(PublicUserProfile::class.java) })
            }

            // 1. Exact username reservation direct match
            val exactList = mutableListOf<PublicUserProfile>()
            runCatching {
                val unameDoc = db.collection("usernames").document(clean).get().await()
                val targetUid = unameDoc.getString("userId")
                if (!targetUid.isNullOrBlank()) {
                    db.collection("publicProfiles").document(targetUid)
                        .get().await().toObject(PublicUserProfile::class.java)?.let { exactList.add(it) }
                }
            }

            // 2. Prefix + substring search across publicProfiles
            val prefixSnap = db.collection("publicProfiles")
                .whereGreaterThanOrEqualTo("username", clean)
                .whereLessThanOrEqualTo("username", "$clean\uf8ff")
                .limit(25)
                .get()
                .await()
            val combined = LinkedHashMap<String, PublicUserProfile>()
            exactList.forEach { p -> combined[p.userId.ifBlank { p.id }] = p }
            prefixSnap.documents.mapNotNull { it.toObject(PublicUserProfile::class.java) }
                .forEach { p -> combined[p.userId.ifBlank { p.id }] = p }

            if (combined.size < 8) {
                val recentSnap = db.collection("publicProfiles").limit(60).get().await()
                recentSnap.documents.mapNotNull { it.toObject(PublicUserProfile::class.java) }
                    .filter {
                        it.username.contains(clean, ignoreCase = true) ||
                            it.displayName.contains(rawQuery.trim(), ignoreCase = true)
                    }
                    .forEach { p -> combined[p.userId.ifBlank { p.id }] = p }
            }

            Result.success(combined.values.toList())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Records a TikTok-style profile visit on another user's public profile.
     * Ensures `profileViewsCount` is incremented once per unique visitor while refreshing visit timestamp.
     */
    suspend fun recordProfileView(targetUserId: String, myProfile: PublicUserProfile?) {
        val viewerUid = auth.currentUser?.uid ?: return
        if (targetUserId.isBlank() || targetUserId == viewerUid) return
        runCatching {
            val ensuredViewer = myProfile ?: ensurePublicProfileExists(auth.currentUser?.displayName ?: "Creator").getOrNull()
            val targetRef = db.collection("publicProfiles").document(targetUserId)
            val viewRef = targetRef.collection("profileViews").document(viewerUid)
            val nowMs = System.currentTimeMillis()
            val entryPayload = mutableMapOf<String, Any>(
                "viewerId" to viewerUid,
                "viewerName" to (ensuredViewer?.displayName?.ifBlank { "NEXORA User" } ?: "NEXORA User").take(100),
                "viewerUsername" to ensuredViewer?.username.orEmpty().take(30),
                "viewerPhotoUrl" to ensuredViewer?.photoUrl.orEmpty().take(2048),
                "viewedAtMs" to nowMs,
                "viewedAt" to FieldValue.serverTimestamp()
            )
            db.runTransaction { tx ->
                val targetSnap = tx.get(targetRef)
                val viewSnap = tx.get(viewRef)
                tx.set(viewRef, entryPayload)
                if (!viewSnap.exists() && targetSnap.exists()) {
                    val cur = (targetSnap.get("profileViewsCount") as? Number)?.toInt() ?: 0
                    tx.update(targetRef, mapOf("profileViewsCount" to cur + 1, "updatedAt" to FieldValue.serverTimestamp()))
                }
            }.await()
        }
    }

    fun observeProfileViews(myUid: String): Flow<List<ProfileViewEntry>> = flow {
        requireUid()
        if (myUid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "publicProfiles/$myUid/profileViews"
        emitAll(
            db.collection("publicProfiles").document(myUid).collection("profileViews")
                .orderBy("viewedAtMs", Query.Direction.DESCENDING)
                .limit(60)
                .snapshots()
                .map { snap -> snap.documents.mapNotNull { it.toObject(ProfileViewEntry::class.java) } }
                .catch { e ->
                    if (e is Exception) handleFirestoreError(e, OperationType.LIST, path)
                    emit(emptyList())
                }
        )
    }

    suspend fun clearProfileViews(myUid: String): Result<Unit> {
        return try {
            val uid = requireUid()
            if (uid != myUid) return Result.failure(SecurityException("Owner only"))
            val snap = db.collection("publicProfiles").document(uid).collection("profileViews").get().await()
            for (doc in snap.documents) {
                doc.reference.delete().await()
            }
            db.collection("publicProfiles").document(uid).update("profileViewsCount", 0).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchMyBookmarkedPosts(recentPool: List<SocialPost>): List<SocialPost> {
        val uid = auth.currentUser?.uid ?: return emptyList()
        return recentPool.filter { post ->
            runCatching {
                db.collection("reels").document(post.id).collection("bookmarks").document(uid).get().await().exists()
            }.getOrDefault(false)
        }
    }

    suspend fun fetchMyLikedPosts(recentPool: List<SocialPost>): List<SocialPost> {
        val uid = auth.currentUser?.uid ?: return emptyList()
        return recentPool.filter { post ->
            runCatching {
                db.collection("reels").document(post.id).collection("likes").document(uid).get().await().exists()
            }.getOrDefault(false)
        }
    }

    // -------------------------------------------------------------
    // HYBRID CLOUD MEDIA UPLOAD (FIREBASE STORAGE + FREE FIRESTORE FALLBACK)
    // -------------------------------------------------------------

    suspend fun uploadCompressedImage(
        context: Context,
        imageUri: Uri? = null,
        localFile: File? = null,
        folder: String = "reels"
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val uid = requireUid()
            val bytes = when {
                localFile != null && localFile.exists() -> compressFileBytes(localFile)
                imageUri != null -> compressUriBytes(context, imageUri)
                else -> return@withContext Result.failure(IllegalArgumentException("No image provided"))
            }

            // Try Firebase Cloud Storage first; if unprovisioned / Blaze-locked, save seamlessly to Firestore
            val storageResult = runCatching {
                val fileId = UUID.randomUUID().toString()
                val ref = storage.reference.child("users/$uid/$folder/$fileId.jpg")
                ref.putBytes(bytes).await()
                ref.downloadUrl.await().toString()
            }
            if (storageResult.isSuccess) {
                return@withContext Result.success(storageResult.getOrThrow())
            }

            val nxUrl = uploadBytesToFirestoreAsset(
                uid = uid,
                bytes = bytes,
                mimeType = "image/jpeg",
                scheme = "nxmedia"
            )
            cacheResolvedBytes(context, nxUrl, bytes)
            Result.success(nxUrl)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Failed to upload photo", e))
        }
    }

    suspend fun uploadVideoFile(
        context: Context,
        videoUri: Uri? = null,
        localFile: File? = null,
        folder: String = "reels"
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val uid = requireUid()
            val fileId = UUID.randomUUID().toString()

            val storageResult = runCatching {
                val ref = storage.reference.child("users/$uid/$folder/$fileId.mp4")
                when {
                    localFile != null && localFile.exists() -> {
                        if (localFile.length() > 48L * 1024L * 1024L) {
                            throw IllegalArgumentException("Video exceeds 48 MB. Please trim it slightly shorter.")
                        }
                        ref.putFile(Uri.fromFile(localFile)).await()
                    }
                    videoUri != null -> {
                        ref.putFile(videoUri).await()
                    }
                    else -> throw IllegalArgumentException("No video provided")
                }
                ref.downloadUrl.await().toString()
            }
            if (storageResult.isSuccess) {
                return@withContext Result.success(storageResult.getOrThrow())
            }

            val bytes = when {
                localFile != null && localFile.exists() -> localFile.readBytes()
                videoUri != null -> context.contentResolver.openInputStream(videoUri)?.use { it.readBytes() }
                    ?: return@withContext Result.failure(IllegalArgumentException("Cannot read selected video"))
                else -> return@withContext Result.failure(IllegalArgumentException("No video provided"))
            }

            if (bytes.size > MAX_FIRESTORE_ASSET_BYTES) {
                return@withContext Result.failure(
                    IllegalArgumentException(
                        "Video is ${(bytes.size / (1024f * 1024f)).let { "%.1f".format(it) }} MB. Trim it shorter (<= 9 MB) in the Video Editor to upload free!"
                    )
                )
            }

            val nxUrl = uploadBytesToFirestoreAsset(
                uid = uid,
                bytes = bytes,
                mimeType = "video/mp4",
                scheme = "nxvideo"
            )
            cacheResolvedBytes(context, nxUrl, bytes)
            Result.success(nxUrl)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Failed to upload video", e))
        }
    }

    private suspend fun uploadBytesToFirestoreAsset(
        uid: String,
        bytes: ByteArray,
        mimeType: String,
        scheme: String
    ): String {
        val assetId = "ast_${UUID.randomUUID().toString().replace("-", "").take(18)}"
        val chunkSize = 420_000
        val chunks = mutableListOf<String>()
        var offset = 0
        while (offset < bytes.size) {
            val end = minOf(offset + chunkSize, bytes.size)
            val slice = bytes.copyOfRange(offset, end)
            chunks.add(Base64.encodeToString(slice, Base64.NO_WRAP))
            offset = end
        }
        if (chunks.isEmpty()) {
            throw IllegalStateException("Media file is empty")
        }
        if (chunks.size > 24) {
            throw IllegalArgumentException("Media too large. Trim video slightly shorter.")
        }

        val assetRef = db.collection("mediaAssets").document(assetId)
        assetRef.set(
            mapOf(
                "ownerId" to uid,
                "mimeType" to mimeType,
                "totalChunks" to chunks.size,
                "totalBytes" to bytes.size,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()

        chunks.forEachIndexed { idx, encoded ->
            assetRef.collection("chunks").document(idx.toString()).set(
                mapOf(
                    "ownerId" to uid,
                    "index" to idx,
                    "data" to encoded
                )
            ).await()
        }
        return "$scheme://$assetId"
    }

    private fun compressFileBytes(file: File): ByteArray {
        val decoded = BitmapFactory.decodeFile(file.absolutePath)
            ?: return file.readBytes()
        return downscaleAndEncodeJpeg(decoded)
    }

    private fun compressUriBytes(context: Context, uri: Uri): ByteArray {
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Cannot open selected image")
        val decoded = stream.use { BitmapFactory.decodeStream(it) }
            ?: throw IllegalStateException("Unsupported image format")
        return downscaleAndEncodeJpeg(decoded)
    }

    private fun downscaleAndEncodeJpeg(bitmap: Bitmap): ByteArray {
        val maxSide = 960f
        val scale = minOf(maxSide / bitmap.width.toFloat(), maxSide / bitmap.height.toFloat(), 1f)
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else bitmap
        var quality = 80
        var outBytes: ByteArray
        do {
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            outBytes = out.toByteArray()
            quality -= 12
        } while (outBytes.size > 680_000 && quality >= 35)
        return outBytes
    }

    // -------------------------------------------------------------
    // REELS FEED, POSTS, LIKES, COMMENTS, REPLIES, BOOKMARKS, SHARES
    // -------------------------------------------------------------

    fun observeReelsFeed(pageSize: Long = 20L): Flow<List<SocialPost>> = flow {
        requireUid()
        val path = "reels"
        emitAll(
            db.collection(path)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(pageSize)
                .snapshots(com.google.firebase.firestore.MetadataChanges.INCLUDE)
                .map { snap -> snap.documents.mapNotNull { it.toObject(SocialPost::class.java) } }
                .catch { e ->
                    if (e is Exception) handleFirestoreError(e, OperationType.LIST, path)
                    throw e
                }
        )
    }

    suspend fun loadMoreReelsAfter(lastDoc: DocumentSnapshot?, pageSize: Long = 15L): Result<List<SocialPost>> {
        return try {
            requireUid()
            var query: Query = db.collection("reels")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(pageSize)
            if (lastDoc != null) {
                query = query.startAfter(lastDoc)
            }
            val snap = query.get().await()
            Result.success(snap.documents.mapNotNull { it.toObject(SocialPost::class.java) })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observePostsByAuthor(authorId: String): Flow<List<SocialPost>> = flow {
        requireUid()
        if (authorId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "reels"
        emitAll(
            db.collection(path)
                .whereEqualTo("authorId", authorId)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(40)
                .snapshots()
                .map { snap -> snap.documents.mapNotNull { it.toObject(SocialPost::class.java) } }
                .catch { e ->
                    if (e is Exception) handleFirestoreError(e, OperationType.LIST, path)
                    throw e
                }
        )
    }

    suspend fun createSocialPost(
        mediaType: SocialMediaType,
        mediaUrl: String,
        caption: String,
        authorProfile: PublicUserProfile?,
        textBgTheme: String = "aurora",
        musicTag: String = "",
        musicTitle: String = "",
        musicArtist: String = "",
        musicPreviewUrl: String = "",
        musicArtworkUrl: String = "",
        activityBadge: String = ""
    ): Result<String> {
        return try {
            val uid = requireUid()
            val ensuredProfile = authorProfile ?: ensurePublicProfileExists(
                auth.currentUser?.displayName ?: "Creator"
            ).getOrNull()

            val postId = "post_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val effectiveMusicTag = musicTag.ifBlank {
                if (musicTitle.isNotBlank()) {
                    if (musicArtist.isNotBlank()) "$musicTitle — $musicArtist" else musicTitle
                } else ""
            }
            val payload = mutableMapOf<String, Any>(
                "authorId" to uid,
                "authorName" to (ensuredProfile?.displayName?.ifBlank { "Creator" } ?: "Creator").take(100),
                "authorPromoted" to ((ensuredProfile?.followersCount ?: 0) >= 100),
                "mediaType" to mediaType.raw,
                "caption" to caption.trim().take(1000),
                "likesCount" to 0,
                "commentsCount" to 0,
                "sharesCount" to 0,
                "viewsCount" to 0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!ensuredProfile?.username.isNullOrBlank()) {
                payload["authorUsername"] = ensuredProfile!!.username.take(30)
            }
            if (!ensuredProfile?.photoUrl.isNullOrBlank()) {
                payload["authorPhotoUrl"] = ensuredProfile!!.photoUrl.take(2048)
            }
            if (mediaUrl.isNotBlank()) {
                payload["mediaUrl"] = mediaUrl.take(2048)
            }
            if (textBgTheme.isNotBlank()) {
                payload["textBgTheme"] = textBgTheme.take(40)
            }
            if (effectiveMusicTag.isNotBlank()) {
                payload["musicTag"] = effectiveMusicTag.take(120)
            }
            if (musicTitle.isNotBlank()) {
                payload["musicTitle"] = musicTitle.take(120)
            }
            if (musicArtist.isNotBlank()) {
                payload["musicArtist"] = musicArtist.take(120)
            }
            if (musicPreviewUrl.isNotBlank()) {
                payload["musicPreviewUrl"] = musicPreviewUrl.take(1024)
            }
            if (musicArtworkUrl.isNotBlank()) {
                payload["musicArtworkUrl"] = musicArtworkUrl.take(1024)
            }
            if (activityBadge.isNotBlank()) {
                payload["activityBadge"] = activityBadge.take(120)
            }

            db.collection("reels").document(postId).set(payload).await()
            Result.success(postId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "reels")
            Result.failure(e)
        }
    }

    /**
     * TikTok-style strict 1-view-per-user dedup:
     * Viewing the same Reel/Post multiple times only increments viewsCount on the user's FIRST view.
     */
    suspend fun recordUniquePostView(postId: String) {
        val uid = auth.currentUser?.uid ?: return
        if (postId.isBlank()) return
        runCatching {
            val postRef = db.collection("reels").document(postId)
            val viewRef = postRef.collection("views").document(uid)
            db.runTransaction { tx ->
                val viewSnap = tx.get(viewRef)
                if (!viewSnap.exists()) {
                    val postSnap = tx.get(postRef)
                    if (postSnap.exists()) {
                        val curViews = (postSnap.get("viewsCount") as? Number)?.toInt() ?: 0
                        tx.set(viewRef, mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp()))
                        tx.update(postRef, mapOf("viewsCount" to curViews + 1, "updatedAt" to FieldValue.serverTimestamp()))
                    }
                }
            }.await()
        }
    }

    // -------------------------------------------------------------
    // 24-HOUR STORIES WITH ONLINE MUSIC & UNIQUE VIEW COUNTER
    // -------------------------------------------------------------

    fun observeActiveStories(): Flow<List<StoryItem>> = flow {
        requireUid()
        val nowMs = System.currentTimeMillis()
        emitAll(
            db.collection("stories")
                .whereGreaterThan("expiresAtMs", nowMs)
                .orderBy("expiresAtMs", Query.Direction.ASCENDING)
                .limit(40)
                .snapshots()
                .map { snap ->
                    val cur = System.currentTimeMillis()
                    snap.documents.mapNotNull { it.toObject(StoryItem::class.java) }
                        .filter { it.expiresAtMs > cur }
                        .sortedByDescending { it.createdAtMs }
                }
                .catch {
                    emit(emptyList())
                }
        )
    }

    suspend fun publishStory(
        mediaType: SocialMediaType,
        mediaUrl: String,
        caption: String,
        authorProfile: PublicUserProfile?,
        textBgTheme: String = "aurora",
        musicTitle: String = "",
        musicArtist: String = "",
        musicPreviewUrl: String = "",
        musicArtworkUrl: String = ""
    ): Result<String> {
        return try {
            val uid = requireUid()
            val ensured = authorProfile ?: ensurePublicProfileExists(auth.currentUser?.displayName ?: "Creator").getOrNull()
            val storyId = "st_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val nowMs = System.currentTimeMillis()
            val expiresMs = nowMs + DAY_MS

            val payload = mutableMapOf<String, Any>(
                "authorId" to uid,
                "authorName" to (ensured?.displayName?.ifBlank { "Creator" } ?: "Creator").take(100),
                "authorUsername" to ensured?.username.orEmpty().take(30),
                "authorPhotoUrl" to ensured?.photoUrl.orEmpty().take(2048),
                "mediaType" to mediaType.raw,
                "mediaUrl" to mediaUrl.take(2048),
                "caption" to caption.trim().take(400),
                "textBgTheme" to textBgTheme.take(40),
                "musicTitle" to musicTitle.take(120),
                "musicArtist" to musicArtist.take(120),
                "musicPreviewUrl" to musicPreviewUrl.take(1024),
                "musicArtworkUrl" to musicArtworkUrl.take(1024),
                "viewsCount" to 0,
                "createdAtMs" to nowMs,
                "expiresAtMs" to expiresMs,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("stories").document(storyId).set(payload).await()
            Result.success(storyId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "stories")
            Result.failure(e)
        }
    }

    suspend fun recordUniqueStoryView(storyId: String) {
        val uid = auth.currentUser?.uid ?: return
        if (storyId.isBlank()) return
        runCatching {
            val storyRef = db.collection("stories").document(storyId)
            val viewRef = storyRef.collection("views").document(uid)
            db.runTransaction { tx ->
                val viewSnap = tx.get(viewRef)
                if (!viewSnap.exists()) {
                    val storySnap = tx.get(storyRef)
                    if (storySnap.exists()) {
                        val curViews = (storySnap.get("viewsCount") as? Number)?.toInt() ?: 0
                        tx.set(viewRef, mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp()))
                        tx.update(storyRef, mapOf("viewsCount" to curViews + 1))
                    }
                }
            }.await()
        }
    }

    suspend fun deleteStory(storyId: String): Result<Unit> {
        return try {
            requireUid()
            db.collection("stories").document(storyId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteSocialPost(postId: String): Result<Unit> {
        return try {
            requireUid()
            db.collection("reels").document(postId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "reels/$postId")
            Result.failure(e)
        }
    }

    suspend fun isPostLikedByMe(postId: String): Boolean {
        val uid = auth.currentUser?.uid ?: return false
        return try {
            db.collection("reels").document(postId).collection("likes").document(uid).get().await().exists()
        } catch (_: Exception) {
            false
        }
    }

    suspend fun isPostBookmarkedByMe(postId: String): Boolean {
        val uid = auth.currentUser?.uid ?: return false
        return try {
            db.collection("reels").document(postId).collection("bookmarks").document(uid).get().await().exists()
        } catch (_: Exception) {
            false
        }
    }

    suspend fun toggleLikePost(post: SocialPost): Result<Boolean> {
        return try {
            val uid = requireUid()
            val postRef = db.collection("reels").document(post.id)
            val likeRef = postRef.collection("likes").document(uid)
            val likeSnap = likeRef.get().await()
            val nowLiked: Boolean
            if (likeSnap.exists()) {
                likeRef.delete().await()
                postRef.update(
                    mapOf(
                        "likesCount" to FieldValue.increment(-1),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                if (post.authorId.isNotBlank()) {
                    runCatching {
                        db.collection("publicProfiles").document(post.authorId).update(
                            mapOf(
                                "totalLikesReceived" to FieldValue.increment(-1),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
                nowLiked = false
            } else {
                likeRef.set(
                    mapOf(
                        "userId" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                postRef.update(
                    mapOf(
                        "likesCount" to FieldValue.increment(1),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                if (post.authorId.isNotBlank()) {
                    runCatching {
                        db.collection("publicProfiles").document(post.authorId).update(
                            mapOf(
                                "totalLikesReceived" to FieldValue.increment(1),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
                nowLiked = true
            }
            Result.success(nowLiked)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "reels/${post.id}/likes")
            Result.failure(e)
        }
    }

    suspend fun toggleBookmarkPost(postId: String): Result<Boolean> {
        return try {
            val uid = requireUid()
            val bmRef = db.collection("reels").document(postId).collection("bookmarks").document(uid)
            val snap = bmRef.get().await()
            if (snap.exists()) {
                bmRef.delete().await()
                Result.success(false)
            } else {
                bmRef.set(
                    mapOf(
                        "userId" to uid,
                        "postId" to postId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun incrementShareCount(postId: String): Result<Unit> {
        return try {
            requireUid()
            db.collection("reels").document(postId).update(
                mapOf(
                    "sharesCount" to FieldValue.increment(1),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------
    // COMMENTS & THREADED REPLIES
    // -------------------------------------------------------------

    fun observeComments(postId: String): Flow<List<PostComment>> = flow {
        requireUid()
        val path = "reels/$postId/comments"
        emitAll(
            db.collection("reels").document(postId).collection("comments")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limit(100)
                .snapshots()
                .map { snap -> snap.documents.mapNotNull { it.toObject(PostComment::class.java) } }
                .catch { e ->
                    if (e is Exception) handleFirestoreError(e, OperationType.LIST, path)
                    throw e
                }
        )
    }

    suspend fun addComment(
        postId: String,
        text: String,
        myProfile: PublicUserProfile?,
        replyToCommentId: String? = null,
        replyToAuthorName: String? = null
    ): Result<Unit> {
        return try {
            val uid = requireUid()
            val cleaned = text.trim().take(600)
            if (cleaned.isEmpty()) return Result.failure(IllegalArgumentException("Comment cannot be empty"))

            val ensured = myProfile ?: ensurePublicProfileExists(auth.currentUser?.displayName ?: "Creator").getOrNull()
            val commentId = "c_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            val payload = mutableMapOf<String, Any>(
                "postId" to postId,
                "authorId" to uid,
                "authorName" to (ensured?.displayName?.ifBlank { "Creator" } ?: "Creator").take(100),
                "text" to cleaned,
                "likesCount" to 0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!ensured?.username.isNullOrBlank()) payload["authorUsername"] = ensured!!.username.take(30)
            if (!ensured?.photoUrl.isNullOrBlank()) payload["authorPhotoUrl"] = ensured!!.photoUrl.take(2048)
            if (!replyToCommentId.isNullOrBlank()) payload["replyToCommentId"] = replyToCommentId
            if (!replyToAuthorName.isNullOrBlank()) payload["replyToAuthorName"] = replyToAuthorName.take(100)

            val postRef = db.collection("reels").document(postId)
            postRef.collection("comments").document(commentId).set(payload).await()
            postRef.update(
                mapOf(
                    "commentsCount" to FieldValue.increment(1),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "reels/$postId/comments")
            Result.failure(e)
        }
    }

    suspend fun likeComment(postId: String, commentId: String): Result<Unit> {
        return try {
            requireUid()
            db.collection("reels").document(postId).collection("comments").document(commentId)
                .update(
                    mapOf(
                        "likesCount" to FieldValue.increment(1),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------
    // REAL FOLLOWERS / FOLLOWING + AUTO PROMOTION AT 100 FOLLOWERS
    // -------------------------------------------------------------

    fun observeFollowingUserIds(): Flow<Set<String>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("follows")
                .whereEqualTo("followerId", uid)
                .snapshots()
                .map { snap -> snap.documents.mapNotNull { it.getString("targetUserId") }.toSet() }
                .catch { e ->
                    if (e is Exception) handleFirestoreError(e, OperationType.LIST, "follows")
                    throw e
                }
        )
    }

    suspend fun toggleFollow(targetUserId: String): Result<Boolean> {
        return try {
            val uid = requireUid()
            if (targetUserId.isBlank() || targetUserId == uid) {
                return Result.failure(IllegalArgumentException("Cannot follow yourself"))
            }
            val followDocId = "${uid}_$targetUserId"
            val followRef = db.collection("follows").document(followDocId)
            val targetRef = db.collection("publicProfiles").document(targetUserId)
            val myRef = db.collection("publicProfiles").document(uid)

            val followSnap = followRef.get().await()
            val targetSnap = targetRef.get().await()
            val currentTargetFollowers = (targetSnap.get("followersCount") as? Number)?.toInt() ?: 0

            val nowFollowing: Boolean
            if (followSnap.exists()) {
                val nextCount = (currentTargetFollowers - 1).coerceAtLeast(0)
                followRef.delete().await()
                if (targetSnap.exists()) {
                    targetRef.update(
                        mapOf(
                            "followersCount" to nextCount,
                            "promotedCreator" to (nextCount >= 100),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                runCatching {
                    myRef.update(
                        mapOf(
                            "followingCount" to FieldValue.increment(-1),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                nowFollowing = false
            } else {
                val nextCount = currentTargetFollowers + 1
                followRef.set(
                    mapOf(
                        "followerId" to uid,
                        "targetUserId" to targetUserId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                if (targetSnap.exists()) {
                    targetRef.update(
                        mapOf(
                            "followersCount" to nextCount,
                            "promotedCreator" to (nextCount >= 100),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                ensurePublicProfileExists(auth.currentUser?.displayName ?: "Creator")
                runCatching {
                    myRef.update(
                        mapOf(
                            "followingCount" to FieldValue.increment(1),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                nowFollowing = true
            }
            Result.success(nowFollowing)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "follows")
            Result.failure(e)
        }
    }

    companion object {
        private const val MAX_FIRESTORE_ASSET_BYTES = 9_500_000
        const val DAY_MS = 24L * 60L * 60L * 1000L
        const val NICKNAME_COOLDOWN_MS = 7L * DAY_MS
        const val USERNAME_COOLDOWN_MS = 21L * DAY_MS

        fun isNxCloudMediaUrl(url: String?): Boolean {
            if (url.isNullOrBlank()) return false
            return url.startsWith("nxmedia://") || url.startsWith("nxvideo://")
        }

        private fun cacheTargetFile(context: Context, nxUrl: String): File {
            val isVideo = nxUrl.startsWith("nxvideo://")
            val assetId = nxUrl.removePrefix("nxvideo://").removePrefix("nxmedia://")
            val dir = File(context.cacheDir, "nxmedia").apply { if (!exists()) mkdirs() }
            return File(dir, "$assetId.${if (isVideo) "mp4" else "jpg"}")
        }

        private fun cacheResolvedBytes(context: Context, nxUrl: String, bytes: ByteArray) {
            runCatching {
                cacheTargetFile(context, nxUrl).writeBytes(bytes)
            }
        }

        suspend fun resolveCloudMediaFile(context: Context, nxUrl: String): File? = withContext(Dispatchers.IO) {
            if (!isNxCloudMediaUrl(nxUrl)) return@withContext null
            val target = cacheTargetFile(context, nxUrl)
            if (target.exists() && target.length() > 0L) {
                return@withContext target
            }
            val assetId = nxUrl.removePrefix("nxvideo://").removePrefix("nxmedia://")
            if (assetId.isBlank()) return@withContext null

            val db = FirebaseFirestore.getInstance(
                context.applicationContext.getString(R.string.firestore_database_id)
            )
            val snap = db.collection("mediaAssets").document(assetId)
                .collection("chunks")
                .orderBy("index", Query.Direction.ASCENDING)
                .get()
                .await()
            if (snap.isEmpty) return@withContext null

            val out = ByteArrayOutputStream()
            for (doc in snap.documents) {
                val b64 = doc.getString("data") ?: continue
                val chunkBytes = Base64.decode(b64, Base64.NO_WRAP)
                out.write(chunkBytes)
            }
            val raw = out.toByteArray()
            if (raw.isEmpty()) return@withContext null
            target.writeBytes(raw)
            target
        }

        fun normalizeUsername(raw: String): String {
            return raw.trim()
                .removePrefix("@")
                .lowercase()
                .replace(Regex("[^a-z0-9_]"), "_")
                .replace(Regex("_+"), "_")
                .trim('_')
                .take(24)
        }

        fun shouldAutoPromote(followersCount: Int): Boolean = followersCount >= 100
    }
}

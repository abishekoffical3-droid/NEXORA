package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class PublicUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val bio: String = "",
    val photoUrl: String = "",
    val bannerUrl: String = "",
    val bannerMediaType: String = "NONE", // NONE, IMAGE, VIDEO
    val profileAccentTheme: String = "violet",
    val level: String = "Beginner",
    val xp: Int = 0,
    val streak: Int = 0,
    val followersCount: Int = 0,
    val followingCount: Int = 0,
    val totalLikesReceived: Int = 0,
    val profileViewsCount: Int = 0,
    val promotedCreator: Boolean = false,
    val socialLinks: Map<String, String> = emptyMap(),
    val usernameLastChangedAtMs: Long = 0L,
    val nicknameLastChangedAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val followerMilestoneProgress: Float
        get() = (followersCount.coerceAtMost(100) / 100f)
}

@Keep
@IgnoreExtraProperties
data class ProfileViewEntry(
    @DocumentId val id: String = "",
    val viewerId: String = "",
    val viewerName: String = "",
    val viewerUsername: String = "",
    val viewerPhotoUrl: String = "",
    val viewedAtMs: Long = 0L,
    @ServerTimestamp val viewedAt: Timestamp? = null
)

enum class SocialMediaType(val raw: String) {
    VIDEO("VIDEO"),
    PHOTO("PHOTO"),
    TEXT("TEXT");

    companion object {
        fun fromRaw(raw: String?): SocialMediaType =
            entries.firstOrNull { it.raw.equals(raw, ignoreCase = true) } ?: TEXT
    }
}

@Keep
@IgnoreExtraProperties
data class SocialPost(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorUsername: String = "",
    val authorPhotoUrl: String = "",
    val authorPromoted: Boolean = false,
    val mediaType: String = SocialMediaType.TEXT.raw,
    val mediaUrl: String = "",
    val caption: String = "",
    val textBgTheme: String = "aurora",
    val musicTag: String = "",
    val musicTitle: String = "",
    val musicArtist: String = "",
    val musicPreviewUrl: String = "",
    val musicArtworkUrl: String = "",
    val activityBadge: String = "",
    val likesCount: Int = 0,
    val commentsCount: Int = 0,
    val sharesCount: Int = 0,
    val viewsCount: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StoryItem(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorUsername: String = "",
    val authorPhotoUrl: String = "",
    val mediaType: String = SocialMediaType.TEXT.raw,
    val mediaUrl: String = "",
    val caption: String = "",
    val textBgTheme: String = "aurora",
    val musicTitle: String = "",
    val musicArtist: String = "",
    val musicPreviewUrl: String = "",
    val musicArtworkUrl: String = "",
    val viewsCount: Int = 0,
    val createdAtMs: Long = 0L,
    val expiresAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PostComment(
    @DocumentId val id: String = "",
    val postId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorUsername: String = "",
    val authorPhotoUrl: String = "",
    val text: String = "",
    val replyToCommentId: String? = null,
    val replyToAuthorName: String? = null,
    val likesCount: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FollowRelation(
    @DocumentId val id: String = "",
    val followerId: String = "",
    val targetUserId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

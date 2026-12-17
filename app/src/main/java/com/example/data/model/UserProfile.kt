package com.example.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@IgnoreExtraProperties
data class UserProfile(
    val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val level: String = "Beginner",
    val xp: Int = 0,
    val streak: Int = 0,
    val bestStreak: Int = 0,
    val lastActiveDate: String = "",
    val focusMinutesTotal: Int = 0,
    val username: String = "",
    val phoneNumber: String = "",
    val bio: String = "",
    val photoUrl: String = "",
    val bannerUrl: String = "",
    val bannerMediaType: String = "NONE", // NONE, IMAGE, VIDEO
    val profileAccentTheme: String = "violet",
    val followersCount: Int = 0,
    val followingCount: Int = 0,
    val totalLikesReceived: Int = 0,
    val profileViewsCount: Int = 0,
    val promotedCreator: Boolean = false,
    val socialLinks: Map<String, String> = emptyMap(),
    val appLockHash: String = "",
    val usernameLastChangedAtMs: Long = 0L,
    val nicknameLastChangedAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

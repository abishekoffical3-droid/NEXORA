package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class SocialChallengeItem(
    val id: String = "",
    val inviteCode: String = "",
    val title: String = "",
    val type: String = "STEPS",
    val targetValue: Int = 10000,
    val creatorId: String = "",
    val creatorName: String = "",
    val participantIds: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantProgress: Map<String, Int> = emptyMap(),
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChallengeInvite(
    val inviteCode: String = "",
    val challengeId: String = "",
    val creatorId: String = "",
    val title: String = "",
    val type: String = "STEPS",
    val targetValue: Int = 10000,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

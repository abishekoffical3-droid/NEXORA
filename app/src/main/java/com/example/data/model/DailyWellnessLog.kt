package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class DailyWellnessLog(
    val id: String = "",
    val userId: String = "",
    val date: String = "",
    val waterMl: Int = 0,
    val sleepHours: Float = 0f,
    val sleepQuality: Int = 0,
    val bedtime: String = "23:00",
    val wakeTime: String = "07:00",
    val moodEmoji: String = "⚡",
    val moodLabel: String = "Energetic",
    val stepsCount: Int = 0,
    val caloriesConsumed: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

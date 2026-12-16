package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * Room entity representing an offline local audio file imported via Android's Storage Access Framework.
 * No broad storage permission is required; access relies on persistable document URI permissions.
 */
@Entity(
    tableName = "local_tracks",
    indices = [
        Index(value = ["uriString"], unique = true),
        Index(value = ["moodCategory"])
    ]
)
data class LocalTrackEntity(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val uriString: String,
    val title: String,
    val artist: String = "Local Audio",
    val album: String = "",
    val durationMs: Long = 0L,
    val moodCategory: String = "FOCUS", // "FOCUS", "WORKOUT", "RELAX"
    val addedAtTimestamp: Long = System.currentTimeMillis()
)

package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.GoalItem
import java.util.UUID

/**
 * Room database entity representing a personal goal and its milestone checklist.
 * Supports offline persistence and synchronization with Cloud Firestore [GoalItem].
 */
@Entity(
    tableName = "goals",
    indices = [
        Index(value = ["userId"]),
        Index(value = ["completed"]),
        Index(value = ["isArchived"])
    ]
)
data class GoalEntity(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val userId: String = "",
    val title: String,
    val description: String? = null,
    val targetDate: String? = null,
    val category: String = "Growth",
    val progress: Int = 0,
    val completed: Boolean = false,
    val milestones: List<String> = emptyList(),
    val completedMilestones: List<String> = emptyList(),
    val isArchived: Boolean = false,
    val createdAtTimestamp: Long = System.currentTimeMillis(),
    val updatedAtTimestamp: Long = System.currentTimeMillis()
) {
    /**
     * Checks whether a specific milestone label has been completed.
     */
    fun isMilestoneCompleted(milestone: String): Boolean {
        return completedMilestones.contains(milestone)
    }

    /**
     * Converts this local Room entity into the shared [GoalItem] model used by Cloud Firestore and UI.
     */
    fun toGoalItem(): GoalItem {
        return GoalItem(
            id = id,
            userId = userId,
            title = title,
            description = description,
            targetDate = targetDate,
            category = category,
            progress = progress,
            completed = completed,
            milestones = milestones,
            completedMilestones = completedMilestones
        )
    }

    companion object {
        /**
         * Converts a Cloud [GoalItem] into a local [GoalEntity].
         */
        fun fromGoalItem(item: GoalItem): GoalEntity {
            val now = System.currentTimeMillis()
            return GoalEntity(
                id = item.id.ifBlank { UUID.randomUUID().toString() },
                userId = item.userId,
                title = item.title,
                description = item.description,
                targetDate = item.targetDate,
                category = item.category.ifBlank { "Growth" },
                progress = item.progress.coerceIn(0, 100),
                completed = item.completed,
                milestones = item.milestones,
                completedMilestones = item.completedMilestones,
                isArchived = false,
                createdAtTimestamp = item.createdAt?.toDate()?.time ?: now,
                updatedAtTimestamp = item.updatedAt?.toDate()?.time ?: now
            )
        }
    }
}

package com.example.data.repository

import com.example.data.local.dao.GoalDao
import com.example.data.local.entity.GoalEntity
import com.example.data.model.GoalItem
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Repository pattern implementation managing Goal data access between Room [GoalDao] and ViewModels.
 */
class LocalGoalRepository(
    private val goalDao: GoalDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    val allActiveGoals: Flow<List<GoalEntity>> = goalDao.getAllActiveGoals()

    fun getActiveGoalsForUser(userId: String): Flow<List<GoalEntity>> {
        return goalDao.getActiveGoalsForUser(userId)
    }

    fun getGoalsByCompletion(userId: String, completed: Boolean): Flow<List<GoalEntity>> {
        return goalDao.getGoalsByCompletionStatus(userId, completed)
    }

    fun getGoalsByCategory(userId: String, category: String): Flow<List<GoalEntity>> {
        return goalDao.getGoalsByCategory(userId, category)
    }

    suspend fun getGoalById(id: String): GoalEntity? = withContext(ioDispatcher) {
        goalDao.getGoalById(id)
    }

    fun getGoalByIdFlow(id: String): Flow<GoalEntity?> {
        return goalDao.getGoalByIdFlow(id)
    }

    suspend fun saveGoal(goal: GoalEntity) = withContext(ioDispatcher) {
        goalDao.insertGoal(goal)
    }

    suspend fun createGoal(
        title: String,
        description: String? = null,
        targetDate: String? = null,
        category: String = "Growth",
        milestones: List<String> = emptyList(),
        userId: String = "",
        id: String = UUID.randomUUID().toString()
    ): GoalEntity = withContext(ioDispatcher) {
        val now = System.currentTimeMillis()
        val cleanMilestones = milestones.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        val goal = GoalEntity(
            id = id,
            userId = userId,
            title = title.trim(),
            description = description?.trim()?.ifBlank { null },
            targetDate = targetDate?.trim()?.ifBlank { null },
            category = category.trim().ifBlank { "Growth" },
            progress = 0,
            completed = false,
            milestones = cleanMilestones,
            completedMilestones = emptyList(),
            isArchived = false,
            createdAtTimestamp = now,
            updatedAtTimestamp = now
        )
        goalDao.insertGoal(goal)
        goal
    }

    /**
     * Toggles a milestone on a goal, recalculates progress percentage and completion status,
     * and persists the updated entity in Room.
     */
    suspend fun toggleGoalMilestone(goalId: String, milestone: String): GoalEntity? = withContext(ioDispatcher) {
        val existing = goalDao.getGoalById(goalId) ?: return@withContext null
        val updatedCompleted = if (existing.completedMilestones.contains(milestone)) {
            existing.completedMilestones - milestone
        } else {
            (existing.completedMilestones + milestone).distinct()
        }

        val totalMilestones = existing.milestones.size
        val newProgress = if (totalMilestones > 0) {
            val doneInDefined = existing.milestones.count { updatedCompleted.contains(it) }
            ((doneInDefined.toFloat() / totalMilestones) * 100f).toInt().coerceIn(0, 100)
        } else {
            if (existing.completed) 0 else 100
        }
        val isComplete = if (totalMilestones > 0) {
            existing.milestones.all { updatedCompleted.contains(it) }
        } else {
            newProgress >= 100
        }

        val updated = existing.copy(
            completedMilestones = updatedCompleted,
            progress = newProgress,
            completed = isComplete,
            updatedAtTimestamp = System.currentTimeMillis()
        )
        goalDao.updateGoal(updated)
        updated
    }

    /**
     * Updates goal progress directly (0..100) and completion flag in Room.
     */
    suspend fun updateGoalProgress(
        goalId: String,
        newProgress: Int,
        completed: Boolean = newProgress >= 100
    ): GoalEntity? = withContext(ioDispatcher) {
        val existing = goalDao.getGoalById(goalId) ?: return@withContext null
        val clampedProgress = newProgress.coerceIn(0, 100)
        val isComplete = completed || clampedProgress >= 100
        val updated = existing.copy(
            progress = clampedProgress,
            completed = isComplete,
            updatedAtTimestamp = System.currentTimeMillis()
        )
        goalDao.updateGoal(updated)
        updated
    }

    suspend fun deleteGoal(goalId: String) = withContext(ioDispatcher) {
        goalDao.deleteGoalById(goalId)
    }

    suspend fun archiveGoal(goalId: String) = withContext(ioDispatcher) {
        goalDao.setGoalArchived(goalId, true, System.currentTimeMillis())
    }

    suspend fun clearGoalsForUser(userId: String) = withContext(ioDispatcher) {
        if (userId.isNotBlank()) {
            goalDao.clearGoalsForUser(userId)
        }
    }

    /**
     * Synchronizes a list of Cloud Firestore [GoalItem] records into local Room storage.
     */
    suspend fun syncFromCloud(cloudGoals: List<GoalItem>) = withContext(ioDispatcher) {
        if (cloudGoals.isEmpty()) return@withContext
        val entities = cloudGoals.map { GoalEntity.fromGoalItem(it) }
        goalDao.insertGoals(entities)
    }
}

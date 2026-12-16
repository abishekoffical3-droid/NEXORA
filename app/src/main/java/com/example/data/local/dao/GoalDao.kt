package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.GoalEntity
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for Goal management operations in Room SQLite database.
 */
@Dao
interface GoalDao {

    @Query("SELECT * FROM goals WHERE isArchived = 0 ORDER BY completed ASC, createdAtTimestamp DESC")
    fun getAllActiveGoals(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goals WHERE userId = :userId AND isArchived = 0 ORDER BY completed ASC, createdAtTimestamp DESC")
    fun getActiveGoalsForUser(userId: String): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goals WHERE userId = :userId AND completed = :completed AND isArchived = 0 ORDER BY createdAtTimestamp DESC")
    fun getGoalsByCompletionStatus(userId: String, completed: Boolean): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goals WHERE userId = :userId AND category = :category AND isArchived = 0 ORDER BY completed ASC, createdAtTimestamp DESC")
    fun getGoalsByCategory(userId: String, category: String): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goals ORDER BY createdAtTimestamp DESC")
    fun getAllGoals(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goals WHERE id = :id LIMIT 1")
    suspend fun getGoalById(id: String): GoalEntity?

    @Query("SELECT * FROM goals WHERE id = :id LIMIT 1")
    fun getGoalByIdFlow(id: String): Flow<GoalEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoal(goal: GoalEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoals(goals: List<GoalEntity>)

    @Update
    suspend fun updateGoal(goal: GoalEntity)

    @Delete
    suspend fun deleteGoal(goal: GoalEntity)

    @Query("DELETE FROM goals WHERE id = :id")
    suspend fun deleteGoalById(id: String): Int

    @Query("UPDATE goals SET progress = :progress, completed = :completed, updatedAtTimestamp = :timestamp WHERE id = :id")
    suspend fun updateGoalProgress(
        id: String,
        progress: Int,
        completed: Boolean,
        timestamp: Long = System.currentTimeMillis()
    )

    @Query("UPDATE goals SET isArchived = :isArchived, updatedAtTimestamp = :timestamp WHERE id = :id")
    suspend fun setGoalArchived(
        id: String,
        isArchived: Boolean,
        timestamp: Long = System.currentTimeMillis()
    )

    @Query("DELETE FROM goals WHERE userId = :userId")
    suspend fun clearGoalsForUser(userId: String)

    @Query("DELETE FROM goals")
    suspend fun clearAllGoals()
}

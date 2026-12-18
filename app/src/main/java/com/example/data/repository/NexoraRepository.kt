package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.ai.FoodNutritionAnalysis
import com.example.data.model.DailyWellnessLog
import com.example.data.model.FocusSession
import com.example.data.model.GoalItem
import com.example.data.model.HabitItem
import com.example.data.model.LoggedMealItem
import com.example.data.model.RickyMessage
import com.example.data.model.RoutineItem
import com.example.data.model.SocialChallengeItem
import com.example.data.model.TaskItem
import com.example.data.model.UserProfile
import com.example.util.OperationType
import com.example.util.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.util.UUID

class NexoraRepository(val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    // -------------------------------------------------------------
    // USER PROFILE
    // -------------------------------------------------------------

    fun observeUserProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java)
                    } else {
                        null
                    }
                }
                .catch { error ->
                    if (error is Exception) handleFirestoreError(error, OperationType.GET, path)
                    throw error
                }
        )
    }

    suspend fun getOrCreateUserProfile(displayName: String, email: String): UserProfile {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid)
        val snapshot = docRef.get().await()
        if (snapshot.exists()) {
            val existing = snapshot.toObject(UserProfile::class.java)
            if (existing != null) return existing
        }

        val initialProfile = UserProfile(
            userId = uid,
            displayName = displayName.ifBlank { "Achiever" },
            email = email,
            level = "Beginner",
            xp = 0,
            streak = 1,
            bestStreak = 1,
            lastActiveDate = LocalDate.now().toString(),
            focusMinutesTotal = 0
        )

        val payload = mapOf(
            "userId" to uid,
            "displayName" to initialProfile.displayName,
            "email" to initialProfile.email,
            "level" to initialProfile.level,
            "xp" to initialProfile.xp,
            "streak" to initialProfile.streak,
            "bestStreak" to initialProfile.bestStreak,
            "lastActiveDate" to initialProfile.lastActiveDate,
            "focusMinutesTotal" to initialProfile.focusMinutesTotal,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        try {
            docRef.set(payload, SetOptions.merge()).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            throw e
        }
        return initialProfile
    }

    suspend fun hasExistingUserProfile(): Boolean {
        val uid = auth.currentUser?.uid ?: return false
        return try {
            db.collection("users").document(uid).get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    suspend fun addXpAndCheckStreak(addedXp: Int) {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid)
        val todayStr = LocalDate.now().toString()

        try {
            val snapshot = docRef.get().await()
            val current = snapshot.toObject(UserProfile::class.java)
            val currentXp = (current?.xp ?: 0) + addedXp
            val newLevel = calculateLevel(currentXp)

            val updates = mutableMapOf<String, Any>(
                "xp" to currentXp,
                "level" to newLevel,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            if (current?.lastActiveDate != todayStr) {
                val newStreak = (current?.streak ?: 0) + 1
                val newBest = maxOf(newStreak, current?.bestStreak ?: 1)
                updates["streak"] = newStreak
                updates["bestStreak"] = newBest
                updates["lastActiveDate"] = todayStr
            }

            docRef.update(updates).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
        }
    }

    suspend fun addFocusMinutes(minutes: Int) {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid)
        try {
            docRef.update(
                mapOf(
                    "focusMinutesTotal" to FieldValue.increment(minutes.toLong()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
        }
    }

    private fun calculateLevel(xp: Int): String {
        return when {
            xp >= 2000 -> "Legend"
            xp >= 1000 -> "Elite"
            xp >= 600 -> "Disciplined"
            xp >= 300 -> "Consistent"
            xp >= 100 -> "Explorer"
            else -> "Beginner"
        }
    }

    // -------------------------------------------------------------
    // TASKS
    // -------------------------------------------------------------

    fun observeTasks(): Flow<List<TaskItem>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/tasks"
        emitAll(
            db.collection("users").document(uid).collection("tasks")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        doc.toObject(TaskItem::class.java)?.let {
                            if (it.id.isBlank()) it.copy(id = doc.id) else it
                        }
                    }
                }
                .catch { error ->
                    if (error is Exception) handleFirestoreError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun createTask(
        title: String,
        notes: String? = null,
        category: String = "Personal",
        priority: String = "MEDIUM",
        dueDate: String? = null,
        dueTime: String? = null
    ): Result<String> {
        val uid = requireUserId()
        val taskId = UUID.randomUUID().toString()
        val docRef = db.collection("users").document(uid).collection("tasks").document(taskId)

        val payload = mutableMapOf<String, Any>(
            "id" to taskId,
            "userId" to uid,
            "title" to title.trim(),
            "category" to category,
            "priority" to priority,
            "completed" to false,
            "xpAwarded" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!notes.isNullOrBlank()) payload["notes"] = notes.trim()
        if (!dueDate.isNullOrBlank()) payload["dueDate"] = dueDate.trim()
        if (!dueTime.isNullOrBlank()) payload["dueTime"] = dueTime.trim()

        return try {
            docRef.set(payload).await()
            Result.success(taskId)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateTask(
        taskId: String,
        title: String,
        notes: String? = null,
        category: String = "Personal",
        priority: String = "MEDIUM",
        dueDate: String? = null,
        dueTime: String? = null
    ): Boolean {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("tasks").document(taskId)
        val updates = mutableMapOf<String, Any>(
            "title" to title.trim(),
            "category" to category,
            "priority" to priority,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (notes != null) updates["notes"] = notes.trim()
        if (dueDate != null) updates["dueDate"] = dueDate.trim()
        if (dueTime != null) updates["dueTime"] = dueTime.trim()

        return try {
            docRef.update(updates).await()
            true
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            false
        }
    }

    suspend fun toggleTaskCompletion(task: TaskItem): Boolean {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("tasks").document(task.id)
        val willBeCompleted = !task.completed
        val awardXp = willBeCompleted && !task.xpAwarded

        val updates = mutableMapOf<String, Any>(
            "completed" to willBeCompleted,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (willBeCompleted) {
            updates["completedAt"] = LocalDate.now().toString()
            if (awardXp) {
                updates["xpAwarded"] = true
            }
        }

        try {
            docRef.update(updates).await()
            if (awardXp) {
                addXpAndCheckStreak(15)
            }
            return true
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            return false
        }
    }

    suspend fun deleteTask(taskId: String): Boolean {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("tasks").document(taskId)
        return try {
            docRef.delete().await()
            true
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            false
        }
    }

    // -------------------------------------------------------------
    // HABITS
    // -------------------------------------------------------------

    fun observeHabits(): Flow<List<HabitItem>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/habits"
        emitAll(
            db.collection("users").document(uid).collection("habits")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        doc.toObject(HabitItem::class.java)?.let {
                            if (it.id.isBlank()) it.copy(id = doc.id) else it
                        }
                    }
                }
                .catch { error ->
                    if (error is Exception) handleFirestoreError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun createHabit(
        title: String,
        notes: String? = null,
        frequency: String = "DAILY",
        targetDaysPerWeek: Int = 7,
        habitId: String = UUID.randomUUID().toString()
    ): Result<String> {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("habits").document(habitId)

        val payload = mutableMapOf<String, Any>(
            "id" to habitId,
            "userId" to uid,
            "title" to title.trim(),
            "frequency" to frequency,
            "targetDaysPerWeek" to targetDaysPerWeek,
            "completedDates" to emptyList<String>(),
            "currentStreak" to 0,
            "bestStreak" to 0,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!notes.isNullOrBlank()) payload["notes"] = notes.trim()

        return try {
            docRef.set(payload).await()
            Result.success(habitId)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleHabitDate(habit: HabitItem, dateStr: String): Boolean {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("habits").document(habit.id)
        val isCompleted = habit.completedDates.contains(dateStr)
        val updatedDates = if (isCompleted) {
            habit.completedDates - dateStr
        } else {
            habit.completedDates + dateStr
        }

        val newStreak = updatedDates.size
        val newBest = maxOf(newStreak, habit.bestStreak)

        return try {
            docRef.update(
                mapOf(
                    "completedDates" to updatedDates,
                    "currentStreak" to newStreak,
                    "bestStreak" to newBest,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (!isCompleted) {
                addXpAndCheckStreak(20)
            }
            true
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            false
        }
    }

    suspend fun deleteHabit(habitId: String): Boolean {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("habits").document(habitId)
        return try {
            docRef.delete().await()
            true
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            false
        }
    }

    // -------------------------------------------------------------
    // GOALS
    // -------------------------------------------------------------

    fun observeGoals(): Flow<List<GoalItem>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/goals"
        emitAll(
            db.collection("users").document(uid).collection("goals")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        doc.toObject(GoalItem::class.java)?.let {
                            if (it.id.isBlank()) it.copy(id = doc.id) else it
                        }
                    }
                }
                .catch { error ->
                    if (error is Exception) handleFirestoreError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun createGoal(
        title: String,
        description: String? = null,
        targetDate: String? = null,
        category: String = "Growth",
        milestones: List<String> = emptyList(),
        goalId: String = UUID.randomUUID().toString()
    ): Result<String> {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("goals").document(goalId)

        val payload = mutableMapOf<String, Any>(
            "id" to goalId,
            "userId" to uid,
            "title" to title.trim(),
            "category" to category,
            "progress" to 0,
            "completed" to false,
            "milestones" to milestones,
            "completedMilestones" to emptyList<String>(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!description.isNullOrBlank()) payload["description"] = description.trim()
        if (!targetDate.isNullOrBlank()) payload["targetDate"] = targetDate.trim()

        return try {
            docRef.set(payload).await()
            Result.success(goalId)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateGoalProgress(goalId: String, newProgress: Int, completed: Boolean): Boolean {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("goals").document(goalId)
        return try {
            docRef.update(
                mapOf(
                    "progress" to newProgress.coerceIn(0, 100),
                    "completed" to completed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (completed) {
                addXpAndCheckStreak(50)
            }
            true
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            false
        }
    }

    suspend fun toggleGoalMilestone(goalId: String, milestone: String): Boolean {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("goals").document(goalId)
        return try {
            val snapshot = docRef.get().await()
            val goal = snapshot.toObject(GoalItem::class.java) ?: return false
            val currentCompleted = goal.completedMilestones.toMutableList()
            if (currentCompleted.contains(milestone)) {
                currentCompleted.remove(milestone)
            } else {
                currentCompleted.add(milestone)
            }
            val totalMilestones = if (goal.milestones.isNotEmpty()) goal.milestones.size else 1
            val newProgress = ((currentCompleted.size.toFloat() / totalMilestones) * 100).toInt().coerceIn(0, 100)
            val isComplete = newProgress == 100 || (goal.milestones.isNotEmpty() && currentCompleted.size == goal.milestones.size)

            val updates = mutableMapOf<String, Any>(
                "completedMilestones" to currentCompleted,
                "progress" to newProgress,
                "completed" to isComplete,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            if (isComplete && !goal.completed) {
                addXpAndCheckStreak(50)
            }
            true
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            false
        }
    }

    suspend fun deleteGoal(goalId: String): Boolean {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("goals").document(goalId)
        return try {
            docRef.delete().await()
            true
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            false
        }
    }

    // -------------------------------------------------------------
    // ROUTINES
    // -------------------------------------------------------------

    fun observeRoutines(): Flow<List<RoutineItem>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/routines"
        emitAll(
            db.collection("users").document(uid).collection("routines")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        doc.toObject(RoutineItem::class.java)?.let {
                            if (it.id.isBlank()) it.copy(id = doc.id) else it
                        }
                    }
                }
                .catch { error ->
                    if (error is Exception) handleFirestoreError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun createRoutine(
        title: String,
        category: String,
        timeOfDay: String,
        items: List<String>
    ): Result<String> {
        val uid = requireUserId()
        val routineId = UUID.randomUUID().toString()
        val docRef = db.collection("users").document(uid).collection("routines").document(routineId)

        val payload = mapOf(
            "id" to routineId,
            "userId" to uid,
            "title" to title.trim(),
            "category" to category,
            "timeOfDay" to timeOfDay,
            "items" to items,
            "completedItems" to emptyList<String>(),
            "active" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        return try {
            docRef.set(payload).await()
            Result.success(routineId)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleRoutineStep(routineId: String, step: String): Boolean {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("routines").document(routineId)
        return try {
            val snapshot = docRef.get().await()
            val routine = snapshot.toObject(RoutineItem::class.java) ?: return false
            val currentCompleted = routine.completedItems.toMutableList()
            val isNowCompleted = !currentCompleted.contains(step)
            if (isNowCompleted) {
                currentCompleted.add(step)
            } else {
                currentCompleted.remove(step)
            }
            docRef.update(
                mapOf(
                    "completedItems" to currentCompleted,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (isNowCompleted) {
                addXpAndCheckStreak(10)
            }
            true
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            false
        }
    }

    suspend fun deleteRoutine(routineId: String): Boolean {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("routines").document(routineId)
        return try {
            docRef.delete().await()
            true
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            false
        }
    }

    // -------------------------------------------------------------
    // FOCUS SESSIONS
    // -------------------------------------------------------------

    fun observeFocusSessions(): Flow<List<FocusSession>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/focusSessions"
        emitAll(
            db.collection("users").document(uid).collection("focusSessions")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        doc.toObject(FocusSession::class.java)?.let {
                            if (it.id.isBlank()) it.copy(id = doc.id) else it
                        }
                    }
                }
                .catch { error ->
                    if (error is Exception) handleFirestoreError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun logFocusSession(
        durationMinutes: Int,
        sessionType: String,
        taskTitle: String? = null
    ): Result<String> {
        val uid = requireUserId()
        val sessionId = UUID.randomUUID().toString()
        val docRef = db.collection("users").document(uid).collection("focusSessions").document(sessionId)

        val payload = mutableMapOf<String, Any>(
            "id" to sessionId,
            "userId" to uid,
            "durationMinutes" to durationMinutes,
            "sessionType" to sessionType,
            "completed" to true,
            "xpAwarded" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!taskTitle.isNullOrBlank()) payload["taskTitle"] = taskTitle.trim()

        return try {
            docRef.set(payload).await()
            addFocusMinutes(durationMinutes)
            addXpAndCheckStreak(25)
            Result.success(sessionId)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------
    // RICKY MESSAGES
    // -------------------------------------------------------------

    fun observeRickyMessages(): Flow<List<RickyMessage>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/rickyMessages"
        emitAll(
            db.collection("users").document(uid).collection("rickyMessages")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        doc.toObject(RickyMessage::class.java)?.let {
                            if (it.id.isBlank()) it.copy(id = doc.id) else it
                        }
                    }.sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    if (error is Exception) handleFirestoreError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun saveRickyMessage(role: String, content: String): Result<String> {
        val uid = requireUserId()
        val messageId = UUID.randomUUID().toString()
        val docRef = db.collection("users").document(uid).collection("rickyMessages").document(messageId)

        val payload = mapOf(
            "id" to messageId,
            "userId" to uid,
            "role" to role,
            "content" to content.trim(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        return try {
            docRef.set(payload).await()
            Result.success(messageId)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun clearRickyHistory(): Boolean {
        val uid = requireUserId()
        val colRef = db.collection("users").document(uid).collection("rickyMessages")
        return try {
            val snapshots = colRef.get().await()
            for (doc in snapshots.documents) {
                doc.reference.delete().await()
            }
            true
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, colRef.path)
            false
        }
    }

    // -------------------------------------------------------------
    // LOGGED MEALS (Feature 1 & 2)
    // -------------------------------------------------------------

    fun observeLoggedMeals(): Flow<List<LoggedMealItem>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/meals"
        emitAll(
            db.collection("users").document(uid).collection("meals")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        doc.toObject(LoggedMealItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.let {
                            if (it.id.isBlank()) it.copy(id = doc.id) else it
                        }
                    }.sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    if (error is Exception) handleFirestoreError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun saveLoggedMeal(
        analysis: FoodNutritionAnalysis,
        mealType: String = "MEAL",
        source: String = "AI_SCAN",
        date: String = LocalDate.now().toString()
    ): Result<String> {
        val uid = requireUserId()
        val mealId = UUID.randomUUID().toString()
        val docRef = db.collection("users").document(uid).collection("meals").document(mealId)

        val safeSource = when (source.uppercase()) {
            "BARCODE", "MANUAL", "AI_SCAN" -> source.uppercase()
            else -> "AI_SCAN"
        }
        val safeName = analysis.foodName.trim().ifBlank { "Logged Meal" }.take(200)
        val safeItems = analysis.items.take(40).map { "${it.name} (${it.estimatedGrams.toInt()}g)" }

        val payload = mutableMapOf<String, Any>(
            "id" to mealId,
            "userId" to uid,
            "date" to date.take(20),
            "foodName" to safeName,
            "mealType" to mealType.take(30),
            "source" to safeSource,
            "calories" to analysis.calories.coerceIn(0, 15000),
            "proteinGrams" to analysis.proteinGrams.coerceAtLeast(0f),
            "carbsGrams" to analysis.carbsGrams.coerceAtLeast(0f),
            "fatsGrams" to analysis.fatsGrams.coerceAtLeast(0f),
            "fiberGrams" to analysis.fiberGrams.coerceAtLeast(0f),
            "sugarGrams" to analysis.sugarGrams.coerceAtLeast(0f),
            "saturatedFatGrams" to analysis.saturatedFatGrams.coerceAtLeast(0f),
            "itemNames" to safeItems,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (analysis.summary.isNotBlank()) {
            payload["notes"] = analysis.summary.take(1000)
        }

        return try {
            docRef.set(payload).await()
            addXpAndCheckStreak(20)
            Result.success(mealId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteLoggedMeal(mealId: String): Result<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("meals").document(mealId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------
    // DAILY WELLNESS LOGS (Sleep, Water, Mood, Steps — Feature 7)
    // -------------------------------------------------------------

    fun observeWellnessLogs(): Flow<List<DailyWellnessLog>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/wellnessLogs"
        emitAll(
            db.collection("users").document(uid).collection("wellnessLogs")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        doc.toObject(DailyWellnessLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.let {
                            if (it.id.isBlank()) it.copy(id = doc.id) else it
                        }
                    }.sortedBy { it.date }
                }
                .catch { error ->
                    if (error is Exception) handleFirestoreError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun upsertDailyWellnessLog(
        date: String = LocalDate.now().toString(),
        waterMl: Int,
        sleepHours: Float,
        sleepQuality: Int,
        bedtime: String,
        wakeTime: String,
        moodEmoji: String,
        moodLabel: String,
        stepsCount: Int,
        caloriesConsumed: Int
    ): Result<Unit> {
        val uid = requireUserId()
        val logId = date.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { LocalDate.now().toString() }
        val docRef = db.collection("users").document(uid).collection("wellnessLogs").document(logId)

        return try {
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updates = mapOf<String, Any>(
                    "waterMl" to waterMl.coerceIn(0, 20000),
                    "sleepHours" to sleepHours.coerceIn(0f, 24f),
                    "sleepQuality" to sleepQuality.coerceIn(0, 100),
                    "bedtime" to bedtime.take(20),
                    "wakeTime" to wakeTime.take(20),
                    "moodEmoji" to moodEmoji.take(16),
                    "moodLabel" to moodLabel.take(50),
                    "stepsCount" to stepsCount.coerceAtLeast(0),
                    "caloriesConsumed" to caloriesConsumed.coerceAtLeast(0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            } else {
                val payload = mapOf<String, Any>(
                    "id" to logId,
                    "userId" to uid,
                    "date" to date.take(20),
                    "waterMl" to waterMl.coerceIn(0, 20000),
                    "sleepHours" to sleepHours.coerceIn(0f, 24f),
                    "sleepQuality" to sleepQuality.coerceIn(0, 100),
                    "bedtime" to bedtime.take(20),
                    "wakeTime" to wakeTime.take(20),
                    "moodEmoji" to moodEmoji.take(16),
                    "moodLabel" to moodLabel.take(50),
                    "stepsCount" to stepsCount.coerceAtLeast(0),
                    "caloriesConsumed" to caloriesConsumed.coerceAtLeast(0),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------
    // SOCIAL CHALLENGES & INVITES (Feature 6)
    // -------------------------------------------------------------

    fun observeChallenges(): Flow<List<SocialChallengeItem>> = flow {
        val uid = requireUserId()
        val path = "challenges"
        emitAll(
            db.collection("challenges")
                .whereArrayContains("participantIds", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        doc.toObject(SocialChallengeItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.let {
                            if (it.id.isBlank()) it.copy(id = doc.id) else it
                        }
                    }.sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    if (error is Exception) handleFirestoreError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun createChallenge(
        title: String,
        type: String,
        targetValue: Int,
        creatorName: String,
        initialProgress: Int = 0
    ): Result<SocialChallengeItem> {
        val uid = requireUserId()
        val challengeId = UUID.randomUUID().toString()
        val inviteCode = generateInviteCode()
        val safeType = if (type.uppercase() == "HABITS") "HABITS" else "STEPS"
        val safeTitle = title.trim().ifBlank { "7-Day Challenge" }.take(120)
        val safeTarget = targetValue.coerceIn(1, 1_000_000)
        val safeCreator = creatorName.trim().ifBlank { "Achiever" }.take(100)

        val challengeRef = db.collection("challenges").document(challengeId)
        val inviteRef = db.collection("challengeInvites").document(inviteCode)

        val challengePayload = mapOf<String, Any>(
            "id" to challengeId,
            "inviteCode" to inviteCode,
            "title" to safeTitle,
            "type" to safeType,
            "targetValue" to safeTarget,
            "creatorId" to uid,
            "creatorName" to safeCreator,
            "participantIds" to listOf(uid),
            "participantNames" to mapOf(uid to safeCreator),
            "participantProgress" to mapOf(uid to initialProgress.coerceAtLeast(0)),
            "active" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        val invitePayload = mapOf<String, Any>(
            "inviteCode" to inviteCode,
            "challengeId" to challengeId,
            "creatorId" to uid,
            "title" to safeTitle,
            "type" to safeType,
            "targetValue" to safeTarget,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        return try {
            challengeRef.set(challengePayload).await()
            inviteRef.set(invitePayload).await()
            Result.success(
                SocialChallengeItem(
                    id = challengeId,
                    inviteCode = inviteCode,
                    title = safeTitle,
                    type = safeType,
                    targetValue = safeTarget,
                    creatorId = uid,
                    creatorName = safeCreator,
                    participantIds = listOf(uid),
                    participantNames = mapOf(uid to safeCreator),
                    participantProgress = mapOf(uid to initialProgress.coerceAtLeast(0)),
                    active = true
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, challengeRef.path)
            Result.failure(e)
        }
    }

    suspend fun joinChallengeByCode(
        rawInviteCode: String,
        displayName: String,
        currentProgress: Int = 0
    ): Result<String> {
        val uid = requireUserId()
        val code = rawInviteCode.trim().uppercase()
        if (!code.matches(Regex("^[A-Z0-9]{6}$"))) {
            return Result.failure(IllegalArgumentException("Enter a valid 6-character challenge code."))
        }

        val inviteRef = db.collection("challengeInvites").document(code)
        return try {
            val inviteSnap = inviteRef.get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalArgumentException("Challenge invite code '$code' not found."))
            }
            val challengeId = inviteSnap.getString("challengeId")
                ?: return Result.failure(IllegalStateException("Challenge reference missing."))
            val title = inviteSnap.getString("title") ?: "Challenge"

            val challengeRef = db.collection("challenges").document(challengeId)
            val safeName = displayName.trim().ifBlank { "Achiever" }.take(100)
            challengeRef.update(
                mapOf(
                    "participantIds" to FieldValue.arrayUnion(uid),
                    "participantNames.$uid" to safeName,
                    "participantProgress.$uid" to currentProgress.coerceAtLeast(0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(title)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, inviteRef.path)
            Result.failure(e)
        }
    }

    suspend fun syncChallengeProgress(
        challengeId: String,
        displayName: String,
        progressValue: Int
    ): Result<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("challenges").document(challengeId)
        return try {
            docRef.update(
                mapOf(
                    "participantNames.$uid" to displayName.trim().ifBlank { "Achiever" }.take(100),
                    "participantProgress.$uid" to progressValue.coerceAtLeast(0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteChallenge(challengeId: String, inviteCode: String): Result<Unit> {
        requireUserId()
        val challengeRef = db.collection("challenges").document(challengeId)
        val inviteRef = db.collection("challengeInvites").document(inviteCode)
        return try {
            runCatching { inviteRef.delete().await() }
            challengeRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, challengeRef.path)
            Result.failure(e)
        }
    }

    private fun generateInviteCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..6).map { alphabet.random() }.joinToString("")
    }

    /**
     * Permanently deletes all cloud documents belonging to the currently signed-in user
     * across all subcollections and the root user profile document (Google Play Data Deletion compliance).
     */
    suspend fun deleteAllUserCloudData(): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("No signed-in user"))

        return try {
            val userDoc = db.collection("users").document(uid)
            val subcollections = listOf(
                "tasks",
                "habits",
                "goals",
                "routines",
                "focusSessions",
                "rickyMessages",
                "meals",
                "wellnessLogs"
            )
            for (sub in subcollections) {
                val snap = userDoc.collection(sub).get().await()
                for (doc in snap.documents) {
                    doc.reference.delete().await()
                }
            }
            val joinedChallenges = db.collection("challenges")
                .whereArrayContains("participantIds", uid)
                .get()
                .await()
            for (doc in joinedChallenges.documents) {
                if (doc.getString("creatorId") == uid) {
                    val code = doc.getString("inviteCode")
                    if (!code.isNullOrBlank()) {
                        runCatching { db.collection("challengeInvites").document(code).delete().await() }
                    }
                    doc.reference.delete().await()
                }
            }
            userDoc.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid")
            Result.failure(e)
        }
    }
}

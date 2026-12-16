package com.example

import com.example.data.local.Converters
import com.example.data.local.dao.GoalDao
import com.example.data.local.dao.HabitDao
import com.example.data.local.entity.GoalEntity
import com.example.data.local.entity.HabitEntity
import com.example.data.model.GoalItem
import com.example.data.model.HabitItem
import com.example.data.repository.LocalGoalRepository
import com.example.data.repository.LocalHabitRepository
import com.example.ui.viewmodel.GoalViewModel
import com.example.ui.viewmodel.HabitViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/**
 * Pure JVM deterministic verification for Room TypeConverters, Entity mappers,
 * LocalHabitRepository, LocalGoalRepository, HabitViewModel, and GoalViewModel.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GoalAndHabitPersistenceUnitTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeHabitDao: FakeHabitDao
    private lateinit var fakeGoalDao: FakeGoalDao
    private lateinit var habitRepository: LocalHabitRepository
    private lateinit var goalRepository: LocalGoalRepository

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        fakeHabitDao = FakeHabitDao()
        fakeGoalDao = FakeGoalDao()
        habitRepository = LocalHabitRepository(fakeHabitDao, testDispatcher)
        goalRepository = LocalGoalRepository(fakeGoalDao, testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun converters_preservePipesBackslashesAndPlainDates() {
        val converters = Converters()
        val raw = listOf("Step 1 | Setup", "Path \\ Windows", "2026-11-23")
        val encoded = converters.fromStringList(raw)
        val decoded = converters.toStringList(encoded)
        assertEquals(raw, decoded)

        // Legacy unescaped pipe string compatibility
        assertEquals(
            listOf("2026-11-21", "2026-11-22"),
            converters.toStringList("2026-11-21|2026-11-22")
        )
    }

    @Test
    fun habitAndGoalEntityMappers_roundTripCleanly() {
        val habit = HabitEntity(
            id = "h1",
            userId = "u1",
            title = "Meditate",
            frequency = "DAILY",
            completedDates = listOf("2026-11-23"),
            currentStreak = 1,
            bestStreak = 3
        )
        val habitRoundTrip = HabitEntity.fromHabitItem(habit.toHabitItem())
        assertEquals(habit.id, habitRoundTrip.id)
        assertEquals(habit.title, habitRoundTrip.title)
        assertEquals(habit.completedDates, habitRoundTrip.completedDates)
        assertEquals(habit.currentStreak, habitRoundTrip.currentStreak)

        val goal = GoalEntity(
            id = "g1",
            userId = "u1",
            title = "Launch App",
            category = "Career",
            progress = 50,
            completed = false,
            milestones = listOf("Design", "Build"),
            completedMilestones = listOf("Design")
        )
        val goalRoundTrip = GoalEntity.fromGoalItem(goal.toGoalItem())
        assertEquals(goal.id, goalRoundTrip.id)
        assertEquals(goal.title, goalRoundTrip.title)
        assertEquals(goal.milestones, goalRoundTrip.milestones)
        assertEquals(goal.completedMilestones, goalRoundTrip.completedMilestones)
        assertEquals(50, goalRoundTrip.progress)
    }

    @Test
    fun habitRepositoryAndViewModel_trackStreaksAndCompletionRates() = runTest(testDispatcher) {
        val vm = HabitViewModel(habitRepository, currentUserId = "u1")
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect {}
        }

        val today = LocalDate.now().toString()
        val yesterday = LocalDate.now().minusDays(1).toString()

        val h1 = habitRepository.createHabit(title = "Read 20m", userId = "u1", id = "h1")
        habitRepository.createHabit(title = "Walk 8k", userId = "u1", id = "h2")

        // Mark yesterday and today on h1 -> 2 day consecutive streak
        habitRepository.toggleHabitCompletion(h1.id, yesterday)
        vm.toggleHabitCompletion(h1.id, today)
        advanceUntilIdle()

        val updatedH1 = habitRepository.getHabitById(h1.id)
        assertNotNull(updatedH1)
        assertEquals(2, updatedH1!!.currentStreak)
        assertEquals(2, updatedH1.bestStreak)

        val state = vm.uiState.first { it.completedCount == 1 && it.totalCount == 2 }
        assertEquals(0.5f, state.completionRate, 0.01f)
        assertTrue(state.completedHabitIds.contains("h1"))
    }

    @Test
    fun goalRepositoryAndViewModel_recalculateMilestonesProgressAndFilters() = runTest(testDispatcher) {
        val vm = GoalViewModel(goalRepository, currentUserId = "u1")
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect {}
        }

        vm.createGoal(
            title = "Master Android Room",
            category = "Career",
            milestones = listOf("Entity", "DAO", "Repository", "ViewModel"),
            id = "goal_1"
        )?.join()
        vm.createGoal(
            title = "Run 10K",
            category = "Fitness",
            milestones = listOf("5K", "10K"),
            id = "goal_2"
        )?.join()
        advanceUntilIdle()

        // Complete 2 of 4 milestones -> 50%
        vm.toggleMilestone("goal_1", "Entity").join()
        vm.toggleMilestone("goal_1", "DAO").join()
        var g1 = goalRepository.getGoalById("goal_1")!!
        assertEquals(50, g1.progress)
        assertFalse(g1.completed)

        // Complete remaining milestones -> 100%, completed = true
        vm.toggleMilestone("goal_1", "Repository").join()
        vm.toggleMilestone("goal_1", "ViewModel").join()
        g1 = goalRepository.getGoalById("goal_1")!!
        assertEquals(100, g1.progress)
        assertTrue(g1.completed)

        vm.updateProgress("goal_2", 40, false).join()
        advanceUntilIdle()

        val state = vm.uiState.first { it.completedCount == 1 && it.totalCount == 2 }
        assertEquals(1, state.activeCount)
        assertEquals(70, state.averageProgress) // (100 + 40) / 2

        vm.filterByCategory("Fitness")
        val fitnessOnly = vm.uiState.first { it.selectedCategory == "Fitness" && it.filteredGoals.size == 1 }
        assertEquals("goal_2", fitnessOnly.filteredGoals.first().id)

        vm.syncWithCloud(
            listOf(GoalItem(id = "cloud_1", userId = "u1", title = "Synced Goal", progress = 90))
        ).join()
        assertEquals("Synced Goal", goalRepository.getGoalById("cloud_1")?.title)
    }

    private class FakeHabitDao : HabitDao {
        private val items = MutableStateFlow<List<HabitEntity>>(emptyList())

        override fun getAllActiveHabits(): Flow<List<HabitEntity>> =
            items.map { list -> list.filter { !it.isArchived }.sortedByDescending { it.createdAtTimestamp } }

        override fun getActiveHabitsForUser(userId: String): Flow<List<HabitEntity>> =
            items.map { list -> list.filter { it.userId == userId && !it.isArchived }.sortedByDescending { it.createdAtTimestamp } }

        override fun getAllHabits(): Flow<List<HabitEntity>> = items

        override suspend fun getHabitById(id: String): HabitEntity? = items.value.find { it.id == id }

        override fun getHabitByIdFlow(id: String): Flow<HabitEntity?> =
            items.map { list -> list.find { it.id == id } }

        override suspend fun insertHabit(habit: HabitEntity) {
            items.update { curr -> curr.filterNot { it.id == habit.id } + habit }
        }

        override suspend fun insertHabits(habits: List<HabitEntity>) {
            items.update { curr ->
                val incomingIds = habits.map { it.id }.toSet()
                curr.filterNot { it.id in incomingIds } + habits
            }
        }

        override suspend fun updateHabit(habit: HabitEntity) = insertHabit(habit)

        override suspend fun deleteHabit(habit: HabitEntity) {
            items.update { curr -> curr.filterNot { it.id == habit.id } }
        }

        override suspend fun deleteHabitById(id: String): Int {
            val before = items.value.size
            items.update { curr -> curr.filterNot { it.id == id } }
            return before - items.value.size
        }

        override suspend fun setHabitArchived(id: String, isArchived: Boolean, timestamp: Long) {
            items.update { curr ->
                curr.map { if (it.id == id) it.copy(isArchived = isArchived, updatedAtTimestamp = timestamp) else it }
            }
        }

        override suspend fun clearHabitsForUser(userId: String) {
            items.update { curr -> curr.filterNot { it.userId == userId } }
        }

        override suspend fun clearAllHabits() {
            items.value = emptyList()
        }
    }

    private class FakeGoalDao : GoalDao {
        private val items = MutableStateFlow<List<GoalEntity>>(emptyList())

        override fun getAllActiveGoals(): Flow<List<GoalEntity>> =
            items.map { list -> list.filter { !it.isArchived }.sortedBy { it.completed } }

        override fun getActiveGoalsForUser(userId: String): Flow<List<GoalEntity>> =
            items.map { list -> list.filter { it.userId == userId && !it.isArchived }.sortedBy { it.completed } }

        override fun getGoalsByCompletionStatus(userId: String, completed: Boolean): Flow<List<GoalEntity>> =
            items.map { list -> list.filter { it.userId == userId && it.completed == completed && !it.isArchived } }

        override fun getGoalsByCategory(userId: String, category: String): Flow<List<GoalEntity>> =
            items.map { list -> list.filter { it.userId == userId && it.category == category && !it.isArchived } }

        override fun getAllGoals(): Flow<List<GoalEntity>> = items

        override suspend fun getGoalById(id: String): GoalEntity? = items.value.find { it.id == id }

        override fun getGoalByIdFlow(id: String): Flow<GoalEntity?> =
            items.map { list -> list.find { it.id == id } }

        override suspend fun insertGoal(goal: GoalEntity) {
            items.update { curr -> curr.filterNot { it.id == goal.id } + goal }
        }

        override suspend fun insertGoals(goals: List<GoalEntity>) {
            items.update { curr ->
                val incomingIds = goals.map { it.id }.toSet()
                curr.filterNot { it.id in incomingIds } + goals
            }
        }

        override suspend fun updateGoal(goal: GoalEntity) = insertGoal(goal)

        override suspend fun deleteGoal(goal: GoalEntity) {
            items.update { curr -> curr.filterNot { it.id == goal.id } }
        }

        override suspend fun deleteGoalById(id: String): Int {
            val before = items.value.size
            items.update { curr -> curr.filterNot { it.id == id } }
            return before - items.value.size
        }

        override suspend fun updateGoalProgress(id: String, progress: Int, completed: Boolean, timestamp: Long) {
            items.update { curr ->
                curr.map { if (it.id == id) it.copy(progress = progress, completed = completed, updatedAtTimestamp = timestamp) else it }
            }
        }

        override suspend fun setGoalArchived(id: String, isArchived: Boolean, timestamp: Long) {
            items.update { curr ->
                curr.map { if (it.id == id) it.copy(isArchived = isArchived, updatedAtTimestamp = timestamp) else it }
            }
        }

        override suspend fun clearGoalsForUser(userId: String) {
            items.update { curr -> curr.filterNot { it.userId == userId } }
        }

        override suspend fun clearAllGoals() {
            items.value = emptyList()
        }
    }
}

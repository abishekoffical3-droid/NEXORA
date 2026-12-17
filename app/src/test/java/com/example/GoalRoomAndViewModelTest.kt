package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.NexoraDatabase
import com.example.data.local.entity.GoalEntity
import com.example.data.model.GoalItem
import com.example.data.repository.LocalGoalRepository
import com.example.ui.viewmodel.GoalViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GoalRoomAndViewModelTest {

    private lateinit var db: NexoraDatabase
    private lateinit var repository: LocalGoalRepository
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, NexoraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = LocalGoalRepository(db.goalDao(), testDispatcher)
    }

    @After
    @Throws(IOException::class)
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun testInsertRetrieveAndRoundTripMilestonesWithSpecialCharacters() = runTest(testDispatcher) {
        val milestones = listOf("Phase 1 | Setup", "Phase 2 \\ Build", "Launch")
        val goal = GoalEntity(
            id = "goal_1",
            userId = "user_abc",
            title = "Ship Nexora v2.0",
            description = "Full release",
            targetDate = "2026-12-31",
            category = "Career",
            progress = 33,
            completed = false,
            milestones = milestones,
            completedMilestones = listOf("Phase 1 | Setup")
        )

        db.goalDao().insertGoal(goal)
        val retrieved = db.goalDao().getGoalById("goal_1")

        assertNotNull(retrieved)
        assertEquals("Ship Nexora v2.0", retrieved?.title)
        assertEquals(milestones, retrieved?.milestones)
        assertEquals(listOf("Phase 1 | Setup"), retrieved?.completedMilestones)
        assertTrue(retrieved!!.isMilestoneCompleted("Phase 1 | Setup"))
        assertFalse(retrieved.isMilestoneCompleted("Launch"))
    }

    @Test
    fun testDaoQueriesFilterByUserArchiveStatusAndDelete() = runTest(testDispatcher) {
        val g1 = GoalEntity(id = "g1", userId = "u1", title = "Run 5K", category = "Fitness")
        val g2 = GoalEntity(id = "g2", userId = "u1", title = "Read 12 Books", category = "Growth", isArchived = true)
        val g3 = GoalEntity(id = "g3", userId = "u2", title = "Other User Goal", category = "Career")

        db.goalDao().insertGoals(listOf(g1, g2, g3))

        val u1Active = db.goalDao().getActiveGoalsForUser("u1").first()
        assertEquals(1, u1Active.size)
        assertEquals("g1", u1Active.first().id)

        db.goalDao().setGoalArchived("g1", true)
        val afterArchive = db.goalDao().getActiveGoalsForUser("u1").first()
        assertTrue(afterArchive.isEmpty())

        db.goalDao().deleteGoalById("g1")
        assertNull(db.goalDao().getGoalById("g1"))
    }

    @Test
    fun testRepositoryMilestoneToggleRecalculatesProgressAndCompletion() = runTest(testDispatcher) {
        val goal = repository.createGoal(
            title = "Master Kotlin",
            category = "Career",
            milestones = listOf("Coroutines", "Compose", "Room", "Tests"),
            userId = "user_123"
        )

        // Complete 2 of 4 -> 50%
        repository.toggleGoalMilestone(goal.id, "Coroutines")
        val halfway = repository.toggleGoalMilestone(goal.id, "Compose")
        assertNotNull(halfway)
        assertEquals(50, halfway!!.progress)
        assertFalse(halfway.completed)

        // Complete remaining 2 -> 100% & completed = true
        repository.toggleGoalMilestone(goal.id, "Room")
        val done = repository.toggleGoalMilestone(goal.id, "Tests")
        assertEquals(100, done!!.progress)
        assertTrue(done.completed)

        // Untoggle one -> 75% & completed = false
        val reverted = repository.toggleGoalMilestone(goal.id, "Tests")
        assertEquals(75, reverted!!.progress)
        assertFalse(reverted.completed)
    }

    @Test
    fun testViewModelManagesGoalsStatsAndFilters() = runTest(testDispatcher) {
        val viewModel = GoalViewModel(repository, currentUserId = "user_vm")
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }

        viewModel.createGoal(
            title = "Build Habit Tracker",
            category = "Career",
            milestones = listOf("Entity", "DAO"),
            id = "goal_vm_1"
        )?.join()

        viewModel.createGoal(
            title = "Half Marathon",
            category = "Fitness",
            milestones = listOf("10K", "15K", "21K"),
            id = "goal_vm_2"
        )?.join()
        advanceUntilIdle()

        // Complete goal_vm_1 milestones via ViewModel
        viewModel.toggleMilestone("goal_vm_1", "Entity").join()
        viewModel.toggleMilestone("goal_vm_1", "DAO").join()
        viewModel.updateProgress("goal_vm_2", 50, false).join()
        advanceUntilIdle()

        val state = viewModel.uiState.first {
            it.completedCount == 1 && it.totalCount == 2 && it.averageProgress == 75
        }
        assertEquals(1, state.activeCount)
        assertEquals(1, state.completedCount)
        assertEquals(75, state.averageProgress) // (100 + 50) / 2

        // Filter by category
        viewModel.filterByCategory("Fitness")
        val fitnessState = viewModel.uiState.first { it.selectedCategory == "Fitness" && it.filteredGoals.size == 1 }
        assertEquals("goal_vm_2", fitnessState.filteredGoals.first().id)

        // Filter completed only
        viewModel.filterByCategory(null)
        viewModel.setShowCompletedOnly(true)
        val completedOnlyState = viewModel.uiState.first { it.showCompletedOnly && it.filteredGoals.size == 1 }
        assertEquals("goal_vm_1", completedOnlyState.filteredGoals.first().id)

        // Sync from cloud
        viewModel.syncWithCloud(
            listOf(
                GoalItem(
                    id = "cloud_goal_1",
                    userId = "user_vm",
                    title = "Cloud Synced Goal",
                    progress = 80
                )
            )
        ).join()
        val syncedGoal = repository.getGoalById("cloud_goal_1")
        assertNotNull(syncedGoal)
        assertEquals("Cloud Synced Goal", syncedGoal!!.title)
        assertEquals(80, syncedGoal.progress)
    }
}

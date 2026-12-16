package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.GoalEntity
import com.example.data.model.GoalItem
import com.example.data.repository.LocalGoalRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.roundToInt

/**
 * UI State for Personal Goal Management backed by Room SQLite database.
 */
data class GoalUiState(
    val goals: List<GoalEntity> = emptyList(),
    val filteredGoals: List<GoalEntity> = emptyList(),
    val selectedCategory: String? = null,
    val showCompletedOnly: Boolean = false,
    val activeCount: Int = 0,
    val completedCount: Int = 0,
    val totalCount: Int = 0,
    val averageProgress: Int = 0,
    val isLoading: Boolean = false,
    val userMessage: String? = null
)

/**
 * ViewModel managing goal creation, milestone completion, progress tracking, and Room persistence.
 */
class GoalViewModel(
    private val localGoalRepository: LocalGoalRepository,
    private val currentUserId: String = ""
) : ViewModel() {

    private val _selectedCategory = MutableStateFlow<String?>(null)
    val selectedCategory: StateFlow<String?> = _selectedCategory.asStateFlow()

    private val _showCompletedOnly = MutableStateFlow(false)
    val showCompletedOnly: StateFlow<Boolean> = _showCompletedOnly.asStateFlow()

    private val _userMessage = MutableStateFlow<String?>(null)
    val userMessage: StateFlow<String?> = _userMessage.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val goalsFlow = if (currentUserId.isNotBlank()) {
        localGoalRepository.getActiveGoalsForUser(currentUserId)
    } else {
        localGoalRepository.allActiveGoals
    }

    /**
     * Reactive UI state combining Room goal entities with active category/completion filters and stats.
     */
    val uiState: StateFlow<GoalUiState> = combine(
        goalsFlow,
        _selectedCategory,
        _showCompletedOnly,
        _userMessage,
        _isLoading
    ) { goals, category, completedOnly, message, loading ->
        val filtered = goals.filter { goal ->
            val matchesCategory = category.isNullOrBlank() || goal.category.equals(category, ignoreCase = true)
            val matchesCompleted = !completedOnly || goal.completed
            matchesCategory && matchesCompleted
        }

        val completedCount = goals.count { it.completed }
        val activeCount = goals.size - completedCount
        val avgProgress = if (goals.isNotEmpty()) {
            goals.map { it.progress }.average().roundToInt().coerceIn(0, 100)
        } else {
            0
        }

        GoalUiState(
            goals = goals,
            filteredGoals = filtered,
            selectedCategory = category,
            showCompletedOnly = completedOnly,
            activeCount = activeCount,
            completedCount = completedCount,
            totalCount = goals.size,
            averageProgress = avgProgress,
            isLoading = loading,
            userMessage = message
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = GoalUiState()
    )

    fun createGoal(
        title: String,
        description: String? = null,
        targetDate: String? = null,
        category: String = "Growth",
        milestones: List<String> = emptyList(),
        id: String = UUID.randomUUID().toString()
    ): Job? {
        if (title.isBlank()) return null
        return viewModelScope.launch {
            _isLoading.value = true
            try {
                val created = localGoalRepository.createGoal(
                    title = title,
                    description = description,
                    targetDate = targetDate,
                    category = category,
                    milestones = milestones,
                    userId = currentUserId,
                    id = id
                )
                _userMessage.value = "Goal \"${created.title}\" created!"
            } catch (e: Exception) {
                _userMessage.value = "Failed to create goal: ${e.localizedMessage ?: "Unknown error"}"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun toggleMilestone(goalId: String, milestone: String): Job = viewModelScope.launch {
        try {
            val updated = localGoalRepository.toggleGoalMilestone(goalId, milestone)
            if (updated != null) {
                _userMessage.value = if (updated.completed) {
                    "Goal \"${updated.title}\" completed!"
                } else {
                    "Updated progress to ${updated.progress}%"
                }
            }
        } catch (e: Exception) {
            _userMessage.value = "Failed to toggle milestone: ${e.localizedMessage ?: "Unknown error"}"
        }
    }

    fun updateProgress(
        goalId: String,
        newProgress: Int,
        completed: Boolean = newProgress >= 100
    ): Job = viewModelScope.launch {
        try {
            val updated = localGoalRepository.updateGoalProgress(goalId, newProgress, completed)
            if (updated != null) {
                _userMessage.value = if (updated.completed) {
                    "Goal \"${updated.title}\" marked complete!"
                } else {
                    "Progress updated to ${updated.progress}%"
                }
            }
        } catch (e: Exception) {
            _userMessage.value = "Failed to update goal progress: ${e.localizedMessage ?: "Unknown error"}"
        }
    }

    fun deleteGoal(goalId: String): Job = viewModelScope.launch {
        try {
            localGoalRepository.deleteGoal(goalId)
            _userMessage.value = "Goal deleted"
        } catch (e: Exception) {
            _userMessage.value = "Failed to delete goal: ${e.localizedMessage ?: "Unknown error"}"
        }
    }

    fun archiveGoal(goalId: String): Job = viewModelScope.launch {
        try {
            localGoalRepository.archiveGoal(goalId)
            _userMessage.value = "Goal archived"
        } catch (e: Exception) {
            _userMessage.value = "Failed to archive goal"
        }
    }

    fun filterByCategory(category: String?) {
        _selectedCategory.value = category
    }

    fun setShowCompletedOnly(completedOnly: Boolean) {
        _showCompletedOnly.value = completedOnly
    }

    fun clearUserMessage() {
        _userMessage.value = null
    }

    fun syncWithCloud(cloudGoals: List<GoalItem>): Job = viewModelScope.launch {
        try {
            localGoalRepository.syncFromCloud(cloudGoals)
        } catch (_: Exception) {
        }
    }
}

/**
 * Factory class for instantiating [GoalViewModel] with dependencies.
 */
class GoalViewModelFactory(
    private val localGoalRepository: LocalGoalRepository,
    private val currentUserId: String = ""
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(GoalViewModel::class.java)) {
            return GoalViewModel(localGoalRepository, currentUserId) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

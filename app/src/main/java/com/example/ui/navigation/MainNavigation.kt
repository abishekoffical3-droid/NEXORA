package com.example.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.RickyAiService
import com.example.data.local.NexoraDatabase
import com.example.data.repository.LocalGoalRepository
import com.example.data.repository.LocalHabitRepository
import com.example.data.repository.LocalMusicRepository
import com.example.data.repository.NexoraPreferences
import com.example.data.repository.NexoraRepository
import com.example.data.repository.PreferencesRepository
import com.example.data.repository.SocialFeedRepository
import com.example.ui.components.LocalMusicMiniPlayer
import com.example.ui.components.LocalMusicQueueSheet
import com.example.ui.components.RickyChatOverlay
import com.example.ui.components.RickyFloatingButton
import com.example.ui.screens.focus.FocusTimerDialog
import com.example.ui.screens.food.FoodAnalyzerCameraScreen
import com.example.ui.screens.home.HomeScreen
import com.example.ui.screens.hub.AdvancedHubScreen
import com.example.ui.screens.planner.PlannerScreen
import com.example.ui.screens.profile.ProfileScreen
import com.example.ui.screens.progress.ProgressScreen
import com.example.ui.screens.reels.ReelsScreen
import com.example.ui.screens.settings.SettingsScreen
import com.example.ui.screens.steps.StepDashboardScreen
import com.example.ui.theme.AppStrings
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.NexoraPurpleHighlight
import com.example.ui.theme.NexoraPurplePrimary
import com.example.ui.viewmodel.GoalViewModel
import com.example.ui.viewmodel.GoalViewModelFactory
import com.example.ui.viewmodel.HabitViewModel
import com.example.ui.viewmodel.HabitViewModelFactory
import com.example.ui.viewmodel.LocalMusicViewModel
import com.example.ui.viewmodel.LocalMusicViewModelFactory
import com.example.util.AdvancedFeaturesManager
import com.example.util.AppUpdateBroadcastManager
import com.example.util.GitHubReleaseUpdateChecker
import com.example.util.GpsRunTracker
import com.example.util.HealthConnectManager
import com.example.util.LocalMusicPlayerController
import com.example.util.NotificationHelper
import com.example.util.PlayStoreIntegrationManager
import com.example.util.StepCounterService
import com.example.util.StepTracker
import com.example.util.UpdateCheckState
import com.example.util.VoiceManager
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

enum class MainTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Default.Home),
    FITNESS("Fitness", Icons.AutoMirrored.Filled.DirectionsRun),
    REELS("Reels", Icons.Default.PlayCircleFilled),
    PLANNER("Planner", Icons.Default.CalendarMonth),
    PROFILE("Profile", Icons.Default.Person);

    fun localizedLabel(strings: AppStrings): String = when (this) {
        HOME -> strings.navHome
        FITNESS -> strings.navSteps
        REELS -> "Reels"
        PLANNER -> strings.navPlanner
        PROFILE -> strings.navProfile
    }
}

enum class FitnessSection(val label: String) {
    STEPS("Steps & Map"),
    FOOD_AI("Food AI"),
    HUB("Hub & Music"),
    PROGRESS("Progress")
}

@Composable
fun MainNavigation(
    repository: NexoraRepository,
    preferencesRepository: PreferencesRepository,
    rickyAiService: RickyAiService,
    stepTracker: StepTracker,
    featuresManager: AdvancedFeaturesManager,
    voiceManager: VoiceManager,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings = LocalAppStrings.current
    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var fitnessSection by remember { mutableStateOf(FitnessSection.STEPS) }
    var showSettingsSubpage by remember { mutableStateOf(false) }

    var showRickyOverlay by remember { mutableStateOf(false) }
    var showFocusTimerDialog by remember { mutableStateOf(false) }
    var showMusicSheet by remember { mutableStateOf(false) }
    var availableGitHubUpdate by remember { mutableStateOf<UpdateCheckState.GitHubUpdateAvailable?>(null) }
    var pendingBroadcastNonce by remember { mutableStateOf<String?>(null) }

    val playStoreManager = remember(context) { PlayStoreIntegrationManager(context) }
    val broadcastManager = remember(context) { AppUpdateBroadcastManager(context) }
    val healthConnectManager = remember(context) { HealthConnectManager(context) }
    val socialRepository = remember(context) { SocialFeedRepository(context) }
    val gpsRunTracker = remember(context) { GpsRunTracker.getInstance(context) }

    // Local Room SQLite persistence for Habits, Goals, and Offline Music Library
    val currentUid = remember { Firebase.auth.currentUser?.uid.orEmpty() }
    val nexoraDatabase = remember(context) { NexoraDatabase.getInstance(context) }
    val localHabitRepository = remember(nexoraDatabase) { LocalHabitRepository(nexoraDatabase.habitDao()) }
    val localGoalRepository = remember(nexoraDatabase) { LocalGoalRepository(nexoraDatabase.goalDao()) }
    val localMusicRepository = remember(nexoraDatabase) { LocalMusicRepository(nexoraDatabase.localTrackDao()) }
    val musicPlayerController = remember(context) { LocalMusicPlayerController.getInstance(context) }
    val habitViewModel: HabitViewModel = viewModel(
        key = "habits_$currentUid",
        factory = HabitViewModelFactory(localHabitRepository, currentUid)
    )
    val goalViewModel: GoalViewModel = viewModel(
        key = "goals_$currentUid",
        factory = GoalViewModelFactory(localGoalRepository, currentUid)
    )
    val musicViewModel: LocalMusicViewModel = viewModel(
        key = "music_library",
        factory = LocalMusicViewModelFactory(localMusicRepository, musicPlayerController)
    )
    val habitUiState by habitViewModel.uiState.collectAsStateWithLifecycle()
    val goalUiState by goalViewModel.uiState.collectAsStateWithLifecycle()
    val musicUiState by musicViewModel.uiState.collectAsStateWithLifecycle()

    // Live streams from repository
    val profile by repository.observeUserProfile().collectAsState(initial = null)
    val publicProfile by socialRepository.observePublicProfile(currentUid).collectAsState(initial = null)
    val tasks by repository.observeTasks().collectAsState(initial = emptyList())
    val habits by repository.observeHabits().collectAsState(initial = emptyList())
    val goals by repository.observeGoals().collectAsState(initial = emptyList())
    val routines by repository.observeRoutines().collectAsState(initial = emptyList())
    val focusSessions by repository.observeFocusSessions().collectAsState(initial = emptyList())
    val rickyMessages by repository.observeRickyMessages().collectAsState(initial = emptyList())
    val loggedMeals by repository.observeLoggedMeals().collectAsState(initial = emptyList())
    val wellnessLogs by repository.observeWellnessLogs().collectAsState(initial = emptyList())
    val challenges by repository.observeChallenges().collectAsState(initial = emptyList())
    val preferences by preferencesRepository.preferencesFlow.collectAsState(initial = NexoraPreferences())
    val stepStats by stepTracker.stepStats.collectAsState()
    val hubState by featuresManager.hubState.collectAsState()

    LaunchedEffect(currentUid, profile?.displayName) {
        if (currentUid.isNotBlank() && profile != null) {
            socialRepository.ensurePublicProfileExists(
                displayName = profile?.displayName.orEmpty(),
                level = profile?.level ?: "Beginner",
                xp = profile?.xp ?: 0,
                streak = profile?.streak ?: 0
            )
        }
    }

    LaunchedEffect(habits) {
        if (habits.isNotEmpty()) {
            habitViewModel.syncWithCloud(habits)
        }
    }
    LaunchedEffect(goals) {
        if (goals.isNotEmpty()) {
            goalViewModel.syncWithCloud(goals)
        }
    }

    val effectiveHabits = remember(habits, habitUiState.habits) {
        if (habitUiState.habits.isNotEmpty()) {
            habitUiState.habits.map { it.toHabitItem() }
        } else {
            habits
        }
    }
    val effectiveGoals = remember(goals, goalUiState.goals) {
        if (goalUiState.goals.isNotEmpty()) {
            goalUiState.goals.map { it.toGoalItem() }
        } else {
            goals
        }
    }

    val todayStr = remember { LocalDate.now().toString() }
    val todayConsumedKcal = remember(loggedMeals, todayStr) {
        loggedMeals.filter { it.date == todayStr }.sumOf { it.calories }
    }

    val suggestedActivityBadge = remember(stepStats.stepsToday, stepStats.distanceKm, profile?.streak) {
        val parts = mutableListOf<String>()
        if (stepStats.stepsToday > 0) {
            parts.add("%,d steps (%.2f km)".format(Locale.US, stepStats.stepsToday, stepStats.distanceKm))
        }
        val streak = profile?.streak ?: 0
        if (streak > 0) {
            parts.add("${streak}d streak")
        }
        parts.joinToString(" • ")
    }

    suspend fun syncTodayWellness() {
        val st = stepTracker.stepStats.value
        val hub = featuresManager.hubState.value
        val mealsCals = loggedMeals.filter { it.date == todayStr }.sumOf { it.calories }
        repository.upsertDailyWellnessLog(
            date = todayStr,
            waterMl = hub.waterIntakeMl,
            sleepHours = hub.sleepDurationHours,
            sleepQuality = hub.sleepQualityScore,
            bedtime = hub.bedtime,
            wakeTime = hub.wakeTime,
            moodEmoji = hub.currentMoodEmoji,
            moodLabel = hub.currentMoodLabel,
            stepsCount = st.stepsToday,
            caloriesConsumed = mealsCals
        )
    }

    LaunchedEffect(
        stepStats.stepsToday / 250,
        hubState.waterIntakeMl,
        hubState.sleepDurationHours,
        hubState.currentMoodLabel,
        todayConsumedKcal
    ) {
        syncTodayWellness()
    }

    LaunchedEffect(Unit) {
        playStoreManager.checkForPlayOrGitHubUpdate(scope) { state ->
            if (state is UpdateCheckState.GitHubUpdateAvailable) {
                availableGitHubUpdate = state
            }
        }
    }

    LaunchedEffect(currentUid) {
        if (currentUid.isNotBlank()) {
            broadcastManager.observeLatestBroadcast().collect { broadcast ->
                if (broadcast != null && broadcastManager.shouldTriggerForDevice(broadcast)) {
                    pendingBroadcastNonce = broadcast.broadcastNonce
                    availableGitHubUpdate = UpdateCheckState.GitHubUpdateAvailable(
                        versionTag = broadcast.versionTag,
                        releaseTitle = broadcast.title,
                        releaseNotes = broadcast.message,
                        downloadUrl = broadcast.downloadUrl,
                        isDirectApkAsset = broadcast.downloadUrl.endsWith(".apk", ignoreCase = true)
                    )
                    NotificationHelper.showUpdateNotification(
                        context = context,
                        title = broadcast.title,
                        message = broadcast.message,
                        downloadUrl = broadcast.downloadUrl
                    )
                }
            }
        }
    }

    // Sub-screen BackHandler compliance
    if (showSettingsSubpage) {
        BackHandler { showSettingsSubpage = false }
    } else if (currentTab == MainTab.FITNESS && fitnessSection != FitnessSection.STEPS) {
        BackHandler { fitnessSection = FitnessSection.STEPS }
    } else if (currentTab != MainTab.HOME) {
        BackHandler { currentTab = MainTab.HOME }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                LocalMusicMiniPlayer(
                    uiState = musicUiState,
                    onTogglePlayPause = { musicViewModel.togglePlayPause() },
                    onSkipNext = { musicViewModel.skipNext() },
                    onOpenPlayer = { showMusicSheet = true }
                )

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outline,
                            RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                        )
                        .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MainTab.entries.forEach { tab ->
                            val isSelected = currentTab == tab && !showSettingsSubpage
                            val tabTitle = tab.localizedLabel(strings)
                            val isCenterReels = tab == MainTab.REELS

                            if (isCenterReels) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 52.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable {
                                            showSettingsSubpage = false
                                            currentTab = tab
                                        }
                                        .padding(vertical = 4.dp)
                                        .testTag("nav_tab_${tab.name.lowercase()}")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 52.dp, height = 34.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                if (isSelected) Brush.linearGradient(
                                                    listOf(NexoraPurplePrimary, Color(0xFFEC4899))
                                                ) else Brush.linearGradient(
                                                    listOf(
                                                        NexoraPurplePrimary.copy(alpha = 0.25f),
                                                        NexoraPurpleHighlight.copy(alpha = 0.22f)
                                                    )
                                                )
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = tab.icon,
                                            contentDescription = tabTitle,
                                            tint = if (isSelected) Color.White else NexoraPurpleHighlight,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = tabTitle,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) NexoraPurpleHighlight else MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            } else {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 52.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                            else Color.Transparent
                                        )
                                        .clickable {
                                            showSettingsSubpage = false
                                            currentTab = tab
                                        }
                                        .padding(vertical = 6.dp)
                                        .testTag("nav_tab_${tab.name.lowercase()}")
                                ) {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tabTitle,
                                        tint = if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = tabTitle,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 11.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (showSettingsSubpage) {
                SettingsScreen(
                    preferencesRepository = preferencesRepository,
                    repository = repository,
                    rickyAiService = rickyAiService,
                    onBack = { showSettingsSubpage = false }
                )
            } else {
                when (currentTab) {
                    MainTab.HOME -> {
                        HomeScreen(
                            profile = profile,
                            tasks = tasks,
                            habits = effectiveHabits,
                            focusSessions = focusSessions,
                            repository = repository,
                            habitViewModel = habitViewModel,
                            goalViewModel = goalViewModel,
                            onStartFocus = { showFocusTimerDialog = true },
                            onOpenMusicPlayer = { showMusicSheet = true },
                            onNavigateToPlanner = { currentTab = MainTab.PLANNER },
                            onNavigateToProgress = {
                                fitnessSection = FitnessSection.PROGRESS
                                currentTab = MainTab.FITNESS
                            },
                            stepsToday = stepStats.stepsToday,
                            distanceKm = stepStats.distanceKm,
                            isStepTrackingActive = stepStats.isBackgroundServiceRunning,
                            onToggleStepTracking = {
                                if (stepStats.isBackgroundServiceRunning) {
                                    StepCounterService.stop(context)
                                    gpsRunTracker.stopGpsRun()
                                } else {
                                    StepCounterService.start(context)
                                    if (gpsRunTracker.hasLocationPermission()) {
                                        gpsRunTracker.startGpsRun(stepStats.stepsToday)
                                    }
                                }
                            },
                            onNavigateToSteps = {
                                fitnessSection = FitnessSection.STEPS
                                currentTab = MainTab.FITNESS
                            },
                            onNavigateToReels = { currentTab = MainTab.REELS }
                        )
                    }

                    MainTab.FITNESS -> {
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Top clean segmented switcher uniting Steps+Map, Food AI, Hub, Progress
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FitnessSection.entries.forEach { section ->
                                    val selected = fitnessSection == section
                                    Surface(
                                        onClick = { fitnessSection = section },
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) NexoraPurpleHighlight else MaterialTheme.colorScheme.outline
                                        ),
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 44.dp)
                                            .testTag("fitness_section_${section.name.lowercase()}")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                        ) {
                                            Text(
                                                text = section.label,
                                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                                fontSize = 12.sp,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }

                            Box(modifier = Modifier.weight(1f)) {
                                when (fitnessSection) {
                                    FitnessSection.STEPS -> {
                                        StepDashboardScreen(
                                            stepTracker = stepTracker,
                                            healthConnectManager = healthConnectManager,
                                            userName = profile?.displayName ?: "Achiever",
                                            userStreakDays = profile?.streak ?: 0,
                                            onHealthConnectSynced = { snap ->
                                                if (snap.lastNightSleepHours > 0f) {
                                                    val quality = ((snap.lastNightSleepHours / 8f) * 100).toInt().coerceIn(40, 100)
                                                    featuresManager.updateSleep(
                                                        hubState.bedtime,
                                                        hubState.wakeTime,
                                                        snap.lastNightSleepHours,
                                                        quality
                                                    )
                                                }
                                                scope.launch { syncTodayWellness() }
                                            },
                                            onNavigateToFoodAi = { fitnessSection = FitnessSection.FOOD_AI }
                                        )
                                    }

                                    FitnessSection.FOOD_AI -> {
                                        FoodAnalyzerCameraScreen(
                                            rickyAiService = rickyAiService,
                                            loggedMeals = loggedMeals,
                                            stepsCaloriesBurned = stepStats.caloriesKcal,
                                            preferences = preferences,
                                            onSaveNutritionTargets = { cal, prot, carbs, fat ->
                                                scope.launch { preferencesRepository.updateNutritionTargets(cal, prot, carbs, fat) }
                                            },
                                            onLogMealToCloud = { analysis, source ->
                                                featuresManager.logFoodMeal(analysis.calories, analysis.proteinGrams.roundToInt())
                                                scope.launch {
                                                    repository.saveLoggedMeal(analysis = analysis, source = source)
                                                    syncTodayWellness()
                                                }
                                            },
                                            onDeleteLoggedMeal = { mealId ->
                                                scope.launch { repository.deleteLoggedMeal(mealId) }
                                            },
                                            onBack = { fitnessSection = FitnessSection.STEPS }
                                        )
                                    }

                                    FitnessSection.HUB -> {
                                        AdvancedHubScreen(
                                            featuresManager = featuresManager,
                                            voiceManager = voiceManager,
                                            stepTracker = stepTracker,
                                            rickyAiService = rickyAiService,
                                            tasks = tasks,
                                            habits = effectiveHabits,
                                            repository = repository,
                                            userProfile = profile,
                                            challenges = challenges,
                                            appLanguage = preferences.appLanguage,
                                            musicUiState = musicUiState,
                                            musicViewModel = musicViewModel,
                                            onOpenMusicQueue = { showMusicSheet = true },
                                            onWellnessChanged = { scope.launch { syncTodayWellness() } },
                                            onOpenRickyVoiceChat = { showRickyOverlay = true }
                                        )
                                    }

                                    FitnessSection.PROGRESS -> {
                                        ProgressScreen(
                                            profile = profile,
                                            tasks = tasks,
                                            habits = effectiveHabits,
                                            goals = effectiveGoals,
                                            focusSessions = focusSessions,
                                            wellnessLogs = wellnessLogs,
                                            loggedMeals = loggedMeals,
                                            weeklyStepHistory = stepStats.weeklyHistory
                                        )
                                    }
                                }
                            }
                        }
                    }

                    MainTab.REELS -> {
                        ReelsScreen(
                            socialRepository = socialRepository,
                            myPublicProfile = publicProfile,
                            suggestedActivityBadge = suggestedActivityBadge,
                            suggestedMusicTag = musicUiState.currentTrack?.title.orEmpty()
                        )
                    }

                    MainTab.PLANNER -> {
                        PlannerScreen(
                            tasks = tasks,
                            routines = routines,
                            repository = repository
                        )
                    }

                    MainTab.PROFILE -> {
                        ProfileScreen(
                            profile = profile,
                            goals = effectiveGoals,
                            repository = repository,
                            goalViewModel = goalViewModel,
                            socialRepository = socialRepository,
                            suggestedActivityBadge = suggestedActivityBadge,
                            suggestedMusicTag = musicUiState.currentTrack?.title.orEmpty(),
                            onOpenSettings = { showSettingsSubpage = true },
                            onSignOut = onSignOut
                        )
                    }
                }
            }

            // Floating RICKY Assistant Button on non-Reels screens so Reels captions remain completely unobstructed
            if (currentTab != MainTab.REELS || showSettingsSubpage) {
                RickyFloatingButton(
                    onClick = { showRickyOverlay = true },
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 16.dp, bottom = 14.dp)
                )
            }

            if (showRickyOverlay) {
                RickyChatOverlay(
                    onDismiss = { showRickyOverlay = false },
                    repository = repository,
                    rickyAiService = rickyAiService,
                    messages = rickyMessages,
                    userProfile = profile,
                    tasks = tasks,
                    habits = effectiveHabits,
                    goals = effectiveGoals,
                    allowPersonalization = preferences.aiPersonalizationAllowed,
                    appLanguage = preferences.appLanguage,
                    loggedMeals = loggedMeals,
                    wellnessLogs = wellnessLogs,
                    focusSessions = focusSessions,
                    stepsToday = stepStats.stepsToday,
                    voiceManager = voiceManager
                )
            }

            if (showFocusTimerDialog) {
                FocusTimerDialog(
                    tasks = tasks,
                    repository = repository,
                    onDismiss = { showFocusTimerDialog = false }
                )
            }

            if (showMusicSheet) {
                LocalMusicQueueSheet(
                    uiState = musicUiState,
                    musicViewModel = musicViewModel,
                    onDismiss = { showMusicSheet = false }
                )
            }

            availableGitHubUpdate?.let { release ->
                AlertDialog(
                    onDismissRequest = {
                        pendingBroadcastNonce?.let { broadcastManager.markBroadcastSeen(it) }
                        pendingBroadcastNonce = null
                        availableGitHubUpdate = null
                    },
                    title = {
                        Text(
                            text = "Update ${release.versionTag} Ready",
                            fontWeight = FontWeight.Bold
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = release.releaseTitle,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = release.releaseNotes,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                pendingBroadcastNonce?.let { broadcastManager.markBroadcastSeen(it) }
                                pendingBroadcastNonce = null
                                availableGitHubUpdate = null
                                GitHubReleaseUpdateChecker.openDownloadUrl(context, release.downloadUrl)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                        ) {
                            Text("Update Now", fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = {
                                pendingBroadcastNonce?.let { broadcastManager.markBroadcastSeen(it) }
                                pendingBroadcastNonce = null
                                availableGitHubUpdate = null
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                        ) {
                            Text("Later")
                        }
                    }
                )
            }
        }
    }
}

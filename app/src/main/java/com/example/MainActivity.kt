package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.ai.RickyAiService
import com.example.data.repository.NexoraPreferences
import com.example.data.repository.NexoraRepository
import com.example.data.repository.PreferencesRepository
import com.example.ui.navigation.MainNavigation
import com.example.ui.screens.auth.AuthScreen
import com.example.ui.screens.auth.attemptAutoSignIn
import com.example.ui.screens.onboarding.OnboardingScreen
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalNexoraMotion
import com.example.ui.theme.NexoraPurplePrimary
import com.example.ui.theme.NexoraTheme
import com.example.ui.theme.appStringsFor
import com.example.ui.theme.rememberNexoraMotionConfig
import com.example.util.NotificationHelper
import com.example.util.PlayStoreIntegrationManager
import com.example.util.configureAppCheck
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private lateinit var stepTracker: com.example.util.StepTracker
    private lateinit var featuresManager: com.example.util.AdvancedFeaturesManager
    private lateinit var voiceManager: com.example.util.VoiceManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Ensure FirebaseApp & App Check are safely initialized before any UI or Firebase calls
        val firebaseInitialized = runCatching {
            if (FirebaseApp.getApps(this).isEmpty()) {
                FirebaseApp.initializeApp(this)
            }
            FirebaseApp.getApps(this).isNotEmpty()
        }.getOrDefault(false)

        if (firebaseInitialized) {
            configureAppCheck(this, intent)
        }
        enableEdgeToEdge()

        stepTracker = com.example.util.StepTracker.getInstance(this)
        featuresManager = com.example.util.AdvancedFeaturesManager(this)
        voiceManager = com.example.util.VoiceManager(this)

        val preferencesRepository = PreferencesRepository(this)
        val repository = if (firebaseInitialized) runCatching { NexoraRepository(this) }.getOrNull() else null
        val rickyAiService = RickyAiService()

        setContent {
            val preferences by preferencesRepository.preferencesFlow.collectAsState(initial = NexoraPreferences())
            val motionConfig = rememberNexoraMotionConfig(preferences.reduceAnimations)
            val appStrings = remember(preferences.appLanguage) { appStringsFor(preferences.appLanguage) }

            // Defer non-critical background services & TTS until after the first UI frame draws
            // so even low-processor phones open NEXORA in < 1 second
            LaunchedEffect(Unit) {
                withContext(Dispatchers.Default) {
                    runCatching { NotificationHelper.initNotificationChannels(this@MainActivity) }
                    runCatching { stepTracker.startTracking() }
                }
                delay(250L)
                runCatching { voiceManager.initTtsAsync() }
                runCatching { com.example.util.StepCounterService.start(this@MainActivity) }
            }

            LaunchedEffect(
                preferences.wakeTime,
                preferences.morningBriefingEnabled,
                preferences.appLanguage
            ) {
                runCatching {
                    com.example.util.MotivationalAlertScheduler.scheduleDailyAlerts(
                        context = this@MainActivity,
                        wakeTime = preferences.wakeTime,
                        morningBriefingEnabled = preferences.morningBriefingEnabled,
                        languageCode = preferences.appLanguage
                    )
                }
            }

            CompositionLocalProvider(
                LocalNexoraMotion provides motionConfig,
                LocalAppStrings provides appStrings
            ) {
                NexoraTheme(themeMode = preferences.themeMode) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        if (!firebaseInitialized || repository == null) {
                            FirebaseConfigFallbackScreen()
                        } else {
                            AppRoot(
                                activity = this,
                                repository = repository,
                                preferencesRepository = preferencesRepository,
                                rickyAiService = rickyAiService,
                                stepTracker = stepTracker,
                                featuresManager = featuresManager,
                                voiceManager = voiceManager
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::stepTracker.isInitialized && !stepTracker.stepStats.value.isBackgroundServiceRunning) {
            runCatching { stepTracker.stopTracking() }
        }
        if (::voiceManager.isInitialized) {
            runCatching { voiceManager.shutdown() }
        }
    }
}

@Composable
private fun FirebaseConfigFallbackScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "NEXORA",
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold,
            color = NexoraPurplePrimary
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Cloud configuration (google-services.json) was missing when this APK was compiled. Please rebuild with valid Firebase config.",
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
            fontSize = 14.sp
        )
    }
}

@Composable
fun AppRoot(
    activity: ComponentActivity,
    repository: NexoraRepository,
    preferencesRepository: PreferencesRepository,
    rickyAiService: RickyAiService,
    stepTracker: com.example.util.StepTracker,
    featuresManager: com.example.util.AdvancedFeaturesManager,
    voiceManager: com.example.util.VoiceManager
) {
    val coroutineScope = rememberCoroutineScope()
    val credentialManager = remember { runCatching { CredentialManager.create(activity) }.getOrNull() }
    var currentUser by remember { mutableStateOf(runCatching { Firebase.auth.currentUser }.getOrNull()) }
    // Instant launch: if user is cached in Firebase, render immediately with 0 delay
    var isCheckingAuth by remember { mutableStateOf(false) }

    val preferences by preferencesRepository.preferencesFlow.collectAsState(initial = NexoraPreferences())

    // Listen for Firebase Auth changes
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        runCatching { Firebase.auth.addAuthStateListener(listener) }
        onDispose {
            runCatching { Firebase.auth.removeAuthStateListener(listener) }
        }
    }

    // Attempt silent auto sign-in once in background if no user is cached
    LaunchedEffect(Unit) {
        if (currentUser == null && credentialManager != null) {
            attemptAutoSignIn(
                context = activity,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
                },
                onUnauthenticated = {
                    // Ready for manual sign-in on AuthScreen
                },
                scope = coroutineScope
            )
        }
    }

    // Returning users who already have a cloud profile enter directly without resetting progress
    LaunchedEffect(currentUser?.uid, preferences.onboardingCompleted) {
        if (currentUser != null && !preferences.onboardingCompleted) {
            if (repository.hasExistingUserProfile()) {
                runCatching { preferencesRepository.setOnboardingCompleted(true) }
            }
        }
    }

    // Lightweight non-blocking Play Store update check on start
    LaunchedEffect(Unit) {
        runCatching {
            PlayStoreIntegrationManager(activity).checkForUpdate { /* surfaced in Settings if available */ }
        }
    }

    if (isCheckingAuth) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = NexoraPurplePrimary)
        }
    } else if (currentUser == null) {
        AuthScreen(
            onAuthSuccess = {
                currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
            }
        )
    } else if (!preferences.onboardingCompleted) {
        OnboardingScreen(
            currentDisplayName = currentUser?.displayName.orEmpty(),
            currentEmail = currentUser?.email.orEmpty(),
            currentPhone = currentUser?.phoneNumber.orEmpty(),
            repository = repository,
            preferencesRepository = preferencesRepository,
            onComplete = {
                // Onboarding complete
            }
        )
    } else {
        key(currentUser?.uid) {
            MainNavigation(
                repository = repository,
                preferencesRepository = preferencesRepository,
                rickyAiService = rickyAiService,
                stepTracker = stepTracker,
                featuresManager = featuresManager,
                voiceManager = voiceManager,
                onSignOut = {
                    currentUser = null
                }
            )
        }
    }
}

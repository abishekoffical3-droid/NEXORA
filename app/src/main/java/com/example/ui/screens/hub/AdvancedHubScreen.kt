package com.example.ui.screens.hub

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.ai.RickyAiService
import com.example.data.model.HabitItem
import com.example.data.model.SocialChallengeItem
import com.example.data.model.TaskItem
import com.example.data.model.UserProfile
import com.example.data.repository.NexoraRepository
import com.example.ui.components.GlassCard
import com.example.ui.components.LocalMusicDeckCard
import com.example.ui.components.NexoraPrimaryButton
import com.example.ui.components.NexoraTonalButton
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.NexoraPurpleHighlight
import com.example.ui.theme.NexoraPurplePrimary
import com.example.ui.theme.NexoraSuccessGreen
import com.example.ui.viewmodel.LocalMusicUiState
import com.example.ui.viewmodel.LocalMusicViewModel
import com.example.util.AdvancedFeaturesManager
import com.example.util.ReportExporter
import com.example.util.StepTracker
import com.example.util.VoiceManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun AdvancedHubScreen(
    featuresManager: AdvancedFeaturesManager,
    voiceManager: VoiceManager,
    stepTracker: StepTracker,
    rickyAiService: RickyAiService,
    tasks: List<TaskItem>,
    habits: List<HabitItem>,
    repository: NexoraRepository? = null,
    userProfile: UserProfile? = null,
    challenges: List<SocialChallengeItem> = emptyList(),
    appLanguage: String = "en",
    musicUiState: LocalMusicUiState = LocalMusicUiState(),
    musicViewModel: LocalMusicViewModel? = null,
    onOpenMusicQueue: () -> Unit = {},
    onWellnessChanged: (() -> Unit)? = null,
    onOpenRickyVoiceChat: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val hubState by featuresManager.hubState.collectAsState()
    val stepStats by stepTracker.stepStats.collectAsState()
    val isListening by voiceManager.isListening.collectAsState()
    val isSpeaking by voiceManager.isSpeaking.collectAsState()

    var showSleepDialog by remember { mutableStateOf(false) }
    var voiceStatusMsg by remember { mutableStateOf<String?>(null) }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voiceManager.startListening(
                onResult = { query ->
                    voiceStatusMsg = "You said: \"$query\""
                    CoroutineScope(Dispatchers.Main).launch {
                        val reply = rickyAiService.askRickyQuickAdvice(query, appLanguage)
                        voiceManager.speak(reply)
                    }
                },
                onError = { err ->
                    voiceStatusMsg = err
                }
            )
        } else {
            Toast.makeText(context, "Microphone permission is needed for RICKY Voice Assistant.", Toast.LENGTH_SHORT).show()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.hubTitle,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    )
                    Text(
                        text = strings.hubSubtitle,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Icon(
                            Icons.Default.Bolt,
                            contentDescription = "XP Level",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Lvl ${hubState.currentLevel}",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                fontFeatureSettings = "tnum"
                            )
                        )
                    }
                }
            }
        }

        // Offline Local Music Player Deck (Zero-permission SAF audio library)
        if (musicViewModel != null) {
            item {
                LocalMusicDeckCard(
                    uiState = musicUiState,
                    musicViewModel = musicViewModel,
                    onOpenQueueSheet = onOpenMusicQueue
                )
            }
        }

        // FEATURE 1: RICKY Live Voice Assistant Card
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ricky_voice_card"),
                contentPadding = PaddingValues(18.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isListening || isSpeaking) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isListening) Icons.Default.Mic
                                    else if (isSpeaking) Icons.AutoMirrored.Filled.VolumeUp
                                    else Icons.Default.AutoAwesome,
                                    contentDescription = "Voice AI",
                                    tint = if (isListening) NexoraSuccessGreen else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "RICKY Voice Assistant",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isListening) "Listening to you..."
                                    else if (isSpeaking) "Ricky is speaking..."
                                    else "Tap Talk to speak with Ricky",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = if (isListening) NexoraSuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        NexoraPrimaryButton(
                            text = if (isListening) "Stop" else if (isSpeaking) "Mute" else "Talk",
                            icon = if (isListening) Icons.Default.MicOff else Icons.Default.Mic,
                            containerColor = if (isListening) NexoraSuccessGreen else MaterialTheme.colorScheme.primary,
                            onClick = {
                                if (isListening) {
                                    voiceManager.stopListening()
                                } else if (isSpeaking) {
                                    voiceManager.stopSpeaking()
                                } else {
                                    val hasMic = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED

                                    if (hasMic) {
                                        voiceManager.startListening(
                                            onResult = { query ->
                                                voiceStatusMsg = "You said: \"$query\""
                                                CoroutineScope(Dispatchers.Main).launch {
                                                    val reply = rickyAiService.askRickyQuickAdvice(query, appLanguage)
                                                    voiceManager.speak(reply)
                                                }
                                            },
                                            onError = { err ->
                                                voiceStatusMsg = err
                                            }
                                        )
                                    } else {
                                        audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            },
                            modifier = Modifier.testTag("voice_talk_btn")
                        )
                    }

                    if (voiceStatusMsg != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = voiceStatusMsg!!,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium
                            )
                        )
                    }
                }
            }
        }

        // FEATURE 6: Level & XP Gamification Card
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(18.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "DISCIPLINE RANK",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                            )
                            Text(
                                text = hubState.levelTitle,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.EmojiEvents,
                                contentDescription = "Trophy",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    val xpProgress = (hubState.totalXp.toFloat() % 300f) / 300f
                    LinearProgressIndicator(
                        progress = { xpProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surface
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${hubState.totalXp} Total XP",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontFeatureSettings = "tnum"
                            )
                        )
                        Text(
                            text = "${300 - (hubState.totalXp % 300)} XP to Next Level",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                fontFeatureSettings = "tnum"
                            )
                        )
                    }
                }
            }
        }

        // FEATURE 2: Water & Hydration Tracker
        item {
            val waterAccent = Color(0xFF0EA5E9)
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hydration_card"),
                contentPadding = PaddingValues(18.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(waterAccent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.WaterDrop,
                                    contentDescription = "Water",
                                    tint = waterAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Hydration Tracker",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                )
                                Text(
                                    text = "${hubState.waterIntakeMl} / ${hubState.waterGoalMl} ml",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontFeatureSettings = "tnum"
                                    )
                                )
                            }
                        }

                        Text(
                            text = "${((hubState.waterIntakeMl.toFloat() / hubState.waterGoalMl.coerceAtLeast(1)) * 100).toInt()}%",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                color = waterAccent,
                                fontFeatureSettings = "tnum"
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    val waterProgress = (hubState.waterIntakeMl.toFloat() / hubState.waterGoalMl.coerceAtLeast(1)).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { waterProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = waterAccent,
                        trackColor = waterAccent.copy(alpha = 0.16f)
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NexoraTonalButton(
                            text = "+250ml",
                            selected = true,
                            accentColor = Color(0xFF0284C7),
                            onClick = {
                                featuresManager.addWater(250)
                                onWellnessChanged?.invoke()
                            },
                            modifier = Modifier.weight(1f)
                        )
                        NexoraTonalButton(
                            text = "+500ml",
                            selected = true,
                            accentColor = Color(0xFF0284C7),
                            onClick = {
                                featuresManager.addWater(500)
                                onWellnessChanged?.invoke()
                            },
                            modifier = Modifier.weight(1f)
                        )
                        NexoraTonalButton(
                            text = "Reset",
                            onClick = {
                                featuresManager.resetWater()
                                onWellnessChanged?.invoke()
                            },
                            modifier = Modifier.weight(0.85f)
                        )
                    }
                }
            }
        }

        // FEATURE 3 & 5: Sleep Recovery & Daily Meal Targets
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GlassCard(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { showSleepDialog = true }
                        .testTag("sleep_card"),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF6366F1).copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.NightlightRound,
                                contentDescription = "Sleep",
                                tint = Color(0xFF818CF8),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "${hubState.sleepDurationHours} hrs",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontFeatureSettings = "tnum"
                            )
                        )
                        Text(
                            text = "Quality: ${hubState.sleepQualityScore}%",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = NexoraSuccessGreen,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${hubState.bedtime} – ${hubState.wakeTime}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontFeatureSettings = "tnum"
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                GlassCard(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("nutrition_target_card"),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFF97316).copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Bolt,
                                contentDescription = "Nutrition",
                                tint = Color(0xFFF97316),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "${hubState.consumedCalories} / ${hubState.targetCalories}",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontFeatureSettings = "tnum"
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Daily Calories (kcal)",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Protein: ${hubState.consumedProteinGrams}g / ${hubState.targetProteinGrams}g",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFF97316),
                                fontFeatureSettings = "tnum"
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // FEATURE 4: Deep Focus Ambience
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ambient_sound_card"),
                contentPadding = PaddingValues(18.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.MusicNote,
                                contentDescription = "Ambient Sounds",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Deep Focus Ambience",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            )
                            Text(
                                text = if (hubState.isAmbientPlaying) "Playing: ${hubState.activeSoundTrack}"
                                else "Calming background audio for study",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = if (hubState.isAmbientPlaying) NexoraSuccessGreen
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("Gentle Rain", "Deep Forest", "Binaural").forEach { track ->
                            val trackKey = if (track == "Binaural") "Binaural White" else track
                            val isSelected = hubState.isAmbientPlaying && hubState.activeSoundTrack == trackKey
                            NexoraTonalButton(
                                text = track,
                                selected = isSelected,
                                onClick = { featuresManager.toggleAmbientSound(trackKey) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // FEATURE 7: Export Weekly Health & Productivity Report
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("export_report_card"),
                contentPadding = PaddingValues(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Weekly Summary Report",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Export steps, habits, XP & meal chart",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    NexoraPrimaryButton(
                        text = "Export",
                        icon = Icons.Default.Share,
                        onClick = {
                            val success = ReportExporter.generateAndShareWeeklyReport(
                                context = context,
                                steps = stepStats.stepsToday,
                                distanceKm = stepStats.distanceKm,
                                caloriesBurned = stepStats.caloriesKcal,
                                waterMl = hubState.waterIntakeMl,
                                tasksCompleted = tasks.count { it.completed },
                                habitsCompleted = habits.sumOf { it.completedDates.size },
                                currentStreak = habits.maxOfOrNull { it.currentStreak } ?: 0,
                                level = hubState.currentLevel,
                                xp = hubState.totalXp
                            )
                            if (success) {
                                featuresManager.addXp(30)
                            } else {
                                Toast.makeText(context, "Could not generate report", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }
            }
        }

        // FEATURE 3: Daily Mood & Energy Check-in
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("mood_journal_card"),
                contentPadding = PaddingValues(18.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Daily Mood & Energy Check-in",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    )
                    Text(
                        text = "Current State: ${hubState.currentMoodEmoji} ${hubState.currentMoodLabel}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            Triple("⚡", "Energetic", "Ready to crush tasks"),
                            Triple("😊", "Happy", "Positive & steady flow"),
                            Triple("🥱", "Tired", "Need light pacing"),
                            Triple("🧘", "Calm", "Centered & mindful")
                        ).forEach { (emoji, label, note) ->
                            val isSelected = hubState.currentMoodLabel == label
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 62.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        featuresManager.setMood(emoji, label, note)
                                        onWellnessChanged?.invoke()
                                    },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline
                                )
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                                ) {
                                    Text(emoji, fontSize = 18.sp)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.onSurface
                                        ),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "RICKY: \"${hubState.moodReflection}\"",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
        }

        // FEATURE 4: Anti-Distraction Zen Focus
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("zen_focus_card"),
                contentPadding = PaddingValues(18.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Anti-Distraction Zen Focus",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            )
                            Text(
                                text = "Full-screen distraction-free deep work session",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        NexoraPrimaryButton(
                            text = if (hubState.isZenModeActive) "Complete" else "Enter Zen",
                            icon = Icons.Default.SelfImprovement,
                            containerColor = if (hubState.isZenModeActive) NexoraSuccessGreen else MaterialTheme.colorScheme.primary,
                            onClick = {
                                if (hubState.isZenModeActive) {
                                    featuresManager.exitZenMode(completed = true)
                                } else {
                                    featuresManager.startZenMode(25)
                                }
                            }
                        )
                    }

                    if (hubState.isZenModeActive) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = NexoraSuccessGreen.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, NexoraSuccessGreen.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Timer,
                                    contentDescription = null,
                                    tint = NexoraSuccessGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Zen session active (25m Pomodoro). Stay focused on your primary task.",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = NexoraSuccessGreen,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        // FEATURE 5: Achievements & Badges Showcase
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("badges_showcase_card"),
                contentPadding = PaddingValues(18.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Achievements (${hubState.unlockedBadges.size})",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        )
                        Text(
                            text = "+40 XP each",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    val allBadges = listOf(
                        Pair("First Step", "Completed first step recording"),
                        Pair("Hydration Starter", "Logged daily water intake"),
                        Pair("Night Owl", "Logged nighttime recovery"),
                        Pair("Zen Master", "Finished 25m distraction lock"),
                        Pair("Hydration Master", "Reached 3,000ml water goal"),
                        Pair("Discipline Master", "Reached Level 5 rank")
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        allBadges.forEach { (badge, desc) ->
                            val isUnlocked = hubState.unlockedBadges.contains(badge)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isUnlocked) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (isUnlocked) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                    else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = if (isUnlocked) Icons.Default.CheckCircle else Icons.Default.Lock,
                                            contentDescription = null,
                                            tint = if (isUnlocked) NexoraSuccessGreen
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = badge,
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isUnlocked) MaterialTheme.colorScheme.primary
                                                    else MaterialTheme.colorScheme.onSurface
                                                )
                                            )
                                            Text(
                                                text = desc,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            )
                                        }
                                    }
                                    if (isUnlocked) {
                                        Text(
                                            text = "Unlocked",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                color = NexoraSuccessGreen
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // FEATURE 2: Android Home-Screen Live Quick Widget Preview
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_widget_preview_card"),
                contentPadding = PaddingValues(18.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Home Widget Preview",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            )
                            Text(
                                text = "Quick 4×2 dashboard telemetry",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        NexoraTonalButton(
                            text = "Sync",
                            icon = Icons.Default.Sync,
                            onClick = {
                                featuresManager.syncWidgetTelemetry()
                                Toast.makeText(context, "Widget synced with live telemetry!", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF17162E),
                        border = BorderStroke(1.dp, NexoraPurplePrimary.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "NEXORA QUICK WIDGET",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFC4B5FD),
                                        letterSpacing = 1.sp
                                    )
                                )
                                Text(
                                    text = "Lvl ${hubState.currentLevel}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = NexoraPurpleHighlight
                                    )
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("Steps", fontSize = 11.sp, color = Color(0xFFB4B6C9))
                                    Text(
                                        text = "${stepStats.stepsToday} / ${stepStats.dailyGoal}",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                                Column {
                                    Text("Hydration", fontSize = 11.sp, color = Color(0xFFB4B6C9))
                                    Text(
                                        text = "${hubState.waterIntakeMl} ml",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF38BDF8)
                                    )
                                }
                                Column {
                                    Text("Pending", fontSize = 11.sp, color = Color(0xFFB4B6C9))
                                    Text(
                                        text = "${tasks.count { !it.completed }} tasks",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = NexoraSuccessGreen
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Social Accountability Challenges & Shareable Progress Cards
        item {
            SocialChallengesAndShareSection(
                challenges = challenges,
                repository = repository,
                userProfile = userProfile,
                stepStats = stepStats,
                habits = habits,
                hubState = hubState
            )
        }

        item {
            Spacer(modifier = Modifier.height(92.dp))
        }
    }

    if (showSleepDialog) {
        var bedInput by remember { mutableStateOf(hubState.bedtime) }
        var wakeInput by remember { mutableStateOf(hubState.wakeTime) }
        var hoursInput by remember { mutableStateOf(hubState.sleepDurationHours.toString()) }

        AlertDialog(
            onDismissRequest = { showSleepDialog = false },
            title = {
                Text("Log Sleep & Recovery", fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = bedInput,
                        onValueChange = { bedInput = it },
                        label = { Text("Bedtime (e.g. 23:00)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = wakeInput,
                        onValueChange = { wakeInput = it },
                        label = { Text("Wake Time (e.g. 07:00)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = hoursInput,
                        onValueChange = { hoursInput = it },
                        label = { Text("Total Hours (e.g. 8.0)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val hours = hoursInput.toFloatOrNull() ?: 7.5f
                        val quality = ((hours / 8f) * 100).toInt().coerceIn(40, 100)
                        featuresManager.updateSleep(bedInput, wakeInput, hours, quality)
                        onWellnessChanged?.invoke()
                        showSleepDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                ) {
                    Text("Save Sleep")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSleepDialog = false },
                    modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

package com.example.ui.screens.hub

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.HabitItem
import com.example.data.model.SocialChallengeItem
import com.example.data.model.UserProfile
import com.example.data.repository.NexoraRepository
import com.example.ui.components.GlassCard
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.NexoraErrorRed
import com.example.ui.theme.NexoraPurpleHighlight
import com.example.ui.theme.NexoraPurplePrimary
import com.example.ui.theme.NexoraSuccessGreen
import com.example.ui.theme.NexoraWarningAmber
import com.example.util.AdvancedHubState
import com.example.util.MilestoneCardType
import com.example.util.ShareCardGenerator
import com.example.util.StepStats
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun SocialChallengesAndShareSection(
    challenges: List<SocialChallengeItem>,
    repository: NexoraRepository?,
    userProfile: UserProfile?,
    stepStats: StepStats,
    habits: List<HabitItem>,
    hubState: AdvancedHubState
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings = LocalAppStrings.current
    val currentUid = Firebase.auth.currentUser?.uid.orEmpty()
    val currentDisplayName = userProfile?.displayName?.takeIf { it.isNotBlank() }
        ?: Firebase.auth.currentUser?.displayName
        ?: "Achiever"

    var showCreateDialog by remember { mutableStateOf(false) }
    var showJoinDialog by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // 1. Shareable Progress Milestone Cards
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("share_milestone_cards_section"),
            contentPadding = PaddingValues(18.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(NexoraPurplePrimary.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Share,
                            contentDescription = strings.shareMilestoneBtn,
                            tint = NexoraPurpleHighlight,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = strings.shareMilestoneBtn,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        )
                        Text(
                            text = "Generate HD 1080×1350 NEXORA milestone poster for Instagram, WhatsApp & friends",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val streak = userProfile?.streak ?: (habits.maxOfOrNull { it.currentStreak } ?: 0)
                    Button(
                        onClick = {
                            ShareCardGenerator.generateAndShareMilestoneCard(
                                context = context,
                                cardType = MilestoneCardType.STEPS,
                                userName = currentDisplayName,
                                primaryValue = String.format(Locale.US, "%,d", stepStats.stepsToday),
                                primaryLabel = "Steps Today",
                                secondaryStatA = "DISTANCE" to String.format(Locale.US, "%.2f km", stepStats.distanceKm),
                                secondaryStatB = "CALORIES BURNED" to "${stepStats.caloriesKcal} kcal",
                                progressRatio = (stepStats.stepsToday.toFloat() / stepStats.dailyGoal.coerceAtLeast(1)),
                                streakDays = streak
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NexoraPurplePrimary),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                    ) {
                        Text(
                            "Steps",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Button(
                        onClick = {
                            ShareCardGenerator.generateAndShareMilestoneCard(
                                context = context,
                                cardType = MilestoneCardType.STREAK,
                                userName = currentDisplayName,
                                primaryValue = "${streak}d",
                                primaryLabel = "Discipline Streak",
                                secondaryStatA = "LEVEL" to (userProfile?.level ?: hubState.levelTitle),
                                secondaryStatB = "TOTAL XP" to "${userProfile?.xp ?: hubState.totalXp} XP",
                                progressRatio = (streak / 30f).coerceIn(0.15f, 1f),
                                streakDays = streak
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                    ) {
                        Text(
                            "Streak",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Button(
                        onClick = {
                            ShareCardGenerator.generateAndShareMilestoneCard(
                                context = context,
                                cardType = MilestoneCardType.NUTRITION,
                                userName = currentDisplayName,
                                primaryValue = "${hubState.consumedCalories} kcal",
                                primaryLabel = "Nutrition Intake",
                                secondaryStatA = "PROTEIN" to "${hubState.consumedProteinGrams}g",
                                secondaryStatB = "HYDRATION" to "${hubState.waterIntakeMl} ml",
                                progressRatio = (hubState.consumedCalories.toFloat() / hubState.targetCalories.coerceAtLeast(1)),
                                streakDays = streak
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                    ) {
                        Text(
                            "Food",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // 2. Social Accountability Challenges & Leaderboard
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("social_challenges_card"),
            contentPadding = PaddingValues(18.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(NexoraWarningAmber.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Leaderboard,
                                contentDescription = strings.challengesTitle,
                                tint = NexoraWarningAmber,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = strings.challengesTitle,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            )
                            Text(
                                text = "Compete with friends using 6-digit invite codes",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { showCreateDialog = true },
                        enabled = repository != null,
                        colors = ButtonDefaults.buttonColors(containerColor = NexoraPurplePrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 46.dp)
                            .testTag("create_challenge_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.createChallengeBtn, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }

                    OutlinedButton(
                        onClick = { showJoinDialog = true },
                        enabled = repository != null,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 46.dp)
                            .testTag("join_challenge_btn")
                    ) {
                        Icon(Icons.Default.GroupAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.joinCodeBtn, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                }

                if (challenges.isEmpty()) {
                    Text(
                        text = "No active friend challenges yet. Create one and share the 6-character code on WhatsApp to start a live leaderboard!",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        challenges.forEach { challenge ->
                            ChallengeLeaderboardItem(
                                challenge = challenge,
                                currentUid = currentUid,
                                currentProgress = if (challenge.type == "HABITS") {
                                    habits.sumOf { it.completedDates.size }
                                } else {
                                    stepStats.stepsToday
                                },
                                onCopyCode = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    clipboard?.setPrimaryClip(ClipData.newPlainText("NEXORA Challenge Code", challenge.inviteCode))
                                    Toast.makeText(context, "Invite code ${challenge.inviteCode} copied!", Toast.LENGTH_SHORT).show()
                                },
                                onSyncProgress = { newProgress ->
                                    val repo = repository ?: return@ChallengeLeaderboardItem
                                    scope.launch {
                                        val res = repo.syncChallengeProgress(challenge.id, currentDisplayName, newProgress)
                                        Toast.makeText(
                                            context,
                                            if (res.isSuccess) "Leaderboard synced ($newProgress)!" else "Sync failed",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                },
                                onDelete = if (challenge.creatorId == currentUid) {
                                    {
                                        val repo = repository ?: return@ChallengeLeaderboardItem
                                        scope.launch {
                                            repo.deleteChallenge(challenge.id, challenge.inviteCode)
                                        }
                                    }
                                } else null
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog && repository != null) {
        var title by remember { mutableStateOf("10K Steps Squad") }
        var type by remember { mutableStateOf("STEPS") }
        var target by remember { mutableStateOf("10000") }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Create Accountability Challenge", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Challenge Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("STEPS" to "Steps Goal", "HABITS" to "Habit Check-ins").forEach { (key, label) ->
                            val selected = type == key
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) NexoraPurplePrimary else MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable {
                                        type = key
                                        target = if (key == "STEPS") "10000" else "21"
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = target,
                        onValueChange = { target = it.filter { ch -> ch.isDigit() } },
                        label = { Text(if (type == "STEPS") "Target Steps" else "Target Check-ins") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val initVal = if (type == "HABITS") habits.sumOf { it.completedDates.size } else stepStats.stepsToday
                        scope.launch {
                            val res = repository.createChallenge(
                                title = title,
                                type = type,
                                targetValue = target.toIntOrNull() ?: 10000,
                                creatorName = currentDisplayName,
                                initialProgress = initVal
                            )
                            res.onSuccess { created ->
                                Toast.makeText(context, "Created! Share code: ${created.inviteCode}", Toast.LENGTH_LONG).show()
                            }.onFailure { err ->
                                Toast.makeText(context, err.localizedMessage ?: "Failed to create challenge", Toast.LENGTH_SHORT).show()
                            }
                        }
                        showCreateDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NexoraPurplePrimary)
                ) {
                    Text("Create", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showJoinDialog && repository != null) {
        var code by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showJoinDialog = false },
            title = { Text("Join Challenge by Invite Code", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter the 6-character code shared by your friend:",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = code,
                        onValueChange = { if (it.length <= 6) code = it.uppercase() },
                        label = { Text("Invite Code (e.g. A7K9P2)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = code.trim().length == 6,
                    onClick = {
                        scope.launch {
                            val res = repository.joinChallengeByCode(
                                rawInviteCode = code,
                                displayName = currentDisplayName,
                                currentProgress = stepStats.stepsToday
                            )
                            res.onSuccess { challengeTitle ->
                                Toast.makeText(context, "Joined '$challengeTitle'!", Toast.LENGTH_SHORT).show()
                                showJoinDialog = false
                            }.onFailure { err ->
                                Toast.makeText(context, err.localizedMessage ?: "Code not found", Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NexoraPurplePrimary)
                ) {
                    Text("Join", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showJoinDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ChallengeLeaderboardItem(
    challenge: SocialChallengeItem,
    currentUid: String,
    currentProgress: Int,
    onCopyCode: () -> Unit,
    onSyncProgress: (Int) -> Unit,
    onDelete: (() -> Unit)?
) {
    val leaderboard = remember(challenge) {
        challenge.participantIds.map { uid ->
            val name = challenge.participantNames[uid] ?: "Player"
            val score = challenge.participantProgress[uid] ?: 0
            Triple(uid, name, score)
        }.sortedByDescending { it.third }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = challenge.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${challenge.type} • Goal: ${challenge.targetValue} • ${challenge.participantIds.size} members",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(NexoraPurplePrimary.copy(alpha = 0.2f))
                        .clickable(onClick = onCopyCode)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(challenge.inviteCode, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = NexoraPurpleHighlight)
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy code", tint = NexoraPurpleHighlight, modifier = Modifier.size(12.dp))
                    }
                }

                if (onDelete != null) {
                    IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete challenge", tint = NexoraErrorRed, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        leaderboard.take(5).forEachIndexed { idx, (uid, name, score) ->
            val ratio = (score.toFloat() / challenge.targetValue.coerceAtLeast(1)).coerceIn(0f, 1f)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (idx == 0) {
                            Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = NexoraWarningAmber, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = if (uid == currentUid) "${idx + 1}. $name (You)" else "${idx + 1}. $name",
                            fontSize = 11.sp,
                            fontWeight = if (uid == currentUid) FontWeight.Bold else FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "$score / ${challenge.targetValue}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = NexoraPurpleHighlight
                    )
                }
                LinearProgressIndicator(
                    progress = { ratio },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = if (idx == 0) NexoraSuccessGreen else NexoraPurplePrimary,
                    trackColor = MaterialTheme.colorScheme.surface
                )
            }
        }

        OutlinedButton(
            onClick = { onSyncProgress(currentProgress) },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Sync My Live Progress ($currentProgress)", fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

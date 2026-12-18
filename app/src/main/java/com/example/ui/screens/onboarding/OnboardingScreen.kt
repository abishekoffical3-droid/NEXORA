package com.example.ui.screens.onboarding

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.repository.NexoraRepository
import com.example.data.repository.PreferencesRepository
import com.example.data.repository.SocialFeedRepository
import com.example.ui.components.GlassCard
import com.example.ui.screens.auth.PhoneAuthHelper
import com.example.ui.theme.NexoraCardBackground
import com.example.ui.theme.NexoraErrorRed
import com.example.ui.theme.NexoraGlassCardBorder
import com.example.ui.theme.NexoraMainBackground
import com.example.ui.theme.NexoraPurpleHighlight
import com.example.ui.theme.NexoraPurplePrimary
import com.example.ui.theme.NexoraTextSecondary
import com.example.ui.theme.NexoraTextWhite
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    currentDisplayName: String,
    currentEmail: String,
    currentPhone: String = "",
    repository: NexoraRepository,
    preferencesRepository: PreferencesRepository,
    onComplete: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val socialRepository = remember(context) { SocialFeedRepository(context) }
    val defaultSuggestedHandle = remember(currentDisplayName) {
        val cleaned = SocialFeedRepository.normalizeUsername(currentDisplayName)
        if (cleaned.length >= 3) cleaned else "nexora_${(100..999).random()}"
    }

    var displayName by remember { mutableStateOf(currentDisplayName.ifBlank { "Achiever" }) }
    var username by remember { mutableStateOf(defaultSuggestedHandle) }
    var emailInput by remember { mutableStateOf(currentEmail) }
    var password by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }
    var selectedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var wakeTime by remember { mutableStateOf("07:00") }
    var sleepTime by remember { mutableStateOf("23:00") }
    var focusTargetMinutes by remember { mutableIntStateOf(60) }
    var enableNotifications by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val avatarPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) selectedPhotoUri = uri
    }

    val goalOptions = listOf(
        "Career & Coding",
        "Deep Focus & Flow",
        "Fitness & Nutrition",
        "Morning Routine Mastery",
        "Reading & Study",
        "Mindfulness"
    )
    val selectedGoals = remember { mutableStateListOf("Career & Coding", "Deep Focus & Flow") }

    fun finishOnboarding(allowOfflineSkip: Boolean = false) {
        if (isSaving) return
        val normalizedHandle = SocialFeedRepository.normalizeUsername(username)
        if (!allowOfflineSkip && normalizedHandle.length < 3) {
            errorMessage = "Choose a username with at least 3 letters/numbers."
            return
        }
        isSaving = true
        errorMessage = null
        scope.launch {
            val uid = Firebase.auth.currentUser?.uid.orEmpty()
            var uploadedPhotoUrl = Firebase.auth.currentUser?.photoUrl?.toString().orEmpty()
            if (selectedPhotoUri != null) {
                socialRepository.uploadCompressedImage(
                    context = context,
                    imageUri = selectedPhotoUri,
                    folder = "avatars"
                ).onSuccess { url ->
                    uploadedPhotoUrl = url
                }.onFailure { err ->
                    Toast.makeText(context, err.localizedMessage ?: "Avatar skipped (local offline)", Toast.LENGTH_SHORT).show()
                }
            }

            val effectiveEmail = emailInput.trim().ifBlank { currentEmail }
            runCatching { repository.getOrCreateUserProfile(displayName.ifBlank { "Achiever" }, effectiveEmail) }
            val lockHash = if (password.isNotBlank() && uid.isNotBlank()) {
                PhoneAuthHelper.saveAccountCredentialsLocally(
                    context = context,
                    uid = uid,
                    email = effectiveEmail,
                    phoneE164 = currentPhone,
                    rawPassword = password
                )
                PhoneAuthHelper.hashPasscode(password, uid)
            } else ""

            val profileRes = socialRepository.claimUsernameAndSetupProfile(
                displayName = displayName.ifBlank { "Achiever" },
                rawUsername = if (normalizedHandle.length >= 3) normalizedHandle else "nx_${uid.take(6).lowercase()}",
                phoneNumber = currentPhone,
                email = effectiveEmail,
                appLockHash = lockHash,
                photoUrl = uploadedPhotoUrl,
                bio = bio
            )

            if (profileRes.isFailure && !allowOfflineSkip) {
                isSaving = false
                errorMessage = profileRes.exceptionOrNull()?.localizedMessage ?: "Failed to save creator profile."
                return@launch
            }

            preferencesRepository.updateSchedule(wakeTime, sleepTime, focusTargetMinutes)
            preferencesRepository.setTaskReminders(enableNotifications)
            preferencesRepository.setHabitReminders(enableNotifications)
            preferencesRepository.setDailyMotivation(enableNotifications)
            preferencesRepository.setOnboardingCompleted(true)
            isSaving = false
            onComplete()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NexoraMainBackground)
            .padding(20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Welcome to NEXORA",
                    color = NexoraTextWhite,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )

                TextButton(
                    onClick = { finishOnboarding(allowOfflineSkip = true) },
                    enabled = !isSaving,
                    modifier = Modifier.testTag("skip_onboarding_button")
                ) {
                    Text("Skip", color = NexoraPurpleHighlight)
                }
            }

            Text(
                text = "Set up your creator identity, passcode & daily rhythm.",
                color = NexoraTextSecondary,
                fontSize = 14.sp
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Step 1: Creator Identity (Avatar + Name + Username + Password/Passcode)
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "1. Your Creator Identity",
                        color = NexoraTextWhite,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(NexoraPurplePrimary.copy(alpha = 0.25f))
                                .border(2.dp, NexoraPurpleHighlight, CircleShape)
                                .clickable {
                                    avatarPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                                .testTag("onboarding_avatar_picker"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selectedPhotoUri != null) {
                                AsyncImage(
                                    model = selectedPhotoUri,
                                    contentDescription = "Selected Profile Photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.AddAPhoto,
                                    contentDescription = "Pick Profile Photo",
                                    tint = NexoraPurpleHighlight,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Profile Picture",
                                color = NexoraTextWhite,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Tap to pick from gallery (visible on Reels & comments)",
                                color = NexoraTextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }

                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("Full Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_name_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NexoraPurplePrimary,
                            unfocusedBorderColor = NexoraGlassCardBorder,
                            focusedTextColor = NexoraTextWhite,
                            unfocusedTextColor = NexoraTextWhite,
                            focusedContainerColor = NexoraCardBackground,
                            unfocusedContainerColor = NexoraCardBackground
                        ),
                        shape = RoundedCornerShape(14.dp)
                    )

                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it.lowercase().filter { ch -> ch.isLetterOrDigit() || ch == '_' } },
                        label = { Text("Username (@handle)") },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = NexoraPurpleHighlight) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_username_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NexoraPurplePrimary,
                            unfocusedBorderColor = NexoraGlassCardBorder,
                            focusedTextColor = NexoraTextWhite,
                            unfocusedTextColor = NexoraTextWhite,
                            focusedContainerColor = NexoraCardBackground,
                            unfocusedContainerColor = NexoraCardBackground
                        ),
                        shape = RoundedCornerShape(14.dp)
                    )

                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = { emailInput = it },
                        label = { Text("Gmail / Contact Email (for future login)") },
                        placeholder = { Text("you@gmail.com") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_email_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NexoraPurplePrimary,
                            unfocusedBorderColor = NexoraGlassCardBorder,
                            focusedTextColor = NexoraTextWhite,
                            unfocusedTextColor = NexoraTextWhite,
                            focusedContainerColor = NexoraCardBackground,
                            unfocusedContainerColor = NexoraCardBackground
                        ),
                        shape = RoundedCornerShape(14.dp)
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Account Password / Passcode") },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = NexoraPurpleHighlight) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_password_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NexoraPurplePrimary,
                            unfocusedBorderColor = NexoraGlassCardBorder,
                            focusedTextColor = NexoraTextWhite,
                            unfocusedTextColor = NexoraTextWhite,
                            focusedContainerColor = NexoraCardBackground,
                            unfocusedContainerColor = NexoraCardBackground
                        ),
                        shape = RoundedCornerShape(14.dp)
                    )

                    OutlinedTextField(
                        value = bio,
                        onValueChange = { if (it.length <= 180) bio = it },
                        label = { Text("Creator Bio (optional)") },
                        placeholder = { Text("Fitness, coding, daily streaks...") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NexoraPurplePrimary,
                            unfocusedBorderColor = NexoraGlassCardBorder,
                            focusedTextColor = NexoraTextWhite,
                            unfocusedTextColor = NexoraTextWhite,
                            focusedContainerColor = NexoraCardBackground,
                            unfocusedContainerColor = NexoraCardBackground
                        ),
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Step 2: Primary Goals
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    Text(
                        text = "2. Select your main priorities",
                        color = NexoraTextWhite,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        goalOptions.forEach { goal ->
                            val isSelected = selectedGoals.contains(goal)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSelected) NexoraPurplePrimary else NexoraCardBackground)
                                    .border(
                                        1.dp,
                                        if (isSelected) NexoraPurpleHighlight else NexoraGlassCardBorder,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable {
                                        if (isSelected) selectedGoals.remove(goal)
                                        else selectedGoals.add(goal)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = NexoraTextWhite,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                    }
                                    Text(
                                        text = goal,
                                        color = NexoraTextWhite,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Step 3: Daily schedule
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    Text(
                        text = "3. Preferred Daily Schedule",
                        color = NexoraTextWhite,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Wake time", color = NexoraTextSecondary, fontSize = 12.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            OutlinedTextField(
                                value = wakeTime,
                                onValueChange = { wakeTime = it },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = NexoraPurplePrimary,
                                    unfocusedBorderColor = NexoraGlassCardBorder,
                                    focusedTextColor = NexoraTextWhite,
                                    unfocusedTextColor = NexoraTextWhite,
                                    focusedContainerColor = NexoraCardBackground,
                                    unfocusedContainerColor = NexoraCardBackground
                                )
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text("Sleep time", color = NexoraTextSecondary, fontSize = 12.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            OutlinedTextField(
                                value = sleepTime,
                                onValueChange = { sleepTime = it },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = NexoraPurplePrimary,
                                    unfocusedBorderColor = NexoraGlassCardBorder,
                                    focusedTextColor = NexoraTextWhite,
                                    unfocusedTextColor = NexoraTextWhite,
                                    focusedContainerColor = NexoraCardBackground,
                                    unfocusedContainerColor = NexoraCardBackground
                                )
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Step 4: Daily focus target
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    Text(
                        text = "4. Daily Deep Focus Target",
                        color = NexoraTextWhite,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(30, 60, 90, 120).forEach { mins ->
                            val isSelected = focusTargetMinutes == mins
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSelected) NexoraPurplePrimary else NexoraCardBackground)
                                    .border(
                                        1.dp,
                                        if (isSelected) NexoraPurpleHighlight else NexoraGlassCardBorder,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable { focusTargetMinutes = mins }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${mins}m",
                                    color = NexoraTextWhite,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Step 5: Notifications
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Enable Smart Reminders",
                            color = NexoraTextWhite,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Habit check-ins, focus intervals, and 9 PM motivation",
                            color = NexoraTextSecondary,
                            fontSize = 12.sp
                        )
                    }

                    Switch(
                        checked = enableNotifications,
                        onCheckedChange = { enableNotifications = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = NexoraTextWhite,
                            checkedTrackColor = NexoraPurplePrimary,
                            uncheckedTrackColor = NexoraCardBackground
                        )
                    )
                }
            }

            if (errorMessage != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = errorMessage ?: "",
                    color = NexoraErrorRed,
                    fontSize = 13.sp
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            Button(
                onClick = { finishOnboarding() },
                enabled = !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("finish_onboarding_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NexoraPurplePrimary)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), color = NexoraTextWhite, strokeWidth = 2.dp)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Enter NEXORA",
                            color = NexoraTextWhite,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(imageVector = Icons.Default.ArrowForward, contentDescription = null)
                    }
                }
            }

            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}

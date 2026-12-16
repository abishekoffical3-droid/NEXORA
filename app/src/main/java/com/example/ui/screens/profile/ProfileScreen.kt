package com.example.ui.screens.profile

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import com.example.data.local.NexoraDatabase
import com.example.data.model.GoalItem
import com.example.data.model.PublicUserProfile
import com.example.data.model.SocialMediaType
import com.example.data.model.SocialPost
import com.example.data.model.UserProfile
import com.example.data.repository.NexoraRepository
import com.example.data.repository.SocialFeedRepository
import com.example.ui.components.GlassCard
import com.example.ui.components.NexoraSectionHeader
import com.example.ui.components.NexoraTonalButton
import com.example.ui.screens.auth.onGoogleSignInClicked
import com.example.ui.screens.auth.performSignOut
import com.example.ui.screens.reels.CreatePostDialog
import com.example.ui.screens.reels.NexoraLoopingVideoPlayer
import com.example.ui.screens.reels.NexoraMediaImage
import com.example.ui.screens.reels.SocialLinkButtonsFlow
import com.example.ui.screens.reels.SocialPostGrid
import com.example.ui.screens.reels.formatCompactCount
import com.example.ui.screens.reels.textReelGradientFor
import com.example.ui.theme.NexoraErrorRed
import com.example.ui.theme.NexoraPurpleHighlight
import com.example.ui.theme.NexoraPurplePrimary
import com.example.ui.theme.NexoraSuccessGreen
import com.example.ui.theme.NexoraWarningAmber
import com.example.ui.viewmodel.GoalViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.UUID

@Composable
fun ProfileScreen(
    profile: UserProfile?,
    goals: List<GoalItem>,
    repository: NexoraRepository,
    goalViewModel: GoalViewModel? = null,
    socialRepository: SocialFeedRepository? = null,
    suggestedActivityBadge: String = "",
    suggestedMusicTag: String = "",
    onOpenSettings: () -> Unit = {},
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val activeSocialRepo = remember(context, socialRepository) {
        socialRepository ?: SocialFeedRepository(context)
    }

    val currentUser = Firebase.auth.currentUser
    val myUid = currentUser?.uid.orEmpty()
    val publicProfile by activeSocialRepo.observePublicProfile(myUid).collectAsState(initial = null)
    val myPosts by activeSocialRepo.observePostsByAuthor(myUid).collectAsState(initial = emptyList())

    var showCreateGoalDialog by remember { mutableStateOf(false) }
    var showCreatePostDialog by remember { mutableStateOf(false) }
    var showBannerDialog by remember { mutableStateOf(false) }
    var showEditBioLinksDialog by remember { mutableStateOf(false) }
    var selectedPostPreview by remember { mutableStateOf<SocialPost?>(null) }
    var isUploadingBanner by remember { mutableStateOf(false) }

    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var showReauthDeleteDialog by remember { mutableStateOf(false) }
    var isDeletingAccount by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }

    val localBannerPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri).orEmpty()
            val isVideo = mime.startsWith("video/", ignoreCase = true)
            isUploadingBanner = true
            scope.launch {
                val uploadRes = if (isVideo) {
                    activeSocialRepo.uploadVideoFile(context, videoUri = uri, folder = "banners")
                } else {
                    activeSocialRepo.uploadCompressedImage(context, imageUri = uri, folder = "banners")
                }
                uploadRes.onSuccess { url ->
                    activeSocialRepo.updateCreatorBannerAndLinks(
                        bannerUrl = url,
                        bannerMediaType = if (isVideo) "VIDEO" else "IMAGE"
                    )
                    Toast.makeText(context, "Live profile banner updated!", Toast.LENGTH_SHORT).show()
                    showBannerDialog = false
                }.onFailure { err ->
                    Toast.makeText(context, err.localizedMessage ?: "Failed to upload banner", Toast.LENGTH_LONG).show()
                }
                isUploadingBanner = false
            }
        }
    }

    fun executeCompleteDeletion() {
        val user = Firebase.auth.currentUser
        isDeletingAccount = true
        scope.launch {
            try {
                repository.deleteAllUserCloudData()
                user?.delete()?.await()

                context.getSharedPreferences("nexora_steps", Context.MODE_PRIVATE).edit().clear().apply()
                context.getSharedPreferences("nexora_alarms", Context.MODE_PRIVATE).edit().clear().apply()
                user?.uid?.let { uid ->
                    withContext(Dispatchers.IO) {
                        val db = NexoraDatabase.getInstance(context)
                        db.habitDao().clearHabitsForUser(uid)
                        db.goalDao().clearGoalsForUser(uid)
                    }
                }

                isDeletingAccount = false
                Toast.makeText(context, "Your NEXORA account and cloud data have been deleted.", Toast.LENGTH_LONG).show()
                performSignOut(context, credentialManager, onSignOut, scope)
            } catch (_: FirebaseAuthRecentLoginRequiredException) {
                isDeletingAccount = false
                showReauthDeleteDialog = true
            } catch (e: Exception) {
                isDeletingAccount = false
                Toast.makeText(
                    context,
                    e.localizedMessage ?: "Failed to delete account. Please try again.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    val effectiveFollowers = publicProfile?.followersCount ?: profile?.followersCount ?: 0
    val effectiveFollowing = publicProfile?.followingCount ?: profile?.followingCount ?: 0
    val effectiveLikes = publicProfile?.totalLikesReceived ?: profile?.totalLikesReceived ?: 0
    val isPromoted = (publicProfile?.promotedCreator == true) || effectiveFollowers >= 100
    val effectiveBannerUrl = publicProfile?.bannerUrl?.ifBlank { profile?.bannerUrl.orEmpty() }
        ?: profile?.bannerUrl.orEmpty()
    val effectiveBannerType = publicProfile?.bannerMediaType ?: profile?.bannerMediaType ?: "NONE"
    val effectivePhotoUrl = publicProfile?.photoUrl?.ifBlank { profile?.photoUrl.orEmpty() }
        ?: profile?.photoUrl.orEmpty()
    val effectiveUsername = publicProfile?.username?.ifBlank { profile?.username.orEmpty() }
        ?: profile?.username.orEmpty()
    val effectiveBio = publicProfile?.bio?.ifBlank { profile?.bio.orEmpty() }
        ?: profile?.bio.orEmpty()
    val effectiveLinks = publicProfile?.socialLinks?.ifEmpty { profile?.socialLinks.orEmpty() }
        ?: profile?.socialLinks.orEmpty()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header with Settings Shortcut
        item {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CREATOR STUDIO & PROFILE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    )
                    Text(
                        text = "Identity, Media & Goals",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .testTag("profile_open_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Open Settings",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Live Banner + Creator Identity Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_identity_card")
            ) {
                Column {
                    // Live Background Banner Area
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(164.dp)
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF2E1065), Color(0xFF0F172A))
                                )
                            )
                    ) {
                        if (effectiveBannerUrl.isNotBlank()) {
                            if (effectiveBannerType.equals("VIDEO", ignoreCase = true)) {
                                NexoraLoopingVideoPlayer(
                                    videoUrl = effectiveBannerUrl,
                                    isPlaying = true,
                                    isMuted = true,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                NexoraMediaImage(
                                    modelUrl = effectiveBannerUrl,
                                    contentDescription = "Profile live banner",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Black.copy(alpha = 0.2f), Color.Black.copy(alpha = 0.72f))
                                    )
                                )
                        )

                        Surface(
                            onClick = { showBannerDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Black.copy(alpha = 0.56f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                                .defaultMinSize(minHeight = 40.dp)
                                .testTag("change_live_banner_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Wallpaper,
                                    contentDescription = "Change live banner",
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Live Banner",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(62.dp)
                                    .clip(CircleShape)
                                    .background(NexoraPurplePrimary.copy(alpha = 0.28f))
                                    .border(2.dp, NexoraPurpleHighlight, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (effectivePhotoUrl.isNotBlank()) {
                                    NexoraMediaImage(
                                        modelUrl = effectivePhotoUrl,
                                        contentDescription = "Profile photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Text(
                                        text = (profile?.displayName?.take(1) ?: "A").uppercase(),
                                        style = MaterialTheme.typography.headlineSmall.copy(
                                            color = Color.White,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = profile?.displayName?.ifBlank { "NEXORA Achiever" }
                                            ?: (publicProfile?.displayName ?: "NEXORA Achiever"),
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (isPromoted) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(shape = RoundedCornerShape(8.dp), color = NexoraWarningAmber) {
                                            Text(
                                                text = "⭐ PROMOTED",
                                                color = Color.Black,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                if (effectiveUsername.isNotBlank()) {
                                    Text(
                                        text = "@$effectiveUsername",
                                        color = NexoraPurpleHighlight,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = currentUser?.phoneNumber?.takeIf { it.isNotBlank() }
                                        ?: currentUser?.email?.takeIf { it.isNotBlank() }
                                        ?: (profile?.phoneNumber?.ifBlank { profile.email } ?: ""),
                                    color = Color.White.copy(alpha = 0.78f),
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Metrics + Bio + Social Buttons
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            ProfileStatMetric("Followers", effectiveFollowers)
                            ProfileStatMetric("Following", effectiveFollowing)
                            ProfileStatMetric("Likes", effectiveLikes)
                            ProfileStatMetric("Posts", myPosts.size)
                        }

                        if (effectiveBio.isNotBlank()) {
                            Text(
                                text = effectiveBio,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            )
                        }

                        if (effectiveLinks.isNotEmpty()) {
                            SocialLinkButtonsFlow(socialLinks = effectiveLinks)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showEditBioLinksDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("edit_social_links_button")
                            ) {
                                Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Bio & Social Links", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                ) {
                                    Text(
                                        text = "${profile?.level ?: "Beginner"} • ${profile?.xp ?: 0} XP",
                                        color = MaterialTheme.colorScheme.primary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 100-Follower Auto-Promotion Status Card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = NexoraWarningAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isPromoted) "Auto-Promotion Unlocked!" else "100-Follower Auto-Promotion",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                        Text(
                            text = "${effectiveFollowers.coerceAtMost(100)} / 100",
                            color = if (isPromoted) NexoraSuccessGreen else NexoraWarningAmber,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (effectiveFollowers.coerceAtMost(100) / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = if (isPromoted) NexoraSuccessGreen else NexoraWarningAmber,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Text(
                        text = if (isPromoted) {
                            "Congratulations! NEXORA automatically features your profile in Rising Stars for every user on Reels."
                        } else {
                            "Post helpful Reels, photos & updates. At 100 followers, NEXORA automatically promotes your account to all users!"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
        }

        // Upload & Edit Studio directly inside Profile
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Creator Upload & Edit Studio",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "Edit & trim videos, apply filters or text stickers to photos, or publish text posts.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = NexoraPurpleHighlight
                        )
                    }

                    Button(
                        onClick = { showCreatePostDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = NexoraPurplePrimary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("profile_upload_post_button")
                    ) {
                        Icon(Icons.Default.Videocam, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Upload Video / Photo / Text (+ Editors)", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // My Posts Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NexoraSectionHeader(
                    overline = "MY REELS & FEED",
                    title = "Published Posts (${myPosts.size})"
                )
                if (myPosts.isEmpty()) {
                    GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                        Text(
                            text = "You haven't published any videos, photos, or text posts yet. Tap Upload above to share with the NEXORA community!",
                            style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                        )
                    }
                } else {
                    SocialPostGrid(
                        posts = myPosts,
                        onPostClick = { selectedPostPreview = it }
                    )
                }
            }
        }

        // Goals Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                NexoraSectionHeader(
                    overline = "Milestones",
                    title = "Personal Goals",
                    modifier = Modifier.weight(1f)
                )

                Surface(
                    onClick = { showCreateGoalDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("add_goal_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Add Goal",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "New",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        if (goals.isEmpty()) {
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(20.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "No active goals yet",
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Define milestones for career, fitness, coding, or learning.",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        } else {
            items(goals, key = { it.id }) { goal ->
                GoalItemCard(
                    goal = goal,
                    onToggleMilestone = { milestone ->
                        goalViewModel?.toggleMilestone(goal.id, milestone)
                        scope.launch { repository.toggleGoalMilestone(goal.id, milestone) }
                    },
                    onUpdateProgress = { newProgress, completed ->
                        goalViewModel?.updateProgress(goal.id, newProgress, completed)
                        scope.launch { repository.updateGoalProgress(goal.id, newProgress, completed) }
                    },
                    onDelete = {
                        goalViewModel?.deleteGoal(goal.id)
                        scope.launch { repository.deleteGoal(goal.id) }
                    }
                )
            }
        }

        // Account Actions
        item {
            NexoraSectionHeader(
                overline = "Security",
                title = "Account Actions",
                modifier = Modifier.padding(top = 6.dp)
            )

            Spacer(modifier = Modifier.height(10.dp))

            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        onClick = { showLogoutDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("profile_logout_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Log Out",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }
                    }

                    Surface(
                        onClick = { showDeleteAccountDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        color = NexoraErrorRed.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, NexoraErrorRed.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("profile_delete_account_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = null,
                                tint = NexoraErrorRed,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Delete Account & Data",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = NexoraErrorRed,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(92.dp))
        }
    }

    if (showCreatePostDialog) {
        CreatePostDialog(
            socialRepository = activeSocialRepo,
            myProfile = publicProfile,
            suggestedActivityBadge = suggestedActivityBadge,
            suggestedMusicTag = suggestedMusicTag,
            onDismiss = { showCreatePostDialog = false },
            onPostPublished = { showCreatePostDialog = false }
        )
    }

    // Live Banner Chooser Dialog (Local Phone Media OR Existing Posts)
    if (showBannerDialog) {
        val mediaPosts = remember(myPosts) {
            myPosts.filter { it.mediaUrl.isNotBlank() && it.mediaType != SocialMediaType.TEXT.raw }
        }
        Dialog(onDismissRequest = { if (!isUploadingBanner) showBannerDialog = false }) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .padding(20.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Choose Live Profile Banner",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Pick a looping video or photo from your phone gallery, or reuse one of your published posts.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp
                    )

                    Button(
                        enabled = !isUploadingBanner,
                        onClick = {
                            localBannerPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NexoraPurplePrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        if (isUploadingBanner) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.Image, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pick Video or Photo from Phone", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (mediaPosts.isNotEmpty()) {
                        Text(
                            text = "Or Select From Your Posts:",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        mediaPosts.take(6).forEach { post ->
                            Surface(
                                onClick = {
                                    scope.launch {
                                        activeSocialRepo.updateCreatorBannerAndLinks(
                                            bannerUrl = post.mediaUrl,
                                            bannerMediaType = post.mediaType
                                        )
                                        Toast.makeText(context, "Post set as Live Banner!", Toast.LENGTH_SHORT).show()
                                        showBannerDialog = false
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (post.mediaType == SocialMediaType.VIDEO.raw) Icons.Default.Videocam else Icons.Default.Image,
                                        contentDescription = null,
                                        tint = NexoraPurpleHighlight
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = post.caption.ifBlank { "${post.mediaType} Post" },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (effectiveBannerUrl.isNotBlank()) {
                            TextButton(
                                onClick = {
                                    scope.launch {
                                        activeSocialRepo.updateCreatorBannerAndLinks(
                                            bannerUrl = "",
                                            bannerMediaType = "NONE"
                                        )
                                        showBannerDialog = false
                                    }
                                }
                            ) {
                                Text("Reset", color = NexoraErrorRed)
                            }
                        } else {
                            Spacer(modifier = Modifier.width(1.dp))
                        }
                        TextButton(onClick = { showBannerDialog = false }) {
                            Text("Close")
                        }
                    }
                }
            }
        }
    }

    // Bio & Social Links Editor Dialog
    if (showEditBioLinksDialog) {
        var bioDraft by remember { mutableStateOf(effectiveBio) }
        var tiktok by remember { mutableStateOf(effectiveLinks["tiktok"].orEmpty()) }
        var facebook by remember { mutableStateOf(effectiveLinks["facebook"].orEmpty()) }
        var instagram by remember { mutableStateOf(effectiveLinks["instagram"].orEmpty()) }
        var youtube by remember { mutableStateOf(effectiveLinks["youtube"].orEmpty()) }
        var website by remember { mutableStateOf(effectiveLinks["website"].orEmpty()) }
        var isSaving by remember { mutableStateOf(false) }

        Dialog(onDismissRequest = { if (!isSaving) showEditBioLinksDialog = false }) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .padding(20.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Bio & Social Profile Buttons",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    OutlinedTextField(
                        value = bioDraft,
                        onValueChange = { if (it.length <= 220) bioDraft = it },
                        label = { Text("Creator Bio") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = tiktok,
                        onValueChange = { tiktok = it },
                        label = { Text("TikTok (@username or URL)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = facebook,
                        onValueChange = { facebook = it },
                        label = { Text("Facebook (profile or URL)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = instagram,
                        onValueChange = { instagram = it },
                        label = { Text("Instagram (@username or URL)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = youtube,
                        onValueChange = { youtube = it },
                        label = { Text("YouTube (@channel or URL)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = website,
                        onValueChange = { website = it },
                        label = { Text("Website URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showEditBioLinksDialog = false }) { Text("Cancel") }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            enabled = !isSaving,
                            onClick = {
                                isSaving = true
                                scope.launch {
                                    activeSocialRepo.updateCreatorBannerAndLinks(
                                        bio = bioDraft.trim(),
                                        socialLinks = mapOf(
                                            "tiktok" to tiktok.trim(),
                                            "facebook" to facebook.trim(),
                                            "instagram" to instagram.trim(),
                                            "youtube" to youtube.trim(),
                                            "website" to website.trim()
                                        )
                                    ).onSuccess {
                                        Toast.makeText(context, "Profile bio & links saved!", Toast.LENGTH_SHORT).show()
                                        showEditBioLinksDialog = false
                                    }.onFailure { err ->
                                        Toast.makeText(context, err.localizedMessage ?: "Failed to save", Toast.LENGTH_SHORT).show()
                                    }
                                    isSaving = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NexoraPurplePrimary)
                        ) {
                            Text("Save", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    // Selected Own Post Preview + Delete / Set Live Banner Action
    selectedPostPreview?.let { post ->
        val type = SocialMediaType.fromRaw(post.mediaType)
        AlertDialog(
            onDismissRequest = { selectedPostPreview = null },
            title = { Text("${post.mediaType} Post", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    when (type) {
                        SocialMediaType.PHOTO -> NexoraMediaImage(
                            modelUrl = post.mediaUrl,
                            contentDescription = post.caption,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                        SocialMediaType.VIDEO -> Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .clip(RoundedCornerShape(14.dp))
                        ) {
                            NexoraLoopingVideoPlayer(
                                videoUrl = post.mediaUrl,
                                isPlaying = true,
                                isMuted = false,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        SocialMediaType.TEXT -> Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Brush.linearGradient(textReelGradientFor(post.textBgTheme)))
                                .padding(14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(post.caption, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text(post.caption, fontSize = 13.sp)
                    Text(
                        text = "${post.likesCount} likes • ${post.commentsCount} comments • ${post.sharesCount} shares",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (post.mediaUrl.isNotBlank() && type != SocialMediaType.TEXT) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    activeSocialRepo.updateCreatorBannerAndLinks(
                                        bannerUrl = post.mediaUrl,
                                        bannerMediaType = post.mediaType
                                    )
                                    Toast.makeText(context, "Updated live banner from post!", Toast.LENGTH_SHORT).show()
                                    selectedPostPreview = null
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Set as Live Profile Banner")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val id = post.id
                        selectedPostPreview = null
                        scope.launch {
                            activeSocialRepo.deleteSocialPost(id)
                            Toast.makeText(context, "Post deleted", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Text("Delete Post", color = NexoraErrorRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedPostPreview = null }) {
                    Text("Close")
                }
            }
        )
    }

    if (showCreateGoalDialog) {
        CreateGoalDialog(
            onDismiss = { showCreateGoalDialog = false },
            onConfirm = { title, desc, targetDate, category, milestones ->
                val goalId = UUID.randomUUID().toString()
                goalViewModel?.createGoal(
                    title = title,
                    description = desc,
                    targetDate = targetDate,
                    category = category,
                    milestones = milestones,
                    id = goalId
                )
                scope.launch {
                    repository.createGoal(
                        title = title,
                        description = desc,
                        targetDate = targetDate,
                        category = category,
                        milestones = milestones,
                        goalId = goalId
                    )
                    showCreateGoalDialog = false
                }
            }
        )
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = {
                Text(
                    text = "Log Out from NEXORA?",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Your progress, habits, Reels, and tasks will remain safely synchronized in Cloud Firestore.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        performSignOut(context, credentialManager, onSignOut, scope)
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                ) {
                    Text("Log Out", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showLogoutDialog = false },
                    modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                ) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }

    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = { if (!isDeletingAccount) showDeleteAccountDialog = false },
            title = {
                Text(
                    text = "Permanently Delete Account?",
                    color = NexoraErrorRed,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "This permanently deletes your Firebase login, Cloud Firestore profile, tasks, habits, goals, routines, focus sessions, RICKY history, and local device records.\n\nWeb deletion policy: ab-dev-studio-prov4.vercel.app (or email abishekoffical3@gmail.com).",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !isDeletingAccount,
                    onClick = {
                        showDeleteAccountDialog = false
                        executeCompleteDeletion()
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                ) {
                    Text(
                        if (isDeletingAccount) "Deleting..." else "Delete Everything",
                        color = NexoraErrorRed,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isDeletingAccount,
                    onClick = { showDeleteAccountDialog = false },
                    modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                ) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }

    if (showReauthDeleteDialog) {
        AlertDialog(
            onDismissRequest = { if (!isDeletingAccount) showReauthDeleteDialog = false },
            title = {
                Text(
                    text = "Confirm Google Identity",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "For security, Google requires a fresh sign-in before permanently deleting your account. Tap Verify & Delete to confirm.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !isDeletingAccount,
                    onClick = {
                        showReauthDeleteDialog = false
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = { executeCompleteDeletion() },
                            onAuthError = { msg ->
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            },
                            scope = scope
                        )
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                ) {
                    Text("Verify & Delete", color = NexoraErrorRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showReauthDeleteDialog = false },
                    modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                ) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }
}

@Composable
private fun ProfileStatMetric(label: String, count: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = formatCompactCount(count),
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.ExtraBold,
                fontFeatureSettings = "tnum"
            )
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )
    }
}

@Composable
fun GoalItemCard(
    goal: GoalItem,
    onToggleMilestone: (String) -> Unit,
    onUpdateProgress: (Int, Boolean) -> Unit,
    onDelete: () -> Unit
) {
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = goal.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = "${goal.category} • Target: ${goal.targetDate ?: "Flexible"}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = MaterialTheme.colorScheme.primary
                        )
                    )
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete Goal",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LinearProgressIndicator(
                progress = { (goal.progress / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = if (goal.completed) NexoraSuccessGreen else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surface
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${goal.progress}% Completed",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontFeatureSettings = "tnum"
                    )
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (goal.progress < 100) {
                        NexoraTonalButton(
                            text = "+25%",
                            onClick = {
                                val next = (goal.progress + 25).coerceAtMost(100)
                                onUpdateProgress(next, next == 100)
                            }
                        )
                    }

                    if (!goal.completed) {
                        NexoraTonalButton(
                            text = "Complete",
                            selected = true,
                            accentColor = NexoraSuccessGreen,
                            onClick = { onUpdateProgress(100, true) }
                        )
                    }
                }
            }

            if (goal.milestones.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Milestones (${goal.completedMilestones.size}/${goal.milestones.size})",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    )
                )
                Spacer(modifier = Modifier.height(6.dp))
                goal.milestones.forEach { milestone ->
                    val isChecked = goal.completedMilestones.contains(milestone)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onToggleMilestone(milestone) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = { onToggleMilestone(milestone) },
                            colors = CheckboxDefaults.colors(
                                checkedColor = MaterialTheme.colorScheme.primary,
                                uncheckedColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                checkmarkColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = milestone,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = if (isChecked) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.onSurface,
                                textDecoration = if (isChecked) TextDecoration.LineThrough else TextDecoration.None
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CreateGoalDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String?, String?, String, List<String>) -> Unit
) {
    var title by remember { mutableStateOf("") }
    val description by remember { mutableStateOf("") }
    var targetDate by remember { mutableStateOf("") }
    var milestonesText by remember { mutableStateOf("") }
    val category by remember { mutableStateOf("Career") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "New Goal",
                    style = MaterialTheme.typography.titleLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = { Text("Goal title (e.g. Master Jetpack Compose)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = targetDate,
                    onValueChange = { targetDate = it },
                    placeholder = { Text("Target date (e.g. 2026-12-31)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = milestonesText,
                    onValueChange = { milestonesText = it },
                    placeholder = { Text("Milestones (e.g. Read docs, Build UI, Add Tests)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )

                Spacer(modifier = Modifier.height(20.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                    ) {
                        Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (title.isNotBlank()) {
                                val parsedMilestones = milestonesText.split("\n", ",")
                                    .map { it.trim() }
                                    .filter { it.isNotBlank() }
                                onConfirm(title, description.ifBlank { null }, targetDate.ifBlank { null }, category, parsedMilestones)
                            }
                        },
                        enabled = title.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                    ) {
                        Text("Create Goal")
                    }
                }
            }
        }
    }
}

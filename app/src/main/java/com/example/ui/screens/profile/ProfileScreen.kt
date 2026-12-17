package com.example.ui.screens.profile

import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.credentials.CredentialManager
import com.example.data.local.NexoraDatabase
import com.example.data.model.GoalItem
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
import com.example.ui.screens.reels.CreatorProfileSheet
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
    val recentFeedPool by activeSocialRepo.observeReelsFeed(pageSize = 60L).collectAsState(initial = emptyList())
    val followingIds by activeSocialRepo.observeFollowingUserIds().collectAsState(initial = emptySet())
    val profileVisitors by activeSocialRepo.observeProfileViews(myUid).collectAsState(initial = emptyList())

    var selectedTab by remember { mutableIntStateOf(0) } // 0: Posts, 1: Goals, 2: Saved, 3: Liked, 4: Studio
    var savedPosts by remember { mutableStateOf<List<SocialPost>>(emptyList()) }
    var likedPosts by remember { mutableStateOf<List<SocialPost>>(emptyList()) }
    var isLoadingCollections by remember { mutableStateOf(false) }

    var showCreateGoalDialog by remember { mutableStateOf(false) }
    var showCreatePostDialog by remember { mutableStateOf(false) }
    var showBannerDialog by remember { mutableStateOf(false) }
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showSearchDialog by remember { mutableStateOf(false) }
    var showVisitorsDialog by remember { mutableStateOf(false) }
    var showMenuDialog by remember { mutableStateOf(false) }
    var inspectedCreatorId by remember { mutableStateOf<String?>(null) }

    var selectedPostPreview by remember { mutableStateOf<SocialPost?>(null) }
    var isUploadingAvatar by remember { mutableStateOf(false) }
    var isUploadingBanner by remember { mutableStateOf(false) }

    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var showReauthDeleteDialog by remember { mutableStateOf(false) }
    var isDeletingAccount by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }

    LaunchedEffect(selectedTab, recentFeedPool) {
        if (selectedTab == 2) {
            isLoadingCollections = true
            savedPosts = activeSocialRepo.fetchMyBookmarkedPosts(recentFeedPool)
            isLoadingCollections = false
        } else if (selectedTab == 3) {
            isLoadingCollections = true
            likedPosts = activeSocialRepo.fetchMyLikedPosts(recentFeedPool)
            isLoadingCollections = false
        }
    }

    val quickAvatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isUploadingAvatar = true
            scope.launch {
                activeSocialRepo.uploadCompressedImage(context, imageUri = uri, folder = "avatars")
                    .onSuccess { url ->
                        activeSocialRepo.customizeProfileWithCooldowns(
                            newDisplayName = null,
                            newRawUsername = null,
                            photoUrl = url
                        )
                        Toast.makeText(context, "Profile photo updated!", Toast.LENGTH_SHORT).show()
                    }
                    .onFailure { err ->
                        Toast.makeText(context, err.localizedMessage ?: "Failed to update photo", Toast.LENGTH_SHORT).show()
                    }
                isUploadingAvatar = false
            }
        }
    }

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
    val effectiveProfileViews = maxOf(publicProfile?.profileViewsCount ?: 0, profileVisitors.size)
    val isPromoted = (publicProfile?.promotedCreator == true) || effectiveFollowers >= 100
    val effectiveBannerUrl = publicProfile?.bannerUrl?.ifBlank { profile?.bannerUrl.orEmpty() }
        ?: profile?.bannerUrl.orEmpty()
    val effectiveBannerType = publicProfile?.bannerMediaType ?: profile?.bannerMediaType ?: "NONE"
    val effectivePhotoUrl = publicProfile?.photoUrl?.ifBlank { profile?.photoUrl.orEmpty() }
        ?: profile?.photoUrl.orEmpty()
    val effectiveDisplayName = publicProfile?.displayName?.ifBlank { profile?.displayName.orEmpty() }
        ?: profile?.displayName?.ifBlank { "NEXORA Achiever" }
        ?: "NEXORA Achiever"
    val effectiveUsername = publicProfile?.username?.ifBlank { profile?.username.orEmpty() }
        ?: profile?.username.orEmpty()
    val effectiveBio = publicProfile?.bio?.ifBlank { profile?.bio.orEmpty() }
        ?: profile?.bio.orEmpty()
    val effectiveLinks = publicProfile?.socialLinks?.ifEmpty { profile?.socialLinks.orEmpty() }
        ?: profile?.socialLinks.orEmpty()
    val effectiveTheme = ProfileAccentTheme.fromId(
        publicProfile?.profileAccentTheme?.ifBlank { profile?.profileAccentTheme ?: "cyan" }
            ?: profile?.profileAccentTheme
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. TikTok-Style Top Bar: Search (Left) | Display Name ▾ (Center) | Profile Views + Menu (Right)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = { showSearchDialog = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("profile_search_users_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search creators by @username",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }

                Surface(
                    onClick = { showEditProfileDialog = true },
                    color = Color.Transparent,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("profile_topbar_name_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = effectiveDisplayName,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onBackground
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Customize profile",
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(contentAlignment = Alignment.TopEnd) {
                        IconButton(
                            onClick = { showVisitorsDialog = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("profile_views_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Visibility,
                                contentDescription = "Who viewed my profile",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        if (effectiveProfileViews > 0) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFFFE2C55),
                                modifier = Modifier.padding(top = 6.dp, end = 6.dp)
                            ) {
                                Text(
                                    text = formatCompactCount(effectiveProfileViews),
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = { showMenuDialog = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("profile_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Menu,
                            contentDescription = "Profile menu & settings",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
        }

        // 2. Centered TikTok Profile Hero + Optional Live Banner Backdrop
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_identity_card")
            ) {
                if (effectiveBannerUrl.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(116.dp)
                    ) {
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
                                contentDescription = "Live profile banner",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.Black.copy(alpha = 0.35f),
                                            MaterialTheme.colorScheme.background
                                        )
                                    )
                                )
                        )
                        Surface(
                            onClick = { showBannerDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            color = Color.Black.copy(alpha = 0.55f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Wallpaper, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Live", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(top = if (effectiveBannerUrl.isNotBlank()) 36.dp else 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Centered 92.dp Avatar with gradient ring + cyan '+' add badge
                    Box(contentAlignment = Alignment.BottomEnd) {
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .border(3.dp, Brush.linearGradient(effectiveTheme.ringColors), CircleShape)
                                .clickable {
                                    quickAvatarPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isUploadingAvatar) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(28.dp),
                                    color = effectiveTheme.primaryAccent,
                                    strokeWidth = 2.5.dp
                                )
                            } else if (effectivePhotoUrl.isNotBlank()) {
                                NexoraMediaImage(
                                    modelUrl = effectivePhotoUrl,
                                    contentDescription = "Profile photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(
                                    text = effectiveDisplayName.take(1).uppercase(),
                                    style = MaterialTheme.typography.headlineLarge.copy(
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                )
                            }
                        }

                        Surface(
                            onClick = {
                                quickAvatarPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = CircleShape,
                            color = Color(0xFF00F2EA),
                            border = BorderStroke(2.dp, MaterialTheme.colorScheme.background),
                            modifier = Modifier
                                .offset(x = (-2).dp, y = (-2).dp)
                                .size(28.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Change profile picture",
                                    tint = Color.Black,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // @username + Level / Promoted badges
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (effectiveUsername.isNotBlank()) "@$effectiveUsername" else "@nx_${myUid.take(6)}",
                            color = MaterialTheme.colorScheme.onBackground,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = effectiveTheme.primaryAccent.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "${profile?.level ?: "Beginner"} • ${profile?.xp ?: 0} XP",
                                color = effectiveTheme.primaryAccent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        if (isPromoted) {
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

                    Spacer(modifier = Modifier.height(14.dp))

                    // Centered 3-Column Metrics: Following | Followers | Likes
                    Row(
                        modifier = Modifier.fillMaxWidth(0.86f),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TikTokProfileMetric(
                            label = "Following",
                            count = effectiveFollowing,
                            onClick = { showSearchDialog = true }
                        )
                        TikTokProfileMetric(
                            label = "Followers",
                            count = effectiveFollowers,
                            badgeCount = if (effectiveProfileViews > 0) effectiveProfileViews else 0,
                            onClick = { showVisitorsDialog = true }
                        )
                        TikTokProfileMetric(
                            label = "Likes",
                            count = effectiveLikes,
                            onClick = {
                                Toast.makeText(
                                    context,
                                    "Total likes received across all NEXORA Reels: $effectiveLikes",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Action Buttons Row: [ Edit profile ] [ Share profile ] [ Find + ]
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = { showEditProfileDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("edit_profile_button")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                            ) {
                                Text(
                                    text = "Edit profile",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Surface(
                            onClick = {
                                val handle = if (effectiveUsername.isNotBlank()) "@$effectiveUsername" else effectiveDisplayName
                                val shareText = "Check out $effectiveDisplayName ($handle) on NEXORA! Followers: $effectiveFollowers • Level: ${profile?.level ?: "Achiever"}"
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(Intent.createChooser(intent, "Share NEXORA Profile"))
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("share_profile_button")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                            ) {
                                Text(
                                    text = "Share profile",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Surface(
                            onClick = { showSearchDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("find_creators_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.PersonAdd,
                                    contentDescription = "Search creators by username",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Bio or "+ Add bio" pill
                    if (effectiveBio.isNotBlank()) {
                        Text(
                            text = effectiveBio,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            ),
                            modifier = Modifier
                                .fillMaxWidth(0.88f)
                                .clickable { showEditProfileDialog = true }
                                .padding(vertical = 4.dp)
                        )
                    } else {
                        Surface(
                            onClick = { showEditProfileDialog = true },
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.defaultMinSize(minHeight = 36.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "+ Add bio",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (effectiveLinks.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        SocialLinkButtonsFlow(socialLinks = effectiveLinks)
                    }
                }
            }
        }

        // 3. TikTok 5-Icon Tab Bar: Posts | Goals | Saved | Liked | Studio
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    TikTokProfileTabButton(
                        icon = Icons.Default.GridOn,
                        label = "Posts",
                        selected = selectedTab == 0,
                        accentColor = effectiveTheme.primaryAccent,
                        onClick = { selectedTab = 0 },
                        modifier = Modifier.weight(1f).testTag("profile_tab_posts")
                    )
                    TikTokProfileTabButton(
                        icon = Icons.Default.Flag,
                        label = "Goals",
                        selected = selectedTab == 1,
                        accentColor = effectiveTheme.primaryAccent,
                        onClick = { selectedTab = 1 },
                        modifier = Modifier.weight(1f).testTag("profile_tab_goals")
                    )
                    TikTokProfileTabButton(
                        icon = Icons.Default.BookmarkBorder,
                        label = "Saved",
                        selected = selectedTab == 2,
                        accentColor = effectiveTheme.primaryAccent,
                        onClick = { selectedTab = 2 },
                        modifier = Modifier.weight(1f).testTag("profile_tab_saved")
                    )
                    TikTokProfileTabButton(
                        icon = Icons.Default.FavoriteBorder,
                        label = "Liked",
                        selected = selectedTab == 3,
                        accentColor = effectiveTheme.primaryAccent,
                        onClick = { selectedTab = 3 },
                        modifier = Modifier.weight(1f).testTag("profile_tab_liked")
                    )
                    TikTokProfileTabButton(
                        icon = Icons.Default.AutoAwesome,
                        label = "Studio",
                        selected = selectedTab == 4,
                        accentColor = effectiveTheme.primaryAccent,
                        onClick = { selectedTab = 4 },
                        modifier = Modifier.weight(1f).testTag("profile_tab_studio")
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            }
        }

        // 4. Tab Content Area
        when (selectedTab) {
            // TAB 0: Posts Grid (TikTok 3-column with ▶ Views counter)
            0 -> {
                item {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (myPosts.isEmpty()) {
                            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Share your first Reel, Photo, or Quote",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                    Text(
                                        text = "Attach any online song and track unique views automatically.",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    Button(
                                        onClick = { showCreatePostDialog = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = NexoraPurplePrimary),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Default.Videocam, contentDescription = null, tint = Color.White)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Upload Post", color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        } else {
                            SocialPostGrid(
                                posts = myPosts,
                                onPostClick = { selectedPostPreview = it }
                            )
                        }
                    }
                }
            }

            // TAB 1: Personal Goals & Milestones
            1 -> {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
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
                                Icon(Icons.Default.Add, contentDescription = "Add Goal", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("New", style = MaterialTheme.typography.labelLarge.copy(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold))
                            }
                        }
                    }
                }
                if (goals.isEmpty()) {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text("No active goals yet", fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Define milestones for career, fitness, coding, or learning.",
                                        style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    items(goals, key = { it.id }) { goal ->
                        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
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
                }
            }

            // TAB 2: Saved / Bookmarked Posts
            2 -> {
                item {
                    Box(modifier = Modifier.padding(horizontal = 12.dp)) {
                        when {
                            isLoadingCollections -> Box(
                                modifier = Modifier.fillMaxWidth().height(160.dp),
                                contentAlignment = Alignment.Center
                            ) { CircularProgressIndicator(color = effectiveTheme.primaryAccent) }
                            savedPosts.isEmpty() -> GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
                                Text(
                                    text = "No saved Reels or posts yet. Tap Bookmark on any post in Reels to save it here.",
                                    style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                                )
                            }
                            else -> SocialPostGrid(posts = savedPosts, onPostClick = { selectedPostPreview = it })
                        }
                    }
                }
            }

            // TAB 3: Liked Posts
            3 -> {
                item {
                    Box(modifier = Modifier.padding(horizontal = 12.dp)) {
                        when {
                            isLoadingCollections -> Box(
                                modifier = Modifier.fillMaxWidth().height(160.dp),
                                contentAlignment = Alignment.Center
                            ) { CircularProgressIndicator(color = effectiveTheme.primaryAccent) }
                            likedPosts.isEmpty() -> GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
                                Text(
                                    text = "No liked posts yet. Double-tap any Reel you love to collect it here.",
                                    style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                                )
                            }
                            else -> SocialPostGrid(posts = likedPosts, onPostClick = { selectedPostPreview = it })
                        }
                    }
                }
            }

            // TAB 4: Creator Studio, 100-Follower Auto-Promotion & Account Actions
            4 -> {
                item {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Star, contentDescription = null, tint = NexoraWarningAmber, modifier = Modifier.size(18.dp))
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
                                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                                    color = if (isPromoted) NexoraSuccessGreen else NexoraWarningAmber,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                                Text(
                                    text = if (isPromoted) {
                                        "NEXORA features your profile in Rising Stars for every user on Reels."
                                    } else {
                                        "At 100 followers, NEXORA automatically promotes your account in Rising Stars."
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                                )
                            }
                        }

                        Button(
                            onClick = { showCreatePostDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = NexoraPurplePrimary),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("profile_upload_post_button")
                        ) {
                            Icon(Icons.Default.Videocam, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Upload Video / Photo / Text (+ Online Music)", color = Color.White, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = { showBannerDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("change_live_banner_button")
                        ) {
                            Icon(Icons.Default.Wallpaper, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Customize Live Profile Banner", fontWeight = FontWeight.Bold)
                        }

                        GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Surface(
                                    onClick = { showLogoutDialog = true },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("profile_logout_button")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Log Out", fontWeight = FontWeight.SemiBold)
                                    }
                                }

                                Surface(
                                    onClick = { showDeleteAccountDialog = true },
                                    shape = RoundedCornerShape(14.dp),
                                    color = NexoraErrorRed.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, NexoraErrorRed.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("profile_delete_account_button")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = null, tint = NexoraErrorRed, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Delete Account & Data", color = NexoraErrorRed, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(92.dp))
        }
    }

    // --- Dialogs & Sheets ---

    if (showEditProfileDialog) {
        EditProfileDialog(
            currentDisplayName = effectiveDisplayName,
            currentUsername = effectiveUsername,
            currentBio = effectiveBio,
            currentPhotoUrl = effectivePhotoUrl,
            currentAccentTheme = effectiveTheme.id,
            currentLinks = effectiveLinks,
            usernameLastChangedAtMs = publicProfile?.usernameLastChangedAtMs ?: 0L,
            nicknameLastChangedAtMs = publicProfile?.nicknameLastChangedAtMs ?: 0L,
            socialRepository = activeSocialRepo,
            onOpenLiveBanner = { showBannerDialog = true },
            onDismiss = { showEditProfileDialog = false }
        )
    }

    if (showSearchDialog) {
        SearchUsersByUsernameDialog(
            socialRepository = activeSocialRepo,
            myUid = myUid,
            onSelectCreator = { cid -> inspectedCreatorId = cid },
            onDismiss = { showSearchDialog = false }
        )
    }

    if (showVisitorsDialog) {
        ProfileVisitorsDialog(
            myUid = myUid,
            socialRepository = activeSocialRepo,
            onSelectVisitor = { vid -> inspectedCreatorId = vid },
            onDismiss = { showVisitorsDialog = false }
        )
    }

    if (showMenuDialog) {
        ProfileMenuDialog(
            onOpenSettings = onOpenSettings,
            onOpenBanner = { showBannerDialog = true },
            onOpenStudio = { selectedTab = 4 },
            onRequestLogout = { showLogoutDialog = true },
            onRequestDelete = { showDeleteAccountDialog = true },
            onDismiss = { showMenuDialog = false }
        )
    }

    inspectedCreatorId?.let { creatorId ->
        CreatorProfileSheet(
            creatorId = creatorId,
            socialRepository = activeSocialRepo,
            myUid = myUid,
            isFollowing = creatorId in followingIds,
            myProfile = publicProfile,
            onDismiss = { inspectedCreatorId = null },
            onToggleFollow = {
                scope.launch { activeSocialRepo.toggleFollow(creatorId) }
            },
            onSelectPost = { selectedPostPreview = it }
        )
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

    if (showBannerDialog) {
        LiveBannerChooserDialog(
            myPosts = myPosts,
            effectiveBannerUrl = effectiveBannerUrl,
            isUploadingBanner = isUploadingBanner,
            onPickFromPhone = {
                localBannerPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
            },
            onSetFromPost = { post ->
                scope.launch {
                    activeSocialRepo.updateCreatorBannerAndLinks(
                        bannerUrl = post.mediaUrl,
                        bannerMediaType = post.mediaType
                    )
                    Toast.makeText(context, "Post set as Live Banner!", Toast.LENGTH_SHORT).show()
                    showBannerDialog = false
                }
            },
            onResetBanner = {
                scope.launch {
                    activeSocialRepo.updateCreatorBannerAndLinks(bannerUrl = "", bannerMediaType = "NONE")
                    showBannerDialog = false
                }
            },
            onDismiss = { showBannerDialog = false }
        )
    }

    selectedPostPreview?.let { post ->
        val type = SocialMediaType.fromRaw(post.mediaType)
        val isOwnPost = post.authorId == myUid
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
                            modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(14.dp))
                        )
                        SocialMediaType.VIDEO -> Box(
                            modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(14.dp))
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
                        text = "${post.viewsCount} views • ${post.likesCount} likes • ${post.commentsCount} comments",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isOwnPost && post.mediaUrl.isNotBlank() && type != SocialMediaType.TEXT) {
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
                if (isOwnPost) {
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
                Text("Log Out from NEXORA?", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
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
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Log Out", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showLogoutDialog = false },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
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
            title = { Text("Permanently Delete Account?", color = NexoraErrorRed, fontWeight = FontWeight.Bold) },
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
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(if (isDeletingAccount) "Deleting..." else "Delete Everything", color = NexoraErrorRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isDeletingAccount,
                    onClick = { showDeleteAccountDialog = false },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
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
            title = { Text("Confirm Google Identity", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold) },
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
                            onAuthError = { msg -> Toast.makeText(context, msg, Toast.LENGTH_LONG).show() },
                            scope = scope
                        )
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Verify & Delete", color = NexoraErrorRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showReauthDeleteDialog = false },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }
}

@Composable
private fun TikTokProfileMetric(
    label: String,
    count: Int,
    badgeCount: Int = 0,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Text(
                text = formatCompactCount(count),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    fontFeatureSettings = "tnum"
                ),
                modifier = Modifier.padding(end = if (badgeCount > 0) 16.dp else 0.dp)
            )
            if (badgeCount > 0) {
                Text(
                    text = "+${formatCompactCount(badgeCount)}",
                    color = Color(0xFFFE2C55),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.offset(y = (-4).dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp
            )
        )
    }
}

@Composable
private fun TikTokProfileTabButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clickable(onClick = onClick)
            .padding(top = 8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .width(34.dp)
                .height(2.5.dp)
                .background(if (selected) accentColor else Color.Transparent)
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
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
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
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Create Goal")
                    }
                }
            }
        }
    }
}

package com.example.ui.screens.profile

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ProfileViewEntry
import com.example.data.model.PublicUserProfile
import com.example.data.model.SocialMediaType
import com.example.data.model.SocialPost
import com.example.data.repository.SocialFeedRepository
import com.example.ui.screens.reels.NexoraLoopingVideoPlayer
import com.example.ui.screens.reels.NexoraMediaImage
import com.example.ui.screens.reels.formatCompactCount
import com.example.ui.screens.reels.textReelGradientFor
import com.example.ui.theme.NexoraErrorRed
import com.example.ui.theme.NexoraPurpleHighlight
import com.example.ui.theme.NexoraPurplePrimary
import com.example.ui.theme.NexoraSuccessGreen
import com.example.ui.theme.NexoraWarningAmber
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class ProfileAccentTheme(
    val id: String,
    val label: String,
    val ringColors: List<Color>,
    val primaryAccent: Color
) {
    CYAN("cyan", "TikTok Cyan", listOf(Color(0xFF00F2EA), Color(0xFF0EA5E9), Color(0xFF2563EB)), Color(0xFF00F2EA)),
    VIOLET("violet", "Royal Violet", listOf(Color(0xFF7C3AED), Color(0xFFC084FC), Color(0xFFEC4899)), Color(0xFF8B5CF6)),
    ROSE("rose", "Neon Rose", listOf(Color(0xFFFE2C55), Color(0xFFF43F5E), Color(0xFFFB923C)), Color(0xFFFE2C55)),
    GOLD("gold", "Solar Gold", listOf(Color(0xFFF59E0B), Color(0xFFFDE047), Color(0xFFEA580C)), Color(0xFFF59E0B)),
    EMERALD("emerald", "Emerald Mint", listOf(Color(0xFF10B981), Color(0xFF2DD4BF), Color(0xFF059669)), Color(0xFF10B981));

    companion object {
        fun fromId(raw: String?): ProfileAccentTheme =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: CYAN
    }
}

fun remainingCooldownDays(lastChangedMs: Long, cooldownDays: Long): Int {
    if (lastChangedMs <= 0L) return 0
    val cooldownMs = cooldownDays * 86_400_000L
    val elapsed = System.currentTimeMillis() - lastChangedMs
    if (elapsed >= cooldownMs) return 0
    return (((cooldownMs - elapsed) / 86_400_000L) + 1L).toInt()
}

fun formatRelativeVisitTime(viewedAtMs: Long): String {
    if (viewedAtMs <= 0L) return "Recently"
    val diff = (System.currentTimeMillis() - viewedAtMs).coerceAtLeast(0L)
    val mins = diff / 60_000L
    return when {
        mins < 1 -> "Just now"
        mins < 60 -> "${mins}m ago"
        mins < 1440 -> "${mins / 60}h ago"
        else -> "${mins / 1440}d ago"
    }
}

@Composable
fun EditProfileDialog(
    currentDisplayName: String,
    currentUsername: String,
    currentBio: String,
    currentPhotoUrl: String,
    currentAccentTheme: String,
    currentLinks: Map<String, String>,
    usernameLastChangedAtMs: Long,
    nicknameLastChangedAtMs: Long,
    socialRepository: SocialFeedRepository,
    onOpenLiveBanner: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var displayNameDraft by remember { mutableStateOf(currentDisplayName) }
    var usernameDraft by remember { mutableStateOf(currentUsername) }
    var bioDraft by remember { mutableStateOf(currentBio) }
    var photoUrlDraft by remember { mutableStateOf(currentPhotoUrl) }
    var themeDraft by remember { mutableStateOf(ProfileAccentTheme.fromId(currentAccentTheme).id) }

    var tiktok by remember { mutableStateOf(currentLinks["tiktok"].orEmpty()) }
    var facebook by remember { mutableStateOf(currentLinks["facebook"].orEmpty()) }
    var instagram by remember { mutableStateOf(currentLinks["instagram"].orEmpty()) }
    var youtube by remember { mutableStateOf(currentLinks["youtube"].orEmpty()) }
    var website by remember { mutableStateOf(currentLinks["website"].orEmpty()) }

    var isUploadingAvatar by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    val nickCooldownDays = remember(nicknameLastChangedAtMs) { remainingCooldownDays(nicknameLastChangedAtMs, 7L) }
    val userCooldownDays = remember(usernameLastChangedAtMs) { remainingCooldownDays(usernameLastChangedAtMs, 21L) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            isUploadingAvatar = true
            scope.launch {
                socialRepository.uploadCompressedImage(context, imageUri = uri, folder = "avatars")
                    .onSuccess { url ->
                        photoUrlDraft = url
                        Toast.makeText(context, "Avatar ready — tap Save to apply!", Toast.LENGTH_SHORT).show()
                    }
                    .onFailure { err ->
                        Toast.makeText(context, err.localizedMessage ?: "Failed to upload avatar", Toast.LENGTH_SHORT).show()
                    }
                isUploadingAvatar = false
            }
        }
    }

    Dialog(
        onDismissRequest = { if (!isSaving && !isUploadingAvatar) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 680.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Edit & Customize Profile",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    IconButton(onClick = { if (!isSaving) onDismiss() }) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                // Avatar + Theme Ring Preview
                val activeTheme = ProfileAccentTheme.fromId(themeDraft)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .border(3.dp, Brush.linearGradient(activeTheme.ringColors), CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable {
                                avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isUploadingAvatar) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                        } else if (photoUrlDraft.isNotBlank()) {
                            NexoraMediaImage(
                                modelUrl = photoUrlDraft,
                                contentDescription = "Profile photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(Icons.Default.CameraAlt, contentDescription = "Upload photo", tint = activeTheme.primaryAccent)
                        }
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            enabled = !isUploadingAvatar,
                            onClick = {
                                avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp)
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Change Profile Photo", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onOpenLiveBanner()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp)
                        ) {
                            Icon(Icons.Default.Wallpaper, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Change Live Banner", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Accent Ring Theme Selector
                Text(
                    text = "Profile Ring & Accent Style",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProfileAccentTheme.entries.forEach { preset ->
                        val selected = themeDraft == preset.id
                        Surface(
                            onClick = { themeDraft = preset.id },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) preset.primaryAccent.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) preset.primaryAccent else MaterialTheme.colorScheme.outline),
                            modifier = Modifier.heightIn(min = 44.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(preset.ringColors))
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(preset.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                // Nickname / Display Name (7-Day Cooldown)
                OutlinedTextField(
                    value = displayNameDraft,
                    onValueChange = { if (it.length <= 50) displayNameDraft = it },
                    enabled = nickCooldownDays == 0,
                    label = { Text("Nickname (Display Name)") },
                    supportingText = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.LockClock, contentDescription = null, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (nickCooldownDays > 0) {
                                    "Locked for $nickCooldownDays more day(s) — changes allowed once every 7 days"
                                } else {
                                    "Can be changed once every 7 days"
                                },
                                color = if (nickCooldownDays > 0) NexoraWarningAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_nickname_input")
                )

                // Unique @username (21-Day Cooldown)
                OutlinedTextField(
                    value = usernameDraft,
                    onValueChange = { raw ->
                        val cleaned = raw.lowercase().filter { it.isLetterOrDigit() || it == '_' }
                        if (cleaned.length <= 24) usernameDraft = cleaned
                    },
                    enabled = userCooldownDays == 0,
                    label = { Text("@username (Public Handle)") },
                    prefix = { Text("@", fontWeight = FontWeight.Bold) },
                    supportingText = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.LockClock, contentDescription = null, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (userCooldownDays > 0) {
                                    "Locked for $userCooldownDays more day(s) — changes allowed once every 21 days"
                                } else {
                                    "Used for search & profile link • Editable once every 21 days"
                                },
                                color = if (userCooldownDays > 0) NexoraWarningAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_username_input")
                )

                OutlinedTextField(
                    value = bioDraft,
                    onValueChange = { if (it.length <= 220) bioDraft = it },
                    label = { Text("Bio") },
                    placeholder = { Text("Tell creators about your goals, sport, or vibe...") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider()
                Text("Social Profile Links", fontSize = 12.sp, fontWeight = FontWeight.Bold)

                OutlinedTextField(value = tiktok, onValueChange = { tiktok = it }, label = { Text("TikTok (@handle or URL)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = instagram, onValueChange = { instagram = it }, label = { Text("Instagram (@handle or URL)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = facebook, onValueChange = { facebook = it }, label = { Text("Facebook (profile or URL)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = youtube, onValueChange = { youtube = it }, label = { Text("YouTube (@channel or URL)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = website, onValueChange = { website = it }, label = { Text("Website URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        enabled = !isSaving && !isUploadingAvatar,
                        onClick = {
                            isSaving = true
                            scope.launch {
                                val linksMap = mapOf(
                                    "tiktok" to tiktok.trim(),
                                    "instagram" to instagram.trim(),
                                    "facebook" to facebook.trim(),
                                    "youtube" to youtube.trim(),
                                    "website" to website.trim()
                                )
                                socialRepository.customizeProfileWithCooldowns(
                                    newDisplayName = if (nickCooldownDays == 0) displayNameDraft.trim() else null,
                                    newRawUsername = if (userCooldownDays == 0) usernameDraft.trim() else null,
                                    bio = bioDraft.trim(),
                                    photoUrl = photoUrlDraft.ifBlank { null },
                                    profileAccentTheme = themeDraft,
                                    socialLinks = linksMap
                                ).onSuccess {
                                    Toast.makeText(context, "Profile updated!", Toast.LENGTH_SHORT).show()
                                    onDismiss()
                                }.onFailure { err ->
                                    Toast.makeText(context, err.localizedMessage ?: "Failed to update profile", Toast.LENGTH_LONG).show()
                                }
                                isSaving = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NexoraPurplePrimary),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("save_profile_edits_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Text("Save Changes", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SearchUsersByUsernameDialog(
    socialRepository: SocialFeedRepository,
    myUid: String,
    onSelectCreator: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<PublicUserProfile>>(emptyList()) }
    var isSearching by remember { mutableStateOf(true) }

    LaunchedEffect(query) {
        isSearching = true
        delay(220L)
        socialRepository.searchProfilesByUsername(query)
            .onSuccess { results = it }
        isSearching = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(min = 380.dp, max = 640.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.PersonSearch, contentDescription = null, tint = NexoraPurpleHighlight)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Find Creators by @username", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close search")
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Type @username or creator name...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotBlank()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().testTag("search_username_input")
                )

                if (isSearching) {
                    Box(modifier = Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = NexoraPurpleHighlight)
                    }
                } else if (results.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = if (query.isBlank()) "No creators found yet." else "No profile matches \"$query\"",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        items(results, key = { it.userId.ifBlank { it.id } }) { creator ->
                            val cid = creator.userId.ifBlank { creator.id }
                            val ringTheme = ProfileAccentTheme.fromId(creator.profileAccentTheme)
                            Surface(
                                onClick = {
                                    onSelectCreator(cid)
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 58.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .border(2.dp, Brush.linearGradient(ringTheme.ringColors), CircleShape)
                                            .background(NexoraPurplePrimary.copy(alpha = 0.25f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (creator.photoUrl.isNotBlank()) {
                                            NexoraMediaImage(
                                                modelUrl = creator.photoUrl,
                                                contentDescription = creator.displayName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Text(
                                                text = creator.displayName.take(1).ifBlank { "U" }.uppercase(),
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = creator.displayName.ifBlank { "NEXORA User" },
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (cid == myUid) {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("You", fontSize = 10.sp, color = NexoraSuccessGreen, fontWeight = FontWeight.Bold)
                                            }
                                            if (creator.promotedCreator) {
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Icon(Icons.Default.Star, contentDescription = null, tint = NexoraWarningAmber, modifier = Modifier.size(13.dp))
                                            }
                                        }
                                        Text(
                                            text = "@${creator.username.ifBlank { "nx_user" }} • ${formatCompactCount(creator.followersCount)} followers",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = "View",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = NexoraPurpleHighlight
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileVisitorsDialog(
    myUid: String,
    socialRepository: SocialFeedRepository,
    onSelectVisitor: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val visitors by socialRepository.observeProfileViews(myUid).collectAsState(initial = emptyList())

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(min = 340.dp, max = 600.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Visibility, contentDescription = null, tint = Color(0xFF00F2EA))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("Profile Views (${visitors.size})", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Text("People who visited your profile", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Row {
                        if (visitors.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    scope.launch {
                                        socialRepository.clearProfileViews(myUid).onSuccess {
                                            Toast.makeText(context, "Visitor history cleared", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            ) {
                                Icon(Icons.Default.DeleteSweep, contentDescription = "Clear visitor history", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close visitors")
                        }
                    }
                }

                if (visitors.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Visibility, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(34.dp))
                            Text(
                                text = "No profile visits recorded yet",
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "When other NEXORA creators view your profile, they appear right here.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        items(visitors, key = { it.viewerId.ifBlank { it.id } }) { visit: ProfileViewEntry ->
                            Surface(
                                onClick = {
                                    val vid = visit.viewerId.ifBlank { visit.id }
                                    if (vid.isNotBlank()) {
                                        onSelectVisitor(vid)
                                        onDismiss()
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .background(NexoraPurplePrimary.copy(alpha = 0.28f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (visit.viewerPhotoUrl.isNotBlank()) {
                                            NexoraMediaImage(
                                                modelUrl = visit.viewerPhotoUrl,
                                                contentDescription = visit.viewerName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Text(
                                                text = visit.viewerName.take(1).ifBlank { "V" }.uppercase(),
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = visit.viewerName.ifBlank { "NEXORA Creator" },
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val sub = buildString {
                                            if (visit.viewerUsername.isNotBlank()) append("@${visit.viewerUsername} • ")
                                            append("Viewed ${formatRelativeVisitTime(visit.viewedAtMs)}")
                                        }
                                        Text(
                                            text = sub,
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = "Profile",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF00F2EA)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileMenuDialog(
    onOpenSettings: () -> Unit,
    onOpenBanner: () -> Unit,
    onOpenStudio: () -> Unit,
    onRequestLogout: () -> Unit,
    onRequestDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Creator Settings & Account", fontWeight = FontWeight.Bold, fontSize = 17.sp)

                ProfileMenuRow(
                    icon = Icons.Default.Settings,
                    label = "App Settings & Updates",
                    tint = NexoraPurpleHighlight,
                    onClick = { onDismiss(); onOpenSettings() }
                )
                ProfileMenuRow(
                    icon = Icons.Default.Wallpaper,
                    label = "Live Profile Banner",
                    tint = Color(0xFF00F2EA),
                    onClick = { onDismiss(); onOpenBanner() }
                )
                ProfileMenuRow(
                    icon = Icons.Default.Videocam,
                    label = "Creator Upload & Edit Studio",
                    tint = NexoraWarningAmber,
                    onClick = { onDismiss(); onOpenStudio() }
                )
                HorizontalDivider()
                ProfileMenuRow(
                    icon = Icons.AutoMirrored.Filled.Logout,
                    label = "Log Out",
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = { onDismiss(); onRequestLogout() }
                )
                ProfileMenuRow(
                    icon = Icons.Default.Delete,
                    label = "Delete Account & Cloud Data",
                    tint = NexoraErrorRed,
                    onClick = { onDismiss(); onRequestDelete() }
                )
            }
        }
    }
}

@Composable
private fun ProfileMenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Text(label, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        }
    }
}

@Composable
fun LiveBannerChooserDialog(
    myPosts: List<SocialPost>,
    effectiveBannerUrl: String,
    isUploadingBanner: Boolean,
    onPickFromPhone: () -> Unit,
    onSetFromPost: (SocialPost) -> Unit,
    onResetBanner: () -> Unit,
    onDismiss: () -> Unit
) {
    val mediaPosts = remember(myPosts) {
        myPosts.filter { it.mediaUrl.isNotBlank() && it.mediaType != SocialMediaType.TEXT.raw }
    }
    Dialog(onDismissRequest = { if (!isUploadingBanner) onDismiss() }) {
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
                Text("Choose Live Profile Banner", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                Text(
                    text = "Pick a looping video or photo from your phone gallery, or reuse one of your published posts.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
                Button(
                    enabled = !isUploadingBanner,
                    onClick = onPickFromPhone,
                    colors = ButtonDefaults.buttonColors(containerColor = NexoraPurplePrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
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
                    Text("Or Select From Your Posts:", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    mediaPosts.take(6).forEach { post ->
                        Surface(
                            onClick = { onSetFromPost(post) },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (post.mediaType == SocialMediaType.VIDEO.raw) Icons.Default.Videocam else Icons.Default.Image,
                                    contentDescription = null,
                                    tint = NexoraPurpleHighlight
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(post.caption.ifBlank { "${post.mediaType} Post" }, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
                            }
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    if (effectiveBannerUrl.isNotBlank()) {
                        TextButton(onClick = onResetBanner) { Text("Reset", color = NexoraErrorRed) }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }
                    TextButton(onClick = onDismiss) { Text("Close") }
                }
            }
        }
    }
}

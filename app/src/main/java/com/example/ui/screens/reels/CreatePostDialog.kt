package com.example.ui.screens.reels

import android.net.Uri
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import coil.compose.AsyncImage
import com.example.data.model.PublicUserProfile
import com.example.data.model.SocialMediaType
import com.example.data.remote.OnlineMusicTrack
import com.example.data.repository.SocialFeedRepository
import com.example.ui.theme.NexoraErrorRed
import com.example.ui.theme.NexoraPurpleHighlight
import com.example.ui.theme.NexoraPurplePrimary
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun CreatePostDialog(
    socialRepository: SocialFeedRepository,
    myProfile: PublicUserProfile?,
    suggestedActivityBadge: String = "",
    suggestedMusicTag: String = "",
    onDismiss: () -> Unit,
    onPostPublished: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var mediaType by remember { mutableStateOf(SocialMediaType.PHOTO) }
    var caption by remember { mutableStateOf("") }
    var musicTag by remember { mutableStateOf(suggestedMusicTag) }
    var selectedOnlineTrack by remember { mutableStateOf<OnlineMusicTrack?>(null) }
    var showOnlineMusicPicker by remember { mutableStateOf(false) }

    var includeActivityBadge by remember { mutableStateOf(suggestedActivityBadge.isNotBlank()) }
    var selectedTextTheme by remember { mutableStateOf("aurora") }

    var pickedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var editedPhotoFile by remember { mutableStateOf<File?>(null) }
    var showPhotoEditor by remember { mutableStateOf(false) }

    var pickedVideoUri by remember { mutableStateOf<Uri?>(null) }
    var editedVideoFile by remember { mutableStateOf<File?>(null) }
    var showVideoEditor by remember { mutableStateOf(false) }

    var isPublishing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedPhotoUri = uri
            editedPhotoFile = null
            showPhotoEditor = true
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedVideoUri = uri
            editedVideoFile = null
            showVideoEditor = true
        }
    }

    Dialog(
        onDismissRequest = { if (!isPublishing) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { if (!isPublishing) onDismiss() }) {
                        Icon(Icons.Default.Close, contentDescription = "Close post studio")
                    }
                    Text(
                        text = "Create Reel / Post",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Button(
                        enabled = !isPublishing,
                        onClick = {
                            errorMessage = null
                            when (mediaType) {
                                SocialMediaType.TEXT -> {
                                    if (caption.isBlank()) {
                                        errorMessage = "Write your post text first."
                                        return@Button
                                    }
                                }
                                SocialMediaType.PHOTO -> {
                                    if (pickedPhotoUri == null && editedPhotoFile == null) {
                                        errorMessage = "Select or edit a photo first."
                                        return@Button
                                    }
                                }
                                SocialMediaType.VIDEO -> {
                                    if (pickedVideoUri == null && editedVideoFile == null) {
                                        errorMessage = "Select or edit a video first."
                                        return@Button
                                    }
                                }
                            }

                            isPublishing = true
                            scope.launch {
                                var uploadedUrl = ""
                                if (mediaType == SocialMediaType.PHOTO) {
                                    val uploadRes = socialRepository.uploadCompressedImage(
                                        context = context,
                                        imageUri = pickedPhotoUri,
                                        localFile = editedPhotoFile,
                                        folder = "reels"
                                    )
                                    if (uploadRes.isFailure) {
                                        isPublishing = false
                                        errorMessage = uploadRes.exceptionOrNull()?.localizedMessage
                                        return@launch
                                    }
                                    uploadedUrl = uploadRes.getOrThrow()
                                } else if (mediaType == SocialMediaType.VIDEO) {
                                    val uploadRes = socialRepository.uploadVideoFile(
                                        context = context,
                                        videoUri = pickedVideoUri,
                                        localFile = editedVideoFile,
                                        folder = "reels"
                                    )
                                    if (uploadRes.isFailure) {
                                        isPublishing = false
                                        errorMessage = uploadRes.exceptionOrNull()?.localizedMessage
                                        return@launch
                                    }
                                    uploadedUrl = uploadRes.getOrThrow()
                                }

                                val postRes = socialRepository.createSocialPost(
                                    mediaType = mediaType,
                                    mediaUrl = uploadedUrl,
                                    caption = caption.ifBlank { "Shared from NEXORA" },
                                    authorProfile = myProfile,
                                    textBgTheme = selectedTextTheme,
                                    musicTag = selectedOnlineTrack?.displayTag ?: musicTag,
                                    musicTitle = selectedOnlineTrack?.title.orEmpty(),
                                    musicArtist = selectedOnlineTrack?.artist.orEmpty(),
                                    musicPreviewUrl = selectedOnlineTrack?.previewUrl.orEmpty(),
                                    musicArtworkUrl = selectedOnlineTrack?.artworkUrl.orEmpty(),
                                    activityBadge = if (includeActivityBadge) suggestedActivityBadge else ""
                                )
                                isPublishing = false
                                postRes.onSuccess {
                                    Toast.makeText(context, "Published to NEXORA Reels!", Toast.LENGTH_SHORT).show()
                                    onPostPublished()
                                }.onFailure { err ->
                                    errorMessage = err.localizedMessage ?: "Failed to publish post"
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NexoraPurplePrimary),
                        modifier = Modifier.testTag("publish_post_button")
                    ) {
                        if (isPublishing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Text("Post", fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }

                // Post Type Selector: Video Reel | Photo | Text Post
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        Triple(SocialMediaType.VIDEO, "Video Reel", Icons.Default.Videocam),
                        Triple(SocialMediaType.PHOTO, "Photo", Icons.Default.Image),
                        Triple(SocialMediaType.TEXT, "Text Post", Icons.Default.TextFields)
                    ).forEach { (type, label, icon) ->
                        val selected = mediaType == type
                        Surface(
                            onClick = { mediaType = type; errorMessage = null },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) NexoraPurplePrimary else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                if (selected) NexoraPurpleHighlight else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("post_type_${type.raw.lowercase()}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = label,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                when (mediaType) {
                    SocialMediaType.PHOTO -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                                .clickable {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            val displayModel = editedPhotoFile ?: pickedPhotoUri
                            if (displayModel != null) {
                                AsyncImage(
                                    model = displayModel,
                                    contentDescription = "Selected photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(36.dp), tint = NexoraPurpleHighlight)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text("Tap to Pick Photo & Open Editor", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        if (pickedPhotoUri != null) {
                            OutlinedButton(
                                onClick = { showPhotoEditor = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("open_photo_editor_btn")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (editedPhotoFile != null) "Re-Edit Photo (Crop / Filter / Text)" else "Edit Photo")
                            }
                        }
                    }

                    SocialMediaType.VIDEO -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0xFF100A24))
                                .border(1.dp, NexoraPurplePrimary.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                                .clickable {
                                    videoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(40.dp), tint = NexoraPurpleHighlight)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = when {
                                        editedVideoFile != null -> "Edited Video Clip Ready (${(editedVideoFile!!.length() / 1024)} KB)"
                                        pickedVideoUri != null -> "Video Selected • Ready to Trim & Filter"
                                        else -> "Tap to Pick Video & Open Video Editor"
                                    },
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                        if (pickedVideoUri != null) {
                            OutlinedButton(
                                onClick = { showVideoEditor = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("open_video_editor_btn")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Trim, Mute & Filter Video")
                            }
                        }
                    }

                    SocialMediaType.TEXT -> {
                        val gradients = listOf(
                            "aurora" to listOf(Color(0xFF4C1D95), Color(0xFF0EA5E9)),
                            "sunset" to listOf(Color(0xFFBE123C), Color(0xFFF59E0B)),
                            "emerald" to listOf(Color(0xFF065F46), Color(0xFF10B981)),
                            "midnight" to listOf(Color(0xFF0F172A), Color(0xFF6D28D9))
                        )
                        val activeColors = gradients.firstOrNull { it.first == selectedTextTheme }?.second
                            ?: gradients.first().second
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Brush.linearGradient(activeColors))
                                .padding(20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = caption.ifBlank { "Your inspirational quote, achievement, or thought..." },
                                color = Color.White,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            gradients.forEach { (id, cols) ->
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Brush.linearGradient(cols))
                                        .border(
                                            width = if (selectedTextTheme == id) 2.dp else 0.dp,
                                            color = Color.White,
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable { selectedTextTheme = id }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = caption,
                    onValueChange = { if (it.length <= 500) caption = it },
                    label = { Text(if (mediaType == SocialMediaType.TEXT) "Post Text" else "Caption & #tags") },
                    placeholder = { Text("Share your focus win, gym progress, or thoughts...") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("post_caption_input"),
                    shape = RoundedCornerShape(14.dp)
                )

                // Online Music Attachment (like TikTok / Facebook Music)
                if (selectedOnlineTrack != null) {
                    val track = selectedOnlineTrack!!
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = NexoraPurplePrimary.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, NexoraPurpleHighlight),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (track.artworkUrl.isNotBlank()) {
                                AsyncImage(
                                    model = track.artworkUrl,
                                    contentDescription = track.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                            } else {
                                Icon(Icons.Default.MusicNote, contentDescription = null, tint = NexoraPurpleHighlight)
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(track.title, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(track.artist, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                            IconButton(onClick = { selectedOnlineTrack = null }) {
                                Icon(Icons.Default.Close, contentDescription = "Remove attached song")
                            }
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = { showOnlineMusicPicker = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("open_online_music_picker_btn")
                    ) {
                        Icon(Icons.Default.MusicNote, contentDescription = null, tint = NexoraPurpleHighlight)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Add Online Song (Search Any Track)", fontWeight = FontWeight.Bold)
                    }
                }

                if (suggestedActivityBadge.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(NexoraPurplePrimary.copy(alpha = 0.14f))
                            .clickable { includeActivityBadge = !includeActivityBadge }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Checkbox(checked = includeActivityBadge, onCheckedChange = { includeActivityBadge = it })
                        Column {
                            Text("Attach Verified NEXORA Activity Proof", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(suggestedActivityBadge, fontSize = 11.sp, color = NexoraPurpleHighlight)
                        }
                    }
                }

                errorMessage?.let { err ->
                    Text(text = err, color = NexoraErrorRed, fontSize = 13.sp)
                }
            }
        }
    }

    if (showOnlineMusicPicker) {
        OnlineMusicPickerDialog(
            initialSelectedTrack = selectedOnlineTrack,
            onSelectTrack = { track ->
                selectedOnlineTrack = track
                musicTag = track.displayTag
                showOnlineMusicPicker = false
            },
            onDismiss = { showOnlineMusicPicker = false }
        )
    }

    if (showPhotoEditor && pickedPhotoUri != null) {
        PhotoEditorDialog(
            sourceUri = pickedPhotoUri!!,
            onDismiss = { showPhotoEditor = false },
            onExported = { file ->
                editedPhotoFile = file
                showPhotoEditor = false
            }
        )
    }

    if (showVideoEditor && pickedVideoUri != null) {
        VideoEditorDialog(
            sourceUri = pickedVideoUri!!,
            onDismiss = { showVideoEditor = false },
            onExported = { file ->
                editedVideoFile = file
                showVideoEditor = false
            }
        )
    }
}

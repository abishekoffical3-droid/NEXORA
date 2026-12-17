package com.example.ui.screens.reels

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import androidx.media3.common.util.UnstableApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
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
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.data.model.PublicUserProfile
import com.example.data.model.SocialMediaType
import com.example.data.model.SocialPost
import com.example.data.repository.SocialFeedRepository
import com.example.ui.theme.NexoraPurpleHighlight
import com.example.ui.theme.NexoraPurplePrimary
import com.example.ui.theme.NexoraWarningAmber

fun textReelGradientFor(theme: String): List<Color> = when (theme.lowercase()) {
    "sunset" -> listOf(Color(0xFFBE123C), Color(0xFFF59E0B))
    "emerald" -> listOf(Color(0xFF065F46), Color(0xFF10B981))
    "midnight" -> listOf(Color(0xFF0F172A), Color(0xFF6D28D9))
    else -> listOf(Color(0xFF4C1D95), Color(0xFF0EA5E9))
}

@Composable
fun NexoraMediaImage(
    modelUrl: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val context = LocalContext.current
    val resolvedModel by produceState<Any?>(
        initialValue = if (SocialFeedRepository.isNxCloudMediaUrl(modelUrl)) null else modelUrl,
        key1 = modelUrl
    ) {
        value = if (SocialFeedRepository.isNxCloudMediaUrl(modelUrl)) {
            SocialFeedRepository.resolveCloudMediaFile(context, modelUrl)
        } else {
            modelUrl
        }
    }

    if (resolvedModel != null) {
        AsyncImage(
            model = resolvedModel,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier.background(Color(0xFF140D2A)),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = NexoraPurpleHighlight,
                strokeWidth = 2.dp
            )
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun NexoraLoopingVideoPlayer(
    videoUrl: String,
    isPlaying: Boolean,
    isMuted: Boolean,
    modifier: Modifier = Modifier,
    cropFill: Boolean = true
) {
    val context = LocalContext.current
    val resolvedUri by produceState<Uri?>(
        initialValue = if (SocialFeedRepository.isNxCloudMediaUrl(videoUrl)) null else Uri.parse(videoUrl),
        key1 = videoUrl
    ) {
        value = if (SocialFeedRepository.isNxCloudMediaUrl(videoUrl)) {
            SocialFeedRepository.resolveCloudMediaFile(context, videoUrl)?.let { Uri.fromFile(it) }
        } else {
            Uri.parse(videoUrl)
        }
    }

    val activeUri = resolvedUri
    if (activeUri == null) {
        Box(
            modifier = modifier.background(Color(0xFF0A061A)),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = NexoraPurpleHighlight, strokeWidth = 2.dp)
        }
        return
    }

    val player = remember(activeUri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(activeUri))
            repeatMode = Player.REPEAT_MODE_ONE
            volume = if (isMuted) 0f else 1f
            prepare()
        }
    }

    LaunchedEffect(isPlaying, activeUri) {
        player.playWhenReady = isPlaying
    }

    LaunchedEffect(isMuted, activeUri) {
        player.volume = if (isMuted) 0f else 1f
    }

    DisposableEffect(activeUri) {
        onDispose {
            player.release()
        }
    }

    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                useController = false
                resizeMode = if (cropFill) {
                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                } else {
                    AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                this.player = player
            }
        },
        update = { pv ->
            if (pv.player !== player) {
                pv.player = player
            }
        },
        modifier = modifier
    )
}

@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
fun SocialLinkButtonsFlow(
    socialLinks: Map<String, String>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val validLinks = remember(socialLinks) {
        socialLinks.entries.filter { it.value.isNotBlank() }
    }
    if (validLinks.isEmpty()) return

    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        validLinks.forEach { (platform, rawUrl) ->
            val label = when (platform.lowercase()) {
                "tiktok" -> "TikTok"
                "facebook" -> "Facebook"
                "instagram" -> "Instagram"
                "youtube" -> "YouTube"
                "website" -> "Website"
                else -> platform.replaceFirstChar { it.uppercase() }
            }
            val accent = when (platform.lowercase()) {
                "tiktok" -> Color(0xFF00F2EA)
                "facebook" -> Color(0xFF3B82F6)
                "instagram" -> Color(0xFFEC4899)
                "youtube" -> Color(0xFFEF4444)
                else -> NexoraPurpleHighlight
            }
            Surface(
                onClick = { openExternalProfileLink(context, platform, rawUrl) },
                shape = RoundedCornerShape(12.dp),
                color = accent.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("social_link_btn_${platform.lowercase()}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (platform.lowercase() == "website") Icons.Default.Language else Icons.Default.OpenInNew,
                        contentDescription = "Open $label",
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = label,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

fun openExternalProfileLink(context: Context, platform: String, rawValue: String) {
    val trimmed = rawValue.trim()
    val url = when {
        trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true) -> trimmed
        platform.equals("tiktok", ignoreCase = true) -> "https://www.tiktok.com/@${trimmed.removePrefix("@")}"
        platform.equals("facebook", ignoreCase = true) -> "https://www.facebook.com/${trimmed.removePrefix("@")}"
        platform.equals("instagram", ignoreCase = true) -> "https://www.instagram.com/${trimmed.removePrefix("@")}"
        platform.equals("youtube", ignoreCase = true) -> "https://www.youtube.com/@${trimmed.removePrefix("@")}"
        else -> "https://$trimmed"
    }
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }.onFailure {
        Toast.makeText(context, "Unable to open link", Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun CreatorProfileSheet(
    creatorId: String,
    socialRepository: SocialFeedRepository,
    myUid: String,
    isFollowing: Boolean,
    myProfile: PublicUserProfile? = null,
    onDismiss: () -> Unit,
    onToggleFollow: () -> Unit,
    onSelectPost: (SocialPost) -> Unit
) {
    val creatorProfile by socialRepository.observePublicProfile(creatorId).collectAsState(initial = null)
    val creatorPosts by socialRepository.observePostsByAuthor(creatorId).collectAsState(initial = emptyList())

    LaunchedEffect(creatorId, myUid) {
        if (creatorId.isNotBlank() && myUid.isNotBlank() && creatorId != myUid) {
            socialRepository.recordProfileView(creatorId, myProfile)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Live Background Banner + Header
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF2B1055), Color(0xFF130B2B))
                                )
                            )
                    ) {
                        val profile = creatorProfile
                        if (profile != null && profile.bannerUrl.isNotBlank()) {
                            if (profile.bannerMediaType.equals("VIDEO", ignoreCase = true)) {
                                NexoraLoopingVideoPlayer(
                                    videoUrl = profile.bannerUrl,
                                    isPlaying = true,
                                    isMuted = true,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                NexoraMediaImage(
                                    modelUrl = profile.bannerUrl,
                                    contentDescription = "Creator live banner",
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
                                        listOf(
                                            Color.Black.copy(alpha = 0.28f),
                                            Color.Black.copy(alpha = 0.72f)
                                        )
                                    )
                                )
                        )

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(12.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close creator profile",
                                tint = Color.White
                            )
                        }

                        if (profile == null) {
                            CircularProgressIndicator(
                                modifier = Modifier.align(Alignment.Center),
                                color = NexoraPurpleHighlight
                            )
                        } else {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(66.dp)
                                        .clip(CircleShape)
                                        .background(NexoraPurplePrimary.copy(alpha = 0.35f))
                                        .border(2.dp, NexoraPurpleHighlight, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (profile.photoUrl.isNotBlank()) {
                                        NexoraMediaImage(
                                            modelUrl = profile.photoUrl,
                                            contentDescription = profile.displayName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Text(
                                            text = profile.displayName.take(1).ifBlank { "C" }.uppercase(),
                                            color = Color.White,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 24.sp
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = profile.displayName.ifBlank { "NEXORA Creator" },
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 18.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (profile.promotedCreator || profile.followersCount >= 100) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = NexoraWarningAmber
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Star,
                                                        contentDescription = "Featured Creator",
                                                        tint = Color.Black,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(2.dp))
                                                    Text(
                                                        text = "PROMOTED",
                                                        color = Color.Black,
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.ExtraBold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (profile.username.isNotBlank()) {
                                        Text(
                                            text = "@${profile.username}",
                                            color = NexoraPurpleHighlight,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    if (profile.bio.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = profile.bio,
                                            color = Color.White.copy(alpha = 0.88f),
                                            fontSize = 12.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Stats & Follow CTA
                creatorProfile?.let { profile ->
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                CreatorStatBlock("Followers", profile.followersCount)
                                CreatorStatBlock("Following", profile.followingCount)
                                CreatorStatBlock("Likes", profile.totalLikesReceived)
                                CreatorStatBlock("Posts", creatorPosts.size)
                            }

                            if (creatorId != myUid) {
                                if (isFollowing) {
                                    OutlinedButton(
                                        onClick = onToggleFollow,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                    ) {
                                        Text("Following ✓", fontWeight = FontWeight.Bold)
                                    }
                                } else {
                                    Button(
                                        onClick = onToggleFollow,
                                        colors = ButtonDefaults.buttonColors(containerColor = NexoraPurplePrimary),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                    ) {
                                        Text("Follow Creator", color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            if (profile.socialLinks.isNotEmpty()) {
                                SocialLinkButtonsFlow(socialLinks = profile.socialLinks)
                            }
                        }
                    }
                }

                // Creator Posts 3-Column Grid
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Posts (${creatorPosts.size})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        if (creatorPosts.isEmpty()) {
                            Text(
                                text = "This creator hasn't uploaded any posts yet.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 13.sp
                            )
                        } else {
                            SocialPostGrid(
                                posts = creatorPosts,
                                onPostClick = onSelectPost
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreatorStatBlock(label: String, count: Int) {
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
fun SocialPostGrid(
    posts: List<SocialPost>,
    onPostClick: (SocialPost) -> Unit,
    modifier: Modifier = Modifier
) {
    val rows = remember(posts) { posts.chunked(3) }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        rows.forEach { rowPosts ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rowPosts.forEach { post ->
                    val type = SocialMediaType.fromRaw(post.mediaType)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(0.76f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { onPostClick(post) }
                    ) {
                        when (type) {
                            SocialMediaType.TEXT -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Brush.linearGradient(textReelGradientFor(post.textBgTheme)))
                                        .padding(8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = post.caption,
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 4,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            SocialMediaType.PHOTO -> {
                                NexoraMediaImage(
                                    modelUrl = post.mediaUrl,
                                    contentDescription = post.caption,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            SocialMediaType.VIDEO -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color(0xFF140D2A)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Videocam,
                                        contentDescription = "Video Reel",
                                        tint = NexoraPurpleHighlight,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                        }

                        if (type == SocialMediaType.VIDEO) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(18.dp)
                            )
                        }

                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                                    )
                                )
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Views",
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(
                                    text = formatCompactCount(post.viewsCount),
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (post.likesCount > 0) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Favorite,
                                        contentDescription = "Likes",
                                        tint = Color.White.copy(alpha = 0.9f),
                                        modifier = Modifier.size(10.dp)
                                    )
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text(
                                        text = formatCompactCount(post.likesCount),
                                        color = Color.White.copy(alpha = 0.9f),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
                repeat(3 - rowPosts.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

fun formatCompactCount(count: Int): String = when {
    count >= 1_000_000 -> String.format("%.1fM", count / 1_000_000f)
    count >= 1_000 -> String.format("%.1fK", count / 1_000f)
    else -> count.toString()
}

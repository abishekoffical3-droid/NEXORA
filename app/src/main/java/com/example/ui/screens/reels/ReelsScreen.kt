package com.example.ui.screens.reels

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import coil.compose.AsyncImage
import com.example.data.model.PostComment
import com.example.data.model.PublicUserProfile
import com.example.data.model.SocialMediaType
import com.example.data.model.SocialPost
import com.example.data.model.StoryItem
import com.example.data.remote.OnlineMusicTrack
import com.example.data.repository.SocialFeedRepository
import com.example.ui.theme.NexoraErrorRed
import com.example.ui.theme.NexoraPurpleHighlight
import com.example.ui.theme.NexoraPurplePrimary
import com.example.ui.theme.NexoraSuccessGreen
import com.example.ui.theme.NexoraWarningAmber
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class ReelsFeedFilter(val label: String) {
    FOR_YOU("For You"),
    FOLLOWING("Following"),
    VIDEO("Videos"),
    PHOTO("Photos"),
    TEXT("Text")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReelsScreen(
    socialRepository: SocialFeedRepository,
    myPublicProfile: PublicUserProfile?,
    suggestedActivityBadge: String = "",
    suggestedMusicTag: String = ""
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val myUid = remember { Firebase.auth.currentUser?.uid.orEmpty() }

    val allPosts by socialRepository.observeReelsFeed(pageSize = 30L).collectAsState(initial = emptyList())
    val activeStories by socialRepository.observeActiveStories().collectAsState(initial = emptyList())
    val promotedCreators by socialRepository.observePromotedCreators().collectAsState(initial = emptyList())
    val followingIds by socialRepository.observeFollowingUserIds().collectAsState(initial = emptySet())

    var selectedFilter by remember { mutableStateOf(ReelsFeedFilter.FOR_YOU) }
    var isMuted by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showCreateStoryDialog by remember { mutableStateOf(false) }
    var viewingAuthorStories by remember { mutableStateOf<List<StoryItem>>(emptyList()) }
    var activeCommentPost by remember { mutableStateOf<SocialPost?>(null) }
    var activeCreatorId by remember { mutableStateOf<String?>(null) }
    var postToDelete by remember { mutableStateOf<SocialPost?>(null) }

    val likedPostMap = remember { mutableStateMapOf<String, Boolean>() }
    val bookmarkedPostMap = remember { mutableStateMapOf<String, Boolean>() }

    val groupedStories = remember(activeStories) {
        activeStories.groupBy { it.authorId }.values.toList()
    }

    val visiblePosts = remember(allPosts, selectedFilter, followingIds) {
        when (selectedFilter) {
            ReelsFeedFilter.FOR_YOU -> allPosts
            ReelsFeedFilter.FOLLOWING -> allPosts.filter { it.authorId in followingIds || it.authorId == myUid }
            ReelsFeedFilter.VIDEO -> allPosts.filter { SocialMediaType.fromRaw(it.mediaType) == SocialMediaType.VIDEO }
            ReelsFeedFilter.PHOTO -> allPosts.filter { SocialMediaType.fromRaw(it.mediaType) == SocialMediaType.PHOTO }
            ReelsFeedFilter.TEXT -> allPosts.filter { SocialMediaType.fromRaw(it.mediaType) == SocialMediaType.TEXT }
        }
    }

    val pagerState = rememberPagerState(pageCount = { visiblePosts.size })

    LaunchedEffect(visiblePosts.size) {
        if (visiblePosts.isNotEmpty() && pagerState.currentPage >= visiblePosts.size) {
            pagerState.scrollToPage(0)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF070512))
    ) {
        if (visiblePosts.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 188.dp, start = 24.dp, end = 24.dp, bottom = 32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = NexoraPurplePrimary.copy(alpha = 0.2f),
                        modifier = Modifier.size(72.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = NexoraPurpleHighlight, modifier = Modifier.size(36.dp))
                        }
                    }
                    Text(
                        text = when (selectedFilter) {
                            ReelsFeedFilter.FOLLOWING -> "No posts from people you follow yet"
                            else -> "Be the First Creator on NEXORA Reels"
                        },
                        color = Color.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Only real user videos, photos, stories, and text posts appear here with online music and unique 1-per-user views!",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = { showCreateDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = NexoraPurplePrimary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(48.dp).testTag("empty_reels_create_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = Color.White)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Publish Video, Photo or Text", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            VerticalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                key = { idx -> visiblePosts[idx].id },
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val post = visiblePosts[page]
                val isCurrentPage = pagerState.currentPage == page &&
                    !showCreateDialog &&
                    !showCreateStoryDialog &&
                    viewingAuthorStories.isEmpty() &&
                    activeCommentPost == null &&
                    activeCreatorId == null

                LaunchedEffect(post.id) {
                    if (!likedPostMap.containsKey(post.id)) {
                        likedPostMap[post.id] = socialRepository.isPostLikedByMe(post.id)
                    }
                    if (!bookmarkedPostMap.containsKey(post.id)) {
                        bookmarkedPostMap[post.id] = socialRepository.isPostBookmarkedByMe(post.id)
                    }
                }

                val isLiked = likedPostMap[post.id] ?: false
                val isBookmarked = bookmarkedPostMap[post.id] ?: false
                val isFollowingAuthor = post.authorId in followingIds

                ReelPostPage(
                    post = post,
                    myUid = myUid,
                    isActivePage = isCurrentPage,
                    isMuted = isMuted,
                    isLiked = isLiked,
                    isBookmarked = isBookmarked,
                    isFollowingAuthor = isFollowingAuthor,
                    onRecordUniqueView = { postId ->
                        socialRepository.recordUniquePostView(postId)
                    },
                    onToggleMute = { isMuted = !isMuted },
                    onToggleLike = {
                        val next = !(likedPostMap[post.id] ?: false)
                        likedPostMap[post.id] = next
                        scope.launch {
                            socialRepository.toggleLikePost(post).onFailure {
                                likedPostMap[post.id] = !next
                            }
                        }
                    },
                    onDoubleTapLike = {
                        if (likedPostMap[post.id] != true) {
                            likedPostMap[post.id] = true
                            scope.launch {
                                socialRepository.toggleLikePost(post).onFailure {
                                    likedPostMap[post.id] = false
                                }
                            }
                        }
                    },
                    onToggleBookmark = {
                        val next = !(bookmarkedPostMap[post.id] ?: false)
                        bookmarkedPostMap[post.id] = next
                        scope.launch {
                            socialRepository.toggleBookmarkPost(post.id).onFailure {
                                bookmarkedPostMap[post.id] = !next
                            }
                        }
                    },
                    onOpenComments = { activeCommentPost = post },
                    onOpenCreator = { activeCreatorId = post.authorId },
                    onToggleFollow = {
                        scope.launch { socialRepository.toggleFollow(post.authorId) }
                    },
                    onSharePost = {
                        val shareText = buildString {
                            append(post.authorName.ifBlank { "NEXORA Creator" })
                            if (post.authorUsername.isNotBlank()) append(" (@${post.authorUsername})")
                            append(" on NEXORA Reels:\n\n")
                            append(post.caption)
                            if (post.mediaUrl.isNotBlank()) {
                                append("\n\n${post.mediaUrl}")
                            }
                        }
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share Reel"))
                        scope.launch { socialRepository.incrementShareCount(post.id) }
                    },
                    onDeleteOwnPost = { postToDelete = post }
                )
            }
        }

        // Top Overlay Header: Filter Pills + Create Post + 24h Stories + Rising Stars
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)
                    )
                )
                .padding(top = 10.dp, start = 12.dp, end = 12.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ReelsFeedFilter.entries.forEach { filter ->
                        val selected = selectedFilter == filter
                        Surface(
                            onClick = { selectedFilter = filter },
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) NexoraPurplePrimary else Color.Black.copy(alpha = 0.45f),
                            border = BorderStroke(
                                1.dp,
                                if (selected) NexoraPurpleHighlight else Color.White.copy(alpha = 0.22f)
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 40.dp)
                                .testTag("reels_filter_${filter.name.lowercase()}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = filter.label,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    onClick = { showCreateDialog = true },
                    shape = RoundedCornerShape(16.dp),
                    color = NexoraPurplePrimary,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("reels_create_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Create Reel or Post", tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Post", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // 24-Hour Stories Strip
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clickable { showCreateStoryDialog = true }
                            .testTag("add_story_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(NexoraPurplePrimary.copy(alpha = 0.28f))
                                .border(2.dp, Color(0xFF00F2EA), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add 24h Story", tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text("Add Story", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                items(groupedStories, key = { it.first().authorId }) { authorStories ->
                    val head = authorStories.first()
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable { viewingAuthorStories = authorStories }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .border(
                                    2.5.dp,
                                    Brush.linearGradient(listOf(Color(0xFF00F2EA), Color(0xFFFE2C55))),
                                    CircleShape
                                )
                                .background(Color(0xFF1A1034)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (head.authorPhotoUrl.isNotBlank()) {
                                NexoraMediaImage(
                                    modelUrl = head.authorPhotoUrl,
                                    contentDescription = head.authorName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(
                                    text = head.authorName.take(1).ifBlank { "S" }.uppercase(),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (head.authorId == myUid) "Your Story" else head.authorName.take(10),
                            color = Color.White,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Auto-Promoted Rising Stars Strip
            if (promotedCreators.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = NexoraWarningAmber.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, NexoraWarningAmber.copy(alpha = 0.55f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Star, contentDescription = null, tint = NexoraWarningAmber, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Rising Stars", color = NexoraWarningAmber, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                    items(promotedCreators, key = { it.userId.ifBlank { it.id } }) { creator ->
                        val cId = creator.userId.ifBlank { creator.id }
                        Surface(
                            onClick = { activeCreatorId = cId },
                            shape = RoundedCornerShape(14.dp),
                            color = Color.Black.copy(alpha = 0.52f),
                            border = BorderStroke(1.dp, NexoraWarningAmber.copy(alpha = 0.45f)),
                            modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("@${creator.username.ifBlank { creator.displayName }}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("${formatCompactCount(creator.followersCount)}★", color = NexoraWarningAmber, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreatePostDialog(
            socialRepository = socialRepository,
            myProfile = myPublicProfile,
            suggestedActivityBadge = suggestedActivityBadge,
            suggestedMusicTag = suggestedMusicTag,
            onDismiss = { showCreateDialog = false },
            onPostPublished = { showCreateDialog = false }
        )
    }

    if (showCreateStoryDialog) {
        CreateStoryDialog(
            socialRepository = socialRepository,
            myProfile = myPublicProfile,
            onDismiss = { showCreateStoryDialog = false },
            onStoryPublished = { showCreateStoryDialog = false }
        )
    }

    if (viewingAuthorStories.isNotEmpty()) {
        StoryViewerDialog(
            stories = viewingAuthorStories,
            myUid = myUid,
            socialRepository = socialRepository,
            onDismiss = { viewingAuthorStories = emptyList() }
        )
    }

    activeCommentPost?.let { post ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { activeCommentPost = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            CommentsBottomSheetContent(
                post = post,
                socialRepository = socialRepository,
                myProfile = myPublicProfile,
                onOpenCreator = { uid ->
                    activeCommentPost = null
                    activeCreatorId = uid
                }
            )
        }
    }

    activeCreatorId?.let { creatorId ->
        CreatorProfileSheet(
            creatorId = creatorId,
            socialRepository = socialRepository,
            myUid = myUid,
            isFollowing = creatorId in followingIds,
            myProfile = myPublicProfile,
            onDismiss = { activeCreatorId = null },
            onToggleFollow = {
                scope.launch { socialRepository.toggleFollow(creatorId) }
            },
            onSelectPost = { selectedPost ->
                activeCreatorId = null
                val index = visiblePosts.indexOfFirst { it.id == selectedPost.id }
                if (index >= 0) {
                    scope.launch { pagerState.scrollToPage(index) }
                }
            }
        )
    }

    postToDelete?.let { post ->
        AlertDialog(
            onDismissRequest = { postToDelete = null },
            title = { Text("Delete Post?", fontWeight = FontWeight.Bold) },
            text = { Text("This removes your post permanently from NEXORA Reels.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val targetId = post.id
                        postToDelete = null
                        scope.launch {
                            socialRepository.deleteSocialPost(targetId).onSuccess {
                                Toast.makeText(context, "Post deleted", Toast.LENGTH_SHORT).show()
                            }.onFailure { err ->
                                Toast.makeText(context, err.localizedMessage ?: "Delete failed", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                ) {
                    Text("Delete", color = NexoraErrorRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { postToDelete = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ReelPostPage(
    post: SocialPost,
    myUid: String,
    isActivePage: Boolean,
    isMuted: Boolean,
    isLiked: Boolean,
    isBookmarked: Boolean,
    isFollowingAuthor: Boolean,
    onRecordUniqueView: suspend (String) -> Unit,
    onToggleMute: () -> Unit,
    onToggleLike: () -> Unit,
    onDoubleTapLike: () -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenComments: () -> Unit,
    onOpenCreator: () -> Unit,
    onToggleFollow: () -> Unit,
    onSharePost: () -> Unit,
    onDeleteOwnPost: () -> Unit
) {
    val context = LocalContext.current
    val mediaType = remember(post.mediaType) { SocialMediaType.fromRaw(post.mediaType) }
    var userPausedVideo by remember(post.id) { mutableStateOf(false) }
    var showDoubleTapHeart by remember { mutableStateOf(false) }

    // Strict TikTok-style 1 view per user when post stays in viewport >= 900ms
    LaunchedEffect(post.id, isActivePage) {
        if (isActivePage) {
            delay(900L)
            onRecordUniqueView(post.id)
        }
    }

    // Play attached online music preview track on PHOTO, TEXT, or muted/song-overlay posts
    val hasMusicStream = post.musicPreviewUrl.isNotBlank()
    if (hasMusicStream && mediaType != SocialMediaType.VIDEO) {
        val bgMusicPlayer = remember(post.musicPreviewUrl) {
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(post.musicPreviewUrl))
                repeatMode = Player.REPEAT_MODE_ONE
                prepare()
            }
        }
        LaunchedEffect(isActivePage, isMuted, post.musicPreviewUrl) {
            bgMusicPlayer.volume = if (isMuted) 0f else 1f
            bgMusicPlayer.playWhenReady = isActivePage
        }
        DisposableEffect(post.musicPreviewUrl) {
            onDispose { bgMusicPlayer.release() }
        }
    }

    LaunchedEffect(showDoubleTapHeart) {
        if (showDoubleTapHeart) {
            delay(650L)
            showDoubleTapHeart = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(post.id, mediaType) {
                detectTapGestures(
                    onDoubleTap = {
                        showDoubleTapHeart = true
                        onDoubleTapLike()
                    },
                    onTap = {
                        if (mediaType == SocialMediaType.VIDEO) {
                            userPausedVideo = !userPausedVideo
                        }
                    }
                )
            }
    ) {
        when (mediaType) {
            SocialMediaType.VIDEO -> {
                if (post.mediaUrl.isNotBlank()) {
                    NexoraLoopingVideoPlayer(
                        videoUrl = post.mediaUrl,
                        isPlaying = isActivePage && !userPausedVideo,
                        isMuted = isMuted,
                        modifier = Modifier.fillMaxSize()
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
            SocialMediaType.TEXT -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(textReelGradientFor(post.textBgTheme)))
                        .padding(start = 28.dp, end = 88.dp, top = 160.dp, bottom = 140.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = post.caption,
                        color = Color.White,
                        fontSize = 23.sp,
                        lineHeight = 31.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(270.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                    )
                )
        )

        if (mediaType == SocialMediaType.VIDEO && userPausedVideo) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.55f),
                modifier = Modifier.align(Alignment.Center).size(72.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.PlayArrow, contentDescription = "Paused", tint = Color.White, modifier = Modifier.size(40.dp))
                }
            }
        }

        AnimatedVisibility(
            visible = showDoubleTapHeart,
            enter = scaleIn(tween(180)) + fadeIn(tween(150)),
            exit = scaleOut(tween(220)) + fadeOut(tween(220)),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Icon(Icons.Default.Favorite, contentDescription = null, tint = Color(0xFFFF2E63), modifier = Modifier.size(96.dp))
        }

        // Mute / Unmute Button (for videos or music-backed photo/text posts)
        if (mediaType == SocialMediaType.VIDEO || hasMusicStream) {
            IconButton(
                onClick = onToggleMute,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 152.dp, end = 12.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
            ) {
                Icon(
                    imageVector = if (isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                    contentDescription = if (isMuted) "Unmute audio" else "Mute audio",
                    tint = Color.White
                )
            }
        }

        // Right-Side TikTok Action Rail
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 10.dp, bottom = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(contentAlignment = Alignment.BottomCenter) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(NexoraPurplePrimary)
                        .border(2.dp, Color.White, CircleShape)
                        .clickable(onClick = onOpenCreator),
                    contentAlignment = Alignment.Center
                ) {
                    if (post.authorPhotoUrl.isNotBlank()) {
                        NexoraMediaImage(
                            modelUrl = post.authorPhotoUrl,
                            contentDescription = "View ${post.authorName} profile",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = post.authorName.take(1).ifBlank { "C" }.uppercase(),
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp
                        )
                    }
                }

                if (post.authorId != myUid) {
                    Surface(
                        onClick = onToggleFollow,
                        shape = CircleShape,
                        color = if (isFollowingAuthor) NexoraSuccessGreen else Color(0xFFFF2E63),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 26.dp, minHeight = 26.dp)
                            .padding(top = 36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(3.dp)) {
                            Icon(
                                imageVector = if (isFollowingAuthor) Icons.Default.Check else Icons.Default.Add,
                                contentDescription = if (isFollowingAuthor) "Following" else "Follow creator",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            RailActionButton(
                icon = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                label = formatCompactCount(post.likesCount),
                tint = if (isLiked) Color(0xFFFF2E63) else Color.White,
                contentDescription = "Like post",
                testTag = "reel_like_${post.id}",
                onClick = onToggleLike
            )

            RailActionButton(
                icon = Icons.Default.ChatBubbleOutline,
                label = formatCompactCount(post.commentsCount),
                tint = Color.White,
                contentDescription = "Comments",
                testTag = "reel_comment_${post.id}",
                onClick = onOpenComments
            )

            RailActionButton(
                icon = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                label = if (isBookmarked) "Saved" else "Save",
                tint = if (isBookmarked) NexoraWarningAmber else Color.White,
                contentDescription = "Bookmark post",
                testTag = "reel_bookmark_${post.id}",
                onClick = onToggleBookmark
            )

            RailActionButton(
                icon = Icons.Default.Share,
                label = formatCompactCount(post.sharesCount),
                tint = Color.White,
                contentDescription = "Share post",
                testTag = "reel_share_${post.id}",
                onClick = onSharePost
            )

            if (post.authorId == myUid) {
                RailActionButton(
                    icon = Icons.Default.Delete,
                    label = "Delete",
                    tint = NexoraErrorRed,
                    contentDescription = "Delete my post",
                    testTag = "reel_delete_${post.id}",
                    onClick = onDeleteOwnPost
                )
            }
        }

        // Bottom-Left Author, Views Pill, Activity Badge, Caption & Song Badge
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(0.78f)
                .padding(start = 16.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable(onClick = onOpenCreator)
            ) {
                Text(
                    text = if (post.authorUsername.isNotBlank()) "@${post.authorUsername}" else post.authorName,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Visibility, contentDescription = "Unique views", tint = Color(0xFF00F2EA), modifier = Modifier.size(12.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "${formatCompactCount(post.viewsCount)} views",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (post.authorPromoted) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(shape = RoundedCornerShape(8.dp), color = NexoraWarningAmber) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Star, contentDescription = "Promoted Creator", tint = Color.Black, modifier = Modifier.size(11.dp))
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("100+★", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }

            if (post.activityBadge.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = NexoraPurplePrimary.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, NexoraPurpleHighlight)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Verified, contentDescription = "Verified activity", tint = Color.White, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(post.activityBadge, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (mediaType != SocialMediaType.TEXT && post.caption.isNotBlank()) {
                Text(
                    text = post.caption,
                    color = Color.White.copy(alpha = 0.94f),
                    fontSize = 14.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val songLabel = when {
                post.musicTitle.isNotBlank() && post.musicArtist.isNotBlank() -> "${post.musicTitle} — ${post.musicArtist}"
                post.musicTitle.isNotBlank() -> post.musicTitle
                else -> post.musicTag
            }
            if (songLabel.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Black.copy(alpha = 0.55f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (post.musicArtworkUrl.isNotBlank()) {
                            AsyncImage(
                                model = post.musicArtworkUrl,
                                contentDescription = songLabel,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(18.dp).clip(CircleShape)
                            )
                        } else {
                            Icon(Icons.Default.MusicNote, contentDescription = null, tint = Color(0xFF00F2EA), modifier = Modifier.size(14.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = songLabel,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateStoryDialog(
    socialRepository: SocialFeedRepository,
    myProfile: PublicUserProfile?,
    onDismiss: () -> Unit,
    onStoryPublished: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var mediaType by remember { mutableStateOf(SocialMediaType.PHOTO) }
    var caption by remember { mutableStateOf("") }
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var selectedTrack by remember { mutableStateOf<OnlineMusicTrack?>(null) }
    var showMusicPicker by remember { mutableStateOf(false) }
    var isPublishing by remember { mutableStateOf(false) }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedUri = uri
            val mime = context.contentResolver.getType(uri).orEmpty()
            mediaType = if (mime.startsWith("video/", ignoreCase = true)) SocialMediaType.VIDEO else SocialMediaType.PHOTO
        }
    }

    Dialog(
        onDismissRequest = { if (!isPublishing) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.94f),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Publish 24h Story", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    IconButton(onClick = { if (!isPublishing) onDismiss() }) {
                        Icon(Icons.Default.Close, contentDescription = "Close story creator")
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (pickedUri != null) "Change Media" else "Photo / Video", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            pickedUri = null
                            mediaType = SocialMediaType.TEXT
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.TextFields, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Text Story", fontSize = 12.sp)
                    }
                }

                if (pickedUri != null) {
                    Text(
                        text = if (mediaType == SocialMediaType.VIDEO) "Video clip selected for 24h Story" else "Photo selected for 24h Story",
                        color = NexoraSuccessGreen,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedTextField(
                    value = caption,
                    onValueChange = { if (it.length <= 240) caption = it },
                    label = { Text("Story Text / Status") },
                    placeholder = { Text("Share today's energy, workout, or quote...") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                if (selectedTrack != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = NexoraPurplePrimary.copy(alpha = 0.16f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.MusicNote, contentDescription = null, tint = Color(0xFF00F2EA))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(selectedTrack!!.displayTag, modifier = Modifier.weight(1f), fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            IconButton(onClick = { selectedTrack = null }) {
                                Icon(Icons.Default.Close, contentDescription = "Remove song")
                            }
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = { showMusicPicker = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.MusicNote, contentDescription = null, tint = NexoraPurpleHighlight)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Online Song to Story", fontWeight = FontWeight.Bold)
                    }
                }

                Button(
                    enabled = !isPublishing && (pickedUri != null || caption.isNotBlank()),
                    onClick = {
                        isPublishing = true
                        scope.launch {
                            var uploadedUrl = ""
                            if (pickedUri != null) {
                                val res = if (mediaType == SocialMediaType.VIDEO) {
                                    socialRepository.uploadVideoFile(context, videoUri = pickedUri, folder = "stories")
                                } else {
                                    socialRepository.uploadCompressedImage(context, imageUri = pickedUri, folder = "stories")
                                }
                                if (res.isFailure) {
                                    isPublishing = false
                                    Toast.makeText(context, res.exceptionOrNull()?.localizedMessage ?: "Story upload failed", Toast.LENGTH_LONG).show()
                                    return@launch
                                }
                                uploadedUrl = res.getOrThrow()
                            } else {
                                mediaType = SocialMediaType.TEXT
                            }

                            socialRepository.publishStory(
                                mediaType = mediaType,
                                mediaUrl = uploadedUrl,
                                caption = caption,
                                authorProfile = myProfile,
                                musicTitle = selectedTrack?.title.orEmpty(),
                                musicArtist = selectedTrack?.artist.orEmpty(),
                                musicPreviewUrl = selectedTrack?.previewUrl.orEmpty(),
                                musicArtworkUrl = selectedTrack?.artworkUrl.orEmpty()
                            ).onSuccess {
                                Toast.makeText(context, "Story shared for 24 hours!", Toast.LENGTH_SHORT).show()
                                onStoryPublished()
                            }.onFailure { err ->
                                Toast.makeText(context, err.localizedMessage ?: "Failed to publish story", Toast.LENGTH_LONG).show()
                            }
                            isPublishing = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NexoraPurplePrimary),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    if (isPublishing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Text("Share Story (24h)", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showMusicPicker) {
        OnlineMusicPickerDialog(
            initialSelectedTrack = selectedTrack,
            onSelectTrack = { selectedTrack = it; showMusicPicker = false },
            onDismiss = { showMusicPicker = false }
        )
    }
}

@Composable
private fun StoryViewerDialog(
    stories: List<StoryItem>,
    myUid: String,
    socialRepository: SocialFeedRepository,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var index by remember { mutableIntStateOf(0) }
    val current = stories.getOrNull(index) ?: return

    LaunchedEffect(current.id) {
        socialRepository.recordUniqueStoryView(current.id)
    }

    if (current.musicPreviewUrl.isNotBlank()) {
        val storyPlayer = remember(current.musicPreviewUrl) {
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(current.musicPreviewUrl))
                repeatMode = Player.REPEAT_MODE_ONE
                prepare()
                playWhenReady = true
            }
        }
        DisposableEffect(current.musicPreviewUrl) {
            onDispose { storyPlayer.release() }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable {
                    if (index + 1 < stories.size) index++ else onDismiss()
                }
        ) {
            when (SocialMediaType.fromRaw(current.mediaType)) {
                SocialMediaType.VIDEO -> if (current.mediaUrl.isNotBlank()) {
                    NexoraLoopingVideoPlayer(
                        videoUrl = current.mediaUrl,
                        isPlaying = true,
                        isMuted = false,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                SocialMediaType.PHOTO -> NexoraMediaImage(
                    modelUrl = current.mediaUrl,
                    contentDescription = current.caption,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                SocialMediaType.TEXT -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(textReelGradientFor(current.textBgTheme)))
                        .padding(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(current.caption, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
                }
            }

            // Story Header & Music Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    stories.forEachIndexed { idx, _ ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(if (idx <= index) Color.White else Color.White.copy(alpha = 0.35f))
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (current.authorUsername.isNotBlank()) "@${current.authorUsername}" else current.authorName,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("👁 ${current.viewsCount} views", color = Color(0xFF00F2EA), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Row {
                        if (current.authorId == myUid) {
                            IconButton(onClick = {
                                val id = current.id
                                onDismiss()
                                scope.launch { socialRepository.deleteStory(id) }
                            }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete story", tint = NexoraErrorRed)
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close story", tint = Color.White)
                        }
                    }
                }
            }

            if (current.caption.isNotBlank() && SocialMediaType.fromRaw(current.mediaType) != SocialMediaType.TEXT) {
                Text(
                    text = current.caption,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 20.dp, vertical = 54.dp)
                )
            }

            if (current.musicTitle.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Black.copy(alpha = 0.65f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.MusicNote, contentDescription = null, tint = Color(0xFF00F2EA), modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("${current.musicTitle} — ${current.musicArtist}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun RailActionButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.36f))
                .testTag(testTag)
        ) {
            Icon(imageVector = icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(26.dp))
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun CommentsBottomSheetContent(
    post: SocialPost,
    socialRepository: SocialFeedRepository,
    myProfile: PublicUserProfile?,
    onOpenCreator: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val comments by socialRepository.observeComments(post.id).collectAsState(initial = emptyList())
    var commentText by remember { mutableStateOf("") }
    var replyingTo by remember { mutableStateOf<PostComment?>(null) }
    var isSending by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Comments (${comments.size})",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
        )

        if (comments.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().height(140.dp), contentAlignment = Alignment.Center) {
                Text("No comments yet. Start the conversation!", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().height(290.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(comments, key = { it.id }) { comment ->
                    val isReply = !comment.replyToCommentId.isNullOrBlank()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = if (isReply) 26.dp else 0.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .padding(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(NexoraPurplePrimary.copy(alpha = 0.28f))
                                .clickable { onOpenCreator(comment.authorId) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (comment.authorPhotoUrl.isNotBlank()) {
                                NexoraMediaImage(
                                    modelUrl = comment.authorPhotoUrl,
                                    contentDescription = comment.authorName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(comment.authorName.take(1).ifBlank { "C" }.uppercase(), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (comment.authorUsername.isNotBlank()) "@${comment.authorUsername}" else comment.authorName,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NexoraPurpleHighlight,
                                    modifier = Modifier.clickable { onOpenCreator(comment.authorId) }
                                )
                                if (!comment.replyToAuthorName.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("↪ @${comment.replyToAuthorName}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(comment.text, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Surface(
                                    onClick = { replyingTo = comment },
                                    color = Color.Transparent,
                                    modifier = Modifier.defaultMinSize(minHeight = 32.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = "Reply", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Reply", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Surface(
                                    onClick = { scope.launch { socialRepository.likeComment(post.id, comment.id) } },
                                    color = Color.Transparent,
                                    modifier = Modifier.defaultMinSize(minHeight = 32.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.FavoriteBorder, contentDescription = "Like comment", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text("${comment.likesCount}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        replyingTo?.let { target ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(NexoraPurplePrimary.copy(alpha = 0.14f))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Replying to @${target.authorUsername.ifBlank { target.authorName }}", fontSize = 12.sp, color = NexoraPurpleHighlight, fontWeight = FontWeight.SemiBold)
                IconButton(onClick = { replyingTo = null }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Cancel reply", modifier = Modifier.size(16.dp))
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = commentText,
                onValueChange = { if (it.length <= 500) commentText = it },
                placeholder = { Text(if (replyingTo != null) "Write your reply..." else "Add a comment...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).testTag("comment_input_field")
            )
            IconButton(
                enabled = commentText.isNotBlank() && !isSending,
                onClick = {
                    val trimmed = commentText.trim()
                    val parent = replyingTo
                    isSending = true
                    scope.launch {
                        socialRepository.addComment(
                            postId = post.id,
                            text = trimmed,
                            myProfile = myProfile,
                            replyToCommentId = parent?.id,
                            replyToAuthorName = parent?.authorUsername?.ifBlank { parent.authorName }
                        ).onSuccess {
                            commentText = ""
                            replyingTo = null
                        }.onFailure { err ->
                            Toast.makeText(context, err.localizedMessage ?: "Failed to comment", Toast.LENGTH_SHORT).show()
                        }
                        isSending = false
                    }
                },
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(NexoraPurplePrimary)
                    .testTag("send_comment_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send comment", tint = Color.White)
            }
        }
    }
}

package com.example.ui.screens.reels

import android.content.Intent
import android.widget.Toast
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import coil.compose.AsyncImage
import com.example.data.model.PostComment
import com.example.data.model.PublicUserProfile
import com.example.data.model.SocialMediaType
import com.example.data.model.SocialPost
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
    val promotedCreators by socialRepository.observePromotedCreators().collectAsState(initial = emptyList())
    val followingIds by socialRepository.observeFollowingUserIds().collectAsState(initial = emptySet())

    var selectedFilter by remember { mutableStateOf(ReelsFeedFilter.FOR_YOU) }
    var isMuted by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var activeCommentPost by remember { mutableStateOf<SocialPost?>(null) }
    var activeCreatorId by remember { mutableStateOf<String?>(null) }
    var postToDelete by remember { mutableStateOf<SocialPost?>(null) }

    val likedPostMap = remember { mutableStateMapOf<String, Boolean>() }
    val bookmarkedPostMap = remember { mutableStateMapOf<String, Boolean>() }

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
            // Genuine zero-seed empty state inviting real creators to post
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 128.dp, start = 24.dp, end = 24.dp, bottom = 32.dp),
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
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = NexoraPurpleHighlight,
                                modifier = Modifier.size(36.dp)
                            )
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
                        text = "Only real user videos, photos, and text posts appear here — zero sample content. Share your activity win or edit a Reel to kick off the community!",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = { showCreateDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = NexoraPurplePrimary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("empty_reels_create_btn")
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
                        scope.launch {
                            socialRepository.toggleFollow(post.authorId)
                        }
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
                        scope.launch {
                            socialRepository.incrementShareCount(post.id)
                        }
                    },
                    onDeleteOwnPost = { postToDelete = post }
                )
            }
        }

        // Top Overlay Header: Filter Pills + Create Post Button + Rising Stars Spotlight
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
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
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Create Reel or Post",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Post",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Auto-Promoted Rising Stars Strip (Appears automatically for creators >= 100 followers)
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
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = null,
                                    tint = NexoraWarningAmber,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Rising Stars",
                                    color = NexoraWarningAmber,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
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
                                Text(
                                    text = "@${creator.username.ifBlank { creator.displayName }}",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${formatCompactCount(creator.followersCount)}★",
                                    color = NexoraWarningAmber,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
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
            onDismiss = { activeCreatorId = null },
            onToggleFollow = {
                scope.launch {
                    socialRepository.toggleFollow(creatorId)
                }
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
                TextButton(onClick = { postToDelete = null }) {
                    Text("Cancel")
                }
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
    val mediaType = remember(post.mediaType) { SocialMediaType.fromRaw(post.mediaType) }
    var userPausedVideo by remember(post.id) { mutableStateOf(false) }
    var showDoubleTapHeart by remember { mutableStateOf(false) }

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
        // Main Full-Bleed Content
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
                        .padding(start = 28.dp, end = 88.dp, top = 110.dp, bottom = 140.dp),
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

        // Bottom Gradient Scrim for legibility
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                    )
                )
        )

        // Pause indicator overlay for Video
        if (mediaType == SocialMediaType.VIDEO && userPausedVideo) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.55f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(72.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Paused",
                        tint = Color.White,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }
        }

        // Double-Tap Heart Animation
        AnimatedVisibility(
            visible = showDoubleTapHeart,
            enter = scaleIn(tween(180)) + fadeIn(tween(150)),
            exit = scaleOut(tween(220)) + fadeOut(tween(220)),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Icon(
                imageVector = Icons.Default.Favorite,
                contentDescription = null,
                tint = Color(0xFFFF2E63),
                modifier = Modifier.size(96.dp)
            )
        }

        // Top-Right Mute Button on Videos
        if (mediaType == SocialMediaType.VIDEO) {
            IconButton(
                onClick = onToggleMute,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 118.dp, end = 12.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
            ) {
                Icon(
                    imageVector = if (isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                    contentDescription = if (isMuted) "Unmute video" else "Mute video",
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
            // Creator Avatar + Follow Pill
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

        // Bottom-Left Author, Verified Activity Badge, Caption & Music Tag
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
                if (post.authorPromoted) {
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
                                contentDescription = "Promoted Creator",
                                tint = Color.Black,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = "100+★",
                                color = Color.Black,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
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
                        Icon(
                            imageVector = Icons.Default.Verified,
                            contentDescription = "Verified activity",
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = post.activityBadge,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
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

            if (post.musicTag.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.MusicNote,
                        contentDescription = null,
                        tint = NexoraPurpleHighlight,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = post.musicTag,
                        color = Color.White.copy(alpha = 0.85f),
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
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(26.dp)
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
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
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No comments yet. Start the conversation!",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp),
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
                                Text(
                                    text = comment.authorName.take(1).ifBlank { "C" }.uppercase(),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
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
                                    Text(
                                        text = "↪ @${comment.replyToAuthorName}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = comment.text,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    onClick = { replyingTo = comment },
                                    color = Color.Transparent,
                                    modifier = Modifier.defaultMinSize(minHeight = 36.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Reply,
                                            contentDescription = "Reply to comment",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Reply",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Surface(
                                    onClick = {
                                        scope.launch {
                                            socialRepository.likeComment(post.id, comment.id)
                                        }
                                    },
                                    color = Color.Transparent,
                                    modifier = Modifier.defaultMinSize(minHeight = 36.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.FavoriteBorder,
                                            contentDescription = "Like comment",
                                            tint = Color(0xFFFF2E63),
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "${comment.likesCount}",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Replying to @${target.authorUsername.ifBlank { target.authorName }}",
                    fontSize = 12.sp,
                    color = NexoraPurpleHighlight,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(
                    onClick = { replyingTo = null },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Cancel reply", modifier = Modifier.size(16.dp))
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = commentText,
                onValueChange = { if (it.length <= 500) commentText = it },
                placeholder = { Text(if (replyingTo != null) "Write a reply..." else "Add a comment...") },
                singleLine = false,
                maxLines = 3,
                modifier = Modifier
                    .weight(1f)
                    .testTag("comment_input_field"),
                shape = RoundedCornerShape(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                enabled = !isSending && commentText.isNotBlank(),
                onClick = {
                    val target = replyingTo
                    val replyHandle = target?.authorUsername?.ifBlank { target.authorName }
                    val draft = commentText
                    isSending = true
                    scope.launch {
                        socialRepository.addComment(
                            postId = post.id,
                            text = draft,
                            myProfile = myProfile,
                            replyToCommentId = target?.id,
                            replyToAuthorName = replyHandle
                        ).onSuccess {
                            commentText = ""
                            replyingTo = null
                        }.onFailure { err ->
                            Toast.makeText(context, err.localizedMessage ?: "Failed to post comment", Toast.LENGTH_SHORT).show()
                        }
                        isSending = false
                    }
                },
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (commentText.isNotBlank()) NexoraPurplePrimary
                        else MaterialTheme.colorScheme.surfaceVariant
                    )
                    .testTag("send_comment_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send comment",
                    tint = Color.White
                )
            }
        }
    }
}

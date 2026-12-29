package com.example.modules.reels

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.modules.core.model.SocialPostDoc
import com.example.modules.core.ui.EmptyStatePanel
import com.example.modules.core.ui.LocalAppStrings
import com.example.modules.core.ui.VerifiedBadge
import com.example.modules.core.ui.VijenderAvatar
import com.example.modules.core.ui.VijenderMediaImage
import com.example.ui.theme.StatusCrimson

@Composable
fun ReelsScreen(
    posts: List<SocialPostDoc>,
    likedPostIds: Set<String>,
    bookmarkedIds: Set<String>,
    blockedUserIds: Set<String>,
    onToggleLike: (SocialPostDoc) -> Unit,
    onOpenComments: (String) -> Unit,
    onToggleBookmark: (String) -> Unit,
    onCreateReel: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val reels = remember(posts, blockedUserIds) {
        posts.filter { it.reel && it.ownerId !in blockedUserIds }
    }

    if (reels.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            EmptyStatePanel(
                icon = Icons.Rounded.VideoLibrary,
                title = strings.emptyReelsTitle,
                subtitle = strings.emptyReelsSubtitle,
                action = {
                    Button(
                        onClick = onCreateReel,
                        modifier = Modifier.testTag("empty_reels_create_button")
                    ) {
                        Text(strings.createReel)
                    }
                }
            )
        }
        return
    }

    val pagerState = rememberPagerState(pageCount = { reels.size })

    VerticalPager(
        state = pagerState,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0E1014))
            .testTag("reels_pager")
    ) { page ->
        val reel = reels[page]
        val isLiked = reel.id in likedPostIds
        val isSaved = reel.id in bookmarkedIds

        Box(modifier = Modifier.fillMaxSize()) {
            VijenderMediaImage(
                mediaKey = reel.mediaKey,
                mediaLocalFile = reel.mediaLocalFile,
                contentDescription = reel.caption,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0f to Color.Black.copy(alpha = 0.45f),
                                0.35f to Color.Transparent,
                                0.65f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.85f)
                            )
                        )
                    )
            )

            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.reelsTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White
                )
                Text(
                    text = "${page + 1} / ${reels.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }

            // Right rail actions
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 12.dp, bottom = 96.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(
                    onClick = { onToggleLike(reel) },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.4f))
                        .testTag("reel_like_${reel.id}")
                ) {
                    Icon(
                        imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Like",
                        tint = if (isLiked) StatusCrimson else Color.White
                    )
                }
                Text(
                    text = "${reel.likesCount}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White
                )

                IconButton(
                    onClick = { onOpenComments(reel.id) },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.4f))
                        .testTag("reel_comment_${reel.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ChatBubbleOutline,
                        contentDescription = strings.commentsTitle,
                        tint = Color.White
                    )
                }
                Text(
                    text = "${reel.commentsCount}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White
                )

                IconButton(
                    onClick = { onToggleBookmark(reel.id) },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.4f))
                        .testTag("reel_save_${reel.id}")
                ) {
                    Icon(
                        imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = strings.savePost,
                        tint = if (isSaved) MaterialTheme.colorScheme.primary else Color.White
                    )
                }

                IconButton(
                    onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, "${reel.authorName}: ${reel.caption}")
                        }
                        context.startActivity(Intent.createChooser(sendIntent, strings.share))
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.4f))
                        .testTag("reel_share_${reel.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = strings.share,
                        tint = Color.White
                    )
                }
            }

            // Bottom metadata
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(0.78f)
                    .padding(start = 18.dp, bottom = 96.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VijenderAvatar(
                        name = reel.authorName,
                        photoUrl = reel.authorPhotoUrl,
                        size = 40.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = reel.authorName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    if (reel.authorVerified) {
                        Spacer(modifier = Modifier.width(4.dp))
                        VerifiedBadge()
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = reel.caption,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = reel.audioTitle.ifBlank { strings.originalAudio },
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.9f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

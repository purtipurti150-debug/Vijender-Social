package com.example.modules.search

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.modules.core.model.PublicProfileDoc
import com.example.modules.core.model.SocialPostDoc
import com.example.modules.core.ui.EmptyStatePanel
import com.example.modules.core.ui.LocalAppStrings
import com.example.modules.core.ui.VerifiedBadge
import com.example.modules.core.ui.VijenderAvatar
import com.example.modules.core.ui.VijenderMediaImage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    currentUserId: String,
    profiles: List<PublicProfileDoc>,
    posts: List<SocialPostDoc>,
    followingIds: Set<String>,
    onBack: () -> Unit,
    onToggleFollow: (String, Long) -> Unit,
    onOpenComments: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val strings = LocalAppStrings.current
    var query by remember { mutableStateOf("") }
    val normalized = query.trim().lowercase()

    val matchedProfiles = remember(profiles, normalized) {
        if (normalized.isEmpty()) profiles
        else profiles.filter {
            it.displayName.lowercase().contains(normalized) ||
                it.handle.lowercase().contains(normalized) ||
                it.bio.lowercase().contains(normalized)
        }
    }

    val matchedPosts = remember(posts, normalized) {
        if (normalized.isEmpty()) posts.take(8)
        else posts.filter {
            it.caption.lowercase().contains(normalized) ||
                it.tags.lowercase().contains(normalized) ||
                it.authorName.lowercase().contains(normalized) ||
                it.category.lowercase().contains(normalized)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(strings.searchPlaceholder) },
                        singleLine = true,
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = strings.close)
                                }
                            }
                        },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 8.dp)
                            .testTag("search_input_field")
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("search_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.close)
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (matchedProfiles.isEmpty() && matchedPosts.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.SearchOff,
                        title = strings.noMatchesTitle,
                        subtitle = strings.noMatchesSubtitle
                    )
                }
            }

            if (matchedProfiles.isNotEmpty()) {
                item {
                    Text(
                        if (normalized.isEmpty()) strings.suggestedCreators else strings.creatorsTitle,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                items(matchedProfiles, key = { it.ownerId }) { profile ->
                    val isFollowing = profile.ownerId in followingIds
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            VijenderAvatar(
                                name = profile.displayName,
                                photoUrl = profile.photoUrl,
                                size = 44.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        profile.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (profile.verified) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        VerifiedBadge()
                                    }
                                }
                                Text(
                                    profile.handle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (profile.ownerId != currentUserId) {
                                TextButton(
                                    onClick = { onToggleFollow(profile.ownerId, profile.followersCount) },
                                    modifier = Modifier.testTag("search_follow_${profile.ownerId}")
                                ) {
                                    Text(if (isFollowing) strings.following else strings.follow)
                                }
                            }
                        }
                    }
                }
            }

            if (matchedPosts.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        if (normalized.isEmpty()) strings.recentPosts else strings.postsTitle,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                items(matchedPosts, key = { it.id }) { post ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenComments(post.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            VijenderMediaImage(
                                mediaKey = post.mediaKey,
                                mediaLocalFile = post.mediaLocalFile,
                                contentDescription = post.caption,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(60.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    post.caption,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${post.authorName} · ${post.category}",
                                    style = MaterialTheme.typography.labelSmall,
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

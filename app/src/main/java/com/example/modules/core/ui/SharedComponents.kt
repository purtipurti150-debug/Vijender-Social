package com.example.modules.core.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.modules.core.data.StoryFileHelper
import com.example.ui.theme.StoryGradientEnd
import com.example.ui.theme.StoryGradientMid
import com.example.ui.theme.StoryGradientStart
import java.io.File
import java.util.Locale

fun mediaKeyToRes(key: String): Int? = when (key) {
    "mountain" -> R.drawable.img_post_mountain
    "heritage" -> R.drawable.img_post_heritage
    "workspace" -> R.drawable.img_post_workspace
    "avatar_creator" -> R.drawable.img_avatar_creator
    else -> null
}

@Composable
fun VijenderMediaImage(
    mediaKey: String,
    mediaLocalFile: String = "",
    mediaUri: String = "",
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val context = LocalContext.current
    val resId = mediaKeyToRes(mediaKey)
    val localFile: File? = if (mediaLocalFile.isNotBlank()) {
        StoryFileHelper.resolveLocalFile(context, mediaLocalFile)
    } else null

    val model: Any? = when {
        localFile != null -> localFile
        mediaUri.isNotBlank() -> Uri.parse(mediaUri)
        resId != null -> resId
        else -> null
    }
    val previewPainter = if (LocalInspectionMode.current && resId != null) {
        painterResource(resId)
    } else {
        null
    }

    if (model != null) {
        AsyncImage(
            model = model,
            contentDescription = contentDescription,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = contentScale,
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier.background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.secondaryContainer
                    )
                )
            ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "V",
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
fun VijenderAvatar(
    name: String,
    avatarKey: String = "",
    photoUrl: String = "",
    size: Dp = 44.dp,
    showStoryRing: Boolean = false,
    isViewed: Boolean = false
) {
    val ringModifier = if (showStoryRing) {
        if (isViewed) {
            Modifier
                .border(2.dp, MaterialTheme.colorScheme.outline, CircleShape)
                .padding(3.dp)
        } else {
            Modifier
                .border(
                    width = 2.5.dp,
                    brush = Brush.linearGradient(
                        listOf(StoryGradientStart, StoryGradientMid, StoryGradientEnd)
                    ),
                    shape = CircleShape
                )
                .padding(3.dp)
        }
    } else {
        Modifier
    }

    Box(
        modifier = Modifier
            .size(size)
            .then(ringModifier)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        val resId = mediaKeyToRes(avatarKey)
        when {
            photoUrl.isNotBlank() -> {
                AsyncImage(
                    model = photoUrl,
                    contentDescription = "$name avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            resId != null -> {
                VijenderMediaImage(
                    mediaKey = avatarKey,
                    contentDescription = "$name avatar",
                    modifier = Modifier.fillMaxSize()
                )
            }
            else -> {
                Text(
                    text = name.ifBlank { "V" }.take(1).uppercase(Locale.ROOT),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

@Composable
fun VerifiedBadge(modifier: Modifier = Modifier) {
    Icon(
        imageVector = Icons.Rounded.Verified,
        contentDescription = "Verified creator",
        tint = MaterialTheme.colorScheme.secondary,
        modifier = modifier.size(16.dp)
    )
}

@Composable
fun BrandWordmark(
    modifier: Modifier = Modifier,
    showModePill: Boolean = true
) {
    val strings = LocalAppStrings.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(Color(0xFF131418)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "V",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFFFF7A45)
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = strings.appTitle,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (showModePill) {
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(
                    text = strings.cloudConnected,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
fun EmptyStatePanel(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(24.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (action != null) {
                Spacer(modifier = Modifier.height(16.dp))
                action()
            }
        }
    }
}

@Composable
fun StatusPill(
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

fun formatBytes(bytes: Long): String = StoryFileHelper.formatFileSize(bytes)

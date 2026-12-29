package com.example.modules.story

import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.modules.core.data.SelectedStoryFileInfo
import com.example.modules.core.data.StoryFileHelper
import com.example.modules.core.model.MAX_STORY_FILE_BYTES
import com.example.modules.core.model.StoryItemDoc
import com.example.modules.core.ui.LocalAppStrings
import com.example.modules.core.ui.VijenderAvatar
import com.example.modules.core.ui.VijenderMediaImage
import com.example.modules.core.ui.formatBytes
import java.io.File

@Composable
fun AddStoryDialog(
    isUploading: Boolean,
    onDismiss: () -> Unit,
    onUpload: (fileInfo: SelectedStoryFileInfo?, fallbackMediaKey: String, caption: String) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    var selectedFile by remember { mutableStateOf<SelectedStoryFileInfo?>(null) }
    var fileError by remember { mutableStateOf<String?>(null) }
    var fallbackKey by remember { mutableStateOf("mountain") }
    var caption by remember { mutableStateOf("") }

    BackHandler(enabled = !isUploading, onBack = onDismiss)

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val info = StoryFileHelper.inspectUri(context, uri)
            if (info.sizeBytes > MAX_STORY_FILE_BYTES) {
                selectedFile = null
                fileError = "${strings.fileTooLargeError} (${formatBytes(info.sizeBytes)})"
            } else {
                selectedFile = info
                fileError = null
            }
        }
    }

    Dialog(
        onDismissRequest = { if (!isUploading) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.addStoryTitle,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismiss,
                        enabled = !isUploading,
                        modifier = Modifier.testTag("close_add_story_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = strings.close)
                    }
                }

                Text(
                    text = strings.maxFileLimitNote,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // File Picker Drop Zone (Any file up to 50 MB)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(
                        1.5.dp,
                        if (selectedFile != null) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !isUploading) { filePicker.launch(arrayOf("*/*")) }
                        .testTag("pick_story_file_button")
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = when (selectedFile?.mediaType) {
                                    "IMAGE" -> Icons.Rounded.Image
                                    "VIDEO" -> Icons.Rounded.VideoFile
                                    "AUDIO" -> Icons.Rounded.AudioFile
                                    "DOCUMENT" -> Icons.Rounded.Description
                                    else -> Icons.Rounded.UploadFile
                                },
                                contentDescription = strings.pickAnyFile50Mb,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(30.dp)
                            )
                        }

                        val picked = selectedFile
                        if (picked != null) {
                            Text(
                                text = picked.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${picked.mediaType} · ${formatBytes(picked.sizeBytes)} / 50 MB",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            OutlinedButton(
                                onClick = { selectedFile = null },
                                enabled = !isUploading,
                                modifier = Modifier.testTag("clear_story_file_button")
                            ) {
                                Text(strings.clearPhoto)
                            }
                        } else {
                            Text(
                                text = strings.pickAnyFile50Mb,
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = strings.storyUploadChip,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (!fileError.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = fileError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // Fallback visual backdrop if no file selected
                if (selectedFile == null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "mountain" to strings.mountainsBackdrop,
                            "heritage" to strings.heritageBackdrop,
                            "workspace" to strings.studioBackdrop
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = fallbackKey == key,
                                onClick = { fallbackKey = key },
                                label = { Text(label) },
                                modifier = Modifier.testTag("story_backdrop_$key")
                            )
                        }
                    }
                    VijenderMediaImage(
                        mediaKey = fallbackKey,
                        contentDescription = fallbackKey,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clip(RoundedCornerShape(18.dp))
                    )
                }

                OutlinedTextField(
                    value = caption,
                    onValueChange = { if (it.length <= 280) caption = it },
                    label = { Text(strings.storyCaptionLabel) },
                    placeholder = { Text(strings.storyCaptionHint) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("story_caption_input")
                )

                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.storyStorageNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                if (isUploading) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                Spacer(modifier = Modifier.weight(1f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isUploading,
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) {
                        Text(strings.cancel)
                    }
                    Button(
                        onClick = { onUpload(selectedFile, fallbackKey, caption.trim()) },
                        enabled = !isUploading && fileError == null,
                        modifier = Modifier
                            .weight(1.4f)
                            .height(50.dp)
                            .testTag("upload_story_submit_button")
                    ) {
                        if (isUploading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.uploading)
                        } else {
                            Icon(Icons.Rounded.CloudUpload, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.uploadStory)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StoryViewerDialog(
    story: StoryItemDoc,
    isOwner: Boolean,
    onDismiss: () -> Unit,
    onDelete: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val localFile: File? = remember(story.localFileName) {
        StoryFileHelper.resolveLocalFile(context, story.localFileName)
    }

    val isAutoAdvance = story.mediaType == "IMAGE"
    val progress = remember(story.id) { Animatable(0f) }

    LaunchedEffect(story.id, isAutoAdvance) {
        if (isAutoAdvance) {
            progress.animateTo(1f, animationSpec = tween(durationMillis = 6500, easing = LinearEasing))
            onDismiss()
        } else {
            progress.snapTo(1f)
        }
    }

    // Audio player state if AUDIO story
    var isAudioPlaying by remember(story.id) { mutableStateOf(false) }
    var audioPlayer by remember(story.id) { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(story.id) {
        onDispose {
            runCatching {
                audioPlayer?.stop()
                audioPlayer?.release()
            }
            audioPlayer = null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0E1014))
        ) {
            // Story Body by Media Type
            when {
                story.mediaType == "IMAGE" -> {
                    VijenderMediaImage(
                        mediaKey = story.mediaKey,
                        mediaLocalFile = story.localFileName,
                        contentDescription = story.caption.ifBlank { story.fileName },
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                story.mediaType == "VIDEO" && localFile != null -> {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                setVideoURI(Uri.fromFile(localFile))
                                setOnPreparedListener { mp ->
                                    mp.isLooping = true
                                    start()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                story.mediaType == "AUDIO" && localFile != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0xFF1F2430), Color(0xFF0E1014))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(96.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.AudioFile,
                                    contentDescription = story.fileName,
                                    tint = Color(0xFFFF9B6A),
                                    modifier = Modifier.size(48.dp)
                                )
                            }
                            Text(
                                text = story.fileName.ifBlank { "Audio Story" },
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = formatBytes(story.fileSizeBytes),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.75f)
                            )
                            Button(
                                onClick = {
                                    if (isAudioPlaying) {
                                        runCatching { audioPlayer?.pause() }
                                        isAudioPlaying = false
                                    } else {
                                        val player = audioPlayer ?: MediaPlayer().apply {
                                            setDataSource(localFile.absolutePath)
                                            prepare()
                                            setOnCompletionListener { isAudioPlaying = false }
                                        }.also { audioPlayer = it }
                                        runCatching { player.start() }
                                        isAudioPlaying = true
                                    }
                                },
                                modifier = Modifier.testTag("story_audio_play_pause")
                            ) {
                                Icon(
                                    if (isAudioPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(strings.playPause)
                            }
                        }
                    }
                }

                else -> {
                    // Document or remote-only story metadata card
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0xFF1A222D), Color(0xFF0E1014))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = Color.White.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(24.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = when (story.mediaType) {
                                        "VIDEO" -> Icons.Rounded.VideoFile
                                        "AUDIO" -> Icons.Rounded.AudioFile
                                        else -> Icons.Rounded.Description
                                    },
                                    contentDescription = story.mediaType,
                                    tint = Color(0xFFFF9B6A),
                                    modifier = Modifier.size(56.dp)
                                )
                                Text(
                                    text = story.fileName.ifBlank { "Story File" },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "${story.mediaType} · ${formatBytes(story.fileSizeBytes)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color(0xFFFFB899)
                                )
                                if (localFile == null) {
                                    Text(
                                        text = strings.fileNotOnDevice,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.78f),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Scrim for top bar legibility
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)
                        )
                    )
            )

            // Header bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .safeDrawingPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                LinearProgressIndicator(
                    progress = { progress.value },
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.35f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(99.dp))
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VijenderAvatar(
                        name = story.authorName,
                        photoUrl = story.authorPhotoUrl,
                        size = 40.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = story.authorName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val sizeTag = if (story.fileSizeBytes > 0L) " · ${formatBytes(story.fileSizeBytes)}" else ""
                        Text(
                            text = "${story.authorHandle} · ${strings.story24h}$sizeTag",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isOwner) {
                        IconButton(
                            onClick = { onDelete(story.id) },
                            modifier = Modifier.testTag("delete_story_button")
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = strings.deletePost,
                                tint = Color.White
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_story_button")
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = strings.close,
                            tint = Color.White
                        )
                    }
                }
            }

            // Bottom Caption + Open/Share actions
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))
                        )
                    )
                    .safeDrawingPadding()
                    .padding(horizontal = 20.dp, vertical = 20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (story.caption.isNotBlank()) {
                        Text(
                            text = story.caption,
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White
                        )
                    }
                    if (localFile != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    StoryFileHelper.openFileWithSystem(context, localFile, story.mimeType)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White.copy(alpha = 0.22f),
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("open_story_file_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.openFile)
                            }
                            OutlinedButton(
                                onClick = {
                                    StoryFileHelper.shareFile(context, localFile, story.mimeType, story.caption)
                                },
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.4f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("share_story_file_button")
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.share)
                            }
                        }
                    }
                }
            }
        }
    }
}

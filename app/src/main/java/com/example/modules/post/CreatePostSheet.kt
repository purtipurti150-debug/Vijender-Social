package com.example.modules.post

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.modules.core.data.StoryFileHelper
import com.example.modules.core.ui.LocalAppStrings
import com.example.modules.core.ui.VijenderMediaImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatePostScreen(
    onBack: () -> Unit,
    onPublish: (
        caption: String,
        category: String,
        tags: String,
        mediaKey: String,
        mediaLocalFile: String,
        isReel: Boolean,
        audioTitle: String
    ) -> Unit
) {
    BackHandler(onBack = onBack)
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var caption by remember { mutableStateOf("") }
    var tags by remember { mutableStateOf("#VijenderSocial #Creator") }
    var category by remember { mutableStateOf("Community") }
    var isReel by remember { mutableStateOf(false) }
    var audioTitle by remember { mutableStateOf(strings.originalAudio) }
    var selectedMediaKey by remember { mutableStateOf("workspace") }
    var pickedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            pickedPhotoUri = uri
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isReel) strings.createReel else strings.createPost) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("create_post_close")) {
                        Icon(Icons.Rounded.Close, contentDescription = strings.close)
                    }
                },
                actions = {
                    Button(
                        onClick = {
                            if (caption.isBlank() || isSaving) return@Button
                            isSaving = true
                            scope.launch {
                                var savedFileName = ""
                                val uri = pickedPhotoUri
                                if (uri != null) {
                                    val info = StoryFileHelper.inspectUri(context, uri)
                                    val res = withContext(Dispatchers.IO) {
                                        StoryFileHelper.copyToAppStorage(context.applicationContext, info)
                                    }
                                    savedFileName = res.getOrNull()?.first.orEmpty()
                                }
                                onPublish(
                                    caption.trim(),
                                    category,
                                    tags.trim(),
                                    if (savedFileName.isBlank()) selectedMediaKey else "",
                                    savedFileName,
                                    isReel,
                                    audioTitle.trim()
                                )
                                isSaving = false
                            }
                        },
                        enabled = caption.isNotBlank() && !isSaving,
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .testTag("publish_post_button")
                    ) {
                        Text(strings.publish)
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Preview Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(if (isReel) 9f / 11f else 4f / 3f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
            ) {
                val uri = pickedPhotoUri
                if (uri != null) {
                    AsyncImage(
                        model = uri,
                        contentDescription = strings.galleryPhoto,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    VijenderMediaImage(
                        mediaKey = selectedMediaKey,
                        contentDescription = selectedMediaKey,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Pick from gallery or preset backdrop
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pick_gallery_photo_button")
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.galleryPhoto)
                }
                if (pickedPhotoUri != null) {
                    OutlinedButton(onClick = { pickedPhotoUri = null }) {
                        Text(strings.clearPhoto)
                    }
                }
            }

            if (pickedPhotoUri == null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "workspace" to strings.studioBackdrop,
                        "mountain" to strings.mountainsBackdrop,
                        "heritage" to strings.heritageBackdrop
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = selectedMediaKey == key,
                            onClick = { selectedMediaKey = key },
                            label = { Text(label) },
                            modifier = Modifier.testTag("backdrop_$key")
                        )
                    }
                }
            }

            OutlinedTextField(
                value = caption,
                onValueChange = { if (it.length <= 1500) caption = it },
                label = { Text(strings.writeCaption) },
                placeholder = { Text(strings.captionHint) },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("post_caption_input")
            )

            OutlinedTextField(
                value = tags,
                onValueChange = { if (it.length <= 240) tags = it },
                label = { Text(strings.hashtags) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("post_tags_input")
            )

            Text(strings.category, style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Community", "Travel", "Culture", "Tech").forEach { item ->
                    FilterChip(
                        selected = category == item,
                        onClick = { category = item },
                        label = { Text(item) },
                        modifier = Modifier.testTag("category_$item")
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.publishAsReel, style = MaterialTheme.typography.titleSmall)
                        Text(
                            strings.publishAsReelSub,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isReel,
                        onCheckedChange = { isReel = it },
                        modifier = Modifier.testTag("publish_as_reel_switch")
                    )
                }
            }

            if (isReel) {
                OutlinedTextField(
                    value = audioTitle,
                    onValueChange = { if (it.length <= 120) audioTitle = it },
                    label = { Text(strings.audioTrackLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

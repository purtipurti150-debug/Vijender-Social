package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.compose.material3.Surface
import com.example.modules.admin.AdminPanelScreen
import com.example.modules.auth.GoogleAuthScreen
import com.example.modules.auth.signOutGoogle
import com.example.modules.chat.ChatListScreen
import com.example.modules.chat.ChatRoomScreen
import com.example.modules.comment.CommentsScreen
import com.example.modules.core.data.FirestoreRepository
import com.example.modules.core.model.ActiveOverlay
import com.example.modules.core.model.AppTab
import com.example.modules.core.ui.LocalAppStrings
import com.example.modules.core.ui.appStringsFor
import com.example.modules.core.vm.VijenderCloudViewModel
import com.example.modules.home.HomeScreen
import com.example.modules.notification.NotificationsScreen
import com.example.modules.post.CreatePostScreen
import com.example.modules.profile.ProfileScreen
import com.example.modules.reels.ReelsScreen
import com.example.modules.report.ReportDialog
import com.example.modules.search.SearchScreen
import com.example.modules.settings.SettingsPrivacyScreen
import com.example.modules.story.AddStoryDialog
import com.example.modules.story.StoryViewerDialog
import com.example.ui.theme.VijenderSocialTheme
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

private data class NavDestination(
    val tab: AppTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    trySend(currentUser)
    val listener = FirebaseAuth.AuthStateListener { auth -> trySend(auth.currentUser) }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val firebaseReady = runCatching {
            FirebaseApp.initializeApp(applicationContext) != null
        }.getOrDefault(false)
        if (!firebaseReady) {
            setContent {
                VijenderSocialTheme(darkTheme = isSystemInDarkTheme()) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = androidx.compose.ui.Alignment.Center
                        ) {
                            Text(
                                text = "Firebase configuration missing.\nAdd app/google-services.json and rebuild the APK.",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }
            }
            return
        }
        setContent {
            val authUser by remember { Firebase.auth.authStateFlow() }
                .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

            var preAuthLanguage by rememberSaveable { mutableStateOf("HI") }
            var currentThemeMode by rememberSaveable { mutableStateOf("SYSTEM") }
            var currentLanguage by rememberSaveable { mutableStateOf(preAuthLanguage) }

            val darkTheme = when (currentThemeMode) {
                "DARK" -> true
                "LIGHT" -> false
                else -> isSystemInDarkTheme()
            }

            val strings = remember(currentLanguage) { appStringsFor(currentLanguage) }

            VijenderSocialTheme(darkTheme = darkTheme) {
                CompositionLocalProvider(LocalAppStrings provides strings) {
                    val user = authUser
                    if (user == null) {
                        LaunchedEffect(preAuthLanguage) {
                            currentLanguage = preAuthLanguage
                        }
                        GoogleAuthScreen(
                            selectedLanguage = preAuthLanguage,
                            onSelectLanguage = { code ->
                                preAuthLanguage = code
                                currentLanguage = code
                            },
                            onAuthSuccess = {}
                        )
                    } else {
                        key(user.uid) {
                            val appContext = LocalContext.current.applicationContext
                            val databaseId = remember(appContext) {
                                appContext.getString(R.string.firestore_database_id)
                            }
                            val vm: VijenderCloudViewModel = viewModel(
                                key = user.uid,
                                factory = viewModelFactory {
                                    initializer {
                                        val db = FirebaseFirestore.getInstance(databaseId)
                                        VijenderCloudViewModel(
                                            repository = FirestoreRepository(db),
                                            currentUserId = user.uid,
                                            currentUserEmail = user.email.orEmpty(),
                                            currentUserName = user.displayName.orEmpty(),
                                            currentUserPhotoUrl = user.photoUrl?.toString().orEmpty(),
                                            initialLanguageCode = preAuthLanguage
                                        )
                                    }
                                }
                            )

                            val privateUser by vm.privateUser.collectAsStateWithLifecycle()
                            val langOverride by vm.languageOverride.collectAsStateWithLifecycle()
                            val themeOverride by vm.themeOverride.collectAsStateWithLifecycle()

                            LaunchedEffect(langOverride, privateUser?.languageCode) {
                                currentLanguage = langOverride ?: privateUser?.languageCode ?: preAuthLanguage
                            }
                            LaunchedEffect(themeOverride, privateUser?.themeMode) {
                                currentThemeMode = themeOverride ?: privateUser?.themeMode ?: "SYSTEM"
                            }

                            VijenderCloudAppRoot(
                                viewModel = vm,
                                fallbackName = user.displayName.orEmpty(),
                                fallbackEmail = user.email.orEmpty(),
                                fallbackPhotoUrl = user.photoUrl?.toString().orEmpty(),
                                activeLanguage = currentLanguage,
                                activeTheme = currentThemeMode
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VijenderCloudAppRoot(
    viewModel: VijenderCloudViewModel,
    fallbackName: String,
    fallbackEmail: String,
    fallbackPhotoUrl: String,
    activeLanguage: String,
    activeTheme: String
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val privateUser by viewModel.privateUser.collectAsStateWithLifecycle()
    val publicProfiles by viewModel.publicProfiles.collectAsStateWithLifecycle()
    val posts by viewModel.posts.collectAsStateWithLifecycle()
    val stories by viewModel.stories.collectAsStateWithLifecycle()
    val likedPostIds by viewModel.likedPostIds.collectAsStateWithLifecycle()
    val bookmarkedIds by viewModel.bookmarkedIds.collectAsStateWithLifecycle()
    val followingIds by viewModel.followingIds.collectAsStateWithLifecycle()
    val blockedUsers by viewModel.blockedUsers.collectAsStateWithLifecycle()
    val chatRooms by viewModel.chatRooms.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val reports by viewModel.reports.collectAsStateWithLifecycle()
    val viewedStoryIds by viewModel.viewedStoryIds.collectAsStateWithLifecycle()
    val isUploadingStory by viewModel.isUploadingStory.collectAsStateWithLifecycle()

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val overlayStack by viewModel.overlayStack.collectAsStateWithLifecycle()
    val feedFilter by viewModel.feedFilter.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    val blockedUserIds = remember(blockedUsers) { blockedUsers.map { it.targetUserId }.toSet() }
    val unreadNotifs = remember(notifications) { notifications.count { !it.seen } }
    val myStoriesCount = remember(stories, viewModel.currentUserId) {
        stories.count { it.ownerId == viewModel.currentUserId }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastMessage) {
        toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    val navItems = remember(strings) {
        listOf(
            NavDestination(AppTab.HOME, strings.navHome, Icons.Rounded.Home, Icons.Outlined.Home),
            NavDestination(AppTab.REELS, strings.navReels, Icons.Rounded.VideoLibrary, Icons.Outlined.VideoLibrary),
            NavDestination(AppTab.CHAT, strings.navChat, Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline),
            NavDestination(AppTab.PROFILE, strings.navProfile, Icons.Rounded.Person, Icons.Outlined.Person)
        )
    }

    val activeOverlay = overlayStack.lastOrNull() ?: ActiveOverlay.None
    val showBottomChrome = activeOverlay is ActiveOverlay.None ||
        activeOverlay is ActiveOverlay.StoryViewer ||
        activeOverlay is ActiveOverlay.ReportPost ||
        activeOverlay is ActiveOverlay.AddStory

    val handleSignOut: () -> Unit = {
        signOutGoogle(
            credentialManager = credentialManager,
            scope = scope,
            onSignOutComplete = {}
        )
    }

    val handleLanguageChange: (String) -> Unit = { code ->
        val nextStrings = appStringsFor(code)
        viewModel.setLanguage(code, nextStrings.toastLanguageUpdated)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                if (showBottomChrome && (selectedTab == AppTab.HOME || selectedTab == AppTab.REELS)) {
                    FloatingActionButton(
                        onClick = { viewModel.pushOverlay(ActiveOverlay.CreatePost) },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_create_post")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = strings.createPost)
                    }
                }
            },
            bottomBar = {
                if (showBottomChrome && !useNavRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        navItems.forEach { dest ->
                            val isSelected = selectedTab == dest.tab
                            NavigationBarItem(
                                selected = isSelected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (isSelected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_tab_${dest.tab.key}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showBottomChrome && useNavRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        navItems.forEach { dest ->
                            val isSelected = selectedTab == dest.tab
                            NavigationRailItem(
                                selected = isSelected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (isSelected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    AnimatedContent(targetState = selectedTab, label = "tab_content") { tab ->
                        when (tab) {
                            AppTab.HOME -> HomeScreen(
                                currentUserId = viewModel.currentUserId,
                                currentUserName = privateUser?.displayName?.ifBlank { fallbackName } ?: fallbackName,
                                currentUserPhotoUrl = privateUser?.photoUrl?.ifBlank { fallbackPhotoUrl } ?: fallbackPhotoUrl,
                                posts = posts,
                                stories = stories,
                                profiles = publicProfiles,
                                likedPostIds = likedPostIds,
                                bookmarkedIds = bookmarkedIds,
                                followingIds = followingIds,
                                viewedStoryIds = viewedStoryIds,
                                blockedUserIds = blockedUserIds,
                                feedFilter = feedFilter,
                                unreadNotifications = unreadNotifs,
                                onSelectFilter = viewModel::setFeedFilter,
                                onOpenSearch = { viewModel.pushOverlay(ActiveOverlay.Search) },
                                onOpenNotifications = { viewModel.pushOverlay(ActiveOverlay.Notifications) },
                                onAddStory = { viewModel.pushOverlay(ActiveOverlay.AddStory) },
                                onOpenStory = { id ->
                                    viewModel.markStoryViewed(id)
                                    viewModel.pushOverlay(ActiveOverlay.StoryViewer(id))
                                },
                                onCreatePost = { viewModel.pushOverlay(ActiveOverlay.CreatePost) },
                                onToggleLike = viewModel::toggleLike,
                                onOpenComments = { id -> viewModel.pushOverlay(ActiveOverlay.Comments(id)) },
                                onToggleBookmark = { id ->
                                    viewModel.toggleBookmark(id, strings.toastSaved, strings.toastUnsaved)
                                },
                                onToggleFollow = viewModel::toggleFollow,
                                onReportPost = { post -> viewModel.pushOverlay(ActiveOverlay.ReportPost(post)) },
                                onDeletePost = viewModel::deletePost
                            )

                            AppTab.REELS -> ReelsScreen(
                                posts = posts,
                                likedPostIds = likedPostIds,
                                bookmarkedIds = bookmarkedIds,
                                blockedUserIds = blockedUserIds,
                                onToggleLike = viewModel::toggleLike,
                                onOpenComments = { id -> viewModel.pushOverlay(ActiveOverlay.Comments(id)) },
                                onToggleBookmark = { id ->
                                    viewModel.toggleBookmark(id, strings.toastSaved, strings.toastUnsaved)
                                },
                                onCreateReel = { viewModel.pushOverlay(ActiveOverlay.CreatePost) }
                            )

                            AppTab.CHAT -> ChatListScreen(
                                rooms = chatRooms,
                                onOpenRoom = { id -> viewModel.pushOverlay(ActiveOverlay.ChatRoom(id)) },
                                onCreateGroup = viewModel::createGroup
                            )

                            AppTab.PROFILE -> ProfileScreen(
                                user = privateUser,
                                fallbackName = fallbackName,
                                fallbackEmail = fallbackEmail,
                                fallbackPhotoUrl = fallbackPhotoUrl,
                                currentUserId = viewModel.currentUserId,
                                isAdminUser = viewModel.isAdminUser,
                                activeLanguage = activeLanguage,
                                posts = posts,
                                bookmarkedIds = bookmarkedIds,
                                followingCount = followingIds.size,
                                myStoriesCount = myStoriesCount,
                                onSelectLanguage = handleLanguageChange,
                                onUpdateProfile = { name, bio, loc ->
                                    viewModel.updateProfile(name, bio, loc, strings.toastProfileUpdated)
                                },
                                onOpenSettings = { viewModel.pushOverlay(ActiveOverlay.Settings) },
                                onOpenAdmin = { viewModel.pushOverlay(ActiveOverlay.Admin) },
                                onOpenComments = { id -> viewModel.pushOverlay(ActiveOverlay.Comments(id)) },
                                onToggleBookmark = { id ->
                                    viewModel.toggleBookmark(id, strings.toastSaved, strings.toastUnsaved)
                                },
                                onSignOut = handleSignOut
                            )
                        }
                    }
                }
            }
        }

        // Fullscreen overlays
        when (val overlay = activeOverlay) {
            is ActiveOverlay.CreatePost -> Box(
                modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                CreatePostScreen(
                    onBack = viewModel::popOverlay,
                    onPublish = { caption, category, tags, mediaKey, mediaLocalFile, isReel, audioTitle ->
                        viewModel.createPost(
                            caption = caption,
                            category = category,
                            tags = tags,
                            mediaKey = mediaKey,
                            mediaLocalFile = mediaLocalFile,
                            isReel = isReel,
                            audioTitle = audioTitle,
                            successToast = if (isReel) strings.toastReelPublished else strings.toastPostPublished
                        )
                    }
                )
            }

            is ActiveOverlay.AddStory -> AddStoryDialog(
                isUploading = isUploadingStory,
                onDismiss = viewModel::popOverlay,
                onUpload = { fileInfo, fallbackKey, caption ->
                    viewModel.uploadFileStory(
                        context = context,
                        fileInfo = fileInfo,
                        fallbackMediaKey = fallbackKey,
                        caption = caption,
                        successToast = strings.toastStoryUploaded,
                        tooLargeToast = strings.fileTooLargeError
                    )
                }
            )

            is ActiveOverlay.Search -> Box(
                modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                SearchScreen(
                    currentUserId = viewModel.currentUserId,
                    profiles = publicProfiles,
                    posts = posts,
                    followingIds = followingIds,
                    onBack = viewModel::popOverlay,
                    onToggleFollow = viewModel::toggleFollow,
                    onOpenComments = { id -> viewModel.pushOverlay(ActiveOverlay.Comments(id)) }
                )
            }

            is ActiveOverlay.Notifications -> Box(
                modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                NotificationsScreen(
                    notifications = notifications,
                    onBack = viewModel::popOverlay,
                    onMarkAllRead = viewModel::markAllNotificationsRead
                )
            }

            is ActiveOverlay.Settings -> Box(
                modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                SettingsPrivacyScreen(
                    user = privateUser,
                    activeTheme = activeTheme,
                    activeLanguage = activeLanguage,
                    blockedUsers = blockedUsers,
                    onBack = viewModel::popOverlay,
                    onSelectTheme = viewModel::setThemeMode,
                    onSelectLanguage = handleLanguageChange,
                    onToggleSetting = viewModel::updateSettingToggle,
                    onUnblockUser = viewModel::unblockUser,
                    onSignOut = handleSignOut
                )
            }

            is ActiveOverlay.Admin -> Box(
                modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                AdminPanelScreen(
                    creatorsCount = publicProfiles.size,
                    postsCount = posts.size,
                    storiesCount = stories.size,
                    reports = reports,
                    onBack = viewModel::popOverlay,
                    onResolveKeep = { id -> viewModel.resolveReport(id) },
                    onRemovePost = { reportId, postId -> viewModel.resolveReport(reportId, postId) },
                    onDismissReport = viewModel::dismissReport
                )
            }

            is ActiveOverlay.ChatRoom -> {
                val room = chatRooms.find { it.id == overlay.roomId }
                if (room != null) {
                    val messagesFlow = remember(room.id) { viewModel.observeMessages(room.id) }
                    val messages by messagesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
                    Box(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                        ChatRoomScreen(
                            room = room,
                            messages = messages,
                            currentUserId = viewModel.currentUserId,
                            onBack = viewModel::popOverlay,
                            onSendMessage = { body -> viewModel.sendMessage(room, body) }
                        )
                    }
                } else {
                    LaunchedEffect(overlay.roomId) { viewModel.popOverlay() }
                }
            }

            is ActiveOverlay.Comments -> {
                val post = posts.find { it.id == overlay.postId }
                if (post != null) {
                    val commentsFlow = remember(post.id) { viewModel.observeComments(post.id) }
                    val comments by commentsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
                    Box(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                        CommentsScreen(
                            post = post,
                            comments = comments,
                            currentUserId = viewModel.currentUserId,
                            onBack = viewModel::popOverlay,
                            onSendComment = { body -> viewModel.addComment(post, body) },
                            onDeleteComment = { commentId -> viewModel.deleteComment(post, commentId) }
                        )
                    }
                } else {
                    LaunchedEffect(overlay.postId) { viewModel.popOverlay() }
                }
            }

            is ActiveOverlay.StoryViewer -> {
                val story = stories.find { it.id == overlay.storyId }
                if (story != null) {
                    StoryViewerDialog(
                        story = story,
                        isOwner = story.ownerId == viewModel.currentUserId || viewModel.isAdminUser,
                        onDismiss = viewModel::popOverlay,
                        onDelete = viewModel::deleteStory
                    )
                } else {
                    LaunchedEffect(overlay.storyId) { viewModel.popOverlay() }
                }
            }

            is ActiveOverlay.ReportPost -> ReportDialog(
                post = overlay.post,
                onDismiss = viewModel::popOverlay,
                onSubmitReport = { reason ->
                    viewModel.submitReport(overlay.post, reason, strings.toastReportSent)
                },
                onBlockUser = {
                    viewModel.blockUser(
                        overlay.post.ownerId,
                        overlay.post.authorName,
                        overlay.post.authorHandle
                    )
                }
            )

            ActiveOverlay.None -> Unit
        }
    }
}

package com.example.modules.core.vm

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.modules.core.data.FirestoreRepository
import com.example.modules.core.data.SelectedStoryFileInfo
import com.example.modules.core.data.StoryFileHelper
import com.example.modules.core.model.ActiveOverlay
import com.example.modules.core.model.AppTab
import com.example.modules.core.model.BlockedUserDoc
import com.example.modules.core.model.ChatMessageDoc
import com.example.modules.core.model.ChatRoomDoc
import com.example.modules.core.model.ModerationReportDoc
import com.example.modules.core.model.NotificationDoc
import com.example.modules.core.model.PostCommentDoc
import com.example.modules.core.model.PrivateUserDoc
import com.example.modules.core.model.PublicProfileDoc
import com.example.modules.core.model.SocialPostDoc
import com.example.modules.core.model.StoryItemDoc
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class VijenderCloudViewModel(
    private val repository: FirestoreRepository,
    val currentUserId: String,
    private val currentUserEmail: String,
    private val currentUserName: String,
    private val currentUserPhotoUrl: String,
    private val initialLanguageCode: String
) : ViewModel() {

    val isAdminUser: Boolean = currentUserEmail.equals("gurjardhiraj798@gmail.com", ignoreCase = true)

    private fun <T> Flow<T>.safeStateIn(initial: T, label: String): StateFlow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Stream error [$label]", firestoreError ?: error)
            _toastMessage.value = (firestoreError ?: error).message ?: "Sync error"
            emit(initial)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = initial
        )

    val privateUser: StateFlow<PrivateUserDoc?> =
        repository.observePrivateUser(currentUserId).safeStateIn(null, "privateUser")

    val publicProfiles: StateFlow<List<PublicProfileDoc>> =
        repository.observePublicProfiles(currentUserId).safeStateIn(emptyList(), "publicProfiles")

    val posts: StateFlow<List<SocialPostDoc>> =
        repository.observePosts(currentUserId).safeStateIn(emptyList(), "posts")

    val stories: StateFlow<List<StoryItemDoc>> =
        repository.observeStories(currentUserId).safeStateIn(emptyList(), "stories")

    val bookmarkedIds: StateFlow<Set<String>> =
        repository.observeBookmarks(currentUserId).safeStateIn(emptySet(), "bookmarks")

    val followingIds: StateFlow<Set<String>> =
        repository.observeFollowing(currentUserId).safeStateIn(emptySet(), "following")

    val blockedUsers: StateFlow<List<BlockedUserDoc>> =
        repository.observeBlocked(currentUserId).safeStateIn(emptyList(), "blocked")

    val chatRooms: StateFlow<List<ChatRoomDoc>> =
        repository.observeChatRooms(currentUserId).safeStateIn(emptyList(), "chatRooms")

    val notifications: StateFlow<List<NotificationDoc>> =
        repository.observeNotifications(currentUserId).safeStateIn(emptyList(), "notifications")

    val reports: StateFlow<List<ModerationReportDoc>> =
        repository.observeReports(currentUserId, isAdminUser).safeStateIn(emptyList(), "reports")

    private val _likedPostIds = MutableStateFlow<Set<String>>(emptySet())
    val likedPostIds: StateFlow<Set<String>> = _likedPostIds.asStateFlow()

    private val _viewedStoryIds = MutableStateFlow<Set<String>>(emptySet())
    val viewedStoryIds: StateFlow<Set<String>> = _viewedStoryIds.asStateFlow()

    private val _selectedTab = MutableStateFlow(AppTab.HOME)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _overlayStack = MutableStateFlow<List<ActiveOverlay>>(emptyList())
    val overlayStack: StateFlow<List<ActiveOverlay>> = _overlayStack.asStateFlow()

    private val _feedFilter = MutableStateFlow("ALL")
    val feedFilter: StateFlow<String> = _feedFilter.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _isUploadingStory = MutableStateFlow(false)
    val isUploadingStory: StateFlow<Boolean> = _isUploadingStory.asStateFlow()

    // Instant local language override so switching Hindi/English/Hinglish updates 100% of UI immediately
    private val _languageOverride = MutableStateFlow<String?>(null)
    val languageOverride: StateFlow<String?> = _languageOverride.asStateFlow()

    private val _themeOverride = MutableStateFlow<String?>(null)
    val themeOverride: StateFlow<String?> = _themeOverride.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(
                uid = currentUserId,
                displayName = currentUserName,
                email = currentUserEmail,
                photoUrl = currentUserPhotoUrl,
                preferredLanguage = initialLanguageCode
            )
        }
        viewModelScope.launch {
            posts.collect { list ->
                if (list.isNotEmpty()) {
                    _likedPostIds.value = repository.observeLikedPostIds(currentUserId, list.map { it.id })
                }
            }
        }
    }

    val effectiveLanguage: String
        get() = _languageOverride.value ?: privateUser.value?.languageCode ?: initialLanguageCode

    val effectiveTheme: String
        get() = _themeOverride.value ?: privateUser.value?.themeMode ?: "SYSTEM"

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun pushOverlay(overlay: ActiveOverlay) {
        _overlayStack.value = _overlayStack.value + overlay
    }

    fun popOverlay() {
        val current = _overlayStack.value
        if (current.isNotEmpty()) {
            _overlayStack.value = current.dropLast(1)
        }
    }

    fun setFeedFilter(filter: String) {
        _feedFilter.value = filter
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    fun observeComments(postId: String): Flow<List<PostCommentDoc>> =
        repository.observeComments(postId, currentUserId).catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }

    fun observeMessages(roomId: String): Flow<List<ChatMessageDoc>> =
        repository.observeMessages(roomId, currentUserId).catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }

    fun setLanguage(code: String, toastText: String) {
        _languageOverride.value = code
        _toastMessage.value = toastText
        viewModelScope.launch {
            repository.updatePrivateSettings(mapOf("languageCode" to code))
        }
    }

    fun setThemeMode(mode: String) {
        _themeOverride.value = mode
        viewModelScope.launch {
            repository.updatePrivateSettings(mapOf("themeMode" to mode))
        }
    }

    fun updateSettingToggle(field: String, value: Boolean) {
        viewModelScope.launch {
            repository.updatePrivateSettings(mapOf(field to value))
        }
    }

    fun updateProfile(displayName: String, bio: String, location: String, successToast: String) {
        viewModelScope.launch {
            val res = repository.updateProfile(displayName, bio, location)
            _toastMessage.value = if (res.isSuccess) successToast else res.exceptionOrNull()?.message
        }
    }

    fun createPost(
        caption: String,
        category: String,
        tags: String,
        mediaKey: String,
        mediaLocalFile: String,
        isReel: Boolean,
        audioTitle: String,
        successToast: String
    ) {
        viewModelScope.launch {
            val profile = privateUser.value
            val res = repository.createPost(
                authorName = profile?.displayName ?: currentUserName.ifBlank { "Creator" },
                authorHandle = profile?.handle ?: "@creator",
                authorPhotoUrl = profile?.photoUrl ?: currentUserPhotoUrl,
                caption = caption,
                category = category,
                tags = tags,
                mediaKey = mediaKey,
                mediaLocalFile = mediaLocalFile,
                isReel = isReel,
                audioTitle = audioTitle
            )
            if (res.isSuccess) {
                popOverlay()
                _selectedTab.value = if (isReel) AppTab.REELS else AppTab.HOME
                _toastMessage.value = successToast
            } else {
                _toastMessage.value = res.exceptionOrNull()?.message ?: "Could not publish post"
            }
        }
    }

    fun deletePost(postId: String) {
        viewModelScope.launch {
            val res = repository.deletePost(postId)
            if (res.isFailure) _toastMessage.value = res.exceptionOrNull()?.message
        }
    }

    fun toggleLike(post: SocialPostDoc) {
        viewModelScope.launch {
            val wasLiked = post.id in _likedPostIds.value
            _likedPostIds.value = if (wasLiked) _likedPostIds.value - post.id else _likedPostIds.value + post.id
            val res = repository.toggleLike(post)
            if (res.isFailure) {
                _likedPostIds.value = if (wasLiked) _likedPostIds.value + post.id else _likedPostIds.value - post.id
                _toastMessage.value = res.exceptionOrNull()?.message
            }
        }
    }

    fun toggleBookmark(postId: String, savedToast: String, unsavedToast: String) {
        viewModelScope.launch {
            val currentlySaved = postId in bookmarkedIds.value
            val res = repository.toggleBookmark(postId, currentlySaved)
            _toastMessage.value = if (res.isSuccess) {
                if (currentlySaved) unsavedToast else savedToast
            } else {
                res.exceptionOrNull()?.message
            }
        }
    }

    fun toggleFollow(targetUserId: String, currentFollowers: Long) {
        if (targetUserId == currentUserId) return
        viewModelScope.launch {
            val currentlyFollowing = targetUserId in followingIds.value
            val res = repository.toggleFollow(targetUserId, currentlyFollowing, currentFollowers)
            if (res.isFailure) _toastMessage.value = res.exceptionOrNull()?.message
        }
    }

    fun addComment(post: SocialPostDoc, body: String) {
        viewModelScope.launch {
            val profile = privateUser.value
            val res = repository.addComment(
                post = post,
                authorName = profile?.displayName ?: currentUserName.ifBlank { "Creator" },
                authorHandle = profile?.handle ?: "@creator",
                body = body
            )
            if (res.isFailure) _toastMessage.value = res.exceptionOrNull()?.message
        }
    }

    fun deleteComment(post: SocialPostDoc, commentId: String) {
        viewModelScope.launch {
            repository.deleteComment(post, commentId)
        }
    }

    fun uploadFileStory(
        context: Context,
        fileInfo: SelectedStoryFileInfo?,
        fallbackMediaKey: String,
        caption: String,
        successToast: String,
        tooLargeToast: String
    ) {
        if (_isUploadingStory.value) return
        viewModelScope.launch {
            _isUploadingStory.value = true
            try {
                val profile = privateUser.value
                var localFileName = ""
                var fileSizeBytes = 0L
                var fileName = "story_$fallbackMediaKey.jpg"
                var mimeType = "image/jpeg"
                var mediaType = "IMAGE"

                if (fileInfo != null) {
                    val copied = withContext(Dispatchers.IO) {
                        StoryFileHelper.copyToAppStorage(context.applicationContext, fileInfo)
                    }
                    if (copied.isFailure) {
                        val err = copied.exceptionOrNull()
                        _toastMessage.value = if (err?.message == "FILE_TOO_LARGE") tooLargeToast else (err?.message ?: "File read error")
                        return@launch
                    }
                    val (savedName, totalBytes) = copied.getOrThrow()
                    localFileName = savedName
                    fileSizeBytes = totalBytes
                    fileName = fileInfo.displayName
                    mimeType = fileInfo.mimeType
                    mediaType = fileInfo.mediaType
                }

                val res = repository.createStory(
                    authorName = profile?.displayName ?: currentUserName.ifBlank { "Creator" },
                    authorHandle = profile?.handle ?: "@creator",
                    authorPhotoUrl = profile?.photoUrl ?: currentUserPhotoUrl,
                    caption = caption,
                    mediaType = mediaType,
                    fileName = fileName,
                    mimeType = mimeType,
                    fileSizeBytes = fileSizeBytes,
                    localFileName = localFileName,
                    mediaKey = if (fileInfo == null) fallbackMediaKey else ""
                )
                if (res.isSuccess) {
                    popOverlay()
                    _toastMessage.value = successToast
                } else {
                    _toastMessage.value = res.exceptionOrNull()?.message ?: "Upload failed"
                }
            } finally {
                _isUploadingStory.value = false
            }
        }
    }

    fun markStoryViewed(storyId: String) {
        _viewedStoryIds.value = _viewedStoryIds.value + storyId
    }

    fun deleteStory(storyId: String) {
        viewModelScope.launch {
            val res = repository.deleteStory(storyId)
            if (res.isSuccess) popOverlay()
            else _toastMessage.value = res.exceptionOrNull()?.message
        }
    }

    fun createGroup(title: String, subtitle: String) {
        viewModelScope.launch {
            val res = repository.createChatRoom(title, subtitle, isGroup = true)
            if (res.isSuccess) {
                res.getOrNull()?.let { pushOverlay(ActiveOverlay.ChatRoom(it)) }
            } else {
                _toastMessage.value = res.exceptionOrNull()?.message
            }
        }
    }

    fun sendMessage(room: ChatRoomDoc, body: String) {
        viewModelScope.launch {
            val sender = privateUser.value?.displayName ?: currentUserName.ifBlank { "Creator" }
            val res = repository.sendMessage(room, sender, body)
            if (res.isFailure) _toastMessage.value = res.exceptionOrNull()?.message
        }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch {
            repository.markAllNotificationsRead(notifications.value)
        }
    }

    fun submitReport(post: SocialPostDoc, reason: String, toast: String) {
        viewModelScope.launch {
            val res = repository.submitReport(post, reason)
            popOverlay()
            _toastMessage.value = if (res.isSuccess) toast else res.exceptionOrNull()?.message
        }
    }

    fun blockUser(targetUserId: String, targetName: String, targetHandle: String) {
        viewModelScope.launch {
            val res = repository.blockUser(targetUserId, targetName, targetHandle)
            popOverlay()
            if (res.isFailure) _toastMessage.value = res.exceptionOrNull()?.message
        }
    }

    fun unblockUser(targetUserId: String) {
        viewModelScope.launch {
            repository.unblockUser(targetUserId)
        }
    }

    fun resolveReport(reportId: String, removePostId: String? = null) {
        viewModelScope.launch {
            repository.updateReportStatus(reportId, "RESOLVED", removePostId)
        }
    }

    fun dismissReport(reportId: String) {
        viewModelScope.launch {
            repository.updateReportStatus(reportId, "DISMISSED")
        }
    }

    private companion object {
        const val TAG = "VijenderCloudVM"
    }
}

package com.example.modules.core.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val MAX_STORY_FILE_BYTES: Long = 50L * 1024L * 1024L // 52,428,800 bytes (50 MB)

@Keep
@IgnoreExtraProperties
data class PrivateUserDoc(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val displayName: String = "",
    val handle: String = "",
    val email: String = "",
    val bio: String = "",
    val location: String = "",
    val photoUrl: String = "",
    val themeMode: String = "SYSTEM",
    val languageCode: String = "EN",
    val pushEnabled: Boolean = true,
    val likesAlerts: Boolean = true,
    val chatAlerts: Boolean = true,
    val privateAccount: Boolean = false,
    val readReceipts: Boolean = true,
    val allowMessageRequests: Boolean = true,
    val showActivityStatus: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublicProfileDoc(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val displayName: String = "",
    val handle: String = "",
    val bio: String = "",
    val location: String = "",
    val photoUrl: String = "",
    val discoverable: Boolean = true,
    val verified: Boolean = false,
    val followersCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SocialPostDoc(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val authorName: String = "",
    val authorHandle: String = "",
    val authorPhotoUrl: String = "",
    val authorVerified: Boolean = false,
    val visibility: String = "public",
    val caption: String = "",
    val category: String = "General",
    val tags: String = "",
    val mediaKey: String = "",
    val mediaLocalFile: String = "",
    val reel: Boolean = false,
    val audioTitle: String = "",
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PostCommentDoc(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val authorName: String = "",
    val authorHandle: String = "",
    val visibility: String = "public",
    val body: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StoryItemDoc(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val authorName: String = "",
    val authorHandle: String = "",
    val authorPhotoUrl: String = "",
    val visibility: String = "public",
    val caption: String = "",
    val mediaType: String = "IMAGE", // IMAGE, VIDEO, AUDIO, DOCUMENT
    val fileName: String = "",
    val mimeType: String = "application/octet-stream",
    val fileSizeBytes: Long = 0L,
    val localFileName: String = "",
    val mediaKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatRoomDoc(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val title: String = "",
    val subtitle: String = "",
    val group: Boolean = false,
    val memberUids: List<String> = emptyList(),
    val lastMessage: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessageDoc(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val senderName: String = "",
    val body: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ModerationReportDoc(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val targetPostId: String = "",
    val targetAuthor: String = "",
    val targetSummary: String = "",
    val reason: String = "",
    val status: String = "OPEN",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BlockedUserDoc(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val targetUserId: String = "",
    val targetName: String = "",
    val targetHandle: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NotificationDoc(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val kind: String = "SYSTEM",
    val actorName: String = "",
    val message: String = "",
    val seen: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class AppTab(val key: String) {
    HOME("home"),
    REELS("reels"),
    CHAT("chat"),
    PROFILE("profile")
}

sealed class ActiveOverlay {
    data object None : ActiveOverlay()
    data object CreatePost : ActiveOverlay()
    data object AddStory : ActiveOverlay()
    data object Search : ActiveOverlay()
    data object Notifications : ActiveOverlay()
    data object Settings : ActiveOverlay()
    data object Admin : ActiveOverlay()
    data class ChatRoom(val roomId: String) : ActiveOverlay()
    data class Comments(val postId: String) : ActiveOverlay()
    data class StoryViewer(val storyId: String) : ActiveOverlay()
    data class ReportPost(val post: SocialPostDoc) : ActiveOverlay()
}

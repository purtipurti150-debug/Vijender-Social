package com.example.modules.core.data

import android.content.Context
import com.example.R
import com.example.modules.core.model.BlockedUserDoc
import com.example.modules.core.model.ChatMessageDoc
import com.example.modules.core.model.ChatRoomDoc
import com.example.modules.core.model.MAX_STORY_FILE_BYTES
import com.example.modules.core.model.ModerationReportDoc
import com.example.modules.core.model.NotificationDoc
import com.example.modules.core.model.PostCommentDoc
import com.example.modules.core.model.PrivateUserDoc
import com.example.modules.core.model.PublicProfileDoc
import com.example.modules.core.model.SocialPostDoc
import com.example.modules.core.model.StoryItemDoc
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun <T> Flow<T>.logFirestoreErrors(op: OperationType, path: String, expectedUid: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: (error as? Exception)
            if (root != null && auth.currentUser?.uid == expectedUid) {
                handleFirestoreError(root, op, path)
            }
            throw error
        }

    // --- BOOTSTRAP PROFILE ---
    suspend fun ensureUserProfile(
        uid: String,
        displayName: String,
        email: String,
        photoUrl: String,
        preferredLanguage: String
    ): Result<Unit> = runMutation(OperationType.WRITE, "users/$uid") {
        val currentUid = requireUserId()
        check(currentUid == uid) { "Signed-in user changed." }
        val userRef = db.collection("users").document(uid)
        val snap = userRef.get().await()
        val safeName = displayName.ifBlank { "Creator" }.take(70)
        val safeHandle = "@" + safeName.lowercase()
            .replace(Regex("[^a-z0-9]"), "")
            .ifBlank { "creator${uid.take(4)}" }
            .take(30)

        if (!snap.exists()) {
            val privatePayload = mapOf(
                "ownerId" to uid,
                "displayName" to safeName,
                "handle" to safeHandle,
                "email" to email.take(150),
                "bio" to "Creator on VIJENDER Social",
                "location" to "India",
                "photoUrl" to photoUrl.take(480),
                "themeMode" to "SYSTEM",
                "languageCode" to preferredLanguage.takeIf { it in listOf("HI", "EN", "HINGLISH") }.orEmpty().ifBlank { "EN" },
                "pushEnabled" to true,
                "likesAlerts" to true,
                "chatAlerts" to true,
                "privateAccount" to false,
                "readReceipts" to true,
                "allowMessageRequests" to true,
                "showActivityStatus" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            userRef.set(privatePayload).await()
        }

        val pubRef = db.collection("publicProfiles").document(uid)
        if (!pubRef.get().await().exists()) {
            val pubPayload = mapOf(
                "ownerId" to uid,
                "displayName" to safeName,
                "handle" to safeHandle,
                "bio" to "Creator on VIJENDER Social",
                "location" to "India",
                "photoUrl" to photoUrl.take(480),
                "discoverable" to true,
                "verified" to false,
                "followersCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            pubRef.set(pubPayload).await()
        }

        // Seed a welcome notification once
        val notifRef = db.collection("users").document(uid).collection("notifications").document("welcome_1")
        if (!notifRef.get().await().exists()) {
            notifRef.set(
                mapOf(
                    "ownerId" to uid,
                    "kind" to "SYSTEM",
                    "actorName" to "VIJENDER Social",
                    "message" to "Firebase Firestore connected! Upload stories up to 50 MB and switch languages anytime.",
                    "seen" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    // --- REALTIME STREAMS ---
    fun observePrivateUser(uid: String): Flow<PrivateUserDoc?> = flow {
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap -> snap.toObject(PrivateUserDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.GET, path, uid)
        )
    }

    fun observePublicProfiles(uid: String): Flow<List<PublicProfileDoc>> = flow {
        val path = "publicProfiles"
        emitAll(
            db.collection(path)
                .whereEqualTo("discoverable", true)
                .snapshots()
                .map { snap -> snap.toObjects(PublicProfileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observePosts(uid: String): Flow<List<SocialPostDoc>> = flow {
        val path = "posts"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snap ->
                    snap.toObjects(SocialPostDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeComments(postId: String, uid: String): Flow<List<PostCommentDoc>> = flow {
        val path = "posts/$postId/comments"
        emitAll(
            db.collection("posts").document(postId).collection("comments")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PostCommentDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeStories(uid: String): Flow<List<StoryItemDoc>> = flow {
        val path = "stories"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snap ->
                    snap.toObjects(StoryItemDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeBookmarks(uid: String): Flow<Set<String>> = flow {
        val path = "users/$uid/bookmarks"
        emitAll(
            db.collection("users").document(uid).collection("bookmarks")
                .snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeFollowing(uid: String): Flow<Set<String>> = flow {
        val path = "users/$uid/following"
        emitAll(
            db.collection("users").document(uid).collection("following")
                .snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeBlocked(uid: String): Flow<List<BlockedUserDoc>> = flow {
        val path = "users/$uid/blocked"
        emitAll(
            db.collection("users").document(uid).collection("blocked")
                .snapshots()
                .map { snap -> snap.toObjects(BlockedUserDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeChatRooms(uid: String): Flow<List<ChatRoomDoc>> = flow {
        val path = "chatRooms"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatRoomDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeMessages(roomId: String, uid: String): Flow<List<ChatMessageDoc>> = flow {
        val path = "chatRooms/$roomId/messages"
        emitAll(
            db.collection("chatRooms").document(roomId).collection("messages")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessageDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeNotifications(uid: String): Flow<List<NotificationDoc>> = flow {
        val path = "users/$uid/notifications"
        emitAll(
            db.collection("users").document(uid).collection("notifications")
                .snapshots()
                .map { snap ->
                    snap.toObjects(NotificationDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeReports(uid: String, isAdminUser: Boolean): Flow<List<ModerationReportDoc>> = flow {
        val path = "reports"
        val query = if (isAdminUser) {
            db.collection(path)
        } else {
            db.collection(path).whereEqualTo("reporterId", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(ModerationReportDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    // --- MUTATIONS ---
    suspend fun updatePrivateSettings(updates: Map<String, Any>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return runMutation(OperationType.UPDATE, path) {
            val payload = updates.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.document(path).update(payload).await()
        }
    }

    suspend fun updateProfile(displayName: String, bio: String, location: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val safeName = displayName.trim().take(80)
        if (safeName.isEmpty()) return Result.failure(IllegalArgumentException("Name cannot be empty"))
        val safeBio = bio.trim().take(280)
        val safeLoc = location.trim().take(90)
        return runMutation(OperationType.UPDATE, "users/$uid") {
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to safeName,
                    "bio" to safeBio,
                    "location" to safeLoc,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("publicProfiles").document(uid).update(
                mapOf(
                    "displayName" to safeName,
                    "bio" to safeBio,
                    "location" to safeLoc,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun createPost(
        authorName: String,
        authorHandle: String,
        authorPhotoUrl: String,
        caption: String,
        category: String,
        tags: String,
        mediaKey: String,
        mediaLocalFile: String,
        isReel: Boolean,
        audioTitle: String
    ): Result<String> {
        val postId = "post_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "posts/$postId"
        return runMutationReturning(OperationType.CREATE, path) {
            val uid = requireUserId()
            val cleanCaption = caption.trim().take(1900)
            require(cleanCaption.isNotEmpty()) { "Caption is required" }
            val payload = mapOf(
                "ownerId" to uid,
                "authorName" to authorName.ifBlank { "Creator" }.take(80),
                "authorHandle" to authorHandle.ifBlank { "@creator" }.take(50),
                "authorPhotoUrl" to authorPhotoUrl.take(480),
                "authorVerified" to false,
                "visibility" to "public",
                "caption" to cleanCaption,
                "category" to category.ifBlank { "General" }.take(40),
                "tags" to tags.trim().take(280),
                "mediaKey" to mediaKey.take(40),
                "mediaLocalFile" to mediaLocalFile.take(180),
                "reel" to isReel,
                "audioTitle" to audioTitle.trim().take(110),
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("posts").document(postId).set(payload).await()
            postId
        }
    }

    suspend fun deletePost(postId: String): Result<Unit> =
        runMutation(OperationType.DELETE, "posts/$postId") {
            requireUserId()
            db.collection("posts").document(postId).delete().await()
        }

    suspend fun toggleLike(post: SocialPostDoc): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val likeRef = db.collection("posts").document(post.id).collection("likes").document(uid)
        return runMutation(OperationType.UPDATE, "posts/${post.id}") {
            val exists = likeRef.get().await().exists()
            if (exists) {
                likeRef.delete().await()
                val nextCount = (post.likesCount - 1L).coerceAtLeast(0L)
                db.collection("posts").document(post.id).update(
                    mapOf("likesCount" to nextCount, "updatedAt" to FieldValue.serverTimestamp())
                ).await()
            } else {
                likeRef.set(
                    mapOf(
                        "ownerId" to uid,
                        "postId" to post.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                db.collection("posts").document(post.id).update(
                    mapOf("likesCount" to post.likesCount + 1L, "updatedAt" to FieldValue.serverTimestamp())
                ).await()
            }
        }
    }

    suspend fun observeLikedPostIds(uid: String, postIds: List<String>): Set<String> {
        if (postIds.isEmpty()) return emptySet()
        val result = mutableSetOf<String>()
        for (pid in postIds.take(40)) {
            val snap = runCatching {
                db.collection("posts").document(pid).collection("likes").document(uid).get().await()
            }.getOrNull()
            if (snap?.exists() == true) result.add(pid)
        }
        return result
    }

    suspend fun toggleBookmark(postId: String, currentlySaved: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/bookmarks/$postId"
        return runMutation(OperationType.WRITE, path) {
            val ref = db.document(path)
            if (currentlySaved) {
                ref.delete().await()
            } else {
                ref.set(
                    mapOf(
                        "ownerId" to uid,
                        "postId" to postId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    suspend fun toggleFollow(targetUserId: String, currentlyFollowing: Boolean, currentFollowers: Long): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/following/$targetUserId"
        return runMutation(OperationType.WRITE, path) {
            val ref = db.document(path)
            val pubRef = db.collection("publicProfiles").document(targetUserId)
            if (currentlyFollowing) {
                ref.delete().await()
                runCatching {
                    pubRef.update(
                        mapOf(
                            "followersCount" to (currentFollowers - 1L).coerceAtLeast(0L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } else {
                ref.set(
                    mapOf(
                        "ownerId" to uid,
                        "targetUserId" to targetUserId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                runCatching {
                    pubRef.update(
                        mapOf(
                            "followersCount" to (currentFollowers + 1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
        }
    }

    suspend fun addComment(post: SocialPostDoc, authorName: String, authorHandle: String, body: String): Result<Unit> {
        val cleanBody = body.trim().take(780)
        if (cleanBody.isEmpty()) return Result.failure(IllegalArgumentException("Comment cannot be empty"))
        val commentId = "cmt_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "posts/${post.id}/comments/$commentId"
        return runMutation(OperationType.CREATE, path) {
            val uid = requireUserId()
            db.document(path).set(
                mapOf(
                    "ownerId" to uid,
                    "authorName" to authorName.ifBlank { "Creator" }.take(80),
                    "authorHandle" to authorHandle.ifBlank { "@creator" }.take(50),
                    "visibility" to "public",
                    "body" to cleanBody,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("posts").document(post.id).update(
                mapOf("commentsCount" to post.commentsCount + 1L, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
        }
    }

    suspend fun deleteComment(post: SocialPostDoc, commentId: String): Result<Unit> =
        runMutation(OperationType.DELETE, "posts/${post.id}/comments/$commentId") {
            requireUserId()
            db.collection("posts").document(post.id).collection("comments").document(commentId).delete().await()
            db.collection("posts").document(post.id).update(
                mapOf(
                    "commentsCount" to (post.commentsCount - 1L).coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    suspend fun createStory(
        authorName: String,
        authorHandle: String,
        authorPhotoUrl: String,
        caption: String,
        mediaType: String,
        fileName: String,
        mimeType: String,
        fileSizeBytes: Long,
        localFileName: String,
        mediaKey: String
    ): Result<String> {
        require(fileSizeBytes in 0L..MAX_STORY_FILE_BYTES) { "FILE_TOO_LARGE" }
        val storyId = "st_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "stories/$storyId"
        return runMutationReturning(OperationType.CREATE, path) {
            val uid = requireUserId()
            val payload = mapOf(
                "ownerId" to uid,
                "authorName" to authorName.ifBlank { "Creator" }.take(80),
                "authorHandle" to authorHandle.ifBlank { "@creator" }.take(50),
                "authorPhotoUrl" to authorPhotoUrl.take(480),
                "visibility" to "public",
                "caption" to caption.trim().take(480),
                "mediaType" to mediaType.takeIf { it in listOf("IMAGE", "VIDEO", "AUDIO", "DOCUMENT") }.orEmpty().ifBlank { "DOCUMENT" },
                "fileName" to fileName.ifBlank { "story_file" }.take(170),
                "mimeType" to mimeType.ifBlank { "application/octet-stream" }.take(110),
                "fileSizeBytes" to fileSizeBytes,
                "localFileName" to localFileName.take(190),
                "mediaKey" to mediaKey.take(40),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.document(path).set(payload).await()
            // Log self notification
            val notifId = "not_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            db.collection("users").document(uid).collection("notifications").document(notifId).set(
                mapOf(
                    "ownerId" to uid,
                    "kind" to "STORY",
                    "actorName" to authorName.ifBlank { "Creator" }.take(80),
                    "message" to "uploaded story \"$fileName\" (${StoryFileHelper.formatFileSize(fileSizeBytes)}).",
                    "seen" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            storyId
        }
    }

    suspend fun deleteStory(storyId: String): Result<Unit> =
        runMutation(OperationType.DELETE, "stories/$storyId") {
            requireUserId()
            db.collection("stories").document(storyId).delete().await()
        }

    suspend fun createChatRoom(title: String, subtitle: String, isGroup: Boolean, otherUid: String? = null): Result<String> {
        val roomId = "room_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "chatRooms/$roomId"
        return runMutationReturning(OperationType.CREATE, path) {
            val uid = requireUserId()
            val members = listOfNotNull(uid, otherUid).distinct()
            db.document(path).set(
                mapOf(
                    "ownerId" to uid,
                    "title" to title.trim().ifBlank { "New Group" }.take(95),
                    "subtitle" to subtitle.trim().take(130),
                    "group" to isGroup,
                    "memberUids" to members,
                    "lastMessage" to "Created",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            roomId
        }
    }

    suspend fun sendMessage(room: ChatRoomDoc, senderName: String, body: String): Result<Unit> {
        val cleanBody = body.trim().take(1900)
        if (cleanBody.isEmpty()) return Result.failure(IllegalArgumentException("Message cannot be empty"))
        val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "chatRooms/${room.id}/messages/$msgId"
        return runMutation(OperationType.CREATE, path) {
            val uid = requireUserId()
            db.document(path).set(
                mapOf(
                    "ownerId" to uid,
                    "senderName" to senderName.ifBlank { "Creator" }.take(80),
                    "body" to cleanBody,
                    "memberUids" to room.memberUids.ifEmpty { listOf(uid) }.take(50),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("chatRooms").document(room.id).update(
                mapOf(
                    "lastMessage" to cleanBody.take(480),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun markAllNotificationsRead(notifications: List<NotificationDoc>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return runMutation(OperationType.UPDATE, "users/$uid/notifications") {
            for (item in notifications.filter { !it.seen }) {
                db.collection("users").document(uid).collection("notifications").document(item.id)
                    .update("seen", true).await()
            }
        }
    }

    suspend fun submitReport(post: SocialPostDoc, reason: String): Result<Unit> {
        val reportId = "rep_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "reports/$reportId"
        return runMutation(OperationType.CREATE, path) {
            val uid = requireUserId()
            db.document(path).set(
                mapOf(
                    "reporterId" to uid,
                    "targetPostId" to post.id,
                    "targetAuthor" to post.authorHandle.ifBlank { "@user" }.take(80),
                    "targetSummary" to post.caption.take(280),
                    "reason" to reason.take(180),
                    "status" to "OPEN",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun updateReportStatus(reportId: String, status: String, removePostId: String? = null): Result<Unit> =
        runMutation(OperationType.UPDATE, "reports/$reportId") {
            requireUserId()
            db.collection("reports").document(reportId).update(
                mapOf(
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (!removePostId.isNullOrBlank()) {
                runCatching { db.collection("posts").document(removePostId).delete().await() }
            }
        }

    suspend fun blockUser(targetUserId: String, targetName: String, targetHandle: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/blocked/$targetUserId"
        return runMutation(OperationType.CREATE, path) {
            db.document(path).set(
                mapOf(
                    "ownerId" to uid,
                    "targetUserId" to targetUserId,
                    "targetName" to targetName.take(80),
                    "targetHandle" to targetHandle.take(50),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun unblockUser(targetUserId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return runMutation(OperationType.DELETE, "users/$uid/blocked/$targetUserId") {
            db.collection("users").document(uid).collection("blocked").document(targetUserId).delete().await()
        }
    }

    private suspend fun runMutation(
        op: OperationType,
        path: String,
        block: suspend () -> Unit
    ): Result<Unit> = try {
        block()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, op, path)
        Result.failure(e)
    }

    private suspend fun <T> runMutationReturning(
        op: OperationType,
        path: String,
        block: suspend () -> T
    ): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, op, path)
        Result.failure(e)
    }
}

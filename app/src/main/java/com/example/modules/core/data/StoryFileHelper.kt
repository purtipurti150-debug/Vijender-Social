package com.example.modules.core.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.modules.core.model.MAX_STORY_FILE_BYTES
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

data class SelectedStoryFileInfo(
    val uri: Uri,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val mediaType: String
)

object StoryFileHelper {

    fun storiesDir(context: Context): File {
        val dir = File(context.filesDir, "stories")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun inspectUri(context: Context, uri: Uri): SelectedStoryFileInfo {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri) ?: "application/octet-stream"
        var name = "story_${System.currentTimeMillis()}"
        var size = -1L

        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIndex >= 0 && !cursor.isNull(nameIndex)) {
                    name = cursor.getString(nameIndex)
                }
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                    size = cursor.getLong(sizeIndex)
                }
            }
        }

        if (size < 0L) {
            size = runCatching {
                resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
            }.getOrDefault(0L)
        }

        val mediaType = when {
            mime.startsWith("image/") -> "IMAGE"
            mime.startsWith("video/") -> "VIDEO"
            mime.startsWith("audio/") -> "AUDIO"
            else -> "DOCUMENT"
        }

        return SelectedStoryFileInfo(
            uri = uri,
            displayName = name.take(160),
            mimeType = mime.take(110),
            sizeBytes = size.coerceAtLeast(0L),
            mediaType = mediaType
        )
    }

    fun copyToAppStorage(context: Context, info: SelectedStoryFileInfo): Result<Pair<String, Long>> {
        if (info.sizeBytes > MAX_STORY_FILE_BYTES) {
            return Result.failure(IllegalArgumentException("FILE_TOO_LARGE"))
        }
        return runCatching {
            val safeExt = info.displayName.substringAfterLast('.', "")
                .replace(Regex("[^a-zA-Z0-9]"), "")
                .take(8)
            val fileName = if (safeExt.isNotBlank()) {
                "st_${UUID.randomUUID()}.$safeExt"
            } else {
                "st_${UUID.randomUUID()}"
            }
            val destFile = File(storiesDir(context), fileName)
            var totalBytes = 0L
            val input = context.contentResolver.openInputStream(info.uri)
                ?: throw IllegalStateException("Unable to read selected file.")
            input.use { src ->
                FileOutputStream(destFile).use { dst ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = src.read(buffer)
                        if (read <= 0) break
                        totalBytes += read
                        if (totalBytes > MAX_STORY_FILE_BYTES) {
                            destFile.delete()
                            throw IllegalArgumentException("FILE_TOO_LARGE")
                        }
                        dst.write(buffer, 0, read)
                    }
                    dst.flush()
                }
            }
            fileName to totalBytes
        }
    }

    fun resolveLocalFile(context: Context, localFileName: String): File? {
        if (localFileName.isBlank()) return null
        val sanitized = File(localFileName).name // Prevent path traversal
        val file = File(storiesDir(context), sanitized)
        return if (file.exists() && file.length() > 0L) file else null
    }

    fun openFileWithSystem(context: Context, file: File, mimeType: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType.ifBlank { "*/*" })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, file.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun shareFile(context: Context, file: File, mimeType: String, caption: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType.ifBlank { "*/*" }
            putExtra(Intent.EXTRA_STREAM, uri)
            if (caption.isNotBlank()) putExtra(Intent.EXTRA_TEXT, caption)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, file.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun formatFileSize(bytes: Long): String = when {
        bytes >= 1_048_576L -> String.format(Locale.US, "%.1f MB", bytes / 1_048_576.0)
        bytes >= 1_024L -> String.format(Locale.US, "%.1f KB", bytes / 1_024.0)
        else -> "$bytes B"
    }
}

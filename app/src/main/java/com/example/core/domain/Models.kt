package com.example.core.domain

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable
import com.example.R
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToLong

enum class DeviceType {
    Phone,
    Pc
}

enum class ItemKind {
    File,
    Image,
    Video,
    App,
    Folder
}

enum class TransferDirection {
    Send,
    Receive
}

enum class TransferStatus {
    InProgress,
    Paused,
    Reconnecting,
    Completed,
    Failed,
    Cancelled
}

enum class FileTransferStatus {
    Queued,
    Active,
    Paused,
    Completed,
    Failed
}

@Immutable
data class Peer(
    val id: String,
    val name: String,
    val type: DeviceType,
    val addresses: List<String>,
    val port: Int,
    val fingerprint: String,
    val fastLink: Boolean,
    val isSending: Boolean = false,
    val sendingFileCount: Int = 0,
    val isReceiving: Boolean = false
) {
    val primaryAddress: String? get() = addresses.firstOrNull()
    val firstWord: String get() = name.trim().substringBefore(' ').ifEmpty { name }
}

@Immutable
data class SharedItem(
    val uri: String,
    val name: String,
    val bytes: Long,
    val kind: ItemKind,
    val mime: String,
    val isFolder: Boolean = false
)

@Immutable
data class IncomingOffer(
    val offerId: String,
    val senderId: String,
    val senderName: String,
    val senderType: DeviceType,
    val senderAddress: String,
    val senderPort: Int,
    val files: List<SharedItem>,
    val totalBytes: Long,
    val receivedAtMillis: Long,
    val expiresAtMillis: Long
)

@Immutable
data class FileProgressUi(
    val index: Int,
    val name: String,
    val kind: ItemKind,
    val totalBytes: Long,
    val doneBytes: Long,
    val status: FileTransferStatus,
    val uri: String = ""
) {
    val progress: Float
        get() = if (totalBytes <= 0L) {
            if (status == FileTransferStatus.Completed) 1f else 0f
        } else {
            (doneBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        }

    val percent: Int get() = (progress * 100f).toInt().coerceIn(0, 100)
}

@Immutable
data class ActiveTransferState(
    val sessionId: String,
    val direction: TransferDirection,
    val peerName: String,
    val status: TransferStatus,
    val sentBytes: Long,
    val totalBytes: Long,
    val bytesPerSec: Long,
    val etaSeconds: Long?,
    val startedAtMillis: Long,
    val endedAtMillis: Long? = null,
    val files: List<FileProgressUi>
) {
    val progress: Float
        get() = if (totalBytes <= 0L) {
            if (status == TransferStatus.Completed) 1f else 0f
        } else {
            (sentBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        }

    val percent: Int get() = (progress * 100f).toInt().coerceIn(0, 100)
    val completedFileCount: Int get() = files.count { it.status == FileTransferStatus.Completed }
    val failedFileCount: Int get() = files.count { it.status == FileTransferStatus.Failed }
}

@Immutable
data class HistoryRecord(
    val id: String,
    val direction: TransferDirection,
    val peerName: String,
    val status: TransferStatus,
    val totalBytes: Long,
    val startedAt: Long,
    val endedAt: Long?,
    val files: List<HistoryFileRecord>
)

@Immutable
data class HistoryFileRecord(
    val index: Int,
    val name: String,
    val uri: String,
    val bytes: Long,
    val doneBytes: Long,
    val sha256: String?,
    val status: FileTransferStatus
)

object Formatters {
    private const val KB = 1_000L
    private const val MB = 1_000_000L
    private const val GB = 1_000_000_000L

    /**
     * Decimal byte formatting per PRD Section 5.8:
     * >= 1000 MB -> one decimal "GB", >= 1 MB -> whole "MB", < 1 MB -> whole "KB".
     */
    fun formatBytes(bytes: Long): String {
        val safe = max(0L, bytes)
        return when {
            safe >= GB -> {
                val gb = safe.toDouble() / GB.toDouble()
                String.format(Locale.getDefault(), "%.1f GB", gb)
            }
            safe >= MB -> {
                val mb = (safe.toDouble() / MB.toDouble()).roundToLong()
                "$mb MB"
            }
            safe >= KB -> {
                val kb = (safe.toDouble() / KB.toDouble()).roundToLong()
                "$kb KB"
            }
            safe == 0L -> "0 MB"
            else -> "1 KB"
        }
    }

    fun formatSpeed(bytesPerSec: Long): String {
        val safe = max(0L, bytesPerSec)
        return when {
            safe == 0L -> "0 MB/s"
            safe >= MB -> "${(safe.toDouble() / MB.toDouble()).roundToLong()} MB/s"
            safe >= KB -> "${(safe.toDouble() / KB.toDouble()).roundToLong()} KB/s"
            else -> "1 KB/s"
        }
    }

    fun formatDurationSeconds(seconds: Long): String {
        val safe = max(1L, seconds)
        return if (safe >= 60L) {
            val mins = safe / 60L
            val rem = safe % 60L
            if (rem == 0L) "$mins min" else "$mins min $rem s"
        } else {
            "$safe s"
        }
    }

    fun computeEtaSeconds(remainingBytes: Long, bytesPerSec: Long): Long? {
        if (remainingBytes <= 0L) return 0L
        if (bytesPerSec <= 0L) return null
        return max(1L, (remainingBytes.toDouble() / bytesPerSec.toDouble()).roundToLong())
    }

    /**
     * Sanitize incoming filenames: strip path separators, null bytes, and parent-dir traversal.
     */
    fun sanitizeFileName(raw: String): String {
        val base = raw
            .replace('\\', '/')
            .substringAfterLast('/')
            .replace("\u0000", "")
            .trim()
        if (base.isEmpty() || base.all { it == '.' }) return "file"
        val cleaned = base
            .replace("..", "_")
            .trim()
            .trimStart('.')
        return cleaned.ifEmpty { "file" }
    }

    /**
     * Deduplicate filename as "name (1).ext", "name (2).ext", etc.
     */
    fun deduplicateFileName(name: String, existingNames: Set<String>): String {
        val clean = sanitizeFileName(name)
        if (clean !in existingNames) return clean
        val dot = clean.lastIndexOf('.')
        val base = if (dot > 0) clean.substring(0, dot) else clean
        val ext = if (dot > 0) clean.substring(dot) else ""
        var counter = 1
        while (true) {
            val candidate = "$base ($counter)$ext"
            if (candidate !in existingNames) return candidate
            counter++
        }
    }

    fun inferItemKind(name: String, mime: String?): ItemKind {
        val lowerMime = mime?.lowercase(Locale.ROOT).orEmpty()
        val lowerName = name.lowercase(Locale.ROOT)
        return when {
            lowerMime.startsWith("video/") ||
                lowerName.endsWith(".mp4") || lowerName.endsWith(".mov") ||
                lowerName.endsWith(".mkv") || lowerName.endsWith(".webm") -> ItemKind.Video
            lowerMime.startsWith("image/") ||
                lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg") ||
                lowerName.endsWith(".png") || lowerName.endsWith(".webp") ||
                lowerName.endsWith(".heic") -> ItemKind.Image
            lowerMime == "application/vnd.android.package-archive" ||
                lowerName.endsWith(".apk") -> ItemKind.App
            else -> ItemKind.File
        }
    }

    @DrawableRes
    fun iconResForKind(kind: ItemKind): Int = when (kind) {
        ItemKind.File -> R.drawable.ic_ts_file
        ItemKind.Image -> R.drawable.ic_ts_img
        ItemKind.Video -> R.drawable.ic_ts_video
        ItemKind.App -> R.drawable.ic_ts_app
        ItemKind.Folder -> R.drawable.ic_ts_folder
    }

    @DrawableRes
    fun iconResForDevice(type: DeviceType): Int = when (type) {
        DeviceType.Phone -> R.drawable.ic_ts_phone
        DeviceType.Pc -> R.drawable.ic_ts_pc
    }
}

package com.khcloudfile.kdrive.core

import android.webkit.MimeTypeMap
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow

enum class FileCategory(val label: String) {
    IMAGE("Photos"),
    VIDEO("Videos"),
    AUDIO("Audio"),
    PDF("PDF"),
    DOCUMENT("Documents"),
    ARCHIVE("Archives"),
    APK("Apps"),
    OTHER("Files")
}

object Formatters {
    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (log10(bytes.toDouble()) / log10(1024.0)).toInt().coerceIn(0, units.lastIndex)
        val value = bytes / 1024.0.pow(digitGroups.toDouble())
        return if (digitGroups == 0) {
            "$bytes B"
        } else {
            String.format(Locale.US, "%.1f %s", value, units[digitGroups])
        }
    }

    fun formatDate(epochMillis: Long): String {
        if (epochMillis <= 0L) return "Unknown"
        val now = Calendar.getInstance()
        val then = Calendar.getInstance().apply { timeInMillis = epochMillis }
        return if (now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)
        ) {
            SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(epochMillis))
        } else if (now.get(Calendar.YEAR) == then.get(Calendar.YEAR)) {
            SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(epochMillis))
        } else {
            SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(epochMillis))
        }
    }

    fun formatFullDate(epochMillis: Long): String {
        if (epochMillis <= 0L) return "Unknown"
        return SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault()).format(Date(epochMillis))
    }

    fun formatDuration(seconds: Int): String {
        if (seconds <= 0) return "0:00"
        val hrs = seconds / 3600
        val mins = (seconds % 3600) / 60
        val secs = seconds % 60
        return if (hrs > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
        } else {
            String.format(Locale.US, "%d:%02d", mins, secs)
        }
    }

    fun formatVideoTime(millis: Long): String {
        val totalSeconds = (millis.coerceAtLeast(0L) / 1000L).toInt()
        val hrs = totalSeconds / 3600
        val mins = (totalSeconds % 3600) / 60
        val secs = totalSeconds % 60
        return if (hrs > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return "0 KB/s"
        return "${formatBytes(bytesPerSec)}/s"
    }

    fun formatEta(remainingBytes: Long, bytesPerSec: Long): String {
        if (remainingBytes <= 0L || bytesPerSec <= 0L) return ""
        val secs = (remainingBytes / bytesPerSec).coerceAtLeast(1L)
        return when {
            secs < 60L -> "${secs}s left"
            secs < 3600L -> "${(secs / 60L).coerceAtLeast(1L)} min left"
            else -> "${secs / 3600L}h ${(secs % 3600L) / 60L}m left"
        }
    }

    fun formatCompletedDate(epochMillis: Long): String {
        if (epochMillis <= 0L) return "Completed"
        return "Completed on ${SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(epochMillis))}"
    }

    fun greetingForHour(hour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): String =
        when (hour) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            in 17..21 -> "Good evening"
            else -> "Welcome back"
        }

    fun categorizeFile(fileName: String, mimeType: String): FileCategory {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
        val mime = mimeType.lowercase(Locale.US)
        return when {
            mime.startsWith("image/") || ext in setOf("jpg", "jpeg", "png", "gif", "webp", "heic", "bmp", "svg") -> FileCategory.IMAGE
            mime.startsWith("video/") || ext in setOf("mp4", "mkv", "mov", "webm", "avi", "3gp", "m4v", "flv", "wmv", "mpg", "mpeg", "m2ts", "mts", "ts", "vob") -> FileCategory.VIDEO
            mime.startsWith("audio/") || ext in setOf("mp3", "wav", "ogg", "flac", "aac", "m4a", "opus", "wma") -> FileCategory.AUDIO
            mime == "application/pdf" || ext == "pdf" -> FileCategory.PDF
            mime == "application/vnd.android.package-archive" || ext == "apk" -> FileCategory.APK
            ext in setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz") || mime.contains("zip") || mime.contains("compressed") -> FileCategory.ARCHIVE
            mime.startsWith("text/") || ext in setOf(
                "txt", "md", "json", "xml", "csv", "log", "kt", "java", "py", "js",
                "html", "css", "yaml", "yml", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "rtf"
            ) -> FileCategory.DOCUMENT
            else -> FileCategory.OTHER
        }
    }

    fun guessMimeType(fileName: String, fallback: String = "application/octet-stream"): String {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
        if (ext.isBlank()) return fallback
        if (ext == "ts" || ext == "m2ts" || ext == "mts") return "video/mp2t"
        if (ext == "mkv") return "video/x-matroska"
        if (ext == "m4a") return "audio/mp4"
        if (ext == "opus") return "audio/ogg"
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: fallback
    }

    fun isTextReadable(fileName: String, mimeType: String): Boolean {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
        val mime = mimeType.lowercase(Locale.US)
        return mime.startsWith("text/") ||
            mime == "application/json" ||
            mime == "application/xml" ||
            ext in setOf("txt", "md", "json", "xml", "csv", "log", "kt", "java", "py", "js", "ts", "html", "css", "yaml", "yml", "ini", "conf", "sh", "gradle")
    }
}

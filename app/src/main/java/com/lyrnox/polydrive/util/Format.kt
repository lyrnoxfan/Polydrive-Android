package com.lyrnox.polydrive.util

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.ui.graphics.vector.ImageVector
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun fmtSize(n: Long): String {
    if (n < 1024) return "$n B"
    val u = arrayOf("KB", "MB", "GB", "TB")
    var v = n.toDouble()
    var i = -1
    do {
        v /= 1024; i++
    } while (v >= 1024 && i < u.size - 1)
    val s = if (v >= 100) v.toInt().toString() else String.format(Locale.US, "%.1f", v)
    return "$s ${u[i]}"
}

fun fmtTime(t: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(t))

enum class MimeKind { IMAGE, VIDEO, AUDIO, PDF, TEXT, OTHER }

fun mimeKindOf(name: String, mime: String?): MimeKind {
    val m = (mime ?: "").lowercase()
    val e = name.substringAfterLast('.', "").lowercase()
    if (m.startsWith("image/") || e in setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "svg")) return MimeKind.IMAGE
    if (m.startsWith("video/") || e in setOf("mp4", "mkv", "mov", "avi", "webm")) return MimeKind.VIDEO
    if (m.startsWith("audio/") || e in setOf("mp3", "flac", "wav", "ogg", "m4a")) return MimeKind.AUDIO
    if (m == "application/pdf" || e == "pdf") return MimeKind.PDF
    if (e in setOf("txt", "md")) return MimeKind.TEXT
    return MimeKind.OTHER
}

fun iconFor(name: String, mime: String?): ImageVector {
    val e = name.substringAfterLast('.', "").lowercase()
    return when (mimeKindOf(name, mime)) {
        MimeKind.IMAGE -> Icons.Filled.Image
        MimeKind.VIDEO -> Icons.Filled.Movie
        MimeKind.AUDIO -> Icons.Filled.Audiotrack
        MimeKind.PDF -> Icons.Filled.PictureAsPdf
        MimeKind.TEXT -> Icons.Filled.Description
        MimeKind.OTHER -> when (e) {
            "apk" -> Icons.Filled.Android
            "zip", "rar", "7z" -> Icons.Filled.Archive
            else -> Icons.Filled.InsertDriveFile
        }
    }
}

val folderIcon: ImageVector get() = Icons.Filled.Folder

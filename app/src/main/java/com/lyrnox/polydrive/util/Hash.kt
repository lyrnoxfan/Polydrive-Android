package com.lyrnox.polydrive.util

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.security.MessageDigest

data class PickedFile(val name: String, val size: Long, val mime: String)

suspend fun queryPickedFile(ctx: Context, uri: Uri): PickedFile = withContext(Dispatchers.IO) {
    var name = "file"
    var size = 0L
    ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
        val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        val si = c.getColumnIndex(OpenableColumns.SIZE)
        if (c.moveToFirst()) {
            if (ni >= 0) name = c.getString(ni) ?: name
            if (si >= 0) size = c.getLong(si)
        }
    }
    val mime = ctx.contentResolver.getType(uri) ?: "application/octet-stream"
    PickedFile(name, size, mime)
}

/** 流式计算整个文件的 SHA-256 */
suspend fun sha256OfUri(
    ctx: Context,
    uri: Uri,
    onProgress: (done: Long, total: Long) -> Unit,
): String = withContext(Dispatchers.IO) {
    val md = MessageDigest.getInstance("SHA-256")
    val total = queryPickedFile(ctx, uri).size
    ctx.contentResolver.openInputStream(uri)!!.use { ins ->
        val buf = ByteArray(4 * 1024 * 1024)
        var done = 0L
        while (true) {
            val n = ins.read(buf)
            if (n < 0) break
            md.update(buf, 0, n)
            done += n
            onProgress(done, total)
        }
    }
    md.digest().joinToString("") { "%02x".format(it) }
}

/** 从 uri 的 offset 处读取 len 字节 */
fun readChunk(ctx: Context, uri: Uri, offset: Long, len: Int): ByteArray {
    ctx.contentResolver.openInputStream(uri)!!.use { ins ->
        var toSkip = offset
        while (toSkip > 0) {
            val s = ins.skip(toSkip)
            if (s <= 0) break
            toSkip -= s
        }
        val out = ByteArrayOutputStream(len)
        val buf = ByteArray(8192)
        var remaining = len
        while (remaining > 0) {
            val n = ins.read(buf, 0, minOf(buf.size, remaining))
            if (n < 0) break
            out.write(buf, 0, n)
            remaining -= n
        }
        return out.toByteArray()
    }
}

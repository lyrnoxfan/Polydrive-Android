package com.lyrnox.polydrive.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.lyrnox.polydrive.data.Api
import com.lyrnox.polydrive.data.ApiException
import com.lyrnox.polydrive.data.FileItem
import com.lyrnox.polydrive.data.UnauthorizedException
import com.lyrnox.polydrive.util.queryPickedFile
import com.lyrnox.polydrive.util.readChunk
import com.lyrnox.polydrive.util.sha256OfUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

data class Transfer(val title: String, val progress: Float, val status: String)

class DriveViewModel(val api: Api) : ViewModel() {
    var onUnauthorized: () -> Unit = {}

    var path by mutableStateOf("/")
    var files by mutableStateOf(emptyList<FileItem>())
    var folders by mutableStateOf(emptyList<String>())
    var loading by mutableStateOf(false)
    var sortKey by mutableStateOf("time_desc")
    var grid by mutableStateOf(false)
    var transfer by mutableStateOf<Transfer?>(null)
    var notice by mutableStateOf<String?>(null)

    private val linkCache = mutableMapOf<String, String>()
    private var linkPrefs: android.content.SharedPreferences? = null

    /** 直链签名永久有效，持久化缓存，预览/缩略图免去每次请求 */
    fun attach(ctx: Context) {
        if (linkPrefs == null) {
            linkPrefs = ctx.applicationContext.getSharedPreferences("pd_links", Context.MODE_PRIVATE)
            linkPrefs!!.all.forEach { (k, v) -> if (v is String) linkCache[k] = v }
        }
    }

    val sortedFiles: List<FileItem>
        get() {
            val (k, d) = sortKey.split("_").let { it[0] to it[1] }
            val dir = if (d == "asc") 1 else -1
            return files.sortedWith { a, b ->
                val r = when (k) {
                    "name" -> a.name.compareTo(b.name)
                    "size" -> a.size.compareTo(b.size)
                    else -> a.createdAt.compareTo(b.createdAt)
                }
                r * dir
            }
        }

    fun refresh() {
        viewModelScope.launch {
            loading = true
            try {
                val (f, fo, p) = api.listFiles(path)
                files = f
                folders = fo.sorted()
                path = p
            } catch (e: UnauthorizedException) {
                onUnauthorized()
            } catch (e: Exception) {
                notice = "加载失败: ${e.message}"
            } finally {
                loading = false
            }
        }
    }

    fun navTo(p: String) {
        path = p
        refresh()
    }

    /** 取签名直链（带缓存） */
    suspend fun linkFor(f: FileItem): String {
        linkCache[f.id]?.let { return it }
        val url = api.fileLink(f.id)
        linkCache[f.id] = url
        linkPrefs?.edit()?.putString(f.id, url)?.apply()
        return url
    }

    // ---------------- 上传 ----------------
    fun upload(ctx: Context, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val appCtx = ctx.applicationContext
                val info = queryPickedFile(appCtx, uri)
                transfer = Transfer("上传 ${info.name}", 0f, "正在计算指纹…")
                val sha = sha256OfUri(appCtx, uri) { done, total ->
                    if (total > 0) transfer =
                        Transfer("上传 ${info.name}", 0.2f * done / total, "正在计算指纹 ${done * 100 / total}%")
                }
                transfer = Transfer("上传 ${info.name}", 0.2f, "正在初始化…")
                val init = api.uploadInit(sha, info.name, path, info.size, info.mime)
                if (init.deduped) {
                    transfer = null
                    notice = "秒传成功"
                    refresh()
                    return@launch
                }
                val chunkSize = init.chunkSize
                for (i in 0 until init.totalChunks) {
                    val len = minOf(chunkSize, info.size - i * chunkSize).toInt()
                    val bytes = readChunk(appCtx, uri, i * chunkSize, len)
                    var ok = false
                    var last = ""
                    var attempt = 0
                    while (!ok && attempt < 3) {
                        try {
                            api.uploadChunk(init.token, i, bytes)
                            ok = true
                        } catch (e: UnauthorizedException) {
                            throw e // 401 直接上抛，触发重新登录
                        } catch (e: Exception) {
                            last = e.message ?: ""
                            attempt++
                            if (!ok && attempt < 3) delay(1500)
                        }
                    }
                    if (!ok) throw ApiException("分片 $i 上传失败: $last")
                    transfer = Transfer(
                        "上传 ${info.name}",
                        0.2f + 0.7f * (i + 1) / init.totalChunks,
                        "正在上传分片 ${i + 1}/${init.totalChunks}",
                    )
                }
                transfer = Transfer("上传 ${info.name}", 0.95f, "正在完成…")
                api.uploadComplete(init.token)
                transfer = null
                notice = "上传完成"
                refresh()
            } catch (e: UnauthorizedException) {
                transfer = null
                onUnauthorized()
            } catch (e: Exception) {
                transfer = null
                notice = "上传失败: ${e.message}"
            }
        }
    }

    // ---------------- 多选 ----------------
    var selectionMode by mutableStateOf(false)
        private set
    var selection by mutableStateOf<Set<String>>(emptySet())
        private set

    fun toggleSelectionMode() {
        selectionMode = !selectionMode
        if (!selectionMode) selection = emptySet()
    }

    fun toggleSelect(id: String) {
        selection = if (selection.contains(id)) selection - id else selection + id
    }

    fun selectAll() {
        selection = files.map { it.id }.toSet()
    }

    fun clearSelection() {
        selectionMode = false
        selection = emptySet()
    }

    // ---------------- 下载 ----------------
    fun download(ctx: Context, f: FileItem) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                downloadOne(ctx.applicationContext, f, "")
                transfer = null
                notice = "已保存到下载目录"
            } catch (e: UnauthorizedException) {
                transfer = null
                onUnauthorized()
            } catch (e: Exception) {
                transfer = null
                notice = "下载失败: ${e.message}"
            }
        }
    }

    /** 批量下载选中文件 */
    fun downloadSelected(ctx: Context) {
        val targets = files.filter { selection.contains(it.id) }
        if (targets.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            var done = 0
            try {
                val appCtx = ctx.applicationContext
                for ((idx, f) in targets.withIndex()) {
                    downloadOne(appCtx, f, "[${idx + 1}/${targets.size}] ")
                    done++
                }
                transfer = null
                notice = "批量下载完成 ($done/${targets.size})，已保存到下载目录"
            } catch (e: UnauthorizedException) {
                transfer = null
                onUnauthorized()
            } catch (e: Exception) {
                transfer = null
                notice = "批量下载中断，已完成 $done/${targets.size}: ${e.message}"
            } finally {
                clearSelection()
            }
        }
    }

    private suspend fun downloadOne(appCtx: Context, f: FileItem, prefix: String) {
        // 服务端 CHUNK_SIZE 为 16MB（见 worker 的 CHUNK_SIZE 常量）。仅有分片数缺失时才回退估算，
        // 估算必须与服务端一致，否则会把分片数算少，导致大文件下载被截断。
        val chunkBytes = 16L * 1024 * 1024
        val total = f.totalChunks.takeIf { it > 0 }
            ?: ((f.size + chunkBytes - 1) / chunkBytes).toInt().coerceAtLeast(1)
        transfer = Transfer("$prefix 下载 ${f.name}", 0f, "准备…")
        openDownloadOutput(appCtx, f.name, f.mime).use { os ->
            for (i in 0 until total) {
                transfer = Transfer("$prefix 下载 ${f.name}", i.toFloat() / total, "正在下载分片 ${i + 1}/$total")
                os.write(api.downloadChunk(f.sha256, i))
            }
        }
    }

    private fun openDownloadOutput(ctx: Context, name: String, mime: String?): OutputStream {
        return if (Build.VERSION.SDK_INT >= 29) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, mime ?: "application/octet-stream")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw ApiException("无法创建下载文件")
            ctx.contentResolver.openOutputStream(uri) ?: throw ApiException("无法写入下载文件")
        } else {
            val dir = ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: ctx.filesDir
            FileOutputStream(File(dir, name))
        }
    }

    // ---------------- 其他操作 ----------------
    fun copyLink(ctx: Context, f: FileItem) {
        viewModelScope.launch {
            try {
                val url = withContext(Dispatchers.IO) { linkFor(f) }
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("polydrive", url))
                notice = "直链已复制（永久有效）"
            } catch (e: UnauthorizedException) {
                onUnauthorized()
            } catch (e: Exception) {
                notice = "失败: ${e.message}"
            }
        }
    }

    fun backupOne(f: FileItem) {
        viewModelScope.launch {
            try {
                val n = api.backup(f.id)
                notice = "已加入备份队列（$n 个分片）"
                refresh()
            } catch (e: UnauthorizedException) {
                onUnauthorized()
            } catch (e: Exception) {
                notice = "失败: ${e.message}"
            }
        }
    }

    fun backupAll() {
        viewModelScope.launch {
            try {
                val n = api.backup(null)
                notice = "已加入备份队列（$n 个分片）"
                refresh()
            } catch (e: UnauthorizedException) {
                onUnauthorized()
            } catch (e: Exception) {
                notice = "失败: ${e.message}"
            }
        }
    }

    fun renameFile(f: FileItem, name: String) {
        viewModelScope.launch {
            try {
                api.renameFile(f.id, name)
                notice = "已重命名"
                refresh()
            } catch (e: UnauthorizedException) {
                onUnauthorized()
            } catch (e: Exception) {
                notice = "失败: ${e.message}"
            }
        }
    }

    fun deleteFile(f: FileItem) {
        viewModelScope.launch {
            try {
                api.deleteFile(f.id)
                notice = "已删除"
                refresh()
            } catch (e: UnauthorizedException) {
                onUnauthorized()
            } catch (e: Exception) {
                notice = "删除失败: ${e.message}"
            }
        }
    }

    fun renameFolder(old: String, newName: String) {
        viewModelScope.launch {
            try {
                val from = (if (path == "/") "" else path) + "/" + old
                val to = (if (path == "/") "" else path) + "/" + newName
                api.renameFolder(from, to)
                notice = "已重命名"
                refresh()
            } catch (e: UnauthorizedException) {
                onUnauthorized()
            } catch (e: Exception) {
                notice = "失败: ${e.message}"
            }
        }
    }

    /** 新建文件夹：服务端以路径隐式存在，直接进入 */
    fun newFolder(name: String) {
        navTo((if (path == "/") "" else path) + "/" + name)
    }
}

class DriveVMFactory(private val api: Api) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = DriveViewModel(api) as T
}

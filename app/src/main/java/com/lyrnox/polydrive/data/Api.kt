package com.lyrnox.polydrive.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

open class ApiException(message: String) : Exception(message)
class UnauthorizedException : ApiException("unauthorized")

/** 内存 Cookie 存储（只存 __Host-pdsession 会话） */
private class MemoryCookieJar : CookieJar {
    private val store = mutableMapOf<String, MutableList<Cookie>>()
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        store[url.host] = cookies.toMutableList()
    }
    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        return (store[url.host] ?: emptyList()).filter { it.expiresAt > now }
    }
    fun clear() = store.clear()
}

/** polydrive Worker API 客户端。会话靠 __Host-pdsession cookie（CookieJar 自动维护）。 */
class Api(baseUrl: String) {
    private val base = baseUrl.trimEnd('/')
    val serverBase: String get() = base

    private val jar = MemoryCookieJar()
    private val client: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(jar)
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(180, TimeUnit.SECONDS)
        .build()

    private suspend fun call(method: String, path: String, json: JSONObject? = null): JSONObject =
        withContext(Dispatchers.IO) {
            val body = json?.toString()?.toRequestBody("application/json".toMediaType())
            val rb = Request.Builder().url(base + path)
            when (method) {
                "GET" -> rb.get()
                "POST" -> rb.post(body ?: ByteArray(0).toRequestBody())
                "PUT" -> rb.put(body ?: ByteArray(0).toRequestBody())
                "DELETE" -> if (body != null) rb.delete(body) else rb.delete()
            }
            client.newCall(rb.build()).execute().use { r ->
                if (r.code == 401) throw UnauthorizedException()
                val txt = r.body?.string().orEmpty()
                if (!r.isSuccessful) {
                    val msg = try {
                        JSONObject(txt).optString("error").ifBlank { "HTTP ${r.code}" }
                    } catch (_: Exception) {
                        "HTTP ${r.code}"
                    }
                    throw ApiException(msg)
                }
                if (txt.isBlank()) JSONObject() else JSONObject(txt)
            }
        }

    // ---------- 认证 ----------
    suspend fun login(password: String) {
        call("POST", "/api/login", JSONObject().put("password", password))
    }

    suspend fun logout() {
        try {
            call("POST", "/api/logout")
        } catch (_: Exception) {
        }
        jar.clear()
    }

    // ---------- 文件 ----------
    suspend fun listFiles(path: String): Triple<List<FileItem>, List<String>, String> {
        val j = call("GET", "/api/files?path=" + URLEncoder.encode(path, "UTF-8"))
        val files = mutableListOf<FileItem>()
        val arr = j.optJSONArray("files")
        if (arr != null) for (i in 0 until arr.length()) files += arr.getJSONObject(i).toFileItem()
        val folders = mutableListOf<String>()
        val farr = j.optJSONArray("folders")
        if (farr != null) for (i in 0 until farr.length()) folders += farr.getString(i)
        return Triple(files, folders, j.optString("path", path))
    }

    suspend fun renameFile(id: String, name: String) {
        call("PUT", "/api/files/$id", JSONObject().put("name", name))
    }

    suspend fun deleteFile(id: String) {
        call("DELETE", "/api/files/$id")
    }

    suspend fun renameFolder(from: String, to: String) {
        call("POST", "/api/folders/rename", JSONObject().put("from", from).put("to", to))
    }

    /** 永久签名直链 */
    suspend fun fileLink(id: String): String =
        call("POST", "/api/files/$id/link").optString("url")

    // ---------- 上传 ----------
    suspend fun uploadInit(sha256: String, name: String, path: String, size: Long, mime: String): UploadInit {
        val j = call(
            "POST", "/api/upload/init",
            JSONObject().put("sha256", sha256).put("name", name).put("path", path)
                .put("size", size).put("mime", mime),
        )
        return UploadInit(
            deduped = j.optBoolean("deduped"),
            token = j.optString("token"),
            chunkSize = j.optLong("chunkSize"),
            totalChunks = j.optInt("totalChunks"),
        )
    }

    suspend fun uploadChunk(token: String, idx: Int, bytes: ByteArray) {
        withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url("$base/api/upload/$token/chunk/$idx")
                .put(bytes.toRequestBody())
                .build()
            client.newCall(req).execute().use { r ->
                if (r.code == 401) throw UnauthorizedException()
                if (!r.isSuccessful) {
                    val txt = r.body?.string().orEmpty()
                    val msg = try {
                        JSONObject(txt).optString("error").ifBlank { "HTTP ${r.code}" }
                    } catch (_: Exception) {
                        "HTTP ${r.code}"
                    }
                    throw ApiException(msg)
                }
            }
        }
    }

    suspend fun uploadComplete(token: String) {
        call("POST", "/api/upload/complete", JSONObject().put("token", token))
    }

    // ---------- 下载 ----------
    suspend fun downloadChunk(sha256: String, idx: Int): ByteArray =
        withContext(Dispatchers.IO) {
            val req = Request.Builder().url("$base/api/chunks/$sha256/$idx").get().build()
            client.newCall(req).execute().use { r ->
                if (r.code == 401) throw UnauthorizedException()
                if (!r.isSuccessful) throw ApiException("分片 $idx 下载失败 HTTP ${r.code}")
                r.body?.bytes() ?: throw ApiException("分片 $idx 为空")
            }
        }

    // ---------- 备份 ----------
    /** 返回加入队列的分片数 */
    suspend fun backup(fileId: String?): Int {
        val body = if (fileId != null) JSONObject().put("file_id", fileId)
        else JSONObject().put("all", true)
        return call("POST", "/api/backup", body).optInt("queued")
    }

    data class BackupTask(
        val sha256: String,
        val name: String,
        val status: String,
        val detail: String,
        val updatedAt: Long,
    )

    suspend fun backupTasks(): List<BackupTask> {
        val j = call("GET", "/api/backup/status")
        val out = mutableListOf<BackupTask>()
        val arr: JSONArray = j.optJSONArray("jobs") ?: return out
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out += BackupTask(
                sha256 = o.optString("sha256"),
                name = o.optString("name").ifEmpty { o.optString("sha256").take(12) },
                status = o.optString("status"),
                detail = o.optString("detail"),
                updatedAt = o.optLong("updated_at"),
            )
        }
        return out
    }

    suspend fun backupCancel(sha256: String) {
        call("POST", "/api/backup/cancel", JSONObject().put("sha256", sha256))
    }

    suspend fun backupClearDone() {
        call("POST", "/api/backup/tasks/clear")
    }

    // ---------- 后端管理 ----------
    suspend fun backends(): List<Backend> {
        val j = call("GET", "/api/backends")
        val out = mutableListOf<Backend>()
        val arr: JSONArray = j.optJSONArray("backends") ?: return out
        for (i in 0 until arr.length()) out += arr.getJSONObject(i).toBackend()
        return out
    }

    suspend fun addTelegramBackend(name: String, botToken: String, chatId: String, priority: Int): String =
        call(
            "POST", "/api/backends",
            JSONObject().put("name", name).put("type", "telegram")
                .put("botToken", botToken).put("chatId", chatId).put("priority", priority),
        ).optString("id")

    suspend fun addWebdavBackend(name: String, url: String, username: String, password: String, priority: Int): String =
        call(
            "POST", "/api/backends",
            JSONObject().put("name", name).put("type", "webdav")
                .put("url", url).put("username", username).put("password", password)
                .put("priority", priority),
        ).optString("id")

    suspend fun checkBackend(id: String): Boolean =
        call("POST", "/api/backends/$id/check").optBoolean("ok")

    suspend fun setBackendEnabled(id: String, enabled: Boolean) {
        call("PUT", "/api/backends/$id", JSONObject().put("enabled", enabled))
    }

    suspend fun deleteBackend(id: String) {
        call("DELETE", "/api/backends/$id")
    }
}

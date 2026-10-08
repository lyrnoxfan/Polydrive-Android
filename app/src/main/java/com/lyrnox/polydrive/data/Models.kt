package com.lyrnox.polydrive.data

import org.json.JSONObject

data class Replica(
    val backendId: String,
    val name: String,
    val type: String,
    val priority: Int,
    val done: Int,
    val total: Int,
) {
    val complete: Boolean get() = total > 0 && done >= total
}

data class FileItem(
    val id: String,
    val name: String,
    val path: String,
    val sha256: String,
    val size: Long,
    val mime: String?,
    val createdAt: Long,
    val replicas: List<Replica>,
) {
    /** 是否所有后端都只有一个分片（可直接拿整文件直链） */
    val singleChunkEverywhere: Boolean get() = replicas.isNotEmpty() && replicas.all { it.total == 1 }
    val totalChunks: Int get() = replicas.maxOfOrNull { it.total } ?: 0
}

data class Backend(
    val id: String,
    val name: String,
    val type: String,
    val priority: Int,
    val enabled: Boolean,
    val healthy: Boolean,
    val lastCheck: Long?,
)

data class UploadInit(
    val deduped: Boolean,
    val token: String,
    val chunkSize: Long,
    val totalChunks: Int,
)

private fun JSONObject.optBoolAny(key: String): Boolean = when (val v = opt(key)) {
    is Boolean -> v
    is Number -> v.toInt() != 0
    is String -> v == "1" || v.equals("true", true)
    else -> false
}

fun JSONObject.toReplica() = Replica(
    backendId = optString("backend_id"),
    name = optString("name"),
    type = optString("type"),
    priority = optInt("priority"),
    done = optInt("done"),
    total = optInt("total"),
)

fun JSONObject.toFileItem(): FileItem {
    val reps = mutableListOf<Replica>()
    val arr = optJSONArray("replicas")
    if (arr != null) for (i in 0 until arr.length()) reps += arr.getJSONObject(i).toReplica()
    return FileItem(
        id = optString("id"),
        name = optString("name"),
        path = optString("path", "/"),
        sha256 = optString("sha256"),
        size = optLong("size"),
        mime = if (isNull("mime")) null else optString("mime"),
        createdAt = optLong("created_at"),
        replicas = reps,
    )
}

fun JSONObject.toBackend() = Backend(
    id = optString("id"),
    name = optString("name"),
    type = optString("type"),
    priority = optInt("priority"),
    enabled = optBoolAny("enabled"),
    healthy = optBoolAny("healthy"),
    lastCheck = if (isNull("last_check")) null else optLong("last_check"),
)

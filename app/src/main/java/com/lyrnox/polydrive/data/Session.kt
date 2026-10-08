package com.lyrnox.polydrive.data

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/** 加密保存服务器地址和登录密码，用于启动自动登录。 */
class Session(ctx: Context) {
    private val prefs = EncryptedSharedPreferences.create(
        ctx,
        "pd_session",
        MasterKey.Builder(ctx).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    var serverUrl: String
        get() = prefs.getString("server", DEFAULT_SERVER).orEmpty().ifBlank { DEFAULT_SERVER }
        set(v) = prefs.edit().putString("server", v.trim().trimEnd('/')).apply()

    var password: String
        get() = prefs.getString("password", "").orEmpty()
        set(v) = prefs.edit().putString("password", v).apply()

    val hasPassword: Boolean get() = password.isNotEmpty()

    fun clear() = prefs.edit().remove("password").apply()

    companion object {
        const val DEFAULT_SERVER = "https://polydrive.lyrnox.workers.dev"
    }
}

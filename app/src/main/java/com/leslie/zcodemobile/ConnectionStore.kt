package com.leslie.zcodemobile

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * 连接配置存储。整条远程链接(含密钥)作为一个不透明字符串保存,
 * 不解析其内部结构——官方参数格式随版本可能变化,解析反而脆弱。
 * 优先加密存储;个别机型 Keystore 异常时降级为普通存储。
 */
object ConnectionStore {
    private const val PREFS_FALLBACK = "connection"
    private const val KEY_URL = "url"

    fun save(context: Context, url: String) {
        prefs(context).edit().putString(KEY_URL, url.trim()).apply()
    }

    fun load(context: Context): String? =
        prefs(context).getString(KEY_URL, null)?.trim()?.takeIf { it.isNotEmpty() }

    fun clear(context: Context) {
        prefs(context).edit().clear().apply()
    }

    private fun prefs(context: Context): SharedPreferences = try {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "zcode_secure",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    } catch (_: Exception) {
        context.getSharedPreferences(PREFS_FALLBACK, Context.MODE_PRIVATE)
    }
}

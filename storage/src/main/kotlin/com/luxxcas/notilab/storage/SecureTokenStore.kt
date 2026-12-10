/**
 * 安全凭证存储：平台密钥使用 EncryptedSharedPreferences，不进入导出文件。
 */
package com.luxxcas.notilab.storage

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/** 平台密钥永不进入 AppConfig、导出文件或日志，只保存在加密存储。 */
class SecureTokenStore(context: Context) {
    private val prefs = EncryptedSharedPreferences.create(
        context.applicationContext,
        "notilab_secure",
        MasterKey.Builder(context.applicationContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    fun credential(platform: String, field: String): String {
        val key = platform + "_" + field
        return prefs.getString(key, "").orEmpty().ifBlank {
            if (key == "wxpusher_token") prefs.getString(LEGACY_WXPUSHER, "").orEmpty() else ""
        }
    }

    fun setCredential(platform: String, field: String, value: String) {
        prefs.edit().putString(platform + "_" + field, value.trim()).apply()
    }

    fun wxPusherToken(): String = credential("wxpusher", "token")

    fun setWxPusherToken(token: String) = setCredential("wxpusher", "token", token)

    companion object {
        private const val LEGACY_WXPUSHER = "wxpusher_app_token"
    }
}

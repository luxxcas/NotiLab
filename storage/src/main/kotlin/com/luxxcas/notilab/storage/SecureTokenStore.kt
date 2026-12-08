package com.luxxcas.notilab.storage

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/** APP_TOKEN never enters AppConfig, exports, logs or the repository. */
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

    fun wxPusherToken(): String = prefs.getString(KEY_WXPUSHER, "").orEmpty()

    fun setWxPusherToken(token: String) {
        prefs.edit().putString(KEY_WXPUSHER, token.trim()).apply()
    }

    companion object {
        private const val KEY_WXPUSHER = "wxpusher_app_token"
    }
}

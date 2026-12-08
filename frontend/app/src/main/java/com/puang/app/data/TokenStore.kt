package com.puang.app.data

import android.content.Context
import androidx.core.content.edit

/**
 * Keeps the JWT pair on the device.
 * Plain SharedPreferences for now; can be swapped for DataStore later.
 */
class TokenStore(context: Context) {
    private val prefs = context.getSharedPreferences("auth", Context.MODE_PRIVATE)

    val accessToken: String?
        get() = prefs.getString(KEY_ACCESS, null)

    val refreshToken: String?
        get() = prefs.getString(KEY_REFRESH, null)

    fun save(tokens: TokenResponse) = prefs.edit {
        putString(KEY_ACCESS, tokens.accessToken)
        putString(KEY_REFRESH, tokens.refreshToken)
    }

    fun clear() = prefs.edit { clear() }

    private companion object {
        const val KEY_ACCESS = "access_token"
        const val KEY_REFRESH = "refresh_token"
    }
}

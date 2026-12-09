package com.puang.app.data

import android.content.Context
import androidx.core.content.edit
import java.util.Base64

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

    /** The logged-in user's id, read from the access token's "sub" claim (the server puts the user id there). */
    val userId: Long?
        get() = accessToken?.let(::userIdFromJwt)

    fun save(tokens: TokenResponse) = prefs.edit {
        putString(KEY_ACCESS, tokens.accessToken)
        putString(KEY_REFRESH, tokens.refreshToken)
    }

    fun clear() = prefs.edit { clear() }

    private companion object {
        fun userIdFromJwt(token: String): Long? = runCatching {
            val payload = token.split(".")[1]
            val json = String(Base64.getUrlDecoder().decode(payload))
            Regex("\"sub\"\\s*:\\s*\"(\\d+)\"").find(json)?.groupValues?.get(1)?.toLong()
        }.getOrNull()

        const val KEY_ACCESS = "access_token"
        const val KEY_REFRESH = "refresh_token"
    }
}

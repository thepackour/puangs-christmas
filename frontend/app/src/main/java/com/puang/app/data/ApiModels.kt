package com.puang.app.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Common response wrapper used by every backend API.
 * On success read [result]; on failure read [code] and [message].
 */
@Serializable
data class ApiResponse<T>(
    @SerialName("isSuccess") val isSuccess: Boolean,
    val code: String,
    val message: String,
    val result: T? = null,
)

/** Body of POST /api/auth/login. */
@Serializable
data class LoginRequest(
    val email: String,
    val password: String,
)

/** Result of POST /api/auth/login and POST /api/auth/refresh. */
@Serializable
data class TokenResponse(
    val accessToken: String,
    val refreshToken: String,
    val expiresIn: Long,
)

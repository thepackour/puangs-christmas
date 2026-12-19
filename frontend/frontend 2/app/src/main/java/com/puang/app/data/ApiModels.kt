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

/** Body of POST /api/users. Server rules: valid email, password 8-64 chars, nickname up to 30 chars. */
@Serializable
data class SignUpRequest(
    val email: String,
    val password: String,
    val nickname: String,
)

/** Result of POST /api/users. */
@Serializable
data class CreateUserResponse(
    val userId: Long,
    val email: String,
    val nickname: String,
)

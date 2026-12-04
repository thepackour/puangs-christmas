package com.puang.app.data

import kotlinx.serialization.json.JsonElement

class AuthRepository(
    private val api: AuthApi = ApiClient.authApi,
) {
    /**
     * Calls the login API.
     * Success -> tokens. Failure -> an exception whose message can be shown on screen.
     */
    suspend fun login(email: String, password: String): Result<TokenResponse> {
        val response = try {
            api.login(LoginRequest(email, password))
        } catch (e: Exception) {
            return Result.failure(Exception("Can't reach the server. Check your connection."))
        }

        val body = response.body()
        if (response.isSuccessful && body?.isSuccess == true && body.result != null) {
            return Result.success(body.result)
        }

        // For 4xx/5xx, Retrofit puts the ApiResponse JSON in errorBody(), not body().
        val error = response.errorBody()?.string()?.let { raw ->
            runCatching { ApiClient.json.decodeFromString<ApiResponse<JsonElement>>(raw) }.getOrNull()
        }
        val message = when {
            error == null -> "Login failed. (HTTP ${response.code()})"
            error.code == "USER401" -> "Incorrect email or password."
            else -> error.message
        }
        return Result.failure(Exception(message))
    }
}

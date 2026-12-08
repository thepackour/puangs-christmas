package com.puang.app.data

import kotlinx.serialization.json.JsonElement
import retrofit2.Response

class AuthRepository(
    private val api: AuthApi = ApiClient.authApi,
) {
    /**
     * Calls the login API.
     * Success -> tokens. Failure -> an exception whose message can be shown on screen.
     */
    suspend fun login(email: String, password: String): Result<TokenResponse> =
        call(action = "Login") { api.login(LoginRequest(email, password)) }

    /** Calls the sign-up API. Success -> the created user. */
    suspend fun signUp(email: String, password: String, nickname: String): Result<CreateUserResponse> =
        call(action = "Sign up") { api.signUp(SignUpRequest(email, password, nickname)) }

    /** Runs a request and turns the ApiResponse (or error body) into a Result. */
    private suspend fun <T> call(
        action: String,
        request: suspend () -> Response<ApiResponse<T>>,
    ): Result<T> {
        val response = try {
            request()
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
        return Result.failure(Exception(messageFor(error?.code, action, response.code())))
    }

    private fun messageFor(code: String?, action: String, httpStatus: Int): String = when (code) {
        "USER401" -> "Incorrect email or password."
        "USER409" -> "This email is already registered."
        "COMMON400" -> "Please check your input."
        else -> "$action failed. (HTTP $httpStatus)"
    }
}

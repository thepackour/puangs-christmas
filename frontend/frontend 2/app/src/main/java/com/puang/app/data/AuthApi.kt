package com.puang.app.data

import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST

interface AuthApi {
    @POST("api/auth/login")
    suspend fun login(@Body body: LoginRequest): Response<ApiResponse<TokenResponse>>

    @POST("api/users")
    suspend fun signUp(@Body body: SignUpRequest): Response<ApiResponse<CreateUserResponse>>
}

object ApiClient {
    private const val BASE_URL = "https://puang.sublumen.xyz/"

    // Ignore fields the app doesn't model yet (e.g. errorDetail) instead of crashing.
    val json = Json { ignoreUnknownKeys = true }

    private val retrofit: Retrofit = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    val authApi: AuthApi = retrofit.create(AuthApi::class.java)
    val roomApi: RoomApi = retrofit.create(RoomApi::class.java)
}

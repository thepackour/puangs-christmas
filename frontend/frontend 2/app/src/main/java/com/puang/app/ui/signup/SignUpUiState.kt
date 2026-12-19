package com.puang.app.ui.signup

import android.util.Patterns

/** Everything the sign-up screen needs to draw itself. */
data class SignUpUiState(
    val email: String = "",
    val nickname: String = "",
    val password: String = "",
    val passwordConfirm: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val isSignedUp: Boolean = false,
) {
    // Field checks mirror the server rules so most mistakes are caught before a request.
    val emailError: String?
        get() = if (email.isNotEmpty() && !Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches())
            "Enter a valid email." else null

    val nicknameError: String?
        get() = if (nickname.length > MAX_NICKNAME) "Up to $MAX_NICKNAME characters." else null

    val passwordError: String?
        get() = if (password.isNotEmpty() && password.length !in MIN_PASSWORD..MAX_PASSWORD)
            "Use $MIN_PASSWORD-$MAX_PASSWORD characters." else null

    val passwordConfirmError: String?
        get() = if (passwordConfirm.isNotEmpty() && passwordConfirm != password)
            "Passwords don't match." else null

    val canSubmit: Boolean
        get() = email.isNotBlank() && nickname.isNotBlank() && password.isNotEmpty() &&
            passwordConfirm.isNotEmpty() && emailError == null && nicknameError == null &&
            passwordError == null && passwordConfirmError == null && !isLoading

    companion object {
        const val MIN_PASSWORD = 8
        const val MAX_PASSWORD = 64
        const val MAX_NICKNAME = 30
    }
}

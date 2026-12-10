package com.puang.app.ui.signup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.puang.app.data.AuthRepository
import com.puang.app.data.TokenStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SignUpViewModel(
    private val repository: AuthRepository,
    private val tokenStore: TokenStore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SignUpUiState())
    val uiState: StateFlow<SignUpUiState> = _uiState.asStateFlow()

    fun onEmailChange(value: String) = _uiState.update { it.copy(email = value, errorMessage = null) }
    fun onNicknameChange(value: String) = _uiState.update { it.copy(nickname = value, errorMessage = null) }
    fun onPasswordChange(value: String) = _uiState.update { it.copy(password = value, errorMessage = null) }
    fun onPasswordConfirmChange(value: String) =
        _uiState.update { it.copy(passwordConfirm = value, errorMessage = null) }

    /** Creates the account, then logs in right away so the user doesn't type it again. */
    fun signUp() {
        val state = _uiState.value
        if (!state.canSubmit) return

        val email = state.email.trim()
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            val result = repository.signUp(email, state.password, state.nickname.trim())
                .mapCatching { repository.login(email, state.password).getOrThrow() }

            result
                .onSuccess { tokens ->
                    tokenStore.save(tokens)
                    _uiState.update { it.copy(isLoading = false, isSignedUp = true) }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.message) }
                }
        }
    }
}

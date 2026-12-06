package com.example.camellando.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.camellando.data.repository.AuthRepository
import com.example.camellando.data.model.UserRole
import com.example.camellando.data.repository.ProfileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LoginViewModel(
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository
) : ViewModel() {

    private var googleSignInPending = false

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()
    private val _authenticatedRole = MutableStateFlow<UserRole?>(null)
    val authenticatedRole: StateFlow<UserRole?> = _authenticatedRole.asStateFlow()

    init {
        viewModelScope.launch {
            authRepository.observeSession().collect { sessionState ->
                if (googleSignInPending && sessionState is com.example.camellando.data.model.AuthSessionState.SignedIn) {
                    googleSignInPending = false
                    completeLogin(sessionState.userId)
                }
            }
        }
    }

    fun onLoginNavigationHandled() {
        _uiState.update { it.copy(loginSucceeded = false) }
        _authenticatedRole.value = null
    }

    fun onEmailChange(email: String) {
        _uiState.update {
            it.copy(
                email = email,
                errorMessage = null,
                loginSucceeded = false
            )
        }
    }

    fun onPasswordChange(password: String) {
        _uiState.update {
            it.copy(
                password = password,
                errorMessage = null,
                loginSucceeded = false
            )
        }
    }

    fun onPasswordVisibilityChange() {
        _uiState.update {
            it.copy(
                isPasswordVisible = !it.isPasswordVisible
            )
        }
    }

    fun onLoginClick() {
        val state = _uiState.value
        val email = state.email.trim()

        when {
            email.isBlank() || state.password.isBlank() -> {
                _uiState.update {
                    it.copy(
                        errorMessage = "Completa el correo y la contraseña."
                    )
                }
            }

            !android.util.Patterns.EMAIL_ADDRESS
                .matcher(email)
                .matches() -> {
                _uiState.update {
                    it.copy(
                        errorMessage = "Ingresa un correo válido."
                    )
                }
            }

            else -> {
                _uiState.update {
                    it.copy(isLoading = true, errorMessage = null, loginSucceeded = false)
                }
                viewModelScope.launch {
                    val signInResult = authRepository.signIn(email, state.password)
                    val userId = signInResult.getOrNull()
                    if (userId != null) {
                        completeLogin(userId)
                    } else {
                        if (userId != null) authRepository.signOut()
                        val errorMessage = signInResult.exceptionOrNull()?.localizedMessage
                            ?: "Verifica tus datos e inténtalo nuevamente."
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = "No se pudo iniciar sesión. $errorMessage"
                            )
                        }
                    }
                }
            }
        }
    }

    fun onGoogleLoginClick() {
        googleSignInPending = true
        _uiState.update {
            it.copy(isGoogleLoading = true, errorMessage = null, loginSucceeded = false)
        }
        viewModelScope.launch {
            val result = authRepository.signInWithGoogle()
            if (result.isFailure) {
                googleSignInPending = false
                _uiState.update {
                    it.copy(
                        isGoogleLoading = false,
                        errorMessage = "No se pudo iniciar sesión con Google. ${result.exceptionOrNull()?.localizedMessage.orEmpty()}"
                    )
                }
            } else {
                // signInWith(Google) abre el navegador; la sesión llega al volver por el deep link.
                _uiState.update { it.copy(isGoogleLoading = false) }
            }
        }
    }

    private suspend fun completeLogin(userId: String) {
        val profileResult = profileRepository.getProfile(userId)
        val profile = profileResult.getOrNull()
        if (profile != null) {
            _authenticatedRole.value = profile.role
            _uiState.update {
                it.copy(isLoading = false, isGoogleLoading = false, loginSucceeded = true)
            }
        } else {
            authRepository.signOut()
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isGoogleLoading = false,
                    loginSucceeded = false,
                    errorMessage = "No se encontró el perfil de esta cuenta. ${profileResult.exceptionOrNull()?.localizedMessage.orEmpty()}"
                )
            }
        }
    }
}

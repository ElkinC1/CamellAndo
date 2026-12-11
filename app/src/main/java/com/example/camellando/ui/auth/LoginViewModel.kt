package com.example.camellando.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.camellando.data.repository.AuthRepository
import com.example.camellando.data.model.UserRole
import com.example.camellando.data.repository.ProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository
) : ViewModel() {

    private var googleSignInPending = false

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            authRepository.observeSession().collect { sessionState ->
                if (googleSignInPending && sessionState is com.example.camellando.data.model.AuthSessionState.SignedIn) {
                    googleSignInPending = false
                    completeLogin(sessionState.userId, isGoogleSignIn = true)
                }
            }
        }
    }

    fun onLoginNavigationHandled() {
        _uiState.update {
            it.copy(
                password = "",
                loginSucceeded = false,
                requiresGoogleProfileCompletion = false,
                authenticatedRole = null
            )
        }
    }

    fun clearSensitiveFields() {
        googleSignInPending = false
        _uiState.update {
            it.copy(
                password = "",
                errorMessage = null,
                loginSucceeded = false,
                requiresGoogleProfileCompletion = false,
                authenticatedRole = null
            )
        }
    }

    fun onEmailChange(email: String) {
        _uiState.update {
            it.copy(
                email = email,
                errorMessage = null,
                loginSucceeded = false,
                authenticatedRole = null
            )
        }
    }

    fun onPasswordChange(password: String) {
        _uiState.update {
            it.copy(
                password = password,
                errorMessage = null,
                loginSucceeded = false,
                authenticatedRole = null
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
                    it.copy(isLoading = true, errorMessage = null, loginSucceeded = false, authenticatedRole = null)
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
        googleSignInPending = false
        _uiState.update {
            it.copy(isGoogleLoading = true, errorMessage = null, loginSucceeded = false, authenticatedRole = null)
        }
        viewModelScope.launch {
            val currentUserResult = authRepository.getCurrentUserId()
            if (currentUserResult.isFailure) {
                _uiState.update {
                    it.copy(
                        isGoogleLoading = false,
                        errorMessage = "No se pudo validar la sesión actual. Intenta nuevamente."
                    )
                }
                return@launch
            }
            if (currentUserResult.getOrNull() != null) {
                val signOutResult = authRepository.signOut()
                if (signOutResult.isFailure) {
                    _uiState.update {
                        it.copy(
                            isGoogleLoading = false,
                            errorMessage = "No se pudo preparar el inicio con Google. Intenta nuevamente."
                        )
                    }
                    return@launch
                }
            }

            googleSignInPending = true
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

    private suspend fun completeLogin(userId: String, isGoogleSignIn: Boolean = false) {
        val initialResult = profileRepository.getProfile(userId)
        val profileResult = if (initialResult.isSuccess) {
            initialResult
        } else {
            profileRepository.ensureProfileExistsFromAuth(userId)
        }
        val profile = profileResult.getOrNull()
        if (profile != null) {
            val needsGoogleProfileCompletion = isGoogleSignIn && (
                profile.location.isNullOrBlank() ||
                    profile.birthDate.isNullOrBlank() ||
                    profile.identification.isNullOrBlank()
                )
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isGoogleLoading = false,
                    loginSucceeded = true,
                    authenticatedRole = profile.role,
                    requiresGoogleProfileCompletion = needsGoogleProfileCompletion
                )
            }
        } else {
            authRepository.signOut()
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isGoogleLoading = false,
                    loginSucceeded = false,
                    authenticatedRole = null,
                    errorMessage = "No se encontró el perfil de esta cuenta. ${profileResult.exceptionOrNull()?.localizedMessage.orEmpty()}"
                )
            }
        }
    }
}

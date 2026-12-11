package com.example.camellando.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.camellando.data.auth.AuthDeepLinkCoordinator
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
    private val authDeepLinkCoordinator: AuthDeepLinkCoordinator
) : ViewModel() {

    private var googleSignInPending = false

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    init {
        _uiState.update {
            it.copy(isPasswordRecovery = authDeepLinkCoordinator.passwordRecoveryPending.value)
        }
        viewModelScope.launch {
            authDeepLinkCoordinator.passwordRecoveryPending.collect { pending ->
                _uiState.update {
                    it.copy(
                        isPasswordRecovery = pending,
                        passwordRecoveryMessage = null,
                        errorMessage = null
                    )
                }
            }
        }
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

    fun openForgotPasswordDialog() {
        _uiState.update {
            it.copy(
                showForgotPasswordDialog = true,
                resetEmail = it.email,
                resetSuccessMessage = null,
                resetErrorMessage = null
            )
        }
    }

    fun dismissForgotPasswordDialog() {
        _uiState.update { it.copy(showForgotPasswordDialog = false, resetErrorMessage = null) }
    }

    fun onResetEmailChange(email: String) {
        _uiState.update { it.copy(resetEmail = email, resetErrorMessage = null) }
    }

    fun sendPasswordResetEmail() {
        val email = _uiState.value.resetEmail.trim()
        if (email.isBlank() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            _uiState.update { it.copy(resetErrorMessage = "Ingresa un correo válido.") }
            return
        }
        _uiState.update { it.copy(isSendingResetEmail = true, resetErrorMessage = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                authRepository.sendPasswordResetEmail(email)
            }
            result.onSuccess {
                _uiState.update {
                    it.copy(
                        isSendingResetEmail = false,
                        showForgotPasswordDialog = false,
                        email = email,
                        resetSuccessMessage = "Si existe una cuenta con ese correo, recibirás un enlace para restablecer la contraseña."
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isSendingResetEmail = false,
                        resetErrorMessage = error.localizedMessage
                            ?: "No se pudo enviar el correo. Inténtalo nuevamente."
                    )
                }
            }
        }
    }

    fun onNewPasswordChange(password: String) {
        _uiState.update { it.copy(newPassword = password, passwordRecoveryMessage = null, errorMessage = null) }
    }

    fun onConfirmNewPasswordChange(password: String) {
        _uiState.update { it.copy(confirmNewPassword = password, passwordRecoveryMessage = null, errorMessage = null) }
    }

    fun cancelPasswordRecovery() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { authRepository.signOut() }
            authDeepLinkCoordinator.clearPasswordRecoveryPending()
            _uiState.update {
                it.copy(
                    isPasswordRecovery = false,
                    newPassword = "",
                    confirmNewPassword = "",
                    errorMessage = null,
                    passwordRecoveryMessage = null
                )
            }
        }
    }

    fun updateRecoveredPassword() {
        val state = _uiState.value
        val passwordError = when {
            state.newPassword != state.newPassword.trim() -> "La contraseña no debe empezar ni terminar con espacios."
            state.newPassword.length < 8 -> "La contraseña debe tener al menos 8 caracteres."
            state.newPassword.none(Char::isUpperCase) -> "Incluye al menos una letra mayúscula."
            state.newPassword.none(Char::isLowerCase) -> "Incluye al menos una letra minúscula."
            state.newPassword.none(Char::isDigit) -> "Incluye al menos un número."
            state.newPassword.none { !it.isLetterOrDigit() && !it.isWhitespace() } -> "Incluye al menos un carácter especial."
            state.newPassword != state.confirmNewPassword -> "Las contraseñas no coinciden."
            else -> null
        }
        if (passwordError != null) {
            _uiState.update { it.copy(errorMessage = passwordError) }
            return
        }

        _uiState.update { it.copy(isUpdatingRecoveredPassword = true, errorMessage = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                authRepository.updatePassword(state.newPassword)
            }
            result.onSuccess {
                withContext(Dispatchers.IO) { authRepository.signOut() }
                authDeepLinkCoordinator.clearPasswordRecoveryPending()
                _uiState.update {
                    it.copy(
                        isUpdatingRecoveredPassword = false,
                        isPasswordRecovery = false,
                        newPassword = "",
                        confirmNewPassword = "",
                        passwordRecoveryMessage = "Contraseña actualizada. Ya puedes iniciar sesión."
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isUpdatingRecoveredPassword = false,
                        errorMessage = error.localizedMessage
                            ?: "No se pudo actualizar la contraseña. Solicita un nuevo enlace."
                    )
                }
            }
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

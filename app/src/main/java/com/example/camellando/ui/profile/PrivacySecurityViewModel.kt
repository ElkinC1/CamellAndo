package com.example.camellando.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.camellando.data.local.AccountProfileLocalDataSource
import com.example.camellando.data.model.AccountStatus
import com.example.camellando.data.model.Profile
import com.example.camellando.data.model.UserRole
import com.example.camellando.data.repository.AuthRepository
import com.example.camellando.data.repository.ProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class PrivacySecurityUiState(
    val isLoading: Boolean = true,
    val isUpdatingRemote: Boolean = false,
    val email: String = "",
    val role: UserRole = UserRole.CLIENT,
    val memberSince: String = "",
    val isGoogleAccount: Boolean = false,
    val accountActive: Boolean = true,
    val cvVisible: Boolean = false,
    val showLocationOnProfile: Boolean = true,
    val allowDirectMessages: Boolean = true,
    val rememberSessionOnDevice: Boolean = true,
    val showPasswordDialog: Boolean = false,
    val newPassword: String = "",
    val confirmPassword: String = "",
    val isUpdatingPassword: Boolean = false,
    val passwordError: String? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

@HiltViewModel
class PrivacySecurityViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
    private val accountProfileLocalDataSource: AccountProfileLocalDataSource
) : ViewModel() {

    private val _uiState = MutableStateFlow(PrivacySecurityUiState())
    val uiState: StateFlow<PrivacySecurityUiState> = _uiState.asStateFlow()

    private var currentProfile: Profile? = null
    private var currentUserId: String? = null

    init {
        loadData()
    }

    fun loadData() {
        _uiState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
        viewModelScope.launch {
            val userId = authRepository.getCurrentUserId().getOrNull()
            if (userId == null) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = "Inicia sesión para gestionar tu privacidad.")
                }
                return@launch
            }
            currentUserId = userId

            val email = authRepository.getCurrentUserEmail()
                ?: accountProfileLocalDataSource.getAccountEmail(userId)
                ?: ""
            val isGoogle = authRepository.isGoogleSession()
            val privacyPrefs = accountProfileLocalDataSource.getPrivacyPreferences(userId)

            val profileRes = withContext(Dispatchers.IO) { profileRepository.getProfile(userId) }
            profileRes
                .onSuccess { profile ->
                    currentProfile = profile
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            email = email,
                            role = profile.role,
                            memberSince = profile.createdAt.take(10),
                            isGoogleAccount = isGoogle,
                            accountActive = profile.accountStatus == AccountStatus.ACTIVE,
                            cvVisible = profile.cvVisible,
                            showLocationOnProfile = privacyPrefs.showLocationOnProfile,
                            allowDirectMessages = privacyPrefs.allowDirectMessages,
                            rememberSessionOnDevice = privacyPrefs.rememberSessionOnDevice,
                            errorMessage = null
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            email = email,
                            isGoogleAccount = isGoogle,
                            showLocationOnProfile = privacyPrefs.showLocationOnProfile,
                            allowDirectMessages = privacyPrefs.allowDirectMessages,
                            rememberSessionOnDevice = privacyPrefs.rememberSessionOnDevice,
                            errorMessage = error.localizedMessage ?: "No se pudo cargar la configuración."
                        )
                    }
                }
        }
    }

    fun onToggleAccountActive(active: Boolean) {
        val userId = currentUserId ?: return
        if (_uiState.value.isUpdatingRemote) return
        val newStatus = if (active) AccountStatus.ACTIVE else AccountStatus.DEACTIVATED

        _uiState.update {
            it.copy(accountActive = active, isUpdatingRemote = true, errorMessage = null, statusMessage = null)
        }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                profileRepository.updateAccountStatus(userId, newStatus)
            }
            res
                .onSuccess {
                    currentProfile = currentProfile?.copy(accountStatus = newStatus)
                    _uiState.update {
                        it.copy(
                            isUpdatingRemote = false,
                            statusMessage = if (active) {
                                "Tu cuenta ahora aparece como activa."
                            } else {
                                "Tu cuenta fue pausada (estado inactivo)."
                            }
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            accountActive = !active,
                            isUpdatingRemote = false,
                            errorMessage = error.localizedMessage ?: "No se pudo actualizar el estado de la cuenta."
                        )
                    }
                }
        }
    }

    fun onToggleCvVisible(visible: Boolean) {
        val profile = currentProfile ?: return
        if (_uiState.value.isUpdatingRemote) return

        _uiState.update {
            it.copy(cvVisible = visible, isUpdatingRemote = true, errorMessage = null, statusMessage = null)
        }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                profileRepository.updateProfile(profile.copy(cvVisible = visible))
            }
            res
                .onSuccess { updated ->
                    currentProfile = updated
                    _uiState.update {
                        it.copy(
                            isUpdatingRemote = false,
                            statusMessage = if (visible) {
                                "Tu CV es visible en tu perfil público."
                            } else {
                                "Tu CV está oculto para otros usuarios."
                            }
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            cvVisible = !visible,
                            isUpdatingRemote = false,
                            errorMessage = error.localizedMessage ?: "No se pudo actualizar la visibilidad del CV."
                        )
                    }
                }
        }
    }

    fun onToggleShowLocation(show: Boolean) {
        val userId = currentUserId ?: return
        viewModelScope.launch {
            accountProfileLocalDataSource.updatePrivacyPreferences(userId) {
                it.copy(showLocationOnProfile = show)
            }
            _uiState.update {
                it.copy(
                    showLocationOnProfile = show,
                    statusMessage = "Preferencia de ubicación guardada para esta cuenta."
                )
            }
        }
    }

    fun onToggleAllowDirectMessages(allow: Boolean) {
        val userId = currentUserId ?: return
        viewModelScope.launch {
            accountProfileLocalDataSource.updatePrivacyPreferences(userId) {
                it.copy(allowDirectMessages = allow)
            }
            _uiState.update {
                it.copy(
                    allowDirectMessages = allow,
                    statusMessage = "Preferencia de mensajería guardada para esta cuenta."
                )
            }
        }
    }

    fun onToggleRememberSession(remember: Boolean) {
        val userId = currentUserId ?: return
        viewModelScope.launch {
            accountProfileLocalDataSource.updatePrivacyPreferences(userId) {
                it.copy(rememberSessionOnDevice = remember)
            }
            _uiState.update {
                it.copy(
                    rememberSessionOnDevice = remember,
                    statusMessage = if (remember) {
                        "Tu sesión permanecerá abierta al reiniciar la app."
                    } else {
                        "Se solicitará iniciar sesión al volver a abrir la app."
                    }
                )
            }
        }
    }

    fun openPasswordDialog() {
        _uiState.update {
            it.copy(
                showPasswordDialog = true,
                newPassword = "",
                confirmPassword = "",
                passwordError = null,
                statusMessage = null
            )
        }
    }

    fun dismissPasswordDialog() {
        _uiState.update {
            it.copy(showPasswordDialog = false, newPassword = "", confirmPassword = "", passwordError = null)
        }
    }

    fun onNewPasswordChanged(value: String) {
        _uiState.update { it.copy(newPassword = value, passwordError = null) }
    }

    fun onConfirmPasswordChanged(value: String) {
        _uiState.update { it.copy(confirmPassword = value, passwordError = null) }
    }

    fun submitPasswordChange() {
        val current = _uiState.value
        if (current.isUpdatingPassword) return

        when {
            current.newPassword.length < 6 -> {
                _uiState.update { it.copy(passwordError = "La contraseña debe tener al menos 6 caracteres.") }
                return
            }
            current.newPassword != current.confirmPassword -> {
                _uiState.update { it.copy(passwordError = "Las contraseñas no coinciden.") }
                return
            }
        }

        _uiState.update { it.copy(isUpdatingPassword = true, passwordError = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                authRepository.updatePassword(current.newPassword)
            }
            result
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isUpdatingPassword = false,
                            showPasswordDialog = false,
                            newPassword = "",
                            confirmPassword = "",
                            passwordError = null,
                            statusMessage = "Contraseña actualizada correctamente."
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isUpdatingPassword = false,
                            passwordError = error.localizedMessage
                                ?: "No se pudo cambiar la contraseña. Intenta iniciar sesión nuevamente."
                        )
                    }
                }
        }
    }

    fun sendPasswordResetEmail() {
        val email = _uiState.value.email
        if (email.isBlank() || _uiState.value.isUpdatingRemote) return
        _uiState.update { it.copy(isUpdatingRemote = true, errorMessage = null, statusMessage = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                authRepository.sendPasswordResetEmail(email)
            }
            result
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isUpdatingRemote = false,
                            statusMessage = "Enviamos un enlace de recuperación a $email."
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isUpdatingRemote = false,
                            errorMessage = error.localizedMessage ?: "No se pudo enviar el correo de recuperación."
                        )
                    }
                }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }
}

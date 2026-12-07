package com.example.camellando.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.camellando.data.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileSettingsUiState(
    val isSigningOut: Boolean = false,
    val signedOut: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class ProfileSettingsViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileSettingsUiState())
    val uiState = _uiState.asStateFlow()

    fun signOut() {
        if (_uiState.value.isSigningOut) return
        _uiState.update { it.copy(isSigningOut = true, errorMessage = null) }
        viewModelScope.launch {
            authRepository.signOut()
                .onSuccess {
                    _uiState.update {
                        it.copy(isSigningOut = false, signedOut = true)
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isSigningOut = false,
                            errorMessage = error.localizedMessage
                                ?: "No se pudo cerrar la sesión. Inténtalo nuevamente."
                        )
                    }
                }
        }
    }

    fun onNavigationHandled() {
        _uiState.update { it.copy(signedOut = false) }
    }
}

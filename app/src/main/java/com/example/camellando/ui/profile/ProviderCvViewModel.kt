package com.example.camellando.ui.profile

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.camellando.data.model.Profile
import com.example.camellando.data.repository.AuthRepository
import com.example.camellando.data.repository.ProfileRepository
import com.example.camellando.data.repository.StorageRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class ProviderCvUiState(
    val isLoading: Boolean = true,
    val isUploading: Boolean = false,
    val canManageCv: Boolean = false,
    val hasCv: Boolean = false,
    val profile: Profile? = null,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val cvUrl: String? = null
)

@HiltViewModel
class ProviderCvViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
    private val storageRepository: StorageRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProviderCvUiState())
    val uiState = _uiState.asStateFlow()
    private var currentProfile: Profile? = null

    init {
        loadProfile()
    }

    private fun loadProfile() {
        viewModelScope.launch {
            val userId = authRepository.getCurrentUserId().getOrNull()
            if (userId == null) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = "Inicia sesión para administrar tu CV.")
                }
                return@launch
            }

            profileRepository.getProfile(userId)
                .onSuccess { profile ->
                    if (profile.role != com.example.camellando.data.model.UserRole.PROVIDER) {
                        _uiState.update {
                            it.copy(isLoading = false, errorMessage = "Esta opción es solo para cuentas de trabajador.")
                        }
                        return@onSuccess
                    }
                    currentProfile = profile
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            canManageCv = true,
                            hasCv = !profile.cvPath.isNullOrBlank(),
                            profile = profile
                        )
                    }
                }
                .onFailure {
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = "No se pudo cargar tu perfil.")
                    }
                }
        }
    }

    fun uploadCv(uri: Uri, contentResolver: ContentResolver) {
        if (_uiState.value.isUploading) return
        viewModelScope.launch {
            _uiState.update { it.copy(isUploading = true, errorMessage = null, successMessage = null) }
            val profile = currentProfile
            val userId = profile?.id
            if (profile == null || userId == null) {
                _uiState.update {
                    it.copy(isUploading = false, errorMessage = "No se encontró el perfil del usuario.")
                }
                return@launch
            }

            val mimeType = contentResolver.getType(uri)
            if (mimeType != PDF_MIME_TYPE) {
                _uiState.update {
                    it.copy(isUploading = false, errorMessage = "Selecciona un archivo PDF.")
                }
                return@launch
            }

            val bytes = runCatching {
                contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("No se pudo leer el archivo seleccionado.")
            }.getOrElse { error ->
                _uiState.update {
                    it.copy(isUploading = false, errorMessage = error.message ?: "No se pudo leer el CV.")
                }
                return@launch
            }
            if (bytes.isEmpty() || bytes.size > MAX_CV_BYTES) {
                _uiState.update {
                    it.copy(
                        isUploading = false,
                        errorMessage = "El PDF debe tener contenido y pesar menos de 10 MB."
                    )
                }
                return@launch
            }

            val path = "$userId/${UUID.randomUUID()}.pdf"
            val uploadResult = storageRepository.uploadCv(path, bytes)
            val uploadedPath = uploadResult.getOrNull()
            if (uploadedPath == null) {
                _uiState.update {
                    it.copy(
                        isUploading = false,
                        errorMessage = "No se pudo validar tu sesión o subir el CV. Inicia sesión nuevamente y vuelve a intentarlo."
                    )
                }
                return@launch
            }

            val updateResult = profileRepository.updateProfile(profile.copy(cvPath = uploadedPath))
            val updatedProfile = updateResult.getOrNull()
            if (updatedProfile == null) {
                storageRepository.deleteCv(uploadedPath)
                _uiState.update {
                    it.copy(
                        isUploading = false,
                        errorMessage = "El archivo se subió, pero no se pudo guardar en el perfil. Inténtalo de nuevo."
                    )
                }
                return@launch
            }

            currentProfile = updatedProfile
            profile.cvPath?.let { oldPath -> storageRepository.deleteCv(oldPath) }
            _uiState.update {
                it.copy(
                    isUploading = false,
                    hasCv = true,
                    successMessage = "CV actualizado correctamente."
                )
            }
        }
    }

    fun openCv() {
        val path = currentProfile?.cvPath ?: return
        viewModelScope.launch {
            storageRepository.createCvSignedUrl(path, SIGNED_URL_SECONDS)
                .onSuccess { url -> _uiState.update { it.copy(cvUrl = url, errorMessage = null) } }
                .onFailure {
                    _uiState.update {
                        it.copy(errorMessage = "No se pudo abrir el CV. Verifica los permisos de Storage e inténtalo de nuevo.")
                    }
                }
        }
    }

    fun onCvUrlHandled() {
        _uiState.update { it.copy(cvUrl = null) }
    }

    private companion object {
        const val PDF_MIME_TYPE = "application/pdf"
        const val MAX_CV_BYTES = 10 * 1024 * 1024
        const val SIGNED_URL_SECONDS = 60L
    }
}

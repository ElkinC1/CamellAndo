package com.example.camellando.ui.feed

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.camellando.data.model.Profile
import com.example.camellando.data.model.ServicePost
import com.example.camellando.data.repository.ProfileRepository
import com.example.camellando.data.repository.ServicePostRepository
import com.example.camellando.data.repository.StorageRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class ServicePostDetailUiState(
    val isLoading: Boolean = true,
    val post: ServicePost? = null,
    val provider: Profile? = null,
    val providerAvatarUrl: String? = null,
    val imageUrls: List<String> = emptyList(),
    val imageErrorMessage: String? = null,
    val errorMessage: String? = null
)

@HiltViewModel
class ServicePostDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val servicePostRepository: ServicePostRepository,
    private val profileRepository: ProfileRepository,
    private val storageRepository: StorageRepository
) : ViewModel() {

    private val postId: String = checkNotNull(savedStateHandle["postId"])
    private val _uiState = MutableStateFlow(ServicePostDetailUiState())
    val uiState = _uiState.asStateFlow()

    init {
        loadPost()
    }

    fun loadPost() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching {
                withContext(Dispatchers.IO) {
                    val post = servicePostRepository.getPost(postId).getOrThrow()
                    val provider = profileRepository.getProfile(post.providerId).getOrNull()
                    val imagesResult = servicePostRepository.getPostImages(post.id)
                    val imageUrls = imagesResult.getOrDefault(emptyList())
                        .sortedBy { it.position }
                        .map { storageRepository.getPublicImageUrl(it.storagePath) }
                    ServicePostDetailUiState(
                        isLoading = false,
                        post = post,
                        provider = provider,
                        providerAvatarUrl = provider?.avatarPath?.takeIf { it.isNotBlank() }?.let {
                            storageRepository.getPublicImageUrl(it)
                        },
                        imageUrls = imageUrls,
                        imageErrorMessage = if (imagesResult.isFailure) {
                            "No se pudieron cargar las fotos de esta publicación."
                        } else {
                            null
                        }
                    )
                }
            }.onSuccess { loaded ->
                _uiState.value = loaded
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = error.localizedMessage
                            ?: "No se pudo cargar la publicación."
                    )
                }
            }
        }
    }
}

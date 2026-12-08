package com.example.camellando.ui.profile

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.camellando.data.model.Profile
import com.example.camellando.data.repository.AuthRepository
import com.example.camellando.data.repository.ContractReviewRepository
import com.example.camellando.data.repository.ProfileRepository
import com.example.camellando.data.repository.ServiceContractRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class ClientContractItem(
    val id: String,
    val providerId: String,
    val providerName: String,
    val providerProfession: String,
    val statusLabel: String,
    val priceLabel: String,
    val rating: Int?,
    val reviewText: String?,
    val dateLabel: String
)

data class ClientProfileUiState(
    val isLoading: Boolean = true,
    val isOwnProfile: Boolean = true,
    val profile: Profile? = null,
    val contracts: List<ClientContractItem> = emptyList(),
    val errorMessage: String? = null
)

@HiltViewModel
class ClientProfileViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
    private val serviceContractRepository: ServiceContractRepository,
    private val contractReviewRepository: ContractReviewRepository
) : ViewModel() {
    private val requestedUserId: String? =
        savedStateHandle.get<String>("userId")?.takeIf { it.isNotBlank() }
    private val _uiState = MutableStateFlow(ClientProfileUiState())
    val uiState = _uiState.asStateFlow()

    init {
        loadProfile()
    }

    private fun loadProfile() {
        viewModelScope.launch {
            val currentUserId = authRepository.getCurrentUserId().getOrNull()
            val targetUserId = requestedUserId ?: currentUserId
            if (targetUserId == null) {
                _uiState.update {
                    it.copy(isLoading = false, isOwnProfile = false, errorMessage = "Inicia sesión para ver tu perfil.")
                }
                return@launch
            }
            val isOwnProfile = targetUserId == currentUserId

            val profileRes = withContext(Dispatchers.IO) { profileRepository.getProfile(targetUserId) }
            profileRes
                .onSuccess { profile ->
                    val contracts = withContext(Dispatchers.IO) {
                        val rawContracts = serviceContractRepository.getContractsForUser(targetUserId)
                            .getOrDefault(emptyList())
                            .sortedByDescending { it.createdAt }
                        val providerIds = rawContracts.map { it.providerId }.distinct()
                        val profilesById = profileRepository.getProfilesByIds(providerIds)
                            .getOrDefault(emptyList())
                            .associateBy { it.id }

                        coroutineScope {
                            rawContracts.map { contract ->
                                async {
                                    val providerProfile = profilesById[contract.providerId]
                                        ?: profileRepository.getProfile(contract.providerId).getOrNull()
                                    val reviews = contractReviewRepository.getReviewsForContract(contract.id)
                                        .getOrDefault(emptyList())
                                    val myReview = reviews.firstOrNull { it.reviewerId == targetUserId } ?: reviews.firstOrNull()
                                    ClientContractItem(
                                        id = contract.id,
                                        providerId = contract.providerId,
                                        providerName = providerProfile?.displayName?.ifBlank { null } ?: "Proveedor",
                                        providerProfession = providerProfile?.occupation?.ifBlank { null }
                                            ?: providerProfile?.bio?.ifBlank { null }
                                            ?: "Servicio profesional",
                                        statusLabel = when (contract.status.name) {
                                            "COMPLETED" -> "Finalizado"
                                            "IN_PROGRESS" -> "En progreso"
                                            "CANCELLED" -> "Cancelado"
                                            else -> "Activo"
                                        },
                                        priceLabel = "$${contract.agreedPriceCents / 100}",
                                        rating = myReview?.rating,
                                        reviewText = myReview?.review,
                                        dateLabel = contract.createdAt.take(10)
                                    )
                                }
                            }.awaitAll()
                        }
                    }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isOwnProfile = isOwnProfile,
                            profile = profile,
                            contracts = contracts
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isOwnProfile = isOwnProfile,
                            errorMessage = error.localizedMessage ?: "No se pudo cargar tu perfil."
                        )
                    }
                }
        }
    }
}

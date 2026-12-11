package com.example.camellando.ui.profile

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.camellando.data.local.AccountProfileLocalDataSource
import com.example.camellando.data.model.Profile
import com.example.camellando.data.model.ServiceContractStatus
import com.example.camellando.data.repository.AuthRepository
import com.example.camellando.data.repository.ContractReviewRepository
import com.example.camellando.data.repository.OfferRepository
import com.example.camellando.data.repository.ProfileRepository
import com.example.camellando.data.repository.ServiceContractRepository
import com.example.camellando.data.repository.ServicePostRepository
import com.example.camellando.data.repository.StorageRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class ClientProfileUiState(
    val isLoading: Boolean = true,
    val isOwnProfile: Boolean = true,
    val profile: Profile? = null,
    val avatarUrl: String? = null,
    val accountEmail: String? = null,
    val showLocationOnProfile: Boolean = true,
    val contracts: List<ContractHistoryItem> = emptyList(),
    val reviews: List<ProviderReviewItem> = emptyList(),
    val averageRating: Double? = null,
    val selectedContract: ContractHistoryItem? = null,
    val isUpdatingContract: Boolean = false,
    val contractActionError: String? = null,
    val errorMessage: String? = null
)

@HiltViewModel
class ClientProfileViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
    private val serviceContractRepository: ServiceContractRepository,
    private val servicePostRepository: ServicePostRepository,
    private val offerRepository: OfferRepository,
    private val contractReviewRepository: ContractReviewRepository,
    private val storageRepository: StorageRepository,
    private val accountProfileLocalDataSource: AccountProfileLocalDataSource
) : ViewModel() {
    private val requestedUserId: String? =
        savedStateHandle.get<String>("userId")?.takeIf { it.isNotBlank() }
    private val _uiState = MutableStateFlow(ClientProfileUiState())
    val uiState = _uiState.asStateFlow()

    private var observedUserId: String? = null
    private var privacyJob: Job? = null

    init {
        loadProfile()
        observeProfileUpdates()
    }

    fun refresh() {
        if (_uiState.value.isLoading) return
        loadProfile()
    }

    private fun observeProfileUpdates() {
        viewModelScope.launch {
            profileRepository.profileUpdates.collect { updated ->
                val activeTarget = observedUserId ?: _uiState.value.profile?.id
                if (activeTarget != null && updated.id == activeTarget) {
                    _uiState.update {
                        it.copy(
                            profile = updated,
                            avatarUrl = resolveAvatarUrl(updated.avatarPath)
                        )
                    }
                }
            }
        }
    }

    private fun observePrivacyForUser(userId: String) {
        if (observedUserId == userId && privacyJob?.isActive == true) return
        observedUserId = userId
        privacyJob?.cancel()
        privacyJob = viewModelScope.launch {
            accountProfileLocalDataSource.observePrivacyPreferences(userId).collect { prefs ->
                _uiState.update { it.copy(showLocationOnProfile = prefs.showLocationOnProfile) }
            }
        }
    }

    private fun resolveAvatarUrl(avatarPath: String?): String? =
        avatarPath?.takeIf { it.isNotBlank() }?.let { storageRepository.getPublicImageUrl(it) }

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
            observePrivacyForUser(targetUserId)

            val accountEmail = if (isOwnProfile) {
                authRepository.getCurrentUserEmail()
                    ?: accountProfileLocalDataSource.getAccountEmail(targetUserId)
            } else {
                null
            }

            val profileRes = withContext(Dispatchers.IO) { profileRepository.getProfile(targetUserId) }
            profileRes
                .onSuccess { profile ->
                    val (contracts, reviews) = withContext(Dispatchers.IO) {
                        coroutineScope {
                            val contractsDeferred = async {
                                loadContractHistoryItems(
                                    targetUserId = targetUserId,
                                    serviceContractRepository = serviceContractRepository,
                                    profileRepository = profileRepository,
                                    servicePostRepository = servicePostRepository,
                                    offerRepository = offerRepository,
                                    contractReviewRepository = contractReviewRepository,
                                    storageRepository = storageRepository
                                )
                            }
                            val reviewsDeferred = async {
                                contractReviewRepository.getReviewsForUser(targetUserId)
                                    .getOrDefault(emptyList())
                                    .sortedByDescending { it.createdAt }
                                    .map { review ->
                                        val reviewer = profileRepository.getProfile(review.reviewerId).getOrNull()
                                        ProviderReviewItem(
                                            id = review.id,
                                            reviewerName = reviewer?.displayName?.ifBlank { null } ?: "Usuario",
                                            rating = review.rating,
                                            comment = review.review.orEmpty()
                                        )
                                    }
                            }
                            contractsDeferred.await() to reviewsDeferred.await()
                        }
                    }
                    _uiState.update { state ->
                        val updatedSelected = state.selectedContract?.let { sel ->
                            contracts.find { it.id == sel.id }
                        }
                        state.copy(
                            isLoading = false,
                            isOwnProfile = isOwnProfile,
                            profile = profile,
                            avatarUrl = resolveAvatarUrl(profile.avatarPath),
                            accountEmail = accountEmail,
                            contracts = contracts,
                            reviews = reviews,
                            averageRating = reviews.takeIf { it.isNotEmpty() }
                                ?.map { it.rating }
                                ?.average(),
                            selectedContract = updatedSelected,
                            errorMessage = null
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isOwnProfile = isOwnProfile,
                            accountEmail = accountEmail,
                            errorMessage = error.localizedMessage ?: "No se pudo cargar tu perfil."
                        )
                    }
                }
        }
    }

    fun selectContract(contract: ContractHistoryItem) {
        _uiState.update { it.copy(selectedContract = contract, contractActionError = null) }
    }

    fun dismissContractDetail() {
        if (_uiState.value.isUpdatingContract) return
        _uiState.update { it.copy(selectedContract = null, contractActionError = null) }
    }

    fun finalizeContract(rating: Int?, reviewText: String?) {
        if (rating == null || rating !in 1..5) {
            _uiState.update { it.copy(contractActionError = "Selecciona una valoración de 1 a 5 estrellas para continuar.") }
            return
        }
        updateSelectedContractStatus(ServiceContractStatus.COMPLETED, rating, reviewText)
    }

    fun cancelContract() {
        updateSelectedContractStatus(ServiceContractStatus.CANCELLED, null, null)
    }

    private fun updateSelectedContractStatus(
        newStatus: ServiceContractStatus,
        rating: Int?,
        reviewText: String?
    ) {
        val state = _uiState.value
        val contract = state.selectedContract ?: return
        val currentProfile = state.profile ?: return
        if (!state.isOwnProfile || !contract.isCurrentUserClient || state.isUpdatingContract) return

        _uiState.update { it.copy(isUpdatingContract = true, contractActionError = null) }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                updateContractHistoryStatus(
                    contract = contract,
                    currentUserId = currentProfile.id,
                    newStatus = newStatus,
                    rating = rating,
                    reviewText = reviewText,
                    serviceContractRepository = serviceContractRepository
                )
            }
            res
                .onSuccess { updatedContract ->
                    _uiState.update { current ->
                        current.copy(
                            isUpdatingContract = false,
                            contracts = current.contracts.map {
                                if (it.id == updatedContract.id) updatedContract else it
                            },
                            selectedContract = updatedContract,
                            contractActionError = null
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isUpdatingContract = false,
                            contractActionError = error.localizedMessage
                                ?: "No se pudo actualizar la contratación."
                        )
                    }
                }
        }
    }
}

package com.example.camellando.ui.profile

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.camellando.data.local.AccountProfileLocalDataSource
import com.example.camellando.data.model.Profile
import com.example.camellando.data.repository.AuthRepository
import com.example.camellando.data.repository.ContractReviewRepository
import com.example.camellando.data.repository.NotificationRepository
import com.example.camellando.data.repository.OfferRepository
import com.example.camellando.data.repository.PortfolioRepository
import com.example.camellando.data.repository.ProfileRepository
import com.example.camellando.data.repository.ServiceContractRepository
import com.example.camellando.data.repository.ServicePostRepository
import com.example.camellando.data.repository.StorageRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject

data class ProviderReviewItem(
    val id: String,
    val reviewerName: String,
    val rating: Int,
    val comment: String,
    val contractId: String? = null,
    val createdAt: String = ""
)

data class ProviderPostItem(
    val id: String,
    val title: String,
    val description: String,
    val category: String,
    val priceLabel: String,
    val imageUrl: String?,
    val imageUrls: List<String> = emptyList(),
    val createdAt: String
)

data class ProviderPortfolioItem(
    val id: String,
    val title: String,
    val description: String,
    val imageUrls: List<String>
)

data class ProviderCvUiState(
    val isLoading: Boolean = true,
    val isUploading: Boolean = false,
    val isOwnProfile: Boolean = true,
    val canManageCv: Boolean = false,
    val hasCv: Boolean = false,
    val profile: Profile? = null,
    val avatarUrl: String? = null,
    val showLocationOnProfile: Boolean = true,
    val reviews: List<ProviderReviewItem> = emptyList(),
    val averageRating: Double? = null,
    val contracts: List<ContractHistoryItem> = emptyList(),
    val selectedContract: ContractHistoryItem? = null,
    val isUpdatingContract: Boolean = false,
    val contractActionError: String? = null,
    val posts: List<ProviderPostItem> = emptyList(),
    val portfolioItems: List<ProviderPortfolioItem> = emptyList(),
    val portfolioErrorMessage: String? = null,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val cvUrl: String? = null
)

@HiltViewModel
class ProviderCvViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
    private val storageRepository: StorageRepository,
    private val servicePostRepository: ServicePostRepository,
    private val portfolioRepository: PortfolioRepository,
    private val contractReviewRepository: ContractReviewRepository,
    private val notificationRepository: NotificationRepository,
    private val serviceContractRepository: ServiceContractRepository,
    private val servicePostOfferRepository: OfferRepository,
    private val accountProfileLocalDataSource: AccountProfileLocalDataSource
) : ViewModel() {

    private val requestedUserId: String? =
        savedStateHandle.get<String>("userId")?.takeIf { it.isNotBlank() }
    private val _uiState = MutableStateFlow(ProviderCvUiState())
    val uiState = _uiState.asStateFlow()
    private var currentProfile: Profile? = null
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
                val targetId = observedUserId ?: currentProfile?.id
                if (targetId != null && updated.id == targetId) {
                    currentProfile = updated
                    _uiState.update {
                        it.copy(
                            profile = updated,
                            hasCv = !updated.cvPath.isNullOrBlank(),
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
                    it.copy(
                        isLoading = false,
                        isOwnProfile = false,
                        errorMessage = "Inicia sesión para ver este perfil."
                    )
                }
                return@launch
            }
            val isOwnProfile = targetUserId == currentUserId
            observePrivacyForUser(targetUserId)

            profileRepository.getProfile(targetUserId)
                .onSuccess { profile ->
                    if (profile.role != com.example.camellando.data.model.UserRole.PROVIDER) {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isOwnProfile = isOwnProfile,
                                canManageCv = false,
                                profile = profile,
                                errorMessage = if (isOwnProfile) {
                                    "Esta opción es solo para cuentas de trabajador."
                                } else {
                                    null
                                }
                            )
                        }
                        return@onSuccess
                    }
                    currentProfile = profile
                    val profileContent = withContext(Dispatchers.IO) {
                        coroutineScope {
                            val reviewsDeferred = async {
                                val rawReviews = contractReviewRepository.getReviewsForUser(targetUserId)
                                    .getOrDefault(emptyList())
                                    .sortedByDescending { it.createdAt }
                                rawReviews.map { review ->
                                    async {
                                        val reviewerName = profileRepository.getProfile(review.reviewerId)
                                            .getOrNull()?.displayName?.ifBlank { null } ?: "Cliente"
                                        ProviderReviewItem(
                                            id = review.id,
                                            reviewerName = reviewerName,
                                            rating = review.rating,
                                            comment = review.review ?: "",
                                            contractId = review.contractId,
                                            createdAt = review.createdAt
                                        )
                                    }
                                }.awaitAll()
                            }
                            val postsDeferred = async {
                                val rawPosts = servicePostRepository.getPostsByProvider(targetUserId)
                                    .getOrDefault(emptyList())
                                    .sortedByDescending { it.createdAt }
                                rawPosts.map { post ->
                                    async {
                                        val imageUrls = servicePostRepository.getPostImages(post.id)
                                            .getOrDefault(emptyList())
                                            .sortedBy { it.position }
                                            .map { storageRepository.getPublicImageUrl(it.storagePath) }
                                        val cleanDesc = (post.description ?: "")
                                            .replace(Regex("\n?Cobro:\\s*[^\n]+", RegexOption.IGNORE_CASE), "")
                                            .trim()
                                        val priceLabel = post.priceCents?.takeIf { it > 0 }?.let {
                                            "$${it / 100}"
                                        } ?: "A cotizar"
                                        ProviderPostItem(
                                            id = post.id,
                                            title = post.title ?: post.category,
                                            description = cleanDesc,
                                            category = post.category,
                                            priceLabel = priceLabel,
                                            imageUrl = imageUrls.firstOrNull(),
                                            imageUrls = imageUrls,
                                            createdAt = post.createdAt.take(10)
                                        )
                                    }
                                }.awaitAll()
                            }
                            val portfolioDeferred = async { loadPortfolio(targetUserId) }
                            val contractsDeferred = async {
                                if (isOwnProfile) loadContractHistoryItems(
                                    targetUserId = targetUserId,
                                    serviceContractRepository = serviceContractRepository,
                                    profileRepository = profileRepository,
                                    servicePostRepository = servicePostRepository,
                                    offerRepository = servicePostOfferRepository,
                                    contractReviewRepository = contractReviewRepository,
                                    storageRepository = storageRepository
                                ) else emptyList()
                            }
                            val contractRowsDeferred = async {
                                if (isOwnProfile) {
                                    serviceContractRepository.getContractsForUser(targetUserId)
                                        .getOrDefault(emptyList())
                                } else emptyList()
                            }
                            Triple(
                                reviewsDeferred.await(),
                                postsDeferred.await(),
                                portfolioDeferred.await()
                            ) to (contractsDeferred.await() to contractRowsDeferred.await())
                        }
                    }
                    val tableReviews = profileContent.first.first
                    val posts = profileContent.first.second
                    val portfolioResult = profileContent.first.third
                    val contracts = profileContent.second.first
                    val rawContracts = profileContent.second.second
                    val contractReviews = withContext(Dispatchers.IO) {
                        rawContracts.mapNotNull { contract ->
                            val rating = contract.resolutionRating
                            if (rating == null || contract.providerId != targetUserId ||
                                contract.status != com.example.camellando.data.model.ServiceContractStatus.COMPLETED ||
                                rating !in 1..5
                            ) return@mapNotNull null

                            val reviewerName = profileRepository.getProfile(contract.clientId)
                                .getOrNull()?.displayName?.ifBlank { null } ?: "Cliente"
                            ProviderReviewItem(
                                id = "contract-${contract.id}",
                                reviewerName = reviewerName,
                                rating = rating,
                                comment = contract.resolutionReview.orEmpty(),
                                contractId = contract.id,
                                createdAt = contract.completedAt ?: contract.resolutionRespondedAt ?: contract.createdAt
                            )
                        }
                    }
                    val reviews = (tableReviews + contractReviews)
                        .distinctBy { it.contractId ?: it.id }
                        .sortedByDescending { it.createdAt }
                    val selectedContract = _uiState.value.selectedContract
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isOwnProfile = isOwnProfile,
                            canManageCv = isOwnProfile,
                            hasCv = !profile.cvPath.isNullOrBlank(),
                            profile = profile,
                            avatarUrl = resolveAvatarUrl(profile.avatarPath),
                            reviews = reviews,
                            averageRating = reviews.takeIf { it.isNotEmpty() }
                                ?.map { it.rating }
                                ?.average(),
                            posts = posts,
                            portfolioItems = portfolioResult.first,
                            portfolioErrorMessage = portfolioResult.second,
                            contracts = contracts,
                            selectedContract = selectedContract?.let { selected ->
                                contracts.find { it.id == selected.id }
                            }
                        )
                    }
                }
                .onFailure {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isOwnProfile = isOwnProfile,
                            errorMessage = if (isOwnProfile) {
                                "No se pudo cargar tu perfil."
                            } else {
                                "No se pudo cargar el perfil del usuario."
                            }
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

    fun respondToContractRequest(accepted: Boolean, reason: String? = null) {
        val state = _uiState.value
        val contract = state.selectedContract ?: return
        val profile = state.profile ?: return
        if (!state.isOwnProfile || contract.isCurrentUserClient || state.isUpdatingContract) return
        if (contract.resolutionRequestStatus != "PENDING" || (!accepted && reason.isNullOrBlank())) return

        _uiState.update { it.copy(isUpdatingContract = true, contractActionError = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                serviceContractRepository.respondToContractResolution(
                    contractId = contract.id,
                    providerId = profile.id,
                    accepted = accepted,
                    responseReason = reason?.trim()?.takeIf { !accepted }
                )
            }
            result.onSuccess {
                withContext(Dispatchers.IO) {
                    notificationRepository.getForUser(profile.id)
                        .getOrDefault(emptyList())
                        .filter { notification ->
                            notification.relatedType.equals("CONTRACT", ignoreCase = true) &&
                                notification.relatedId == contract.id &&
                                notification.type in setOf(
                                    "CONTRACT_COMPLETION_REQUESTED",
                                    "CONTRACT_CANCELLATION_REQUESTED"
                                ) && !notification.isRead
                        }
                        .forEach { notification ->
                            notificationRepository.markAsRead(notification.id, profile.id)
                        }
                }
                loadProfile()
                _uiState.update { it.copy(isUpdatingContract = false, selectedContract = null) }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isUpdatingContract = false,
                        contractActionError = error.localizedMessage ?: "No se pudo responder la solicitud."
                    )
                }
            }
        }
    }

    private suspend fun loadPortfolio(
        providerId: String
    ): Pair<List<ProviderPortfolioItem>, String?> = coroutineScope {
        val portfolio = portfolioRepository.getPortfolioByProvider(providerId).getOrElse {
            return@coroutineScope emptyList<ProviderPortfolioItem>() to
                "No se pudo cargar el portafolio."
        } ?: return@coroutineScope emptyList<ProviderPortfolioItem>() to null

        val items = portfolioRepository.getItems(portfolio.id).getOrElse {
            return@coroutineScope emptyList<ProviderPortfolioItem>() to
                "No se pudo cargar el portafolio."
        }

        val loadedItems = items.sortedBy { it.position }.map { item ->
            async {
                val imageResult = portfolioRepository.getItemImages(item.id)
                val imageUrls = imageResult.getOrNull()
                    ?.sortedBy { it.position }
                    ?.map { storageRepository.getPublicImageUrl(it.storagePath) }
                    .orEmpty()
                ProviderPortfolioItem(
                    id = item.id,
                    title = item.title?.ifBlank { null } ?: "Trabajo realizado",
                    description = item.description.orEmpty(),
                    imageUrls = imageUrls
                ) to imageResult.isFailure
            }
        }.awaitAll()

        val hasImageLoadErrors = loadedItems.any { it.second }
        loadedItems.map { it.first } to if (hasImageLoadErrors) {
            "Algunas imágenes del portafolio no se pudieron cargar."
        } else {
            null
        }
    }

    fun uploadCv(uri: Uri, contentResolver: ContentResolver) {
        if (!_uiState.value.canManageCv || _uiState.value.isUploading) return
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

            val bytesResult = withContext(Dispatchers.IO) {
                runCatching {
                    contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: error("No se pudo leer el archivo seleccionado.")
                }
            }
            val bytes = bytesResult.getOrElse { error ->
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

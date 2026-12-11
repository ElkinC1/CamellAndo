package com.example.camellando.ui.negotiation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.camellando.data.model.ServicePost
import com.example.camellando.data.repository.AuthRepository
import com.example.camellando.data.repository.NotificationRepository
import com.example.camellando.data.repository.OfferRepository
import com.example.camellando.data.repository.ProfileRepository
import com.example.camellando.data.repository.ServicePostRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import javax.inject.Inject
import kotlin.math.roundToLong

data class CreateOfferUiState(
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    val postCategory: String = "Oficio / Servicio",
    val providerName: String = "",
    val isOwnPost: Boolean = false,
    val taskDescription: String = "",
    val budgetText: String = "",
    val errorMessage: String? = null,
    val offerSubmitted: Boolean = false
)

@HiltViewModel
class CreateOfferViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val authRepository: AuthRepository,
    private val servicePostRepository: ServicePostRepository,
    private val profileRepository: ProfileRepository,
    private val offerRepository: OfferRepository,
    private val notificationRepository: NotificationRepository
) : ViewModel() {

    private val postId: String? = savedStateHandle.get<String>("postId")?.takeIf { it.isNotBlank() }
    private val directProviderId: String? = savedStateHandle.get<String>("providerId")?.takeIf { it.isNotBlank() }

    private val _uiState = MutableStateFlow(CreateOfferUiState())
    val uiState: StateFlow<CreateOfferUiState> = _uiState.asStateFlow()

    private var loadedPost: ServicePost? = null
    private var currentUserId: String? = null

    init {
        loadPost()
    }

    fun loadPost() {
        val id = postId
        if (id == null) {
            if (directProviderId != null) loadDirectProvider(directProviderId)
            else _uiState.update { it.copy(isLoading = false, errorMessage = "No se encontró el destinatario de la cotización.") }
            return
        }

        _uiState.update { it.copy(isLoading = true, errorMessage = null, offerSubmitted = false) }
        viewModelScope.launch {
            val uid = authRepository.getCurrentUserId().getOrNull()
            currentUserId = uid
            val postRes = withContext(Dispatchers.IO) { servicePostRepository.getPost(id) }
            postRes
                .onSuccess { post ->
                    loadedPost = post
                    val provider = withContext(Dispatchers.IO) {
                        profileRepository.getProfile(post.providerId).getOrNull()
                    }
                    val suggestedPrice = post.priceCents?.takeIf { it > 0 }?.let { cents ->
                        if (cents % 100L == 0L) (cents / 100L).toString()
                        else String.format(Locale.US, "%.2f", cents / 100.0)
                    }.orEmpty()

                    val isOwn = uid != null && uid == post.providerId
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            postCategory = post.category.ifBlank { "Servicio" },
                            providerName = provider?.displayName.orEmpty(),
                            isOwnPost = isOwn,
                            taskDescription = post.title?.trim().orEmpty(),
                            budgetText = suggestedPrice,
                            errorMessage = if (isOwn) {
                                "No puedes enviar una oferta a tu propia publicación."
                            } else {
                                null
                            }
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.localizedMessage ?: "No se pudo cargar la publicación."
                        )
                    }
                }
        }
    }

    private fun loadDirectProvider(providerId: String) {
        _uiState.update { it.copy(isLoading = true, errorMessage = null, offerSubmitted = false) }
        viewModelScope.launch {
            val uid = authRepository.getCurrentUserId().getOrNull()
            currentUserId = uid
            val profile = withContext(Dispatchers.IO) { profileRepository.getProfile(providerId).getOrNull() }
            if (profile == null) {
                _uiState.update { it.copy(isLoading = false, errorMessage = "No se pudo cargar el perfil del prestador.") }
                return@launch
            }
            val isOwn = uid != null && uid == providerId
            _uiState.update {
                it.copy(
                    isLoading = false,
                    postCategory = "Cotización directa",
                    providerName = profile.displayName,
                    isOwnPost = isOwn,
                    taskDescription = "",
                    budgetText = "",
                    errorMessage = if (isOwn) "No puedes enviarte una cotización a ti mismo." else null
                )
            }
        }
    }

    fun onTaskDescriptionChanged(value: String) {
        _uiState.update { it.copy(taskDescription = value, errorMessage = null) }
    }

    fun onBudgetChanged(value: String) {
        if (value.all { it.isDigit() || it == ',' || it == '.' }) {
            _uiState.update { it.copy(budgetText = value, errorMessage = null) }
        }
    }

    fun submitOffer() {
        val state = _uiState.value
        val post = loadedPost
        val targetProviderId = post?.providerId ?: directProviderId
        val clientId = currentUserId
        if (state.isSubmitting) return

        if (clientId == null) {
            _uiState.update { it.copy(errorMessage = "Inicia sesión para enviar una oferta.") }
            return
        }
        if (targetProviderId == null) {
            _uiState.update { it.copy(errorMessage = "No se encontró el prestador destinatario.") }
            return
        }
        if (clientId == targetProviderId) {
            _uiState.update { it.copy(errorMessage = "No puedes ofertar en tu propia publicación.") }
            return
        }

        val cleanTask = state.taskDescription.trim()
        if (cleanTask.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Escribe el tipo de trabajo que necesitas.") }
            return
        }

        val parsedAmount = state.budgetText.trim().replace(',', '.').toDoubleOrNull()
        if (parsedAmount == null || parsedAmount <= 0.0) {
            _uiState.update { it.copy(errorMessage = "Ingresa un precio válido mayor a $0.") }
            return
        }

        val amountCents = (parsedAmount * 100.0).roundToLong()
        if (amountCents <= 0L) {
            _uiState.update { it.copy(errorMessage = "Ingresa un monto mayor a $0.") }
            return
        }

        _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }

        viewModelScope.launch {
            val offerRes = withContext(Dispatchers.IO) {
                offerRepository.createOffer(
                    postId = post?.id,
                    clientId = clientId,
                    providerId = targetProviderId,
                    amountCents = amountCents,
                    message = cleanTask,
                    parentOfferId = null
                )
            }

            offerRes
                .onSuccess { createdOffer ->
                    withContext(Dispatchers.IO) {
                        val clientName = profileRepository.getProfile(clientId)
                            .getOrNull()?.displayName?.ifBlank { null } ?: "Un cliente"
                        val amountFormatted = String.format(Locale.US, "$%.2f", amountCents / 100.0)
                        runCatching {
                            notificationRepository.createNotification(
                                recipientId = targetProviderId,
                                actorId = clientId,
                                type = "OFFER_RECEIVED",
                                title = "Nueva oferta recibida",
                                body = "$clientName ofertó $amountFormatted por: $cleanTask",
                                relatedType = "OFFER",
                                relatedId = createdOffer.id
                            )
                        }
                    }
                    _uiState.update {
                        it.copy(isSubmitting = false, offerSubmitted = true, errorMessage = null)
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = error.localizedMessage ?: "No se pudo enviar la oferta."
                        )
                    }
                }
        }
    }

    fun onNavigationHandled() {
        _uiState.update { it.copy(offerSubmitted = false) }
    }
}

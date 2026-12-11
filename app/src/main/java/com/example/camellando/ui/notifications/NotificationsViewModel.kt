package com.example.camellando.ui.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.camellando.data.model.AuthSessionState
import com.example.camellando.data.model.Notification
import com.example.camellando.data.model.Offer
import com.example.camellando.data.model.OfferStatus
import com.example.camellando.data.model.ServiceContract
import com.example.camellando.data.repository.ServiceContractRepository
import com.example.camellando.data.repository.AuthRepository
import com.example.camellando.data.repository.NotificationRepository
import com.example.camellando.data.repository.OfferRepository
import com.example.camellando.data.repository.ProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject

data class NotificationItemUi(
    val id: String,
    val type: String,
    val title: String,
    val body: String,
    val relatedType: String?,
    val relatedId: String?,
    val isRead: Boolean,
    val timeLabel: String,
    val createdAt: String,
    val isSynthetic: Boolean = false,
    val isPendingContractRequest: Boolean = false
)

data class NotificationsUiState(
    val isLoading: Boolean = false,
    val notifications: List<NotificationItemUi> = emptyList(),
    val selectedFilter: String = "Todas",
    val errorMessage: String? = null
) {
    val unreadCount: Int
        get() = notifications.count { !it.isRead }

    val filteredNotifications: List<NotificationItemUi>
        get() = when (selectedFilter) {
            "Ofertas" -> notifications.filter {
                it.type.contains("OFFER", ignoreCase = true) ||
                    it.relatedType.equals("OFFER", ignoreCase = true) ||
                    it.relatedType.equals("CONTRACT", ignoreCase = true)
            }
            "Comentarios" -> notifications.filter {
                it.type.contains("COMMENT", ignoreCase = true) ||
                    it.relatedType.equals("POST", ignoreCase = true) ||
                    it.relatedType.equals("COMMENT", ignoreCase = true)
            }
            else -> notifications
        }
}

@HiltViewModel
class NotificationsViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val notificationRepository: NotificationRepository,
    private val offerRepository: OfferRepository,
    private val profileRepository: ProfileRepository,
    private val serviceContractRepository: ServiceContractRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(NotificationsUiState())
    val uiState: StateFlow<NotificationsUiState> = _uiState.asStateFlow()

    private var currentUserId: String? = null
    private var observeJob: Job? = null
    private var cachedRemoteNotifications: List<Notification> = emptyList()
    private var cachedFallbackItems: List<NotificationItemUi> = emptyList()
    private var cachedContracts: List<ServiceContract> = emptyList()
    private var respondingContractId: String? = null
    private val readSyntheticIds = mutableSetOf<String>()

    init {
        observeSession()
    }

    private fun observeSession() {
        viewModelScope.launch {
            authRepository.observeSession().collect { session ->
                when (session) {
                    is AuthSessionState.SignedIn -> {
                        if (currentUserId != session.userId) {
                            currentUserId = session.userId
                            startObservingNotifications(session.userId)
                            refresh()
                        }
                    }
                    AuthSessionState.SignedOut -> {
                        currentUserId = null
                        observeJob?.cancel()
                        cachedRemoteNotifications = emptyList()
                        cachedFallbackItems = emptyList()
                        readSyntheticIds.clear()
                        _uiState.value = NotificationsUiState()
                    }
                    else -> Unit
                }
            }
        }
    }

    private fun startObservingNotifications(userId: String) {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            notificationRepository.observeForUser(userId)
                .catch { /* Se mantiene el polling/carga manual en refresh() */ }
                .collect { remote ->
                    cachedRemoteNotifications = remote
                    rebuildMergedNotifications()
                    viewModelScope.launch(Dispatchers.IO) {
                        val contracts = serviceContractRepository.getContractsForUser(userId).getOrDefault(emptyList())
                        withContext(Dispatchers.Main) {
                            cachedContracts = contracts
                            rebuildMergedNotifications()
                        }
                    }
                }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            val uid = currentUserId ?: authRepository.getCurrentUserId().getOrNull() ?: return@launch
            currentUserId = uid
            _uiState.update { it.copy(isLoading = cachedRemoteNotifications.isEmpty() && cachedFallbackItems.isEmpty(), errorMessage = null) }

            val loadResult = withContext(Dispatchers.IO) {
                coroutineScope {
                    val notifDeferred = async { notificationRepository.getForUser(uid) }
                    val pendingFallbacksDeferred = async { loadPendingOfferFallbacks(uid) }
                    val contractsDeferred = async { serviceContractRepository.getContractsForUser(uid) }
                    Triple(notifDeferred.await(), pendingFallbacksDeferred.await(), contractsDeferred.await())
                }
            }

            val (notifRes, fallbacks, contractsResult) = loadResult
            cachedFallbackItems = fallbacks
            cachedContracts = contractsResult.getOrDefault(emptyList())
            notifRes
                .onSuccess { remote ->
                    cachedRemoteNotifications = remote
                    rebuildMergedNotifications()
                    _uiState.update { it.copy(isLoading = false, errorMessage = null) }
                }
                .onFailure { err ->
                    rebuildMergedNotifications()
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = if (fallbacks.isEmpty()) {
                                err.localizedMessage ?: "No se pudieron cargar las notificaciones."
                            } else {
                                null
                            }
                        )
                    }
                }
        }
    }

    fun onFilterSelected(filter: String) {
        _uiState.update { it.copy(selectedFilter = filter) }
    }

    fun markAsRead(item: NotificationItemUi) {
        val uid = currentUserId ?: return
        if (item.isRead) return

        _uiState.update { state ->
            state.copy(
                notifications = state.notifications.map {
                    if (it.id == item.id) it.copy(isRead = true) else it
                }
            )
        }

        if (item.isSynthetic) {
            readSyntheticIds.add(item.id)
        } else {
            viewModelScope.launch(Dispatchers.IO) {
                notificationRepository.markAsRead(item.id, uid)
            }
        }
    }

    fun markAllAsRead() {
        val uid = currentUserId ?: return
        _uiState.value.notifications.filter { it.isSynthetic }.forEach {
            readSyntheticIds.add(it.id)
        }
        _uiState.update { state ->
            state.copy(notifications = state.notifications.map { it.copy(isRead = true) })
        }
        viewModelScope.launch(Dispatchers.IO) {
            notificationRepository.markAllAsRead(uid)
        }
    }

    fun respondToContractRequest(item: NotificationItemUi, accepted: Boolean, reason: String? = null) {
        val uid = currentUserId ?: return
        val contractId = item.relatedId ?: return
        if (!item.isPendingContractRequest || respondingContractId != null) return
        if (!accepted && reason.isNullOrBlank()) return

        respondingContractId = contractId
        _uiState.update { it.copy(errorMessage = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                serviceContractRepository.respondToContractResolution(
                    contractId = contractId,
                    providerId = uid,
                    accepted = accepted,
                    responseReason = reason
                )
            }
            respondingContractId = null
            if (result.isSuccess) {
                withContext(Dispatchers.IO) {
                    notificationRepository.markAsRead(item.id, uid)
                }
            }
            result.onFailure { error ->
                _uiState.update {
                    it.copy(errorMessage = error.localizedMessage ?: "No se pudo responder la solicitud.")
                }
            }
            refresh()
        }
    }

    private fun rebuildMergedNotifications() {
        val remoteMapped = cachedRemoteNotifications
            .distinctBy { n ->
                // Evita duplicados si un trigger en DB y la app insertaron la misma notificación de oferta
                if (n.relatedType.equals("OFFER", ignoreCase = true) && !n.relatedId.isNullOrBlank()) {
                    "${n.type}|${n.relatedType}|${n.relatedId}"
                } else {
                    n.id
                }
            }
            .map { n ->
                NotificationItemUi(
                    id = n.id,
                    type = n.type,
                    title = n.title,
                    body = n.body,
                    relatedType = n.relatedType,
                    relatedId = n.relatedId,
                    isRead = n.isRead,
                    timeLabel = formatRelativeTime(n.createdAt),
                    createdAt = n.createdAt,
                    isSynthetic = false,
                    isPendingContractRequest = n.relatedType.equals("CONTRACT", ignoreCase = true) &&
                        n.type in setOf("CONTRACT_COMPLETION_REQUESTED", "CONTRACT_CANCELLATION_REQUESTED") &&
                        cachedContracts.any { contract ->
                            contract.id == n.relatedId && contract.resolutionRequestStatus == "PENDING" &&
                                contract.providerId == currentUserId
                        }
                )
            }

        val existingOfferIds = remoteMapped
            .filter { it.relatedType.equals("OFFER", ignoreCase = true) && !it.relatedId.isNullOrBlank() }
            .mapNotNull { it.relatedId }
            .toSet()

        val missingFallbacks = cachedFallbackItems.filter { it.relatedId !in existingOfferIds }
        val merged = (remoteMapped + missingFallbacks).sortedByDescending { it.createdAt }
        _uiState.update { it.copy(notifications = merged) }
    }

    /**
     * Si la tabla notifications tiene RLS restrictivo o aún no hay trigger para ofertas,
     * detecta ofertas pendientes dirigidas al usuario actual directamente desde la tabla offers.
     */
    private suspend fun loadPendingOfferFallbacks(userId: String): List<NotificationItemUi> {
        val asProvider = offerRepository.getOffersByProvider(userId).getOrDefault(emptyList())
        val asClient = offerRepository.getOffersByClient(userId).getOrDefault(emptyList())
        val allUserOffers = (asProvider + asClient).distinctBy { it.id }
        val pendingOffers = allUserOffers.filter { it.status == OfferStatus.PENDING }
        if (pendingOffers.isEmpty()) return emptyList()

        val offersByPost = allUserOffers.groupBy { it.postId }
        val result = mutableListOf<NotificationItemUi>()

        for (offer in pendingOffers) {
            val postOffers = (offersByPost[offer.postId].orEmpty()).associateBy { it.id }
            var depth = 0
            var cursor: Offer? = offer
            val visited = mutableSetOf<String>()
            while (cursor?.parentOfferId != null && cursor.parentOfferId !in visited) {
                visited.add(cursor.id)
                val parent = postOffers[cursor.parentOfferId] ?: break
                depth++
                cursor = parent
            }

            val isFromClient = depth % 2 == 0
            val recipientId = if (isFromClient) offer.providerId else offer.clientId
            val senderId = if (isFromClient) offer.clientId else offer.providerId
            if (recipientId != userId) continue

            val senderName = profileRepository.getProfile(senderId)
                .getOrNull()?.displayName?.ifBlank { null }
                ?: if (isFromClient) "Un cliente" else "El prestador"
            val amount = String.format(Locale.US, "$%.2f", offer.amountCents / 100.0)
            val taskSnippet = offer.message?.lineSequence()?.firstOrNull()?.take(60).orEmpty()

            val type = if (depth == 0) "OFFER_RECEIVED" else "COUNTER_OFFER_RECEIVED"
            val title = if (depth == 0) "Nueva oferta recibida" else "Nueva contraoferta recibida"
            val body = if (depth == 0) {
                "$senderName ofertó $amount${if (taskSnippet.isNotBlank()) " por: $taskSnippet" else ""}"
            } else {
                "$senderName propuso $amount${if (taskSnippet.isNotBlank()) " por: $taskSnippet" else ""}"
            }

            val fallbackId = "offer_fallback_${offer.id}"
            result.add(
                NotificationItemUi(
                    id = fallbackId,
                    type = type,
                    title = title,
                    body = body,
                    relatedType = "OFFER",
                    relatedId = offer.id,
                    isRead = fallbackId in readSyntheticIds,
                    timeLabel = formatRelativeTime(offer.createdAt),
                    createdAt = offer.createdAt,
                    isSynthetic = true
                )
            )
        }
        return result
    }

    private fun formatRelativeTime(isoString: String): String = runCatching {
        val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val date = parser.parse(isoString.substringBefore(".")) ?: return "Reciente"
        val diffMin = (System.currentTimeMillis() - date.time) / (1000 * 60)
        val diffHours = diffMin / 60
        when {
            diffMin < 1 -> "Ahora"
            diffHours < 1 -> "Hace ${diffMin} m"
            diffHours < 24 -> "Hace ${diffHours} h"
            else -> "Hace ${diffHours / 24} d"
        }
    }.getOrDefault("Reciente")
}

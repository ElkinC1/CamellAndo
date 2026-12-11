package com.example.camellando.ui.negotiation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.camellando.data.model.Offer
import com.example.camellando.data.model.OfferStatus
import com.example.camellando.data.model.Profile
import com.example.camellando.data.model.ServiceContractStatus
import com.example.camellando.data.model.ServicePost
import com.example.camellando.data.repository.AuthRepository
import com.example.camellando.data.repository.ContractReviewRepository
import com.example.camellando.data.repository.NotificationRepository
import com.example.camellando.data.repository.OfferRepository
import com.example.camellando.data.repository.ProfileRepository
import com.example.camellando.data.repository.ServiceContractRepository
import com.example.camellando.data.repository.ServicePostRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject
import kotlin.math.roundToLong

enum class NegotiationDialogStep {
    LOADING,
    OFFER_RECEIVED,
    COUNTER_OFFER_RECEIVED,
    AGREEMENT_REACHED,
    INFO_OR_CLOSED
}

data class NegotiationUiState(
    val step: NegotiationDialogStep = NegotiationDialogStep.LOADING,
    val isSubmitting: Boolean = false,
    val showCounterOfferInput: Boolean = false,
    val offerReceivedModel: OfertaDetalleModel? = null,
    val counterOfferReceivedModel: ContraOfertaDetalleModel? = null,
    val agreementModel: AcuerdoDetalleModel? = null,
    val currentAmountLabel: String = "",
    val serviceTitle: String = "",
    val canRespond: Boolean = false,
    val otherPartyId: String? = null,
    val statusInfoMessage: String? = null,
    val errorMessage: String? = null,
    val counterOfferError: String? = null,
    val actionCompletedMessage: String? = null,
    val shouldClose: Boolean = false
)

@HiltViewModel
class NegotiationViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val authRepository: AuthRepository,
    private val offerRepository: OfferRepository,
    private val servicePostRepository: ServicePostRepository,
    private val profileRepository: ProfileRepository,
    private val contractReviewRepository: ContractReviewRepository,
    private val serviceContractRepository: ServiceContractRepository,
    private val notificationRepository: NotificationRepository
) : ViewModel() {

    private val offerId: String? = savedStateHandle.get<String>("offerId")?.takeIf { it.isNotBlank() }

    private val _uiState = MutableStateFlow(NegotiationUiState())
    val uiState: StateFlow<NegotiationUiState> = _uiState.asStateFlow()

    private var activeOffer: Offer? = null
    private var activePost: ServicePost? = null
    private var currentUserId: String? = null
    private var otherPartyId: String? = null
    private var rootTaskTitle: String = "Servicio"

    init {
        loadOffer()
    }

    fun loadOffer() {
        val targetOfferId = offerId
        if (targetOfferId == null) {
            _uiState.update {
                it.copy(
                    step = NegotiationDialogStep.INFO_OR_CLOSED,
                    errorMessage = "No se encontró la oferta seleccionada."
                )
            }
            return
        }

        _uiState.update { it.copy(step = NegotiationDialogStep.LOADING, errorMessage = null) }

        viewModelScope.launch {
            val uid = authRepository.getCurrentUserId().getOrNull()
            currentUserId = uid
            if (uid == null) {
                _uiState.update {
                    it.copy(
                        step = NegotiationDialogStep.INFO_OR_CLOSED,
                        errorMessage = "Inicia sesión para gestionar tus ofertas."
                    )
                }
                return@launch
            }

            val offerRes = withContext(Dispatchers.IO) { offerRepository.getOffer(targetOfferId) }
            val offer = offerRes.getOrNull()
            if (offer == null) {
                _uiState.update {
                    it.copy(
                        step = NegotiationDialogStep.INFO_OR_CLOSED,
                        errorMessage = offerRes.exceptionOrNull()?.localizedMessage
                            ?: "No se pudo cargar la oferta."
                    )
                }
                return@launch
            }
            activeOffer = offer

            val data = withContext(Dispatchers.IO) {
                val post = offer.postId?.let { servicePostRepository.getPost(it).getOrNull() }
                val relatedOffers = offer.postId?.let { offerRepository.getOffersForPost(it).getOrDefault(emptyList()) }
                    ?: (offerRepository.getOffersByClient(offer.clientId).getOrDefault(emptyList()) +
                        offerRepository.getOffersByProvider(offer.providerId).getOrDefault(emptyList()))
                val allPostOffers = (relatedOffers.ifEmpty { listOf(offer) })
                    .filter { it.clientId == offer.clientId && it.providerId == offer.providerId }
                val offersById = allPostOffers.associateBy { it.id }

                var depth = 0
                var cursor: Offer? = offer
                var root: Offer = offer
                val visited = mutableSetOf<String>()
                while (cursor?.parentOfferId != null && cursor.parentOfferId !in visited) {
                    visited.add(cursor.id)
                    val parent = offersById[cursor.parentOfferId] ?: break
                    depth++
                    root = parent
                    cursor = parent
                }

                val parentOffer = offer.parentOfferId?.let { offersById[it] }
                val isFromClient = depth % 2 == 0
                val senderId = if (isFromClient) offer.clientId else offer.providerId
                val recipientId = if (isFromClient) offer.providerId else offer.clientId

                val senderProfile = profileRepository.getProfile(senderId).getOrNull()
                val reviews = contractReviewRepository.getReviewsForUser(senderId)
                    .getOrDefault(emptyList())

                LoadedOfferBundle(
                    post = post,
                    depth = depth,
                    rootOffer = root,
                    parentOffer = parentOffer,
                    isFromClient = isFromClient,
                    senderId = senderId,
                    recipientId = recipientId,
                    senderProfile = senderProfile,
                    avgRating = if (reviews.isNotEmpty()) reviews.map { it.rating }.average() else 0.0,
                    reviewCount = reviews.size
                )
            }

            activePost = data.post
            otherPartyId = if (uid == data.recipientId) data.senderId else data.recipientId

            val taskTitle = data.rootOffer.message?.takeIf { it.isNotBlank() }
                ?: data.post?.title?.takeIf { it.isNotBlank() }
                ?: data.post?.category
                ?: "Servicio solicitado"
            rootTaskTitle = taskTitle

            val noteDescription = when {
                data.depth > 0 && offer.message?.contains("\nNota: ") == true ->
                    offer.message.substringAfter("\nNota: ").trim()
                data.depth > 0 ->
                    data.post?.description?.replace(Regex("\n?Cobro:\\s*[^\n]+", RegexOption.IGNORE_CASE), "")?.trim()
                        ?.takeIf { it.isNotBlank() }
                        ?: "Nueva propuesta económica enviada en la negociación."
                else ->
                    offer.message?.takeIf { it.isNotBlank() }
                        ?: data.post?.description?.replace(Regex("\n?Cobro:\\s*[^\n]+", RegexOption.IGNORE_CASE), "")?.trim()
                        ?: "Solicitud de servicio en CamellAndo."
            }

            val amountFormatted = formatCurrency(offer.amountCents)
            val canRespond = offer.status == OfferStatus.PENDING && uid == data.recipientId
            val timeLabel = formatRelativeTime(offer.createdAt)
            val dateLabel = offer.createdAt.take(16).replace("T", " ")

            if (offer.status == OfferStatus.ACCEPTED) {
                _uiState.update {
                    it.copy(
                        step = NegotiationDialogStep.AGREEMENT_REACHED,
                        currentAmountLabel = amountFormatted,
                        serviceTitle = taskTitle,
                        agreementModel = AcuerdoDetalleModel(
                            id = offer.id,
                            tituloServicio = taskTitle,
                            montoAcordado = amountFormatted,
                            moneda = offer.currency
                        )
                    )
                }
                return@launch
            }

            val statusMsg = when (offer.status) {
                OfferStatus.REJECTED -> "Esta oferta ya fue rechazada."
                OfferStatus.WITHDRAWN -> "Esta oferta fue actualizada por una contraoferta."
                OfferStatus.PENDING -> if (!canRespond) "Esperando respuesta de la otra parte." else null
                OfferStatus.ACCEPTED -> null
            }

            val senderName = data.senderProfile?.displayName?.ifBlank { null }
                ?: if (data.isFromClient) "Cliente" else "Prestador"
            val senderLocation = data.senderProfile?.location?.ifBlank { null } ?: "Ecuador"
            val roundedRating = if (data.reviewCount > 0) {
                ((data.avgRating * 10).roundToLong() / 10.0)
            } else {
                5.0
            }

            if (data.depth == 0) {
                val ofertaDetalle = OfertaDetalleModel(
                    id = offer.id,
                    tiempoTranscurrido = timeLabel,
                    tituloServicio = taskTitle,
                    descripcionServicio = noteDescription,
                    fechaHora = dateLabel,
                    categoria = data.post?.category ?: "Servicio",
                    presupuestoOfrecido = amountFormatted,
                    moneda = offer.currency,
                    cliente = ClienteOfertaModel(
                        id = data.senderId,
                        nombre = senderName,
                        rol = "CLIENTE",
                        calificacion = roundedRating,
                        totalResenas = data.reviewCount,
                        ubicacion = senderLocation,
                        estaEnLinea = true
                    )
                )
                _uiState.update {
                    it.copy(
                        step = NegotiationDialogStep.OFFER_RECEIVED,
                        offerReceivedModel = ofertaDetalle,
                        currentAmountLabel = amountFormatted,
                        serviceTitle = taskTitle,
                        canRespond = canRespond,
                        otherPartyId = otherPartyId,
                        statusInfoMessage = statusMsg
                    )
                }
            } else {
                val previousAmount = data.parentOffer?.let { formatCurrency(it.amountCents) }.orEmpty()
                val senderRoleLabel = if (data.isFromClient) "CLIENTE" else "PRESTADOR DE SERVICIOS"
                val senderProfession = data.senderProfile?.occupation?.ifBlank { null }
                    ?: if (data.isFromClient) "Solicitante" else (data.post?.category ?: "Servicios")
                val contraDetalle = ContraOfertaDetalleModel(
                    id = offer.id,
                    tiempoTranscurrido = timeLabel,
                    tituloServicio = taskTitle,
                    descripcionServicio = noteDescription,
                    fechaHora = dateLabel,
                    categoria = data.post?.category ?: "Servicio",
                    presupuestoOfrecido = amountFormatted,
                    presupuestoOriginal = previousAmount,
                    moneda = offer.currency,
                    prestador = PrestadorContraOfertaModel(
                        id = data.senderId,
                        nombre = senderName,
                        profesion = senderProfession,
                        rol = senderRoleLabel,
                        calificacion = roundedRating.toFloat(),
                        totalResenas = data.reviewCount,
                        ubicacion = senderLocation,
                        estaEnLinea = true
                    )
                )
                _uiState.update {
                    it.copy(
                        step = NegotiationDialogStep.COUNTER_OFFER_RECEIVED,
                        counterOfferReceivedModel = contraDetalle,
                        currentAmountLabel = amountFormatted,
                        serviceTitle = taskTitle,
                        canRespond = canRespond,
                        otherPartyId = otherPartyId,
                        statusInfoMessage = statusMsg
                    )
                }
            }
        }
    }

    fun openCounterOfferInput() {
        if (!_uiState.value.canRespond || _uiState.value.isSubmitting) return
        _uiState.update { it.copy(showCounterOfferInput = true, counterOfferError = null) }
    }

    fun dismissCounterOfferInput() {
        if (_uiState.value.isSubmitting) return
        _uiState.update { it.copy(showCounterOfferInput = false, counterOfferError = null) }
    }

    fun submitCounterOffer(amountText: String, note: String) {
        val offer = activeOffer ?: return
        val uid = currentUserId ?: return
        val recipientId = otherPartyId ?: return
        if (!_uiState.value.canRespond || _uiState.value.isSubmitting) return

        val parsedAmount = amountText.trim().replace(',', '.').toDoubleOrNull()
        if (parsedAmount == null || parsedAmount <= 0.0) {
            _uiState.update { it.copy(counterOfferError = "Ingresa un monto válido mayor a $0.") }
            return
        }
        val amountCents = (parsedAmount * 100.0).roundToLong()
        if (amountCents <= 0L) {
            _uiState.update { it.copy(counterOfferError = "Ingresa un monto mayor a $0.") }
            return
        }

        val cleanNote = note.trim()
        val counterMessage = if (cleanNote.isNotBlank()) {
            "$rootTaskTitle\nNota: $cleanNote"
        } else {
            rootTaskTitle
        }

        _uiState.update { it.copy(isSubmitting = true, counterOfferError = null, errorMessage = null) }

        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val createRes = offerRepository.createOffer(
                    postId = offer.postId,
                    clientId = offer.clientId,
                    providerId = offer.providerId,
                    amountCents = amountCents,
                    message = counterMessage,
                    parentOfferId = offer.id
                )
                if (createRes.isSuccess) {
                    offerRepository.updateOfferStatus(offer.id, OfferStatus.WITHDRAWN)
                }
                createRes
            }

            result
                .onSuccess { newCounterOffer ->
                    withContext(Dispatchers.IO) {
                        val myName = profileRepository.getProfile(uid)
                            .getOrNull()?.displayName?.ifBlank { null } ?: "Un usuario"
                        val amountFormatted = formatCurrency(amountCents)
                        runCatching {
                            notificationRepository.createNotification(
                                recipientId = recipientId,
                                actorId = uid,
                                type = "COUNTER_OFFER_RECEIVED",
                                title = "Nueva contraoferta recibida",
                                body = "$myName propuso $amountFormatted por: $rootTaskTitle",
                                relatedType = "OFFER",
                                relatedId = newCounterOffer.id
                            )
                        }
                    }
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            showCounterOfferInput = false,
                            actionCompletedMessage = "Contraoferta enviada correctamente.",
                            shouldClose = true
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            counterOfferError = err.localizedMessage ?: "No se pudo enviar la contraoferta."
                        )
                    }
                }
        }
    }

    fun acceptCurrentOffer() {
        val offer = activeOffer ?: return
        val uid = currentUserId ?: return
        val recipientId = otherPartyId ?: return
        if (!_uiState.value.canRespond || _uiState.value.isSubmitting) return

        _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }

        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val clientContracts = serviceContractRepository.getContractsForUser(offer.clientId)
                if (clientContracts.isFailure) {
                    return@withContext Result.failure<String>(
                        clientContracts.exceptionOrNull() ?: Exception("No se pudieron verificar tus contratos activos.")
                    )
                }
                if (clientContracts.getOrThrow().count { it.status == ServiceContractStatus.IN_PROGRESS } >= 3) {
                    return@withContext Result.failure<String>(
                        IllegalStateException("Ya tienes 3 contratos activos. Finaliza o cancela uno antes de aceptar otro.")
                    )
                }

                val providerContracts = serviceContractRepository.getContractsForUser(offer.providerId)
                if (providerContracts.isFailure) {
                    return@withContext Result.failure<String>(
                        providerContracts.exceptionOrNull() ?: Exception("No se pudieron verificar los contratos activos del prestador.")
                    )
                }
                if (providerContracts.getOrThrow().count { it.status == ServiceContractStatus.IN_PROGRESS } >= 3) {
                    return@withContext Result.failure<String>(
                        IllegalStateException("Este prestador ya tiene 3 contratos activos y no puede aceptar otro por ahora.")
                    )
                }

                val updateRes = offerRepository.updateOfferStatus(offer.id, OfferStatus.ACCEPTED)
                if (updateRes.isFailure) {
                    return@withContext Result.failure<String>(
                        updateRes.exceptionOrNull() ?: Exception("No se pudo aceptar la oferta.")
                    )
                }
                val contractRes = serviceContractRepository.createContract(
                    clientId = offer.clientId,
                    providerId = offer.providerId,
                    agreedPriceCents = offer.amountCents,
                    servicePostId = offer.postId,
                    acceptedOfferId = offer.id
                )
                if (contractRes.isFailure) {
                    runCatching {
                        offerRepository.updateOfferStatus(offer.id, OfferStatus.PENDING)
                    }
                    return@withContext Result.failure<String>(
                        contractRes.exceptionOrNull() ?: Exception("No se pudo crear la contratación.")
                    )
                }
                val contractId = contractRes.getOrNull()?.id ?: offer.id

                val myName = profileRepository.getProfile(uid)
                    .getOrNull()?.displayName?.ifBlank { null } ?: "Tu contacto"
                val amountFormatted = formatCurrency(offer.amountCents)
                runCatching {
                    notificationRepository.createNotification(
                        recipientId = recipientId,
                        actorId = uid,
                        type = "OFFER_ACCEPTED",
                        title = "¡Acuerdo alcanzado!",
                        body = "$myName aceptó la oferta de $amountFormatted por: $rootTaskTitle",
                        relatedType = "OFFER",
                        relatedId = offer.id
                    )
                }
                Result.success(contractId)
            }

            result
                .onSuccess { contractId ->
                    val amountFormatted = formatCurrency(offer.amountCents)
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            canRespond = false,
                            step = NegotiationDialogStep.AGREEMENT_REACHED,
                            agreementModel = AcuerdoDetalleModel(
                                id = contractId,
                                tituloServicio = rootTaskTitle,
                                montoAcordado = amountFormatted,
                                moneda = offer.currency
                            )
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = err.localizedMessage ?: "No se pudo aceptar la oferta."
                        )
                    }
                }
        }
    }

    fun rejectCurrentOffer() {
        val offer = activeOffer ?: return
        val uid = currentUserId ?: return
        val recipientId = otherPartyId ?: return
        if (!_uiState.value.canRespond || _uiState.value.isSubmitting) return

        _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }

        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                offerRepository.updateOfferStatus(offer.id, OfferStatus.REJECTED)
            }
            res
                .onSuccess {
                    withContext(Dispatchers.IO) {
                        val myName = profileRepository.getProfile(uid)
                            .getOrNull()?.displayName?.ifBlank { null } ?: "Tu contacto"
                        val amountFormatted = formatCurrency(offer.amountCents)
                        runCatching {
                            notificationRepository.createNotification(
                                recipientId = recipientId,
                                actorId = uid,
                                type = "OFFER_REJECTED",
                                title = "Oferta rechazada",
                                body = "$myName rechazó la oferta de $amountFormatted por: $rootTaskTitle",
                                relatedType = "OFFER",
                                relatedId = offer.id
                            )
                        }
                    }
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            actionCompletedMessage = "Oferta rechazada.",
                            shouldClose = true
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = err.localizedMessage ?: "No se pudo rechazar la oferta."
                        )
                    }
                }
        }
    }

    private fun formatCurrency(cents: Long): String =
        String.format(Locale.US, "$%.2f", cents / 100.0)

    private fun formatRelativeTime(isoString: String): String = runCatching {
        val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val date = parser.parse(isoString.substringBefore(".")) ?: return "Reciente"
        val diffMin = (System.currentTimeMillis() - date.time) / (1000 * 60)
        val diffHours = diffMin / 60
        when {
            diffMin < 1 -> "Ahora"
            diffHours < 1 -> "Hace ${diffMin} min"
            diffHours < 24 -> "Hace ${diffHours} h"
            else -> "Hace ${diffHours / 24} d"
        }
    }.getOrDefault("Reciente")

    private data class LoadedOfferBundle(
        val post: ServicePost?,
        val depth: Int,
        val rootOffer: Offer,
        val parentOffer: Offer?,
        val isFromClient: Boolean,
        val senderId: String,
        val recipientId: String,
        val senderProfile: Profile?,
        val avgRating: Double,
        val reviewCount: Int
    )
}

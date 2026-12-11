package com.example.camellando.ui.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.camellando.data.model.ServiceContractStatus
import com.example.camellando.data.repository.ContractReviewRepository
import com.example.camellando.data.repository.OfferRepository
import com.example.camellando.data.repository.ProfileRepository
import com.example.camellando.data.repository.ServiceContractRepository
import com.example.camellando.data.repository.ServicePostRepository
import com.example.camellando.data.repository.StorageRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.util.Locale

private val ContractBlue = Color(0xFF9A6700)
private val ContractGray = Color(0xFF64748B)
private val ContractDark = Color(0xFF1F2937)

data class ContractHistoryItem(
    val id: String,
    val servicePostId: String?,
    val acceptedOfferId: String?,
    val clientId: String,
    val providerId: String,
    val counterpartId: String,
    val counterpartName: String,
    val counterpartRoleLabel: String,
    val counterpartProfession: String,
    val counterpartAvatarUrl: String?,
    val serviceTitle: String,
    val serviceDescription: String,
    val status: ServiceContractStatus,
    val statusLabel: String,
    val priceLabel: String,
    val currency: String,
    val rating: Int?,
    val reviewText: String?,
    val dateLabel: String,
    val completedAtLabel: String?,
    val cancelledAtLabel: String?,
    val isCurrentUserClient: Boolean,
    val resolutionRequestType: String? = null,
    val resolutionRequestStatus: String? = null,
    val resolutionResponseReason: String? = null
)

suspend fun loadContractHistoryItems(
    targetUserId: String,
    serviceContractRepository: ServiceContractRepository,
    profileRepository: ProfileRepository,
    servicePostRepository: ServicePostRepository,
    offerRepository: OfferRepository,
    contractReviewRepository: ContractReviewRepository,
    storageRepository: StorageRepository
): List<ContractHistoryItem> = coroutineScope {
    val rawContracts = serviceContractRepository.getContractsForUser(targetUserId)
        .getOrDefault(emptyList())
        .sortedByDescending { it.createdAt }

    if (rawContracts.isEmpty()) return@coroutineScope emptyList()

    val counterpartIds = rawContracts.map { contract ->
        if (contract.clientId == targetUserId) contract.providerId else contract.clientId
    }.distinct()

    val profilesById = profileRepository.getProfilesByIds(counterpartIds)
        .getOrDefault(emptyList())
        .associateBy { it.id }

    rawContracts.map { contract ->
        async {
            val isCurrentUserClient = contract.clientId == targetUserId
            val counterpartId = if (isCurrentUserClient) contract.providerId else contract.clientId
            val counterpartProfile = profilesById[counterpartId]
                ?: profileRepository.getProfile(counterpartId).getOrNull()

            val post = contract.servicePostId?.let { servicePostRepository.getPost(it).getOrNull() }
            val offer = contract.acceptedOfferId?.let { offerRepository.getOffer(it).getOrNull() }
            val reviews = contractReviewRepository.getReviewsForContract(contract.id)
                .getOrDefault(emptyList())
            val myReview = reviews.firstOrNull { it.reviewerId == targetUserId } ?: reviews.firstOrNull()

            val defaultProfession = if (isCurrentUserClient) {
                counterpartProfile?.occupation?.ifBlank { null }
                    ?: counterpartProfile?.bio?.ifBlank { null }
                    ?: "Servicio profesional"
            } else {
                counterpartProfile?.location?.ifBlank { null } ?: "Cliente"
            }

            val rawOfferMsg = offer?.message.orEmpty()
            val offerFirstLine = rawOfferMsg.lineSequence().firstOrNull()?.trim().orEmpty()
            val offerNote = if (rawOfferMsg.contains("\nNota: ")) {
                rawOfferMsg.substringAfter("\nNota: ").trim()
            } else {
                ""
            }

            val cleanPostDesc = post?.description.orEmpty()
                .replace(Regex("\n?Cobro:\\s*[^\n]+", RegexOption.IGNORE_CASE), "")
                .trim()

            val serviceTitle = post?.title?.takeIf { it.isNotBlank() }
                ?: offerFirstLine.takeIf { it.isNotBlank() }
                ?: post?.category?.takeIf { it.isNotBlank() }
                ?: defaultProfession

            val serviceDescription = cleanPostDesc.ifBlank { offerNote }

            val priceLabel = if (contract.agreedPriceCents % 100L == 0L) {
                "$${contract.agreedPriceCents / 100L}"
            } else {
                String.format(Locale.US, "$%.2f", contract.agreedPriceCents / 100.0)
            }

            val avatarUrl = counterpartProfile?.avatarPath?.takeIf { it.isNotBlank() }?.let {
                storageRepository.getPublicImageUrl(it)
            }

            ContractHistoryItem(
                id = contract.id,
                servicePostId = contract.servicePostId,
                acceptedOfferId = contract.acceptedOfferId,
                clientId = contract.clientId,
                providerId = contract.providerId,
                counterpartId = counterpartId,
                counterpartName = counterpartProfile?.displayName?.ifBlank { null }
                    ?: if (isCurrentUserClient) "Proveedor" else "Cliente",
                counterpartRoleLabel = if (isCurrentUserClient) "PRESTADOR DE SERVICIO" else "CLIENTE",
                counterpartProfession = defaultProfession,
                counterpartAvatarUrl = avatarUrl,
                serviceTitle = serviceTitle,
                serviceDescription = serviceDescription,
                status = contract.status,
                statusLabel = contractStatusLabel(contract.status),
                priceLabel = priceLabel,
                currency = contract.currency,
                rating = if (contract.status == ServiceContractStatus.COMPLETED) {
                    contract.resolutionRating ?: myReview?.rating
                } else {
                    myReview?.rating
                },
                reviewText = if (contract.status == ServiceContractStatus.COMPLETED) {
                    contract.resolutionReview?.takeIf { it.isNotBlank() } ?: myReview?.review
                } else {
                    myReview?.review
                },
                dateLabel = contract.createdAt.take(10),
                completedAtLabel = contract.completedAt?.take(10),
                cancelledAtLabel = contract.cancelledAt?.take(10),
                isCurrentUserClient = isCurrentUserClient,
                resolutionRequestType = contract.resolutionRequestType,
                resolutionRequestStatus = contract.resolutionRequestStatus,
                resolutionResponseReason = contract.resolutionResponseReason
            )
        }
    }.awaitAll()
}

fun contractStatusLabel(status: ServiceContractStatus): String = when (status) {
    ServiceContractStatus.COMPLETED -> "Trabajo finalizado"
    ServiceContractStatus.IN_PROGRESS -> "En progreso"
    ServiceContractStatus.CANCELLED -> "Cancelado"
}

suspend fun updateContractHistoryStatus(
    contract: ContractHistoryItem,
    currentUserId: String,
    newStatus: ServiceContractStatus,
    rating: Int? = null,
    reviewText: String? = null,
    serviceContractRepository: ServiceContractRepository
): Result<ContractHistoryItem> {
    if (!contract.isCurrentUserClient) {
        return Result.failure(IllegalStateException("Solo el contratador puede solicitar este cambio."))
    }
    val requestType = if (newStatus == ServiceContractStatus.COMPLETED) "COMPLETION" else "CANCELLATION"
    val requestRes = serviceContractRepository.requestContractResolution(
        contractId = contract.id,
        clientId = currentUserId,
        requestType = requestType,
        rating = rating?.takeIf { newStatus == ServiceContractStatus.COMPLETED && it in 1..5 },
        review = reviewText?.takeIf { newStatus == ServiceContractStatus.COMPLETED }
    )
    if (requestRes.isFailure) {
        return Result.failure(requestRes.exceptionOrNull() ?: Exception("No se pudo enviar la solicitud."))
    }

    return Result.success(
        contract.copy(
            statusLabel = contractStatusLabel(contract.status),
            resolutionRequestType = requestType,
            resolutionRequestStatus = "PENDING",
            resolutionResponseReason = null
        )
    )
}

@Composable
private fun contractStatusColors(status: ServiceContractStatus): Pair<Color, Color> = when (status) {
    ServiceContractStatus.COMPLETED -> Color(0xFFE9FBF3) to Color(0xFF16805D)
    ServiceContractStatus.IN_PROGRESS -> Color(0xFFFFF4D6) to Color(0xFF805500)
    ServiceContractStatus.CANCELLED -> Color(0xFFFEF2F2) to Color(0xFFDC2626)
}

@Composable
fun ContractHistorySection(
    contracts: List<ContractHistoryItem>,
    emptyMessage: String = "Aún no tienes contrataciones registradas.",
    horizontalPaddingDp: Int = 16,
    onContractClick: (ContractHistoryItem) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(
                    start = 20.dp,
                    end = 20.dp,
                    top = 20.dp,
                    bottom = 12.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .width(5.dp)
                    .height(18.dp)
                    .background(
                        ContractBlue,
                        RoundedCornerShape(4.dp)
                    )
            )

            Spacer(Modifier.width(8.dp))

            Text(
                "Historial de Contrataciones",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = ContractDark
            )

            Spacer(Modifier.weight(1f))

            Surface(
                color = Color(0xFFFFF4D6),
                shape = RoundedCornerShape(15.dp)
            ) {
                Text(
                    "${contracts.size} Servicios",
                    modifier = Modifier.padding(
                        horizontal = 10.dp,
                        vertical = 5.dp
                    ),
                    fontSize = 11.sp,
                    color = ContractBlue
                )
            }
        }

        if (contracts.isEmpty()) {
            Surface(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPaddingDp.dp)
                    .padding(bottom = 24.dp),
                color = Color.White,
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 1.dp
            ) {
                Text(
                    text = emptyMessage,
                    modifier = Modifier.padding(20.dp),
                    fontSize = 13.sp,
                    color = ContractGray
                )
            }
        } else {
            contracts.forEach { contract ->
                ContractHistoryCard(
                    contract = contract,
                    horizontalPaddingDp = horizontalPaddingDp,
                    onClick = { onContractClick(contract) }
                )
            }
        }
    }
}

@Composable
private fun ContractHistoryCard(
    contract: ContractHistoryItem,
    horizontalPaddingDp: Int,
    onClick: () -> Unit
) {
    val initials = contract.counterpartName
        .split(" ")
        .take(2)
        .mapNotNull { it.firstOrNull()?.uppercase() }
        .joinToString("")
        .ifBlank { "P" }
    val (statusBg, statusFg) = contractStatusColors(contract.status)

    Surface(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPaddingDp.dp)
            .padding(bottom = 16.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        color = Color.White,
        shape = RoundedCornerShape(20.dp),
        shadowElevation = 1.dp
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFF1F5F9), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (!contract.counterpartAvatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = contract.counterpartAvatarUrl,
                            contentDescription = "Foto de perfil de ${contract.counterpartName}",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Text(
                            initials,
                            color = ContractBlue,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))

                Column(Modifier.weight(1f)) {
                    Text(
                        contract.counterpartRoleLabel,
                        fontSize = 11.sp,
                        color = ContractGray,
                        letterSpacing = 1.sp
                    )

                    Text(
                        contract.counterpartName,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = ContractDark
                    )

                    Text(
                        contract.counterpartProfession,
                        fontSize = 11.sp,
                        color = ContractGray
                    )
                }

                Surface(
                    color = statusBg,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        contract.statusLabel,
                        modifier = Modifier.padding(
                            horizontal = 10.dp,
                            vertical = 8.dp
                        ),
                        color = statusFg,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

            }

            val resolutionMessage = when (contract.resolutionRequestStatus) {
                "PENDING" -> if (contract.isCurrentUserClient) {
                    "Tu solicitud de ${if (contract.resolutionRequestType == "COMPLETION") "finalización" else "cancelación"} está pendiente de respuesta del prestador."
                } else {
                    "El cliente solicita ${if (contract.resolutionRequestType == "COMPLETION") "finalizar" else "cancelar"} el contrato. Revisa el detalle para responder."
                }
                "DECLINED" -> contract.resolutionResponseReason?.takeIf { it.isNotBlank() }?.let { reason ->
                    if (contract.isCurrentUserClient) {
                        "El prestador declinó la solicitud: $reason"
                    } else {
                        "Declinaste la solicitud: $reason"
                    }
                }
                else -> null
            }
            resolutionMessage?.let { message ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = if (contract.resolutionRequestStatus == "PENDING") {
                        Color(0xFFFFF8E1)
                    } else {
                        Color(0xFFFEF2F2)
                    },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = message,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        color = if (contract.resolutionRequestStatus == "PENDING") {
                            Color(0xFF805500)
                        } else {
                            Color(0xFFB91C1C)
                        },
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
            }

            HorizontalDivider(
                Modifier.padding(vertical = 14.dp),
                color = Color(0xFFF1F5F9)
            )

            if (contract.serviceTitle.isNotBlank()) {
                Text(
                    contract.serviceTitle,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ContractDark
                )
                Spacer(Modifier.height(4.dp))
            }

            Text(
                "MONTO ACORDADO: ${contract.priceLabel}",
                fontSize = 12.sp,
                color = ContractGray,
                letterSpacing = 0.5.sp
            )

            if (contract.rating != null || !contract.reviewText.isNullOrBlank()) {
                Spacer(Modifier.height(12.dp))

                Surface(
                    color = Color(0xFFF8FAFC),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "PUNTUACIÓN DEL TRABAJO:",
                                fontSize = 12.sp,
                                color = ContractGray,
                                letterSpacing = .5.sp,
                                modifier = Modifier.weight(1f)
                            )

                            if (contract.rating != null) {
                                Text(
                                    "★ ${contract.rating}/5",
                                    fontSize = 11.sp,
                                    color = Color(0xFFF4B51C),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (!contract.reviewText.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))

                            Text(
                                "\"${contract.reviewText}\"",
                                fontSize = 12.sp,
                                color = ContractGray,
                                lineHeight = 18.sp
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Fecha: ${contract.dateLabel}",
                    fontSize = 12.sp,
                    color = ContractGray,
                    modifier = Modifier.weight(1f)
                )

                TextButton(
                    onClick = onClick,
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text(
                        "Ver detalle ›",
                        color = ContractBlue,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

private enum class ContractConfirmStep {
    DETAILS,
    CONFIRM_FINALIZE,
    CONFIRM_CANCEL
}

@Composable
fun ContractDetailDialog(
    contract: ContractHistoryItem,
    isOwnProfile: Boolean,
    isUpdating: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onFinalize: (rating: Int?, review: String?) -> Unit,
    onCancel: () -> Unit,
    onRespondToRequest: (accepted: Boolean, reason: String?) -> Unit = { _, _ -> },
    onViewCounterpartProfile: (String) -> Unit
) {
    var step by remember(contract.id, contract.status) { mutableStateOf(ContractConfirmStep.DETAILS) }
    var selectedRating by remember(contract.id) { mutableIntStateOf(0) }
    var reviewComment by remember(contract.id) { mutableStateOf("") }
    var declineReason by remember(contract.id) { mutableStateOf("") }
    val (statusBg, statusFg) = contractStatusColors(contract.status)
    val initials = contract.counterpartName
        .split(" ")
        .take(2)
        .mapNotNull { it.firstOrNull()?.uppercase() }
        .joinToString("")
        .ifBlank { "U" }

    Dialog(
        onDismissRequest = { if (!isUpdating) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(24.dp),
            color = Color.White,
            shadowElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Detalle de Contratación",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = ContractDark
                    )
                    IconButton(
                        onClick = onDismiss,
                        enabled = !isUpdating,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar",
                            tint = ContractGray
                        )
                    }
                }

                Surface(
                    color = statusBg,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "Estado: ${contract.statusLabel}",
                        color = statusFg,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                // Información del servicio
                Surface(
                    color = Color(0xFFF8FAFC),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "SERVICIO ACORDADO",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = ContractGray,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = contract.serviceTitle,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = ContractDark
                        )
                        if (contract.serviceDescription.isNotBlank()) {
                            Text(
                                text = contract.serviceDescription,
                                fontSize = 13.sp,
                                color = ContractGray,
                                lineHeight = 18.sp
                            )
                        }
                    }
                }

                // Contraparte
                Surface(
                    color = Color(0xFFF8FAFC),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFE2E8F0)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!contract.counterpartAvatarUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = contract.counterpartAvatarUrl,
                                    contentDescription = "Foto de ${contract.counterpartName}",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Text(
                                    text = initials,
                                    color = ContractBlue,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                        }

                        Spacer(Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = contract.counterpartRoleLabel,
                                fontSize = 10.sp,
                                color = ContractGray,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = contract.counterpartName,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = ContractDark
                            )
                            Text(
                                text = contract.counterpartProfession,
                                fontSize = 12.sp,
                                color = ContractGray
                            )
                        }

                        if (contract.counterpartId.isNotBlank()) {
                            TextButton(
                                onClick = { onViewCounterpartProfile(contract.counterpartId) },
                                enabled = !isUpdating
                            ) {
                                Text(
                                    text = "Ver perfil",
                                    color = ContractBlue,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                // Monto y fechas
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ContractDetailRow("Monto acordado", "${contract.priceLabel} ${contract.currency}")
                    ContractDetailRow("Fecha de contratación", contract.dateLabel)
                    contract.completedAtLabel?.let {
                        ContractDetailRow("Finalizado el", it)
                    }
                    contract.cancelledAtLabel?.let {
                        ContractDetailRow("Cancelado el", it)
                    }
                }

                if (contract.rating != null || !contract.reviewText.isNullOrBlank()) {
                    Surface(
                        color = Color(0xFFFFFBEB),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "RESEÑA REGISTRADA",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF92400E),
                                    modifier = Modifier.weight(1f)
                                )
                                contract.rating?.let { r ->
                                    Text(
                                        text = "★ $r.0 / 5",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFD97706)
                                    )
                                }
                            }
                            contract.reviewText?.takeIf { it.isNotBlank() }?.let { comment ->
                                Text(
                                    text = "\"$comment\"",
                                    fontSize = 13.sp,
                                    color = Color(0xFF78350F)
                                )
                            }
                        }
                    }
                }

                if (errorMessage != null) {
                    Surface(
                        color = Color(0xFFFEE2E2),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage,
                            color = Color(0xFFB91C1C),
                            fontSize = 12.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (isOwnProfile && contract.isCurrentUserClient &&
                    contract.status == ServiceContractStatus.IN_PROGRESS &&
                    contract.resolutionRequestStatus != "PENDING"
                ) {
                    HorizontalDivider(color = Color(0xFFF1F5F9))

                    when (step) {
                        ContractConfirmStep.DETAILS -> {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = { step = ContractConfirmStep.CONFIRM_FINALIZE },
                                    enabled = !isUpdating,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF16A34A),
                                        contentColor = Color.White
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "Solicitar finalización",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                }

                                OutlinedButton(
                                    onClick = { step = ContractConfirmStep.CONFIRM_CANCEL },
                                    enabled = !isUpdating,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, Color(0xFFDC2626)),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = Color(0xFFDC2626)
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Cancel,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "Cancelar contratación",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                }
                            }
                        }

                        ContractConfirmStep.CONFIRM_FINALIZE -> {
                            Surface(
                                color = Color(0xFFF0FDF4),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "¿Quieres solicitar al prestador confirmar que el trabajo finalizó?",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF166534)
                                    )

                                    if (contract.isCurrentUserClient) {
                                        Text(
                                            text = "Tu valoración del servicio es obligatoria.",
                                            fontSize = 12.sp,
                                            color = ContractGray
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            for (star in 1..5) {
                                                IconButton(
                                                    onClick = { selectedRating = star },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = if (star <= selectedRating) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                                        contentDescription = "$star estrellas",
                                                        tint = Color(0xFFF59E0B)
                                                    )
                                                }
                                            }
                                        }
                                        OutlinedTextField(
                                            value = reviewComment,
                                            onValueChange = { reviewComment = it },
                                            label = { Text("Reseña (opcional)") },
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(10.dp),
                                            maxLines = 3
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { step = ContractConfirmStep.DETAILS },
                                            enabled = !isUpdating,
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text("Volver")
                                        }
                                        Button(
                                            onClick = {
                                                val ratingArg = selectedRating.takeIf {
                                                    contract.isCurrentUserClient && it in 1..5
                                                }
                                                val reviewArg = if (contract.isCurrentUserClient) {
                                                    reviewComment.trim().ifBlank { null }
                                                } else null
                                                onFinalize(ratingArg, reviewArg)
                                            },
                                            enabled = !isUpdating && (!contract.isCurrentUserClient || selectedRating in 1..5),
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A))
                                        ) {
                                            if (isUpdating) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    color = Color.White,
                                                    strokeWidth = 2.dp
                                                )
                                            } else {
                                                Text("Enviar solicitud", color = Color.White, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        ContractConfirmStep.CONFIRM_CANCEL -> {
                            Surface(
                                color = Color(0xFFFEF2F2),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "¿Quieres solicitar la cancelación de esta contratación?",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF991B1B)
                                    )
                                    Text(
                                        text = "El prestador recibirá la solicitud y podrá aceptarla o declinarla indicando el motivo.",
                                        fontSize = 12.sp,
                                        color = Color(0xFFB91C1C)
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { step = ContractConfirmStep.DETAILS },
                                            enabled = !isUpdating,
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text("Volver")
                                        }
                                        Button(
                                            onClick = onCancel,
                                            enabled = !isUpdating,
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                                        ) {
                                            if (isUpdating) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    color = Color.White,
                                                    strokeWidth = 2.dp
                                                )
                                            } else {
                                                Text("Enviar solicitud", color = Color.White, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (isOwnProfile && !contract.isCurrentUserClient &&
                    contract.status == ServiceContractStatus.IN_PROGRESS &&
                    contract.resolutionRequestStatus == "PENDING"
                ) {
                    HorizontalDivider(color = Color(0xFFF1F5F9))
                    Surface(
                        color = Color(0xFFFFFBEB),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "El cliente solicita ${if (contract.resolutionRequestType == "COMPLETION") "finalizar" else "cancelar"} el contrato.",
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF92400E),
                                fontSize = 14.sp
                            )
                            OutlinedTextField(
                                value = declineReason,
                                onValueChange = { declineReason = it },
                                label = { Text("Motivo si declinas") },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !isUpdating,
                                maxLines = 3
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onRespondToRequest(false, declineReason.trim()) },
                                    enabled = !isUpdating && declineReason.isNotBlank(),
                                    modifier = Modifier.weight(1f)
                                ) { Text("Declinar") }
                                Button(
                                    onClick = { onRespondToRequest(true, null) },
                                    enabled = !isUpdating,
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A))
                                ) { Text("Aceptar", color = Color.White) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContractDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            color = ContractGray
        )
        Text(
            text = value,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = ContractDark
        )
    }
}

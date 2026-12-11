package com.example.camellando.ui.negotiation

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun NegotiationFlowScreen(
    onClose: () -> Unit,
    onViewAgreementDetails: () -> Unit,
    onOpenChat: (String) -> Unit = {},
    viewModel: NegotiationViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(state.shouldClose, state.actionCompletedMessage) {
        if (state.shouldClose) {
            state.actionCompletedMessage?.let { msg ->
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
            onClose()
        }
    }

    when (state.step) {
        NegotiationDialogStep.LOADING -> {
            Dialog(
                onDismissRequest = onClose,
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = Color(0xFF9A6700))
                            Text("Cargando oferta...", fontSize = 14.sp, color = Color(0xFF475569))
                        }
                    }
                }
            }
        }

        NegotiationDialogStep.OFFER_RECEIVED -> {
            val oferta = state.offerReceivedModel ?: OfertaDetalleModel()
            OfferReceivedDialog(
                oferta = oferta,
                canRespond = state.canRespond,
                isProcessing = state.isSubmitting,
                statusMessage = state.statusInfoMessage,
                errorMessage = state.errorMessage,
                onOpenChat = { state.otherPartyId?.let(onOpenChat) },
                onDismiss = onClose,
                onAceptarOferta = viewModel::acceptCurrentOffer,
                onContraoferta = viewModel::openCounterOfferInput,
                onRechazarOferta = viewModel::rejectCurrentOffer
            )
        }

        NegotiationDialogStep.COUNTER_OFFER_RECEIVED -> {
            val contra = state.counterOfferReceivedModel ?: ContraOfertaDetalleModel()
            CounterOfferReceivedDialog(
                contraoferta = contra,
                canRespond = state.canRespond,
                isProcessing = state.isSubmitting,
                statusMessage = state.statusInfoMessage,
                externalError = state.errorMessage,
                onOpenChat = { state.otherPartyId?.let(onOpenChat) },
                onDismiss = onClose,
                onAceptarContraoferta = viewModel::acceptCurrentOffer,
                onContraoferta = viewModel::openCounterOfferInput,
                onRechazarContraoferta = viewModel::rejectCurrentOffer
            )
        }

        NegotiationDialogStep.AGREEMENT_REACHED -> {
            AgreementReachedDialog(
                acuerdo = state.agreementModel ?: AcuerdoDetalleModel(),
                onDismiss = onClose,
                onReadyClicked = onClose,
                onViewDetailsClicked = onViewAgreementDetails
            )
        }

        NegotiationDialogStep.INFO_OR_CLOSED -> {
            AlertDialog(
                onDismissRequest = onClose,
                title = { Text("Negociación", fontWeight = FontWeight.Bold) },
                text = {
                    Text(
                        text = state.errorMessage ?: state.statusInfoMessage ?: "No hay información disponible.",
                        fontSize = 14.sp,
                        color = Color(0xFF475569)
                    )
                },
                confirmButton = {
                    Button(onClick = onClose) { Text("Cerrar") }
                },
                containerColor = Color.White,
                shape = RoundedCornerShape(16.dp)
            )
        }
    }

    if (state.showCounterOfferInput) {
        CounterOfferDialog(
            currentAmountLabel = state.currentAmountLabel,
            serviceTitle = state.serviceTitle,
            isSubmitting = state.isSubmitting,
            errorMessage = state.counterOfferError,
            onSubmit = viewModel::submitCounterOffer,
            onDismiss = viewModel::dismissCounterOfferInput
        )
    }
}

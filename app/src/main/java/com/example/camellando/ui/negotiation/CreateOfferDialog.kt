package com.example.camellando.ui.negotiation

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun CreateOfferDialog(
    viewModel: CreateOfferViewModel = hiltViewModel(),
    onDismiss: () -> Unit = {},
    onOfertar: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(state.offerSubmitted) {
        if (state.offerSubmitted) {
            Toast.makeText(context, "Oferta enviada al prestador.", Toast.LENGTH_SHORT).show()
            viewModel.onNavigationHandled()
            onOfertar()
        }
    }

    val dorado = Color(0xFF9A6700)
    val texto = Color(0xFF273142)
    val fondoCampo = Color(0xFFF7F9FC)

    Dialog(
        onDismissRequest = { if (!state.isSubmitting) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF687386).copy(alpha = 0.38f))
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            IconButton(
                onClick = { if (!state.isSubmitting) onDismiss() },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 4.dp)
                    .size(44.dp)
                    .background(Color.White, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Cerrar",
                    tint = Color(0xFF475569),
                    modifier = Modifier.size(23.dp)
                )
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White
                ),
                elevation = CardDefaults.cardElevation(
                    defaultElevation = 8.dp
                )
            ) {
                if (state.isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = dorado)
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Tipo de trabajo",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = texto
                                )

                                Surface(
                                    color = Color(0xFFFFF4D6),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = state.postCategory,
                                        modifier = Modifier.padding(
                                            horizontal = 10.dp,
                                            vertical = 5.dp
                                        ),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = dorado
                                    )
                                }
                            }

                            if (state.providerName.isNotBlank()) {
                                Text(
                                    text = "Para: ${state.providerName}",
                                    fontSize = 12.sp,
                                    color = Color(0xFF64748B)
                                )
                            }

                            OutlinedTextField(
                                value = state.taskDescription,
                                onValueChange = viewModel::onTaskDescriptionChanged,
                                placeholder = {
                                    Text(
                                        text = "Ej. Reparación de toma eléctrica y cableado en cocina",
                                        fontSize = 13.sp,
                                        color = Color(0xFF94A3B8)
                                    )
                                },
                                minLines = 2,
                                maxLines = 4,
                                enabled = !state.isSubmitting && !state.isOwnPost,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = fondoCampo,
                                    unfocusedContainerColor = fondoCampo,
                                    focusedBorderColor = dorado,
                                    unfocusedBorderColor = Color(0xFFE0E7F0),
                                    focusedTextColor = texto,
                                    unfocusedTextColor = texto
                                ),
                                textStyle = TextStyle(
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp
                                )
                            )
                        }

                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Precio dispuesto a pagar",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = texto
                            )

                            OutlinedTextField(
                                value = state.budgetText,
                                onValueChange = viewModel::onBudgetChanged,
                                placeholder = { Text("45.00", color = Color(0xFF94A3B8)) },
                                enabled = !state.isSubmitting && !state.isOwnPost,
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(14.dp),
                                leadingIcon = {
                                    Text(
                                        text = "$",
                                        modifier = Modifier.padding(start = 4.dp),
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = texto
                                    )
                                },
                                trailingIcon = {
                                    Surface(
                                        color = Color(0xFFE9EEF5),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "USD",
                                            modifier = Modifier.padding(
                                                horizontal = 9.dp,
                                                vertical = 5.dp
                                            ),
                                            fontSize = 11.sp,
                                            color = Color(0xFF64748B)
                                        )
                                    }
                                },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = fondoCampo,
                                    unfocusedContainerColor = fondoCampo,
                                    focusedBorderColor = dorado,
                                    unfocusedBorderColor = Color(0xFFE0E7F0),
                                    focusedTextColor = texto,
                                    unfocusedTextColor = texto
                                ),
                                textStyle = TextStyle(
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }

                        state.errorMessage?.let { error ->
                            Surface(
                                color = Color(0xFFFEE2E2),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = error,
                                    color = Color(0xFFB91C1C),
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        Button(
                            onClick = viewModel::submitOffer,
                            enabled = !state.isSubmitting && !state.isOwnPost,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = dorado
                            ),
                            elevation = ButtonDefaults.buttonElevation(
                                defaultElevation = 5.dp
                            )
                        ) {
                            if (state.isSubmitting) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Enviando...",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            } else {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Ofertar",
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold
                                    )

                                    Spacer(modifier = Modifier.width(10.dp))

                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

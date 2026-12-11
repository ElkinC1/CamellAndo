package com.example.camellando.ui.negotiation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.SyncAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
fun CounterOfferDialog(
    currentAmountLabel: String = "",
    serviceTitle: String = "",
    isSubmitting: Boolean = false,
    errorMessage: String? = null,
    onSubmit: (amountText: String, note: String) -> Unit = { _, _ -> },
    onDismiss: () -> Unit = {}
) {
    var nuevoValor by remember { mutableStateOf("") }
    var nota by remember { mutableStateOf("") }

    val primaryBlue = Color(0xFF1E60F9)
    val textDark = Color(0xFF0F172A)
    val textMuted = Color(0xFF64748B)
    val fieldBg = Color(0xFFF7F9FC)

    Dialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(),
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = Color(0xFFEFF6FF),
                                shape = CircleShape,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.SyncAlt,
                                        contentDescription = null,
                                        tint = primaryBlue,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Enviar contraoferta",
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                color = textDark
                            )
                        }

                        IconButton(
                            onClick = { if (!isSubmitting) onDismiss() },
                            modifier = Modifier
                                .size(34.dp)
                                .background(Color(0xFFF1F5F9), CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cerrar",
                                tint = Color(0xFF334155),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    if (serviceTitle.isNotBlank() || currentAmountLabel.isNotBlank()) {
                        Surface(
                            color = Color(0xFFF8FAFC),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (serviceTitle.isNotBlank()) {
                                    Text(
                                        text = serviceTitle,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = textDark
                                    )
                                }
                                if (currentAmountLabel.isNotBlank()) {
                                    Text(
                                        text = "Oferta actual: $currentAmountLabel USD",
                                        fontSize = 12.sp,
                                        color = textMuted
                                    )
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Valor requerido",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = textDark
                        )
                        OutlinedTextField(
                            value = nuevoValor,
                            onValueChange = { input ->
                                if (input.all { it.isDigit() || it == ',' || it == '.' }) {
                                    nuevoValor = input
                                }
                            },
                            placeholder = { Text("Ej. 60.00", color = Color(0xFF94A3B8)) },
                            enabled = !isSubmitting,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            leadingIcon = {
                                Text(
                                    text = "$",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textDark
                                )
                            },
                            trailingIcon = {
                                Text(
                                    text = "USD",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textMuted,
                                    modifier = Modifier.padding(end = 8.dp)
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = fieldBg,
                                unfocusedContainerColor = fieldBg,
                                focusedBorderColor = primaryBlue,
                                unfocusedBorderColor = Color(0xFFE2E8F0)
                            ),
                            textStyle = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Detalle o condición (opcional)",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textDark
                        )
                        OutlinedTextField(
                            value = nota,
                            onValueChange = { nota = it },
                            placeholder = {
                                Text("Ej. Incluye materiales y garantía", fontSize = 13.sp)
                            },
                            enabled = !isSubmitting,
                            minLines = 2,
                            maxLines = 3,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = fieldBg,
                                unfocusedContainerColor = fieldBg,
                                focusedBorderColor = primaryBlue,
                                unfocusedBorderColor = Color(0xFFE2E8F0)
                            )
                        )
                    }

                    errorMessage?.let { err ->
                        Text(
                            text = err,
                            color = Color(0xFFDC2626),
                            fontSize = 13.sp
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            enabled = !isSubmitting,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Cancelar", color = textMuted, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = { onSubmit(nuevoValor, nota) },
                            enabled = !isSubmitting,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = primaryBlue)
                        ) {
                            Text(
                                text = if (isSubmitting) "Enviando..." else "Enviar",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

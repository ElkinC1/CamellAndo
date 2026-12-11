package com.example.camellando.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MarkChatUnread
import androidx.compose.material.icons.outlined.PhonelinkLock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.camellando.data.model.UserRole

private val SecurityBlue = Color(0xFF9A6700)
private val SecurityBg = Color(0xFFF7F9FC)
private val SecurityTextDark = Color(0xFF111827)
private val SecurityTextMuted = Color(0xFF64748B)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacySecurityScreen(
    onBack: () -> Unit,
    onSignOut: () -> Unit,
    isSigningOut: Boolean = false,
    viewModel: PrivacySecurityViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showSignOutConfirm by remember { mutableStateOf(false) }

    if (state.showPasswordDialog) {
        ChangePasswordDialog(
            newPassword = state.newPassword,
            confirmPassword = state.confirmPassword,
            isUpdating = state.isUpdatingPassword,
            errorMessage = state.passwordError,
            onNewPasswordChange = viewModel::onNewPasswordChanged,
            onConfirmPasswordChange = viewModel::onConfirmPasswordChanged,
            onConfirm = viewModel::submitPasswordChange,
            onDismiss = viewModel::dismissPasswordDialog
        )
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            title = { Text("Cerrar sesión", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Los datos de tu cuenta permanecerán guardados de forma segura para cuando vuelvas a ingresar.",
                    fontSize = 14.sp,
                    color = SecurityTextMuted
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutConfirm = false
                        onSignOut()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                ) {
                    Text("Cerrar sesión", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) {
                    Text("Cancelar", color = SecurityTextMuted)
                }
            },
            containerColor = Color.White,
            shape = RoundedCornerShape(16.dp)
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Privacidad y seguridad",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = SecurityTextDark
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = SecurityTextDark
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        },
        containerColor = SecurityBg
    ) { paddingValues ->
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = SecurityBlue)
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            state.statusMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFECFDF5),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = msg,
                        color = Color(0xFF065F46),
                        fontSize = 13.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            state.errorMessage?.let { err ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFEE2E2),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = err,
                        color = Color(0xFFB91C1C),
                        fontSize = 13.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Resumen de la cuenta
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .background(Color(0xFFFFF4D6), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = null,
                            tint = SecurityBlue
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.email.ifBlank { "Cuenta autenticada" },
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = SecurityTextDark
                        )
                        val roleText = if (state.role == UserRole.PROVIDER) {
                            "Prestador de servicios"
                        } else {
                            "Cliente"
                        }
                        val sinceText = state.memberSince.takeIf { it.isNotBlank() }?.let { " • Desde $it" }.orEmpty()
                        Text(
                            text = "$roleText$sinceText",
                            fontSize = 12.sp,
                            color = SecurityTextMuted
                        )
                    }
                    Surface(
                        color = if (state.accountActive) Color(0xFFE9FBF3) else Color(0xFFF1F5F9),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (state.accountActive) "Activa" else "Inactiva",
                            color = if (state.accountActive) Color(0xFF16805D) else SecurityTextMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Seguridad de acceso
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                    Text(
                        text = "Seguridad de la cuenta",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = SecurityTextDark,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )

                    if (!state.isGoogleAccount) {
                        SecurityActionRow(
                            icon = Icons.Outlined.Key,
                            title = "Cambiar contraseña",
                            subtitle = "Actualiza tu clave de acceso a CamellAndo",
                            onClick = viewModel::openPasswordDialog
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = Color(0xFFF1F5F9)
                        )
                        if (state.email.isNotBlank()) {
                            SecurityActionRow(
                                icon = Icons.Outlined.Email,
                                title = "Enviar enlace de recuperación",
                                subtitle = "Recibe un correo para restablecer tu contraseña",
                                onClick = viewModel::sendPasswordResetEmail
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = Color(0xFFF1F5F9)
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = SecurityTextMuted,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Inicio de sesión con Google",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = SecurityTextDark
                                )
                                Text(
                                    text = "Tu contraseña se administra directamente desde tu cuenta de Google.",
                                    fontSize = 12.sp,
                                    color = SecurityTextMuted
                                )
                            }
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = Color(0xFFF1F5F9)
                        )
                    }

                    SecuritySwitchRow(
                        icon = Icons.Outlined.PhonelinkLock,
                        title = "Recordar sesión en este dispositivo",
                        subtitle = "Mantiene tu cuenta iniciada al volver a abrir la app",
                        checked = state.rememberSessionOnDevice,
                        onCheckedChange = viewModel::onToggleRememberSession
                    )
                }
            }

            // Privacidad del perfil
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                    Text(
                        text = "Privacidad del perfil",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = SecurityTextDark,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )

                    SecuritySwitchRow(
                        icon = Icons.Outlined.Shield,
                        title = "Cuenta activa / disponible",
                        subtitle = if (state.accountActive) {
                            "Tu perfil aparece disponible en la plataforma"
                        } else {
                            "Tu cuenta está pausada temporalmente"
                        },
                        checked = state.accountActive,
                        enabled = !state.isUpdatingRemote,
                        onCheckedChange = viewModel::onToggleAccountActive
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = Color(0xFFF1F5F9)
                    )

                    SecuritySwitchRow(
                        icon = Icons.Outlined.LocationOn,
                        title = "Mostrar ubicación en mi perfil",
                        subtitle = "Oculta o muestra tu cantón en la cabecera de tu perfil",
                        checked = state.showLocationOnProfile,
                        onCheckedChange = viewModel::onToggleShowLocation
                    )

                    if (state.role == UserRole.PROVIDER) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = Color(0xFFF1F5F9)
                        )
                        SecuritySwitchRow(
                            icon = Icons.Outlined.Description,
                            title = "Currículum público",
                            subtitle = "Permite que otros usuarios consulten tu CV",
                            checked = state.cvVisible,
                            enabled = !state.isUpdatingRemote,
                            onCheckedChange = viewModel::onToggleCvVisible
                        )
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = Color(0xFFF1F5F9)
                    )

                    SecuritySwitchRow(
                        icon = Icons.Outlined.MarkChatUnread,
                        title = "Permitir mensajes directos",
                        subtitle = "Recibe mensajes nuevos desde publicaciones y perfil",
                        checked = state.allowDirectMessages,
                        onCheckedChange = viewModel::onToggleAllowDirectMessages
                    )
                }
            }

            // Cerrar sesión
            OutlinedButton(
                onClick = { showSignOutConfirm = true },
                enabled = !isSigningOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.White,
                    contentColor = Color(0xFFDC2626)
                ),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFCA5A5))
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isSigningOut) "Cerrando sesión..." else "Cerrar sesión",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SecurityActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = SecurityBlue,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = SecurityTextDark
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = SecurityTextMuted
            )
        }
        Text("›", fontSize = 20.sp, color = SecurityTextMuted)
    }
}

@Composable
private fun SecuritySwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = SecurityBlue,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = SecurityTextDark
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = SecurityTextMuted,
                lineHeight = 16.sp
            )
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = SecurityBlue
            )
        )
    }
}

@Composable
private fun ChangePasswordDialog(
    newPassword: String,
    confirmPassword: String,
    isUpdating: Boolean,
    errorMessage: String?,
    onNewPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    var showNew by remember { mutableStateOf(false) }
    var showConfirm by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isUpdating) onDismiss() },
        title = {
            Text("Cambiar contraseña", fontWeight = FontWeight.Bold, fontSize = 17.sp)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Ingresa una nueva contraseña de al menos 6 caracteres.",
                    fontSize = 13.sp,
                    color = SecurityTextMuted
                )
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = onNewPasswordChange,
                    label = { Text("Nueva contraseña") },
                    singleLine = true,
                    visualTransformation = if (showNew) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showNew = !showNew }) {
                            Icon(
                                imageVector = if (showNew) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                                contentDescription = null
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = onConfirmPasswordChange,
                    label = { Text("Confirmar contraseña") },
                    singleLine = true,
                    visualTransformation = if (showConfirm) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showConfirm = !showConfirm }) {
                            Icon(
                                imageVector = if (showConfirm) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                                contentDescription = null
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                errorMessage?.let { err ->
                    Text(err, color = Color(0xFFDC2626), fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !isUpdating,
                colors = ButtonDefaults.buttonColors(containerColor = SecurityBlue)
            ) {
                Text(if (isUpdating) "Guardando..." else "Actualizar", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isUpdating) {
                Text("Cancelar", color = SecurityTextMuted)
            }
        },
        containerColor = Color.White,
        shape = RoundedCornerShape(16.dp)
    )
}

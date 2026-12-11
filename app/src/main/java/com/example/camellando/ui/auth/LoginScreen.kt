package com.example.camellando.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import com.example.camellando.R
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.IconButton
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.material.icons.automirrored.outlined.ArrowForward

@Composable
fun LoginScreen(
    modifier: Modifier = Modifier,
    loginViewModel: LoginViewModel,
    onNavigateToRegister: () -> Unit = {},
    onGoogleProfileSetupRequired: () -> Unit = {},
    onLoginSuccess: (com.example.camellando.data.model.UserRole) -> Unit = {}
) {
    val uiState by loginViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.loginSucceeded) {
        if (uiState.loginSucceeded) {
            val requiresProfileCompletion = uiState.requiresGoogleProfileCompletion
            loginViewModel.onLoginNavigationHandled()
            if (requiresProfileCompletion) {
                onGoogleProfileSetupRequired()
            } else {
                uiState.authenticatedRole?.let(onLoginSuccess)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (uiState.isPasswordRecovery) {
            Spacer(modifier = Modifier.height(72.dp))
            Text(
                text = "Restablecer contraseña",
                style = MaterialTheme.typography.headlineSmall,
                color = Color(0xFF111827)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Ingresa una nueva contraseña para tu cuenta.",
                color = Color(0xFF4B5563)
            )
            Spacer(modifier = Modifier.height(24.dp))
            OutlinedTextField(
                value = uiState.newPassword,
                onValueChange = loginViewModel::onNewPasswordChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Nueva contraseña") },
                singleLine = true,
                visualTransformation = if (uiState.isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = loginViewModel::onPasswordVisibilityChange) {
                        Icon(
                            imageVector = if (uiState.isPasswordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (uiState.isPasswordVisible) "Ocultar contraseña" else "Mostrar contraseña"
                        )
                    }
                },
                supportingText = {
                    Text("Mínimo 8 caracteres, con mayúscula, minúscula, número y carácter especial.")
                }
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = uiState.confirmNewPassword,
                onValueChange = loginViewModel::onConfirmNewPasswordChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Confirma la nueva contraseña") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation()
            )
            uiState.errorMessage?.let { message ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(message, color = Color(0xFFDC2626), modifier = Modifier.fillMaxWidth())
            }
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = loginViewModel::updateRecoveredPassword,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(28.dp),
                enabled = !uiState.isUpdatingRecoveredPassword
            ) {
                Text(if (uiState.isUpdatingRecoveredPassword) "Actualizando..." else "Guardar contraseña")
            }
            TextButton(onClick = loginViewModel::cancelPasswordRecovery) {
                Text("Cancelar y volver al inicio de sesión")
            }
        } else {
        Spacer(modifier = Modifier.height(90.dp))

        Image(
            painter = painterResource(id = R.drawable.camellando_logo),
            contentDescription = "Logo de CameLlando",
            modifier = Modifier.size(80.dp),
            contentScale = ContentScale.Fit
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Inicio de sesión",
            style = MaterialTheme.typography.headlineSmall,
            color = Color(0xFF111827)
        )

        Spacer(modifier = Modifier.height(28.dp))

        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Correo",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF374151)
            )

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = uiState.email,
                onValueChange = { loginViewModel.onEmailChange(it) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text(
                        text = "Ingresa tu correo",
                        color = Color(0xFF6B7280)
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Email,
                        contentDescription = "Correo",
                        tint = Color(0xFF4B5563)
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color(0xFF111827),
                    unfocusedTextColor = Color(0xFF111827),
                    focusedBorderColor = Color(0xFF2563EB)
                )

            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Contraseña",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF374151)
            )

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = uiState.password,
                onValueChange = { loginViewModel.onPasswordChange(it) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text(
                        text = "Ingresa tu contraseña",
                        color = Color(0xFF6B7280)
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = "Contraseña",
                        tint = Color(0xFF4B5563)
                    )
                },
                trailingIcon = {
                    IconButton(
                        onClick = {
                            loginViewModel.onPasswordVisibilityChange()
                        }
                    ) {
                        Icon(
                            imageVector = if (uiState.isPasswordVisible) {
                                Icons.Outlined.VisibilityOff
                            } else {
                                Icons.Outlined.Visibility
                            },
                            contentDescription = if (uiState.isPasswordVisible) {
                                "Ocultar contraseña"
                            } else {
                                "Mostrar contraseña"
                            },
                            tint = Color(0xFF4B5563)
                        )
                    }
                },
                visualTransformation = if (uiState.isPasswordVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color(0xFF111827),
                    unfocusedTextColor = Color(0xFF111827),
                    focusedBorderColor = Color(0xFF2563EB)
                )
            )
        }

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.CenterEnd
        ) {
            TextButton(
                onClick = loginViewModel::openForgotPasswordDialog
            ) {
                Text(
                    text = "¿Olvidaste tu contraseña?",
                    color = Color(0xFF2563EB)
                )
            }
        }

        if (uiState.errorMessage != null) {
            Text(
                text = uiState.errorMessage.orEmpty(),
                color = Color(0xFFDC2626),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))
        }

        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = {
                loginViewModel.onLoginClick()
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(28.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF2563EB)
            ),
            enabled = !uiState.isLoading
        ) {
            Text(
                text = if (uiState.isLoading) {
                    "Iniciando sesión..."
                } else {
                    "Iniciar sesión"
                },
                color = Color.White,
                style = MaterialTheme.typography.titleMedium
            )

            Spacer(modifier = Modifier.width(8.dp))

            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                contentDescription = null,
                tint = Color.White
            )
        }

        uiState.resetSuccessMessage?.let { message ->
            Text(
                text = message,
                color = Color(0xFF15803D),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.fillMaxWidth()
            )
        }
        uiState.passwordRecoveryMessage?.let { message ->
            Text(
                text = message,
                color = Color(0xFF15803D),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(22.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HorizontalDivider(
                modifier = Modifier.weight(1f),
                color = Color(0xFFE5E7EB)
            )

            Text(
                text = "  O CONTINÚA CON  ",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF6B7280)
            )

            HorizontalDivider(
                modifier = Modifier.weight(1f),
                color = Color(0xFFE5E7EB)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedButton(
            onClick = {
                loginViewModel.onGoogleLoginClick()
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(28.dp),
            enabled = !uiState.isLoading && !uiState.isGoogleLoading
        ) {
            Text(
                text = "G",
                color = Color(0xFF4285F4),
                style = MaterialTheme.typography.titleLarge
            )

            Spacer(modifier = Modifier.width(10.dp))

            Text(
                text = if (uiState.isGoogleLoading) "Abriendo Google..." else "Continuar con Google",
                color = Color(0xFF111827)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "¿No tienes una cuenta?",
                color = Color(0xFF4B5563),
                style = MaterialTheme.typography.bodyMedium
            )

            TextButton(
                onClick = onNavigateToRegister
            ) {
                Text(
                    text = "Regístrate",
                    color = Color(0xFF2563EB)
                )
            }
        }
        }
    }

    if (uiState.showForgotPasswordDialog) {
        AlertDialog(
            onDismissRequest = loginViewModel::dismissForgotPasswordDialog,
            title = { Text("Recuperar contraseña") },
            text = {
                Column {
                    Text("Te enviaremos un enlace para restablecer la contraseña.")
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = uiState.resetEmail,
                        onValueChange = loginViewModel::onResetEmailChange,
                        label = { Text("Correo") },
                        singleLine = true,
                        isError = uiState.resetErrorMessage != null,
                        supportingText = {
                            uiState.resetErrorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = loginViewModel::sendPasswordResetEmail,
                    enabled = !uiState.isSendingResetEmail
                ) {
                    Text(if (uiState.isSendingResetEmail) "Enviando..." else "Enviar enlace")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = loginViewModel::dismissForgotPasswordDialog,
                    enabled = !uiState.isSendingResetEmail
                ) {
                    Text("Cancelar")
                }
            }
        )
    }
}

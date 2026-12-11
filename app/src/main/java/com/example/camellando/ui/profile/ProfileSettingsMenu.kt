package com.example.camellando.ui.profile

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

@Composable
fun ProfileSettingsMenu(
    onSignOut: () -> Unit,
    isSigningOut: Boolean = false,
    errorMessage: String? = null,
    modifier: Modifier = Modifier,
    onEditProfile: () -> Unit = {},
    onPrivacySecurity: () -> Unit = {}
) {
    var expanded by remember { mutableStateOf(false) }

    androidx.compose.foundation.layout.Box(modifier = modifier) {
        IconButton(onClick = { expanded = true }, enabled = !isSigningOut) {
            Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = "Configuración",
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            errorMessage?.let { message ->
                DropdownMenuItem(
                    text = { Text(message, color = MaterialTheme.colorScheme.error) },
                    onClick = { expanded = false },
                    enabled = false
                )
            }
            DropdownMenuItem(
                text = { Text("Editar perfil") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = null
                    )
                },
                onClick = {
                    expanded = false
                    onEditProfile()
                }
            )
            DropdownMenuItem(
                text = { Text("Privacidad y seguridad") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null
                    )
                },
                onClick = {
                    expanded = false
                    onPrivacySecurity()
                }
            )
            DropdownMenuItem(
                text = { Text(if (isSigningOut) "Cerrando sesión..." else "Cerrar sesión") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Logout,
                        contentDescription = null
                    )
                },
                onClick = {
                    expanded = false
                    onSignOut()
                },
                enabled = !isSigningOut
            )
        }
    }
}

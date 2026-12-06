package com.example.camellando.ui.profile

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

@Composable
fun ProfileSettingsMenu(
    onSignOut: () -> Unit,
    isSigningOut: Boolean = false,
    errorMessage: String? = null,
    modifier: Modifier = Modifier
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
                text = { Text("Editar perfil (próximamente)") },
                onClick = { expanded = false },
                enabled = false
            )
            DropdownMenuItem(
                text = { Text("Privacidad y seguridad (próximamente)") },
                onClick = { expanded = false },
                enabled = false
            )
            DropdownMenuItem(
                text = { Text(if (isSigningOut) "Cerrando sesión..." else "Cerrar sesión") },
                onClick = {
                    expanded = false
                    onSignOut()
                },
                enabled = !isSigningOut
            )
        }
    }
}

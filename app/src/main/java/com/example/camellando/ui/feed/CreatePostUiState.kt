package com.example.camellando.ui.feed

import android.net.Uri

data class CreatePostUiState(
    val autor: String = "Usuario",
    val autorInicial: String = "U",
    val esPublico: Boolean = true,
    val titulo: String = "",
    val descripcion: String = "",
    val categoria: String = "",
    val precioEstimado: String = "", // Opcional en dólares
    val tipoTarifa: String = "Por trabajo", // Por trabajo, Por hora, Por cita
    val profesionesPerfil: List<String> = emptyList(),
    val categoriasDisponibles: List<String> = emptyList(),
    val isLoadingProfile: Boolean = true,
    val isProviderRole: Boolean = false,
    val errorPerfilProfesiones: String? = null,
    val tiposTarifaDisponibles: List<String> = listOf("Por trabajo", "Por hora", "Por cita"),
    val fotosSeleccionadas: List<Uri> = emptyList(),
    val estadoPublicacion: String = "Borrador",
    val isLoading: Boolean = false,
    val mensajeError: String? = null,
    val publicacionExitosa: Boolean = false,
    val mostrarAlertaExito: Boolean = false
) {
    val tieneProfesionesRegistradas: Boolean
        get() = profesionesPerfil.isNotEmpty()

    val categoriaPermitida: Boolean
        get() = tieneProfesionesRegistradas &&
            categoria.isNotBlank() &&
            categoriasDisponibles.any { it.equals(categoria, ignoreCase = true) }

    val puedePublicar: Boolean
        get() = !isLoading &&
            !isLoadingProfile &&
            isProviderRole &&
            tieneProfesionesRegistradas &&
            categoriaPermitida &&
            (titulo.isNotBlank() || descripcion.isNotBlank() || fotosSeleccionadas.isNotEmpty())
}

package com.example.camellando.ui.feed

import android.net.Uri
import androidx.annotation.DrawableRes
import com.example.camellando.data.model.UserRole

data class FotoPostModel(
    val id: String = "",
    val storagePath: String = "",
    val url: String = ""
)

data class ComentarioModel(
    val id: String = "",
    val postId: String = "",
    val userId: String = "",
    val autorNombre: String = "Usuario",
    val autorInicial: String = "U",
    val autorAvatarUrl: String? = null,
    val contenido: String = "",
    val parentCommentId: String? = null,
    val respondiendoANombre: String? = null,
    val tiempo: String = "",
    val esPropio: Boolean = false,
    val likesCount: Int = 0,
    val esLiked: Boolean = false,
    val respuestas: List<ComentarioModel> = emptyList()
)

data class ReaccionUsuarioModel(
    val userId: String = "",
    val nombre: String = "Usuario",
    val inicial: String = "U",
    val avatarUrl: String? = null,
    val esUsuarioActual: Boolean = false
)

data class ServicioModel(
    val id: String = "",
    val providerId: String = "",
    val nombreProveedor: String = "",
    val avatarUrl: String? = null,
    val profesion: String = "",
    val esVerificado: Boolean = false,
    val tiempoPublicacion: String = "",
    val categoria: String = "",
    val precio: String = "",
    val tipoTarifa: String = "",
    val tituloDescripcion: String = "",
    val descripcionDetallada: String = "",
    val rawTitle: String = "",
    val rawDescription: String = "",
    val priceCents: Long? = null,
    val currency: String = "USD",
    @param:DrawableRes val imagenResId: Int? = null,
    val imagenUri: String? = null,
    val imagenesUrls: List<String> = emptyList(),
    val fotos: List<FotoPostModel> = emptyList(),
    val cantidadFotos: String = "1/1",
    val likes: Int = 0,
    val esLiked: Boolean = false,
    val comentarios: Int = 0,
    val comentariosList: List<ComentarioModel> = emptyList(),
    val estaDisponibleHoy: Boolean = true,
    val esGuardado: Boolean = false,
    val esPropia: Boolean = false
)

data class EditarPostUiState(
    val postId: String = "",
    val titulo: String = "",
    val descripcion: String = "",
    val categoria: String = "",
    val precio: String = "",
    val tipoTarifa: String = "Por trabajo",
    val fotos: List<FotoPostModel> = emptyList(),
    val nuevasFotos: List<Uri> = emptyList(),
    val fotosAEliminar: List<FotoPostModel> = emptyList(),
    val isSaving: Boolean = false,
    val errorMessage: String? = null
) {
    val totalFotos: Int get() = fotos.size + nuevasFotos.size
}

data class HomeUiState(
    val pestañaSeleccionada: Int = 0, // 0: Para ti, 1: Mis Guardados
    val categoriaSeleccionada: String = "Todos",
    val listaCategorias: List<String> = listOf("Todos", "Electricidad", "Plomería", "Limpieza", "Pintura", "Construcción", "Otros"),
    val publicaciones: List<ServicioModel> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val mostrarAlertaCreada: Boolean = false,
    val postParaComentarios: ServicioModel? = null,
    val comentarioDraft: String = "",
    val comentarioRespondiendoA: ComentarioModel? = null,
    val comentariosConRespuestasVisibles: Set<String> = emptySet(),
    val menuAbiertoCommentId: String? = null,
    val comentarioEditando: ComentarioModel? = null,
    val comentarioEditDraft: String = "",
    val isGuardandoEdicionComentario: Boolean = false,
    val comentarioIdParaEliminar: String? = null,
    val isCargandoComentarios: Boolean = false,
    val isEnviandoComentario: Boolean = false,
    val comentariosError: String? = null,
    val postParaReacciones: ServicioModel? = null,
    val listaReaccionesPost: List<ReaccionUsuarioModel> = emptyList(),
    val isCargandoReacciones: Boolean = false,
    val reaccionesError: String? = null,
    val postIdParaEliminar: String? = null,
    val menuAbiertoPostId: String? = null,
    val edicionPostState: EditarPostUiState? = null,
    val currentUserId: String? = null,
    val currentUserRole: UserRole? = null
) {
    val canCreatePost: Boolean
        get() = currentUserRole == UserRole.PROVIDER
}

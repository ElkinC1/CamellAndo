package com.example.camellando.ui.feed

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.camellando.data.local.PostLocalDataSource
import com.example.camellando.data.repository.AuthRepository
import com.example.camellando.data.repository.ProfileRepository
import com.example.camellando.data.repository.ServicePostRepository
import com.example.camellando.data.repository.StorageRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class CreatePostViewModel @Inject constructor(
    private val servicePostRepository: ServicePostRepository,
    private val storageRepository: StorageRepository,
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
    private val postLocalDataSource: PostLocalDataSource,
    private val contentResolver: ContentResolver,
    @ApplicationContext private val context: Context
) : ViewModel() {

    companion object {
        const val MAX_FOTOS = 3 // Límite de 3 fotos para pruebas y plan gratuito
        const val MAX_BYTES_POR_FOTO = 1_500_000 // 1.5 MB límite estricto
        const val MAX_DIMENSION_PX = 1080 // Máx 1080 px ancho/alto
        const val JPEG_QUALITY = 75 // Compresión 75%
        const val CATEGORIA_OTROS = "Otros"
    }

    private val _uiState = MutableStateFlow(CreatePostUiState())
    val uiState: StateFlow<CreatePostUiState> = _uiState.asStateFlow()

    init {
        cargarAutor()
    }

    fun cargarAutor() {
        _uiState.update { it.copy(isLoadingProfile = true, errorPerfilProfesiones = null) }
        viewModelScope.launch {
            val profileResult = withContext(Dispatchers.IO) {
                val userId = authRepository.getCurrentUserId().getOrNull()
                if (userId == null) {
                    return@withContext null to "Inicia sesión para cargar las profesiones de tu perfil."
                }
                val profile = profileRepository.getProfile(userId).getOrNull()
                if (profile == null) {
                    return@withContext null to "No se pudo cargar tu perfil para validar tus profesiones."
                }
                profile to null
            }

            val (profile, loadError) = profileResult
            if (profile == null) {
                _uiState.update {
                    it.copy(
                        isLoadingProfile = false,
                        profesionesPerfil = emptyList(),
                        categoriasDisponibles = emptyList(),
                        categoria = "",
                        errorPerfilProfesiones = loadError
                    )
                }
                return@launch
            }

            val displayName = profile.displayName.trim().ifBlank { "Usuario" }
            val initial = displayName.first().uppercase()
            val isProvider = profile.role == com.example.camellando.data.model.UserRole.PROVIDER
            if (!isProvider) {
                _uiState.update { current ->
                    current.copy(
                        autor = displayName,
                        autorInicial = initial,
                        isLoadingProfile = false,
                        isProviderRole = false,
                        profesionesPerfil = emptyList(),
                        categoriasDisponibles = emptyList(),
                        categoria = "",
                        errorPerfilProfesiones = "Solo los prestadores de servicios pueden crear publicaciones."
                    )
                }
                return@launch
            }
            val profesiones = parsearProfesiones(profile.occupation)
            val categorias = construirCategoriasPermitidas(profesiones)

            _uiState.update { current ->
                val categoriaValidaActual = categorias.firstOrNull {
                    it.equals(current.categoria, ignoreCase = true)
                }
                val categoriaSeleccionada = categoriaValidaActual ?: profesiones.firstOrNull().orEmpty()
                val sinProfesionesMsg = if (profesiones.isEmpty()) {
                    "Aún no tienes profesiones registradas en tu perfil. Registra al menos una profesión para poder publicar."
                } else {
                    null
                }

                current.copy(
                    autor = displayName,
                    autorInicial = initial,
                    isLoadingProfile = false,
                    isProviderRole = true,
                    profesionesPerfil = profesiones,
                    categoriasDisponibles = categorias,
                    categoria = categoriaSeleccionada,
                    errorPerfilProfesiones = sinProfesionesMsg
                )
            }
        }
    }

    private fun parsearProfesiones(rawOccupation: String?): List<String> {
        if (rawOccupation.isNullOrBlank()) return emptyList()
        val seen = HashSet<String>()
        return rawOccupation
            .split(Regex("[,;|/\\n]+"))
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .filter { seen.add(it.lowercase()) }
    }

    private fun construirCategoriasPermitidas(profesiones: List<String>): List<String> {
        if (profesiones.isEmpty()) return emptyList()
        val hasOtros = profesiones.any { it.equals(CATEGORIA_OTROS, ignoreCase = true) }
        return if (hasOtros) profesiones else profesiones + CATEGORIA_OTROS
    }

    fun onTituloChanged(titulo: String) {
        _uiState.update { it.copy(titulo = titulo, mensajeError = null) }
    }

    fun onDescripcionChanged(descripcion: String) {
        _uiState.update { it.copy(descripcion = descripcion, mensajeError = null) }
    }

    fun onCategoriaChanged(categoria: String) {
        _uiState.update { current ->
            if (!current.tieneProfesionesRegistradas) {
                current.copy(
                    mensajeError = "Aún no tienes profesiones registradas en tu perfil. Registra al menos una profesión para publicar."
                )
            } else {
                val match = current.categoriasDisponibles.firstOrNull {
                    it.equals(categoria, ignoreCase = true)
                }
                if (match != null) {
                    current.copy(categoria = match, mensajeError = null)
                } else {
                    current.copy(
                        mensajeError = "Solo puedes elegir una profesión registrada en tu perfil o la categoría $CATEGORIA_OTROS."
                    )
                }
            }
        }
    }

    fun onPrecioChanged(precio: String) {
        val sanitized = precio.filter { it.isDigit() || it == '.' }
        _uiState.update { it.copy(precioEstimado = sanitized) }
    }

    fun onTipoTarifaChanged(tipo: String) {
        _uiState.update { it.copy(tipoTarifa = tipo) }
    }

    fun onFotosAgregadas(uris: List<Uri>) {
        if (uris.isNotEmpty()) {
            _uiState.update { current ->
                val nuevasFotos = (current.fotosSeleccionadas + uris).distinct().take(MAX_FOTOS)
                val aviso = if ((current.fotosSeleccionadas + uris).distinct().size > MAX_FOTOS) {
                    "Límite de prueba: máximo $MAX_FOTOS fotos por publicación para cuidar el almacenamiento."
                } else null

                current.copy(
                    fotosSeleccionadas = nuevasFotos,
                    mensajeError = aviso
                )
            }
        }
    }

    fun onEliminarFoto(uri: Uri) {
        _uiState.update { current ->
            current.copy(fotosSeleccionadas = current.fotosSeleccionadas - uri)
        }
    }

    fun onTogglePrivacidad() {
        _uiState.update { it.copy(esPublico = !it.esPublico) }
    }

    /**
     * Redimensiona a máx 1080px y comprime a JPEG 75% para optimizar almacenamiento en Supabase.
     */
    private fun comprimirImagen(uri: Uri): ByteArray? {
        return try {
            val inputBytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(inputBytes, 0, inputBytes.size, options)

            var inSampleSize = 1
            if (options.outHeight > MAX_DIMENSION_PX || options.outWidth > MAX_DIMENSION_PX) {
                val halfHeight = options.outHeight / 2
                val halfWidth = options.outWidth / 2
                while ((halfHeight / inSampleSize) >= MAX_DIMENSION_PX || (halfWidth / inSampleSize) >= MAX_DIMENSION_PX) {
                    inSampleSize *= 2
                }
            }

            val decodeOptions = BitmapFactory.Options().apply {
                this.inSampleSize = inSampleSize
            }
            val originalBitmap = BitmapFactory.decodeByteArray(inputBytes, 0, inputBytes.size, decodeOptions) ?: return null

            val finalBitmap = if (originalBitmap.width > MAX_DIMENSION_PX || originalBitmap.height > MAX_DIMENSION_PX) {
                val ratio = originalBitmap.width.toFloat() / originalBitmap.height.toFloat()
                val (targetWidth, targetHeight) = if (ratio > 1f) {
                    MAX_DIMENSION_PX to (MAX_DIMENSION_PX / ratio).toInt()
                } else {
                    (MAX_DIMENSION_PX * ratio).toInt() to MAX_DIMENSION_PX
                }
                val scaled = Bitmap.createScaledBitmap(originalBitmap, targetWidth, targetHeight, true)
                if (scaled != originalBitmap) originalBitmap.recycle()
                scaled
            } else {
                originalBitmap
            }

            val outputStream = ByteArrayOutputStream()
            finalBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, outputStream)
            finalBitmap.recycle()
            outputStream.toByteArray()
        } catch (_: Exception) {
            null
        }
    }

    fun publicar(onSuccess: () -> Unit) {
        val state = _uiState.value
        if (state.isLoadingProfile) {
            _uiState.update {
                it.copy(mensajeError = "Espera un momento mientras cargamos las profesiones de tu perfil.")
            }
            return
        }
        if (!state.tieneProfesionesRegistradas) {
            _uiState.update {
                it.copy(
                    mensajeError = "No puedes publicar porque aún no tienes profesiones registradas en tu perfil."
                )
            }
            return
        }
        val categoriaMatch = state.categoriasDisponibles.firstOrNull {
            it.equals(state.categoria, ignoreCase = true)
        }
        if (categoriaMatch == null) {
            _uiState.update {
                it.copy(
                    mensajeError = "No puedes publicar en esta categoría porque no pertenece a tus profesiones registradas ni a $CATEGORIA_OTROS."
                )
            }
            return
        }
        if (state.titulo.isBlank() && state.descripcion.isBlank() && state.fotosSeleccionadas.isEmpty()) {
            _uiState.update {
                it.copy(mensajeError = "Debes ingresar un título, descripción o adjuntar fotos.")
            }
            return
        }

        _uiState.update { it.copy(isLoading = true, mensajeError = null) }

        viewModelScope.launch {
            val userId = withContext(Dispatchers.IO) {
                authRepository.getCurrentUserId().getOrNull()
            }
            if (userId == null) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        mensajeError = "No se encontró sesión de usuario activa. Inicia sesión nuevamente."
                    )
                }
                return@launch
            }

            // Revalidar contra el perfil en Supabase antes de crear la publicación
            val freshProfile = withContext(Dispatchers.IO) {
                profileRepository.getProfile(userId).getOrNull()
            }
            if (freshProfile?.role != com.example.camellando.data.model.UserRole.PROVIDER) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isProviderRole = false,
                        profesionesPerfil = emptyList(),
                        categoriasDisponibles = emptyList(),
                        categoria = "",
                        errorPerfilProfesiones = "Solo los prestadores de servicios pueden crear publicaciones.",
                        mensajeError = "Solo los prestadores de servicios pueden crear publicaciones."
                    )
                }
                return@launch
            }
            val freshProfesiones = parsearProfesiones(freshProfile?.occupation)
            val freshCategorias = construirCategoriasPermitidas(freshProfesiones)
            val freshCategoriaPermitida = freshCategorias.firstOrNull {
                it.equals(categoriaMatch, ignoreCase = true)
            }
            if (freshProfesiones.isEmpty()) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        profesionesPerfil = emptyList(),
                        categoriasDisponibles = emptyList(),
                        categoria = "",
                        errorPerfilProfesiones = "Aún no tienes profesiones registradas en tu perfil. Registra al menos una profesión para poder publicar.",
                        mensajeError = "No puedes publicar porque aún no tienes profesiones registradas en tu perfil."
                    )
                }
                return@launch
            }
            if (freshCategoriaPermitida == null) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        profesionesPerfil = freshProfesiones,
                        categoriasDisponibles = freshCategorias,
                        categoria = freshProfesiones.first(),
                        errorPerfilProfesiones = null,
                        mensajeError = "La categoría \"$categoriaMatch\" no está registrada en tu perfil."
                    )
                }
                return@launch
            }

            val priceCents: Long? = state.precioEstimado.toDoubleOrNull()?.let {
                (it * 100).toLong()
            }

            // Incluir modalidad de cobro en description para sincronizarla entre dispositivos vía Supabase
            val cleanDesc = state.descripcion.trim()
            val finalDescription = buildString {
                if (cleanDesc.isNotBlank()) {
                    append(cleanDesc)
                    append("\n")
                }
                append("Cobro: ${state.tipoTarifa}")
            }
            val finalTitle = state.titulo.trim().ifBlank { null }

            val postResult = withContext(Dispatchers.IO) {
                servicePostRepository.createPost(
                    providerId = userId,
                    title = finalTitle,
                    description = finalDescription,
                    category = freshCategoriaPermitida,
                    priceCents = priceCents
                )
            }

            val createdPost = postResult.getOrNull()
            if (createdPost == null) {
                val err = postResult.exceptionOrNull()?.localizedMessage
                    ?: "Error al crear la publicación en Supabase."
                _uiState.update { it.copy(isLoading = false, mensajeError = err) }
                return@launch
            }

            // Guardar modalidad de cobro (ej: Por hora) asociada a esta publicación
            postLocalDataSource.savePostTarifa(createdPost.id, state.tipoTarifa)

            // Procesar y subir imágenes a Supabase Storage + tabla post_images
            var imageUploadError: String? = null
            if (state.fotosSeleccionadas.isNotEmpty()) {
                withContext(Dispatchers.IO) {
                    val localImagePaths = mutableListOf<String>()
                    val imagesDir = File(context.filesDir, "post_images").apply { mkdirs() }

                    state.fotosSeleccionadas.take(MAX_FOTOS).forEachIndexed { index, uri ->
                        try {
                            val compressedBytes = comprimirImagen(uri)
                            if (compressedBytes != null) {
                                // 1. Subir a Supabase Storage y registrar en post_images
                                val storagePath = "posts/${createdPost.id}/img_${UUID.randomUUID()}.jpg"
                                val uploadResult = storageRepository.uploadImage(
                                    path = storagePath,
                                    bytes = compressedBytes,
                                    contentType = "image/jpeg"
                                )

                                if (uploadResult.isSuccess) {
                                    val dbImgResult = servicePostRepository.addPostImage(
                                        postId = createdPost.id,
                                        storagePath = storagePath,
                                        position = index + 1
                                    )
                                    if (dbImgResult.isFailure) {
                                        imageUploadError = dbImgResult.exceptionOrNull()?.localizedMessage
                                            ?: "No se pudo registrar la imagen en la base de datos."
                                        val localFile = File(imagesDir, "${createdPost.id}_${index}_${UUID.randomUUID()}.jpg")
                                        localFile.writeBytes(compressedBytes)
                                        localImagePaths.add(localFile.absolutePath)
                                    }
                                } else {
                                    imageUploadError = uploadResult.exceptionOrNull()?.localizedMessage
                                        ?: "No se pudo subir la imagen a Supabase Storage."
                                    val localFile = File(imagesDir, "${createdPost.id}_${index}_${UUID.randomUUID()}.jpg")
                                    localFile.writeBytes(compressedBytes)
                                    localImagePaths.add(localFile.absolutePath)
                                }
                            }
                        } catch (e: Exception) {
                            imageUploadError = e.localizedMessage ?: "Error al procesar la imagen."
                        }
                    }

                    if (localImagePaths.isNotEmpty()) {
                        postLocalDataSource.savePostImages(createdPost.id, localImagePaths)
                    }
                }
            }

            if (imageUploadError != null) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        mensajeError = "La publicación se guardó, pero hubo un error al subir las fotos: $imageUploadError"
                    )
                }
                return@launch
            }

            _uiState.update {
                it.copy(
                    isLoading = false,
                    publicacionExitosa = true,
                    mostrarAlertaExito = true
                )
            }
            onSuccess()
        }
    }

    fun onDismissAlertaExito() {
        _uiState.update { it.copy(mostrarAlertaExito = false) }
    }

    fun reiniciarEstado() {
        _uiState.value = CreatePostUiState()
        cargarAutor()
    }
}

typealias CreatePostScreenViewModel = CreatePostViewModel
typealias PostViewModel = CreatePostViewModel

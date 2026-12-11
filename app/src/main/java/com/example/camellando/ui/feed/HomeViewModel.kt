package com.example.camellando.ui.feed

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.camellando.data.local.PostLocalDataSource
import com.example.camellando.data.model.AccountStatus
import com.example.camellando.data.model.AuthSessionState
import com.example.camellando.data.model.PostComment
import com.example.camellando.data.model.Profile
import com.example.camellando.data.model.ServicePost
import com.example.camellando.data.model.UserRole
import com.example.camellando.data.repository.AuthRepository
import com.example.camellando.data.repository.NotificationRepository
import com.example.camellando.data.repository.ProfileRepository
import com.example.camellando.data.repository.ServicePostRepository
import com.example.camellando.data.repository.StorageRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val servicePostRepository: ServicePostRepository,
    private val storageRepository: StorageRepository,
    private val profileRepository: ProfileRepository,
    private val authRepository: AuthRepository,
    private val notificationRepository: NotificationRepository,
    private val postLocalDataSource: PostLocalDataSource,
    private val contentResolver: ContentResolver,
    @param:ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val profileCache = ConcurrentHashMap<String, Profile>()

    init {
        cargarFeed(forzar = true)
        observarSesion()
        observarActualizacionesPerfil()
    }

    private fun observarActualizacionesPerfil() {
        viewModelScope.launch {
            profileRepository.profileUpdates.collect { updated ->
                profileCache[updated.id] = updated
                if (_uiState.value.publicaciones.isNotEmpty()) {
                    cargarFeed(forzar = true)
                }
            }
        }
    }

    private fun observarSesion() {
        viewModelScope.launch {
            authRepository.observeSession().collect { session ->
                if (session is AuthSessionState.SignedIn) {
                    val prevUserId = _uiState.value.currentUserId
                    if (prevUserId != session.userId) {
                        profileCache.clear()
                        cargarFeed(forzar = true)
                    }
                }
            }
        }
    }

    private suspend fun preloadProfiles(userIds: List<String>) {
        val missingIds = userIds.distinct().filter { it.isNotBlank() && !profileCache.containsKey(it) }
        if (missingIds.isEmpty()) return
        val batch = profileRepository.getProfilesByIds(missingIds).getOrNull()
        if (batch != null) {
            batch.forEach { profileCache[it.id] = it }
        }
    }

    private fun resolveAvatarUrl(avatarPath: String?): String? =
        avatarPath?.takeIf { it.isNotBlank() }?.let { storageRepository.getPublicImageUrl(it) }

    private suspend fun getProfileCached(userId: String): Profile? {
        profileCache[userId]?.let { return it }
        val loaded = profileRepository.getProfile(userId).getOrNull()
        if (loaded != null) {
            profileCache[userId] = loaded
        }
        return loaded
    }

    /**
     * Consulta el feed y las interacciones compartidas (likes, comentarios, imágenes) en Supabase.
     */
    fun cargarFeed(forzar: Boolean = false) {
        if (!forzar && _uiState.value.publicaciones.isNotEmpty()) {
            return
        }

        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val currentUserId = authRepository.getCurrentUserId().getOrNull()
                val currentProfile = currentUserId?.let { getProfileCached(it) }
                val currentUserRole = currentProfile?.role
                val feedResult = servicePostRepository.getFeed()
                if (feedResult.isFailure) {
                    return@withContext FeedLoadResult(
                        currentUserId = currentUserId,
                        currentUserRole = currentUserRole,
                        servicios = emptyList(),
                        errorMessage = feedResult.exceptionOrNull()?.localizedMessage
                            ?: "Error al cargar las publicaciones."
                    )
                }

                val posts = feedResult.getOrDefault(emptyList())
                    .sortedByDescending { it.createdAt }
                preloadProfiles(posts.map { it.providerId })
                val listaServicios = coroutineScope {
                    posts.map { post ->
                        async { mapearPostAServicio(post, currentUserId, currentUserRole) }
                    }.awaitAll()
                }
                FeedLoadResult(
                    currentUserId = currentUserId,
                    currentUserRole = currentUserRole,
                    servicios = listaServicios,
                    errorMessage = null
                )
            }

            _uiState.update { state ->
                val activeCommentsPost = state.postParaComentarios?.let { modalPost ->
                    result.servicios.find { it.id == modalPost.id } ?: modalPost
                }
                val activeReactionsPost = state.postParaReacciones?.let { reactionPost ->
                    result.servicios.find { it.id == reactionPost.id } ?: reactionPost
                }
                state.copy(
                    currentUserId = result.currentUserId,
                    currentUserRole = result.currentUserRole,
                    publicaciones = if (result.errorMessage == null) result.servicios else state.publicaciones,
                    postParaComentarios = activeCommentsPost,
                    postParaReacciones = activeReactionsPost,
                    isLoading = false,
                    errorMessage = result.errorMessage
                )
            }
        }
    }

    /**
     * Control del menú de tres puntos (⋮) para publicaciones propias
     */
    fun abrirMenuOpciones(servicioId: String) {
        _uiState.update { it.copy(menuAbiertoPostId = servicioId) }
    }

    fun cerrarMenuOpciones() {
        _uiState.update { it.copy(menuAbiertoPostId = null) }
    }

    fun onEditarPublicacion(servicioId: String) {
        iniciarEdicion(servicioId)
    }

    private fun comprimirImagen(uri: Uri): ByteArray? {
        return try {
            val inputBytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(inputBytes, 0, inputBytes.size, options)

            var inSampleSize = 1
            val maxPx = 1080
            if (options.outHeight > maxPx || options.outWidth > maxPx) {
                val halfHeight = options.outHeight / 2
                val halfWidth = options.outWidth / 2
                while ((halfHeight / inSampleSize) >= maxPx || (halfWidth / inSampleSize) >= maxPx) {
                    inSampleSize *= 2
                }
            }

            val decodeOptions = BitmapFactory.Options().apply {
                this.inSampleSize = inSampleSize
            }
            val originalBitmap = BitmapFactory.decodeByteArray(inputBytes, 0, inputBytes.size, decodeOptions) ?: return null

            val finalBitmap = if (originalBitmap.width > maxPx || originalBitmap.height > maxPx) {
                val ratio = originalBitmap.width.toFloat() / originalBitmap.height.toFloat()
                val (targetWidth, targetHeight) = if (ratio > 1f) {
                    maxPx to (maxPx / ratio).toInt()
                } else {
                    (maxPx * ratio).toInt() to maxPx
                }
                val scaled = Bitmap.createScaledBitmap(originalBitmap, targetWidth, targetHeight, true)
                if (scaled != originalBitmap) originalBitmap.recycle()
                scaled
            } else {
                originalBitmap
            }

            val outputStream = ByteArrayOutputStream()
            finalBitmap.compress(Bitmap.CompressFormat.JPEG, 75, outputStream)
            finalBitmap.recycle()
            outputStream.toByteArray()
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Gestión del modal de edición de publicación (título, descripción, precio, categoría y fotos)
     */
    fun iniciarEdicion(servicioId: String) {
        val servicio = _uiState.value.publicaciones.find { it.id == servicioId } ?: return
        val precioFormateado = if (servicio.priceCents != null && servicio.priceCents > 0) {
            if (servicio.priceCents % 100L == 0L) {
                (servicio.priceCents / 100L).toString()
            } else {
                String.format(Locale.US, "%.2f", servicio.priceCents / 100.0)
            }
        } else {
            ""
        }
        val cleanDesc = servicio.rawDescription.replace(Regex("\n?Cobro:\\s*[^\n]+", RegexOption.IGNORE_CASE), "").trim()

        _uiState.update {
            it.copy(
                menuAbiertoPostId = null,
                edicionPostState = EditarPostUiState(
                    postId = servicio.id,
                    titulo = servicio.rawTitle,
                    descripcion = cleanDesc,
                    categoria = servicio.categoria,
                    precio = precioFormateado,
                    tipoTarifa = servicio.tipoTarifa.ifBlank { "Por trabajo" },
                    fotos = servicio.fotos,
                    nuevasFotos = emptyList(),
                    fotosAEliminar = emptyList()
                )
            )
        }
    }

    fun onTituloEdicionChanged(titulo: String) {
        _uiState.update { state ->
            state.copy(edicionPostState = state.edicionPostState?.copy(titulo = titulo))
        }
    }

    fun onDescripcionEdicionChanged(descripcion: String) {
        _uiState.update { state ->
            state.copy(edicionPostState = state.edicionPostState?.copy(descripcion = descripcion))
        }
    }

    fun onCategoriaEdicionChanged(categoria: String) {
        _uiState.update { state ->
            state.copy(edicionPostState = state.edicionPostState?.copy(categoria = categoria))
        }
    }

    fun onPrecioEdicionChanged(precio: String) {
        val sanitized = precio.filter { it.isDigit() || it == '.' }
        _uiState.update { state ->
            state.copy(edicionPostState = state.edicionPostState?.copy(precio = sanitized))
        }
    }

    fun onTipoTarifaEdicionChanged(tipo: String) {
        _uiState.update { state ->
            state.copy(edicionPostState = state.edicionPostState?.copy(tipoTarifa = tipo))
        }
    }

    fun onNuevasFotosEdicionAgregadas(uris: List<Uri>) {
        if (uris.isEmpty()) return
        _uiState.update { state ->
            val actual = state.edicionPostState ?: return@update state
            val espacioDisponible = (3 - actual.fotos.size).coerceAtLeast(0)
            val fotosParaAgregar = (actual.nuevasFotos + uris).distinct().take(espacioDisponible)
            val aviso = if ((actual.nuevasFotos + uris).distinct().size > espacioDisponible) {
                "Límite: máximo 3 fotos por publicación."
            } else null
            state.copy(
                edicionPostState = actual.copy(
                    nuevasFotos = fotosParaAgregar,
                    errorMessage = aviso
                )
            )
        }
    }

    fun onEliminarNuevaFotoEdicion(uri: Uri) {
        _uiState.update { state ->
            val actual = state.edicionPostState ?: return@update state
            state.copy(
                edicionPostState = actual.copy(
                    nuevasFotos = actual.nuevasFotos - uri
                )
            )
        }
    }

    fun onEliminarFotoEnEdicion(foto: FotoPostModel) {
        _uiState.update { state ->
            val actual = state.edicionPostState ?: return@update state
            state.copy(
                edicionPostState = actual.copy(
                    fotos = actual.fotos.filter { it.id != foto.id },
                    fotosAEliminar = actual.fotosAEliminar + foto
                )
            )
        }
    }

    fun cancelarEdicion() {
        _uiState.update { it.copy(edicionPostState = null) }
    }

    fun guardarEdicion() {
        val edicion = _uiState.value.edicionPostState ?: return
        _uiState.update {
            it.copy(edicionPostState = edicion.copy(isSaving = true, errorMessage = null))
        }

        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    edicion.fotosAEliminar.forEach { foto ->
                        storageRepository.deleteImage(foto.storagePath)
                        servicePostRepository.deletePostImage(foto.id)
                        postLocalDataSource.removePostImage(edicion.postId, foto.url)
                        postLocalDataSource.removePostImage(edicion.postId, foto.storagePath)
                    }

                    if (edicion.nuevasFotos.isNotEmpty()) {
                        val imagesDir = File(context.filesDir, "post_images").apply { mkdirs() }
                        val fallbackLocalPaths = mutableListOf<String>()

                        edicion.nuevasFotos.forEachIndexed { index, uri ->
                            try {
                                val compressedBytes = comprimirImagen(uri)
                                if (compressedBytes != null) {
                                    val storagePath = "posts/${edicion.postId}/img_${UUID.randomUUID()}.jpg"
                                    val uploadResult = storageRepository.uploadImage(
                                        path = storagePath,
                                        bytes = compressedBytes,
                                        contentType = "image/jpeg"
                                    )
                                    val dbImgResult = if (uploadResult.isSuccess) {
                                        servicePostRepository.addPostImage(
                                            postId = edicion.postId,
                                            storagePath = storagePath,
                                            position = edicion.fotos.size + index + 1
                                        )
                                    } else {
                                        Result.failure(uploadResult.exceptionOrNull() ?: Exception("Upload failed"))
                                    }
                                    if (dbImgResult.isFailure) {
                                        val localFile = File(imagesDir, "${edicion.postId}_edit_${index}_${UUID.randomUUID()}.jpg")
                                        localFile.writeBytes(compressedBytes)
                                        fallbackLocalPaths.add(localFile.absolutePath)
                                    }
                                }
                            } catch (_: Exception) {}
                        }

                        if (fallbackLocalPaths.isNotEmpty()) {
                            postLocalDataSource.addPostImages(edicion.postId, fallbackLocalPaths)
                        }
                    }

                    if (edicion.fotos.isEmpty() && edicion.nuevasFotos.isEmpty()) {
                        postLocalDataSource.savePostImages(edicion.postId, emptyList())
                    }

                    postLocalDataSource.savePostTarifa(edicion.postId, edicion.tipoTarifa)

                    val priceCents: Long? = edicion.precio.toDoubleOrNull()?.let {
                        (it * 100).toLong()
                    }

                    val postOriginal = servicePostRepository.getPost(edicion.postId).getOrNull()
                    if (postOriginal != null) {
                        val cleanDesc = edicion.descripcion.trim()
                        val fullDescription = buildString {
                            if (cleanDesc.isNotBlank()) {
                                append(cleanDesc)
                                append("\n")
                            }
                            append("Cobro: ${edicion.tipoTarifa}")
                        }
                        val postActualizado = postOriginal.copy(
                            title = edicion.titulo.trim().ifBlank { null },
                            description = fullDescription,
                            category = edicion.categoria,
                            priceCents = priceCents
                        )
                        servicePostRepository.updatePost(postActualizado)
                    }
                }

                _uiState.update { it.copy(edicionPostState = null) }
                cargarFeed(forzar = true)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        edicionPostState = edicion.copy(
                            isSaving = false,
                            errorMessage = e.localizedMessage ?: "Error al guardar los cambios."
                        )
                    )
                }
            }
        }
    }

    /**
     * Gestión del estado del diálogo de eliminación en el State Holder
     */
    fun solicitarEliminarPublicacion(servicioId: String) {
        _uiState.update { it.copy(menuAbiertoPostId = null, postIdParaEliminar = servicioId) }
    }

    fun cancelarEliminarPublicacion() {
        _uiState.update { it.copy(postIdParaEliminar = null) }
    }

    fun confirmarEliminarPublicacion() {
        val id = _uiState.value.postIdParaEliminar ?: return
        _uiState.update { it.copy(postIdParaEliminar = null) }
        eliminarPublicacion(id)
    }

    private fun eliminarPublicacion(servicioId: String) {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                val deleteResult = withContext(Dispatchers.IO) {
                    val images = servicePostRepository.getPostImages(servicioId).getOrDefault(emptyList())
                    images.forEach { image ->
                        storageRepository.deleteImage(image.storagePath)
                    }
                    servicePostRepository.deletePost(servicioId)
                }
                if (deleteResult.isSuccess) {
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            publicaciones = state.publicaciones.filter { it.id != servicioId },
                            errorMessage = null
                        )
                    }
                } else {
                    val err = deleteResult.exceptionOrNull()?.localizedMessage
                        ?: "No se pudo eliminar la publicación."
                    _uiState.update { it.copy(isLoading = false, errorMessage = err) }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Error al eliminar")
                }
            }
        }
    }

    private data class FeedLoadResult(
        val currentUserId: String?,
        val currentUserRole: UserRole?,
        val servicios: List<ServicioModel>,
        val errorMessage: String?
    )

    private suspend fun mapearPostAServicio(
        post: ServicePost,
        currentUserId: String?,
        currentUserRole: UserRole?
    ): ServicioModel = coroutineScope {
        val imagesDeferred = async { servicePostRepository.getPostImages(post.id) }
        val likesDeferred = async { servicePostRepository.getPostLikes(post.id) }
        val commentsDeferred = async { servicePostRepository.getPostComments(post.id) }
        val profileDeferred = async { getProfileCached(post.providerId) }
        val isSavedDeferred = async { postLocalDataSource.isPostSaved(post.id) }
        val localImagesDeferred = async { postLocalDataSource.getPostImages(post.id) }
        val localTarifaDeferred = async { postLocalDataSource.getPostTarifa(post.id) }

        val remoteImages = imagesDeferred.await().getOrDefault(emptyList()).sortedBy { it.position }
        val localImagePaths = localImagesDeferred.await()

        val remoteFotos = remoteImages
            .filter { img ->
                val path = img.storagePath
                if (path.startsWith("/") || path.startsWith("file://")) {
                    File(path.removePrefix("file://")).exists()
                } else {
                    true
                }
            }
            .map { img ->
                FotoPostModel(
                    id = img.id,
                    storagePath = img.storagePath,
                    url = storageRepository.getPublicImageUrl(img.storagePath)
                )
            }
        val localFotos = localImagePaths
            .filter { path -> File(path.removePrefix("file://")).exists() }
            .mapIndexed { index, path ->
                FotoPostModel(
                    id = "local_${post.id}_$index",
                    storagePath = path,
                    url = path
                )
            }
        val fotosList = if (remoteFotos.isNotEmpty()) {
            // Las fotos remotas en Supabase ya son la fuente de verdad; evitar mezclarlas con rutas locales
            // porque sus URLs públicas (https://...) nunca coinciden con rutas de archivo locales (/data/...).
            remoteFotos.distinctBy { it.storagePath }
        } else {
            localFotos.distinctBy { it.storagePath }
        }
        val urls = fotosList.map { it.url }
        val imagenPrincipal = urls.firstOrNull()
        val cantidadFotosStr = if (urls.isNotEmpty()) "1/${urls.size}" else "0/0"

        val profile = profileDeferred.await()
        val nombre = profile?.displayName?.ifBlank { null } ?: "Proveedor"
        val avatarUrl = resolveAvatarUrl(profile?.avatarPath)
        val profesion = profile?.occupation?.ifBlank { null }
            ?: profile?.bio?.ifBlank { null }
            ?: post.category
        val esVerificado = profile?.accountStatus == AccountStatus.ACTIVE

        val rawDesc = post.description ?: ""
        val modalityFromLocal = localTarifaDeferred.await()
        val modalityMatch = Regex("Cobro:\\s*([^\n]+)", RegexOption.IGNORE_CASE).find(rawDesc)
        val modality = modalityMatch?.groupValues?.get(1)?.trim() ?: modalityFromLocal ?: "Por trabajo"
        val cleanDesc = rawDesc.replace(Regex("\n?Cobro:\\s*[^\n]+", RegexOption.IGNORE_CASE), "").trim()

        val suffix = when {
            modality.contains("hora", ignoreCase = true) -> "/ por hora"
            modality.contains("cita", ignoreCase = true) -> "/ por cita"
            modality.contains("trabajo", ignoreCase = true) -> "/ por trabajo"
            else -> "/ $modality"
        }

        val precioStr = if (post.priceCents != null && post.priceCents > 0) {
            val amount = if (post.priceCents % 100L == 0L) {
                "$${post.priceCents / 100L}"
            } else {
                String.format(Locale.US, "$%.2f", post.priceCents / 100.0)
            }
            "$amount $suffix"
        } else {
            "A cotizar"
        }

        val likesList = likesDeferred.await().getOrDefault(emptyList())
        val isLiked = currentUserId != null && likesList.any { it.userId == currentUserId }

        val rawComments = commentsDeferred.await().getOrDefault(emptyList())
        val comentariosTree = construirHiloComentarios(rawComments, currentUserId)

        ServicioModel(
            id = post.id,
            providerId = post.providerId,
            nombreProveedor = nombre,
            avatarUrl = avatarUrl,
            profesion = profesion,
            esVerificado = esVerificado,
            tiempoPublicacion = formatearFecha(post.createdAt),
            categoria = post.category,
            precio = precioStr,
            tipoTarifa = modality,
            tituloDescripcion = post.title ?: post.category,
            descripcionDetallada = cleanDesc,
            rawTitle = post.title ?: "",
            rawDescription = cleanDesc,
            priceCents = post.priceCents,
            currency = post.currency,
            fotos = fotosList,
            imagenUri = imagenPrincipal,
            imagenesUrls = urls,
            cantidadFotos = cantidadFotosStr,
            likes = likesList.size,
            esLiked = isLiked,
            comentarios = rawComments.size,
            comentariosList = comentariosTree,
            estaDisponibleHoy = true,
            esGuardado = isSavedDeferred.await(),
            esPropia = currentUserId != null &&
                post.providerId == currentUserId &&
                currentUserRole == UserRole.PROVIDER
        )
    }

    private suspend fun construirHiloComentarios(
        comments: List<PostComment>,
        currentUserId: String?
    ): List<ComentarioModel> = coroutineScope {
        if (comments.isEmpty()) return@coroutineScope emptyList()

        val userIds = comments.map { it.userId }.distinct()
        val commentIds = comments.map { it.id }

        val profilesJob = async {
            preloadProfiles(userIds)
            userIds.filter { !profileCache.containsKey(it) }
                .map { uid -> async { getProfileCached(uid) } }
                .awaitAll()
        }
        val likesJob = async { servicePostRepository.getCommentLikes(commentIds).getOrDefault(emptyList()) }

        profilesJob.await()
        val likesByComment = likesJob.await().groupBy { it.commentId }

        val mapped = comments.map { comment ->
            val profile = profileCache[comment.userId]
            val autor = profile?.displayName?.ifBlank { null } ?: "Usuario"
            val inicial = autor.trim().firstOrNull()?.uppercase() ?: "U"
            val commentLikes = likesByComment[comment.id].orEmpty()
            ComentarioModel(
                id = comment.id,
                postId = comment.postId,
                userId = comment.userId,
                autorNombre = autor,
                autorInicial = inicial,
                autorAvatarUrl = resolveAvatarUrl(profile?.avatarPath),
                contenido = comment.content,
                parentCommentId = comment.parentCommentId,
                tiempo = formatearHoraComentario(comment.createdAt),
                esPropio = currentUserId != null && comment.userId == currentUserId,
                likesCount = commentLikes.size,
                esLiked = currentUserId != null && commentLikes.any { it.userId == currentUserId }
            )
        }

        val mappedById = mapped.associateBy { it.id }
        val repliesByParent = mapped.filter { it.parentCommentId != null }
            .map { reply ->
                val parentAuthor = mappedById[reply.parentCommentId]?.autorNombre
                reply.copy(respondiendoANombre = parentAuthor)
            }
            .groupBy { it.parentCommentId!! }

        val topLevel = mapped.filter { it.parentCommentId == null }.map { parent ->
            parent.copy(respuestas = repliesByParent[parent.id].orEmpty())
        }

        // Incluir respuestas huérfanas si algún padre fue eliminado, como nivel raíz para no perderlas
        val topLevelIds = topLevel.map { it.id }.toSet()
        val orphanedReplies = mapped.filter { it.parentCommentId != null && it.parentCommentId !in topLevelIds }

        topLevel + orphanedReplies
    }

    private fun formatearHoraComentario(isoString: String): String {
        return try {
            val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val date = parser.parse(isoString.substringBefore(".")) ?: return "Reciente"

            val localTz = TimeZone.getDefault()
            val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault()).apply { timeZone = localTz }
            val dateTimeFmt = SimpleDateFormat("dd/MM · HH:mm", Locale.getDefault()).apply { timeZone = localTz }

            val nowCal = Calendar.getInstance(localTz)
            val msgCal = Calendar.getInstance(localTz).apply { time = date }
            val isToday = nowCal.get(Calendar.YEAR) == msgCal.get(Calendar.YEAR) &&
                nowCal.get(Calendar.DAY_OF_YEAR) == msgCal.get(Calendar.DAY_OF_YEAR)

            if (isToday) timeFmt.format(date) else dateTimeFmt.format(date)
        } catch (_: Exception) {
            "Reciente"
        }
    }

    private fun formatearFecha(isoString: String): String {
        return try {
            val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val date = parser.parse(isoString.substringBefore("."))
            if (date != null) {
                val diffMillis = System.currentTimeMillis() - date.time
                val minutes = diffMillis / (1000 * 60)
                val hours = diffMillis / (1000 * 60 * 60)
                when {
                    minutes < 1 -> "Ahora"
                    hours < 1 -> "Hace ${minutes} m"
                    hours < 24 -> "Hace ${hours} h"
                    else -> "Hace ${hours / 24} d"
                }
            } else {
                "Reciente"
            }
        } catch (_: Exception) {
            "Reciente"
        }
    }

    fun onPestañaSelected(index: Int) {
        _uiState.update { it.copy(pestañaSeleccionada = index) }
    }

    fun onCategoriaSelected(categoria: String) {
        _uiState.update { it.copy(categoriaSeleccionada = categoria) }
    }

    /**
     * Guardar publicación localmente en DataStore (preferencia estrictamente local del dispositivo)
     */
    fun toggleGuardarServicio(servicioId: String) {
        viewModelScope.launch {
            val isSaved = withContext(Dispatchers.IO) {
                postLocalDataSource.toggleSave(servicioId)
            }
            _uiState.update { state ->
                val listaActualizada = state.publicaciones.map { servicio ->
                    if (servicio.id == servicioId) {
                        servicio.copy(esGuardado = isSaved)
                    } else {
                        servicio
                    }
                }
                state.copy(publicaciones = listaActualizada)
            }
        }
    }

    /**
     * Likes compartidos en Supabase (post_likes)
     */
    fun toggleLikeServicio(servicioId: String) {
        val currentState = _uiState.value
        val target = currentState.publicaciones.find { it.id == servicioId } ?: return
        val newLiked = !target.esLiked
        val newLikesCount = if (newLiked) target.likes + 1 else (target.likes - 1).coerceAtLeast(0)

        // Actualización optimista inmediata
        actualizarLikeEnEstado(servicioId, newLiked, newLikesCount)

        viewModelScope.launch {
            val syncResult: Result<Pair<Boolean, Int>> = withContext(Dispatchers.IO) {
                val userId = currentState.currentUserId ?: authRepository.getCurrentUserId().getOrNull()
                if (userId == null) {
                    return@withContext Result.failure<Pair<Boolean, Int>>(
                        IllegalStateException("Inicia sesión para dar me gusta.")
                    )
                }
                val opResult = if (newLiked) {
                    servicePostRepository.addPostLike(servicioId, userId).map { Unit }
                } else {
                    servicePostRepository.removePostLike(servicioId, userId)
                }

                // Re-sincronizar contador real desde post_likes tras la operación
                if (opResult.isSuccess) {
                    val freshLikes = servicePostRepository.getPostLikes(servicioId).getOrNull()
                    if (freshLikes != null) {
                        val syncedLiked = freshLikes.any { it.userId == userId }
                        return@withContext Result.success(Pair(syncedLiked, freshLikes.size))
                    }
                }
                opResult.map { Pair(newLiked, newLikesCount) }
            }

            if (syncResult.isSuccess) {
                val (syncedLiked, syncedCount) = syncResult.getOrThrow()
                actualizarLikeEnEstado(servicioId, syncedLiked, syncedCount)
            } else {
                // Revertir si falló la sincronización remota
                actualizarLikeEnEstado(servicioId, target.esLiked, target.likes)
                _uiState.update {
                    it.copy(errorMessage = syncResult.exceptionOrNull()?.localizedMessage ?: "No se pudo actualizar el me gusta.")
                }
            }
        }
    }

    fun darLikePorDobleToque(servicioId: String) {
        val target = _uiState.value.publicaciones.find { it.id == servicioId } ?: return
        if (!target.esLiked) {
            toggleLikeServicio(servicioId)
        }
    }

    /**
     * Lista de personas que reaccionaron a la publicación (post_likes + profiles)
     */
    fun abrirReaccionesPost(servicio: ServicioModel) {
        _uiState.update {
            it.copy(
                postParaReacciones = servicio,
                listaReaccionesPost = emptyList(),
                isCargandoReacciones = true,
                reaccionesError = null
            )
        }

        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val currentUserId = _uiState.value.currentUserId ?: authRepository.getCurrentUserId().getOrNull()
                val likesRes = servicePostRepository.getPostLikes(servicio.id)
                if (likesRes.isFailure) {
                    return@withContext Result.failure<Triple<List<ReaccionUsuarioModel>, Boolean, Int>>(
                        likesRes.exceptionOrNull() ?: Exception("No se pudieron cargar las reacciones.")
                    )
                }

                val likes = likesRes.getOrDefault(emptyList())
                    .sortedByDescending { it.createdAt }
                    .distinctBy { it.userId }
                preloadProfiles(likes.map { it.userId })
                val usuarios = coroutineScope {
                    likes.map { like ->
                        async {
                            val profile = getProfileCached(like.userId)
                            val nombre = profile?.displayName?.ifBlank { null } ?: "Usuario"
                            val inicial = nombre.trim().firstOrNull()?.uppercase() ?: "U"
                            ReaccionUsuarioModel(
                                userId = like.userId,
                                nombre = nombre,
                                inicial = inicial,
                                avatarUrl = resolveAvatarUrl(profile?.avatarPath),
                                esUsuarioActual = currentUserId != null && like.userId == currentUserId
                            )
                        }
                    }.awaitAll()
                }
                val esLikedActual = currentUserId != null && likes.any { it.userId == currentUserId }
                Result.success(Triple(usuarios, esLikedActual, likes.size))
            }

            if (result.isSuccess) {
                val (usuarios, esLikedActual, totalLikes) = result.getOrThrow()
                actualizarLikeEnEstado(servicio.id, esLikedActual, totalLikes)
                _uiState.update {
                    it.copy(
                        listaReaccionesPost = usuarios,
                        isCargandoReacciones = false,
                        reaccionesError = null
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isCargandoReacciones = false,
                        reaccionesError = result.exceptionOrNull()?.localizedMessage
                            ?: "No se pudieron cargar las reacciones."
                    )
                }
            }
        }
    }

    fun cerrarReaccionesPost() {
        _uiState.update {
            it.copy(
                postParaReacciones = null,
                listaReaccionesPost = emptyList(),
                isCargandoReacciones = false,
                reaccionesError = null
            )
        }
    }

    private fun actualizarLikeEnEstado(servicioId: String, esLiked: Boolean, likes: Int) {
        _uiState.update { state ->
            val listaActualizada = state.publicaciones.map { servicio ->
                if (servicio.id == servicioId) {
                    servicio.copy(esLiked = esLiked, likes = likes)
                } else {
                    servicio
                }
            }
            val modalActualizado = if (state.postParaComentarios?.id == servicioId) {
                state.postParaComentarios.copy(esLiked = esLiked, likes = likes)
            } else {
                state.postParaComentarios
            }
            val reaccionesModalActualizado = if (state.postParaReacciones?.id == servicioId) {
                state.postParaReacciones.copy(esLiked = esLiked, likes = likes)
            } else {
                state.postParaReacciones
            }
            state.copy(
                publicaciones = listaActualizada,
                postParaComentarios = modalActualizado,
                postParaReacciones = reaccionesModalActualizado
            )
        }
    }

    fun abrirComentariosPorPostId(postId: String) {
        val existing = _uiState.value.publicaciones.find { it.id == postId }
        if (existing != null) {
            abrirComentarios(existing)
            val parentIdsWithReplies = existing.comentariosList
                .filter { it.respuestas.isNotEmpty() }
                .map { it.id }
                .toSet()
            if (parentIdsWithReplies.isNotEmpty()) {
                _uiState.update { it.copy(comentariosConRespuestasVisibles = parentIdsWithReplies) }
            }
            return
        }

        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                val userId = _uiState.value.currentUserId ?: authRepository.getCurrentUserId().getOrNull()
                val role = userId?.let { getProfileCached(it)?.role }
                val post = servicePostRepository.getPost(postId).getOrNull() ?: return@withContext null
                mapearPostAServicio(post, userId, role)
            } ?: return@launch

            abrirComentarios(loaded)
            val parentIdsWithReplies = loaded.comentariosList
                .filter { it.respuestas.isNotEmpty() }
                .map { it.id }
                .toSet()
            if (parentIdsWithReplies.isNotEmpty()) {
                _uiState.update { it.copy(comentariosConRespuestasVisibles = parentIdsWithReplies) }
            }
        }
    }

    /**
     * Comentarios y respuestas compartidas en Supabase (post_comments)
     */
    fun abrirComentarios(servicio: ServicioModel) {
        _uiState.update {
            it.copy(
                postParaComentarios = servicio,
                comentarioDraft = "",
                comentarioRespondiendoA = null,
                comentariosConRespuestasVisibles = emptySet(),
                menuAbiertoCommentId = null,
                comentarioEditando = null,
                comentarioEditDraft = "",
                isGuardandoEdicionComentario = false,
                comentarioIdParaEliminar = null,
                isCargandoComentarios = true,
                comentariosError = null
            )
        }

        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val userId = _uiState.value.currentUserId ?: authRepository.getCurrentUserId().getOrNull()
                val commentsRes = servicePostRepository.getPostComments(servicio.id)
                if (commentsRes.isFailure) {
                    return@withContext Result.failure<Pair<Int, List<ComentarioModel>>>(
                        commentsRes.exceptionOrNull() ?: Exception("Error al cargar comentarios")
                    )
                }
                val rawComments = commentsRes.getOrDefault(emptyList())
                val tree = construirHiloComentarios(rawComments, userId)
                Result.success(Pair(rawComments.size, tree))
            }

            if (result.isSuccess) {
                val (totalCount, tree) = result.getOrThrow()
                actualizarComentariosEnEstado(servicio.id, totalCount, tree)
                _uiState.update { it.copy(isCargandoComentarios = false) }
            } else {
                _uiState.update {
                    it.copy(
                        isCargandoComentarios = false,
                        comentariosError = result.exceptionOrNull()?.localizedMessage
                            ?: "No se pudieron cargar los comentarios."
                    )
                }
            }
        }
    }

    fun cerrarComentarios() {
        _uiState.update {
            it.copy(
                postParaComentarios = null,
                comentarioDraft = "",
                comentarioRespondiendoA = null,
                comentariosConRespuestasVisibles = emptySet(),
                menuAbiertoCommentId = null,
                comentarioEditando = null,
                comentarioEditDraft = "",
                isGuardandoEdicionComentario = false,
                comentarioIdParaEliminar = null,
                isCargandoComentarios = false,
                isEnviandoComentario = false,
                comentariosError = null
            )
        }
    }

    fun toggleRespuestasVisibles(commentId: String) {
        _uiState.update { state ->
            val actual = state.comentariosConRespuestasVisibles
            val nuevo = if (commentId in actual) actual - commentId else actual + commentId
            state.copy(comentariosConRespuestasVisibles = nuevo)
        }
    }

    fun abrirMenuComentario(commentId: String) {
        _uiState.update { it.copy(menuAbiertoCommentId = commentId) }
    }

    fun cerrarMenuComentario() {
        _uiState.update { it.copy(menuAbiertoCommentId = null) }
    }

    fun iniciarEdicionComentario(comentario: ComentarioModel) {
        _uiState.update {
            it.copy(
                menuAbiertoCommentId = null,
                comentarioEditando = comentario,
                comentarioEditDraft = comentario.contenido,
                comentariosError = null
            )
        }
    }

    fun onComentarioEditDraftChanged(texto: String) {
        _uiState.update { it.copy(comentarioEditDraft = texto, comentariosError = null) }
    }

    fun cancelarEdicionComentario() {
        _uiState.update {
            it.copy(
                comentarioEditando = null,
                comentarioEditDraft = "",
                isGuardandoEdicionComentario = false
            )
        }
    }

    fun guardarEdicionComentario() {
        val state = _uiState.value
        val post = state.postParaComentarios ?: return
        val target = state.comentarioEditando ?: return
        val newContent = state.comentarioEditDraft.trim()
        if (newContent.isBlank() || state.isGuardandoEdicionComentario) return

        _uiState.update { it.copy(isGuardandoEdicionComentario = true, comentariosError = null) }

        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val userId = state.currentUserId ?: authRepository.getCurrentUserId().getOrNull()
                val updateRes = servicePostRepository.updatePostComment(target.id, newContent)
                if (updateRes.isFailure) {
                    return@withContext Result.failure<Pair<Int, List<ComentarioModel>>>(
                        updateRes.exceptionOrNull() ?: Exception("No se pudo editar el comentario.")
                    )
                }
                val updatedRaw = servicePostRepository.getPostComments(post.id).getOrDefault(emptyList())
                val tree = construirHiloComentarios(updatedRaw, userId)
                Result.success(Pair(updatedRaw.size, tree))
            }

            if (result.isSuccess) {
                val (totalCount, tree) = result.getOrThrow()
                actualizarComentariosEnEstado(post.id, totalCount, tree)
                _uiState.update {
                    it.copy(
                        comentarioEditando = null,
                        comentarioEditDraft = "",
                        isGuardandoEdicionComentario = false,
                        comentariosError = null
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isGuardandoEdicionComentario = false,
                        comentariosError = result.exceptionOrNull()?.localizedMessage
                            ?: "No se pudo actualizar el comentario."
                    )
                }
            }
        }
    }

    fun solicitarEliminarComentario(commentId: String) {
        _uiState.update {
            it.copy(
                menuAbiertoCommentId = null,
                comentarioIdParaEliminar = commentId
            )
        }
    }

    fun cancelarEliminarComentario() {
        _uiState.update { it.copy(comentarioIdParaEliminar = null) }
    }

    fun confirmarEliminarComentario() {
        val state = _uiState.value
        val post = state.postParaComentarios ?: return
        val commentId = state.comentarioIdParaEliminar ?: return

        _uiState.update { it.copy(comentarioIdParaEliminar = null, isCargandoComentarios = true, comentariosError = null) }

        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val userId = state.currentUserId ?: authRepository.getCurrentUserId().getOrNull()
                val deleteRes = servicePostRepository.deletePostComment(commentId)
                if (deleteRes.isFailure) {
                    return@withContext Result.failure<Pair<Int, List<ComentarioModel>>>(
                        deleteRes.exceptionOrNull() ?: Exception("No se pudo eliminar el comentario.")
                    )
                }
                val updatedRaw = servicePostRepository.getPostComments(post.id).getOrDefault(emptyList())
                val tree = construirHiloComentarios(updatedRaw, userId)
                Result.success(Pair(updatedRaw.size, tree))
            }

            if (result.isSuccess) {
                val (totalCount, tree) = result.getOrThrow()
                actualizarComentariosEnEstado(post.id, totalCount, tree)
                _uiState.update {
                    it.copy(
                        isCargandoComentarios = false,
                        comentarioEditando = if (it.comentarioEditando?.id == commentId) null else it.comentarioEditando
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isCargandoComentarios = false,
                        comentariosError = result.exceptionOrNull()?.localizedMessage
                            ?: "No se pudo eliminar el comentario."
                    )
                }
            }
        }
    }

    fun toggleLikeComentario(commentId: String) {
        val state = _uiState.value
        val post = state.postParaComentarios ?: return
        val targetComment = encontrarComentario(post.comentariosList, commentId) ?: return

        val newLiked = !targetComment.esLiked
        val newLikesCount = if (newLiked) targetComment.likesCount + 1 else (targetComment.likesCount - 1).coerceAtLeast(0)

        // Actualización optimista en árbol de comentarios
        actualizarLikeComentarioEnEstado(post.id, commentId, newLiked, newLikesCount)

        viewModelScope.launch {
            val syncResult: Result<Pair<Boolean, Int>> = withContext(Dispatchers.IO) {
                val userId = state.currentUserId ?: authRepository.getCurrentUserId().getOrNull()
                if (userId == null) {
                    return@withContext Result.failure(IllegalStateException("Inicia sesión para dar me gusta."))
                }
                val opResult = if (newLiked) {
                    servicePostRepository.addCommentLike(commentId, userId).map { Unit }
                } else {
                    servicePostRepository.removeCommentLike(commentId, userId)
                }

                if (opResult.isSuccess) {
                    val freshLikes = servicePostRepository.getCommentLikes(listOf(commentId)).getOrNull()
                    if (freshLikes != null) {
                        val syncedLiked = freshLikes.any { it.userId == userId }
                        return@withContext Result.success(Pair(syncedLiked, freshLikes.size))
                    }
                }
                opResult.map { Pair(newLiked, newLikesCount) }
            }

            if (syncResult.isSuccess) {
                val (syncedLiked, syncedCount) = syncResult.getOrThrow()
                actualizarLikeComentarioEnEstado(post.id, commentId, syncedLiked, syncedCount)
            } else {
                actualizarLikeComentarioEnEstado(post.id, commentId, targetComment.esLiked, targetComment.likesCount)
                _uiState.update {
                    it.copy(
                        comentariosError = syncResult.exceptionOrNull()?.localizedMessage
                            ?: "No se pudo actualizar el me gusta del comentario."
                    )
                }
            }
        }
    }

    private fun encontrarComentario(lista: List<ComentarioModel>, commentId: String): ComentarioModel? {
        for (item in lista) {
            if (item.id == commentId) return item
            item.respuestas.find { it.id == commentId }?.let { return it }
        }
        return null
    }

    private fun actualizarLikeComentarioEnEstado(
        postId: String,
        commentId: String,
        esLiked: Boolean,
        likesCount: Int
    ) {
        fun updateTree(list: List<ComentarioModel>): List<ComentarioModel> = list.map { c ->
            val updatedReplies = c.respuestas.map { r ->
                if (r.id == commentId) r.copy(esLiked = esLiked, likesCount = likesCount) else r
            }
            if (c.id == commentId) {
                c.copy(esLiked = esLiked, likesCount = likesCount, respuestas = updatedReplies)
            } else {
                c.copy(respuestas = updatedReplies)
            }
        }

        _uiState.update { state ->
            val updatedPosts = state.publicaciones.map { p ->
                if (p.id == postId) p.copy(comentariosList = updateTree(p.comentariosList)) else p
            }
            val updatedModal = state.postParaComentarios?.let { modal ->
                if (modal.id == postId) modal.copy(comentariosList = updateTree(modal.comentariosList)) else modal
            }
            state.copy(publicaciones = updatedPosts, postParaComentarios = updatedModal)
        }
    }

    fun onComentarioDraftChanged(texto: String) {
        _uiState.update { it.copy(comentarioDraft = texto, comentariosError = null) }
    }

    fun iniciarRespuestaComentario(comentario: ComentarioModel) {
        _uiState.update { state ->
            val prevPrefix = state.comentarioRespondiendoA?.let { "@${it.autorNombre} " }
            val currentDraft = state.comentarioDraft
            val cleanedDraft = if (prevPrefix != null && currentDraft.startsWith(prevPrefix)) {
                currentDraft.removePrefix(prevPrefix)
            } else {
                currentDraft
            }
            val newDraft = "@${comentario.autorNombre} " + cleanedDraft.trimStart()
            state.copy(
                comentarioRespondiendoA = comentario,
                comentarioDraft = newDraft,
                comentariosError = null
            )
        }
    }

    fun cancelarRespuestaComentario() {
        _uiState.update { state ->
            val prevPrefix = state.comentarioRespondiendoA?.let { "@${it.autorNombre}" }
            val currentDraft = state.comentarioDraft
            val cleanedDraft = if (prevPrefix != null && currentDraft.startsWith(prevPrefix)) {
                currentDraft.removePrefix(prevPrefix).trimStart()
            } else {
                currentDraft
            }
            state.copy(
                comentarioRespondiendoA = null,
                comentarioDraft = cleanedDraft
            )
        }
    }

    fun enviarComentario() {
        val state = _uiState.value
        val post = state.postParaComentarios ?: return
        val content = state.comentarioDraft.trim()
        if (content.isBlank() || state.isEnviandoComentario) return

        val replyingTo = state.comentarioRespondiendoA
        // Hilo simple de un solo nivel: si responde a una respuesta, se enlaza al comentario padre
        val parentCommentId = replyingTo?.let { target ->
            target.parentCommentId ?: target.id
        }

        _uiState.update { it.copy(isEnviandoComentario = true, comentariosError = null) }

        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val userId = state.currentUserId ?: authRepository.getCurrentUserId().getOrNull()
                if (userId == null) {
                    return@withContext Result.failure<Pair<Int, List<ComentarioModel>>>(
                        IllegalStateException("Inicia sesión para comentar.")
                    )
                }

                val createResult = servicePostRepository.addPostComment(
                    postId = post.id,
                    userId = userId,
                    content = content,
                    parentCommentId = parentCommentId
                )
                if (createResult.isFailure) {
                    return@withContext Result.failure<Pair<Int, List<ComentarioModel>>>(
                        createResult.exceptionOrNull() ?: Exception("Error al enviar comentario")
                    )
                }

                // Notificar al autor del comentario respondido y/o al dueño de la publicación
                val actorName = getProfileCached(userId)?.displayName?.ifBlank { null } ?: "Un usuario"
                val snippet = content.take(80)
                val postTitle = post.tituloDescripcion.ifBlank { post.categoria }.take(50)

                if (replyingTo != null) {
                    if (replyingTo.userId != userId) {
                        runCatching {
                            notificationRepository.createNotification(
                                recipientId = replyingTo.userId,
                                actorId = userId,
                                type = "COMMENT_REPLY",
                                title = "Respondieron a tu comentario",
                                body = "$actorName respondió a tu comentario en \"$postTitle\": \"$snippet\"",
                                relatedType = "POST",
                                relatedId = post.id
                            )
                        }
                    }
                    if (post.providerId != userId && post.providerId != replyingTo.userId) {
                        runCatching {
                            notificationRepository.createNotification(
                                recipientId = post.providerId,
                                actorId = userId,
                                type = "POST_COMMENT",
                                title = "Nuevo comentario en tu publicación",
                                body = "$actorName comentó en \"$postTitle\": \"$snippet\"",
                                relatedType = "POST",
                                relatedId = post.id
                            )
                        }
                    }
                } else if (post.providerId != userId) {
                    runCatching {
                        notificationRepository.createNotification(
                            recipientId = post.providerId,
                            actorId = userId,
                            type = "POST_COMMENT",
                            title = "Nuevo comentario en tu publicación",
                            body = "$actorName comentó en \"$postTitle\": \"$snippet\"",
                            relatedType = "POST",
                            relatedId = post.id
                        )
                    }
                }

                val updatedRaw = servicePostRepository.getPostComments(post.id).getOrDefault(emptyList())
                val tree = construirHiloComentarios(updatedRaw, userId)
                Result.success(Pair(updatedRaw.size, tree))
            }

            if (result.isSuccess) {
                val (totalCount, tree) = result.getOrThrow()
                actualizarComentariosEnEstado(post.id, totalCount, tree)
                _uiState.update {
                    val respuestasVisibles = if (parentCommentId != null) {
                        it.comentariosConRespuestasVisibles + parentCommentId
                    } else {
                        it.comentariosConRespuestasVisibles
                    }
                    it.copy(
                        comentarioDraft = "",
                        comentarioRespondiendoA = null,
                        comentariosConRespuestasVisibles = respuestasVisibles,
                        isEnviandoComentario = false,
                        comentariosError = null
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isEnviandoComentario = false,
                        comentariosError = result.exceptionOrNull()?.localizedMessage
                            ?: "No se pudo publicar el comentario."
                    )
                }
            }
        }
    }

    private fun actualizarComentariosEnEstado(
        servicioId: String,
        totalCount: Int,
        tree: List<ComentarioModel>
    ) {
        _uiState.update { state ->
            val listaActualizada = state.publicaciones.map { servicio ->
                if (servicio.id == servicioId) {
                    servicio.copy(comentarios = totalCount, comentariosList = tree)
                } else {
                    servicio
                }
            }
            val modalActualizado = if (state.postParaComentarios?.id == servicioId) {
                state.postParaComentarios.copy(comentarios = totalCount, comentariosList = tree)
            } else {
                state.postParaComentarios
            }
            state.copy(
                publicaciones = listaActualizada,
                postParaComentarios = modalActualizado
            )
        }
    }

    fun mostrarAlertaPublicacionCreada() {
        _uiState.update { it.copy(mostrarAlertaCreada = true) }
        cargarFeed(forzar = true)
    }

    fun ocultarAlertaPublicacionCreada() {
        _uiState.update { it.copy(mostrarAlertaCreada = false) }
    }
}

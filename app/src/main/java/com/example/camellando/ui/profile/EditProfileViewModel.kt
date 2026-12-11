package com.example.camellando.ui.profile

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.camellando.data.local.AccountProfileLocalDataSource
import com.example.camellando.data.mock.listaExperiencia
import com.example.camellando.data.mock.listaOficios
import com.example.camellando.data.model.Profile
import com.example.camellando.data.model.UserRole
import com.example.camellando.data.repository.AuthRepository
import com.example.camellando.data.repository.PortfolioRepository
import com.example.camellando.data.repository.ProfileRepository
import com.example.camellando.data.repository.StorageRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.UUID
import javax.inject.Inject

const val MAX_PORTFOLIO_PHOTOS = 5

data class EditProfileUiState(
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val role: UserRole = UserRole.CLIENT,
    val email: String = "",
    val displayName: String = "",
    val bio: String = "",
    val location: String = "",
    val birthDateDisplay: String = "",
    val identification: String = "",
    val occupation: String = "",
    val experienceYears: String = "",
    val minPriceText: String = "",
    val maxPriceText: String = "",
    val currentAvatarUrl: String? = null,
    val pendingAvatarUri: Uri? = null,
    val removeAvatarRequested: Boolean = false,
    val isPortfolioLoading: Boolean = false,
    val isAddingPortfolioItem: Boolean = false,
    val portfolioTitle: String = "",
    val portfolioDescription: String = "",
    val selectedPortfolioPhotos: List<Uri> = emptyList(),
    val portfolioItems: List<ProviderPortfolioItem> = emptyList(),
    val portfolioErrorMessage: String? = null,
    val portfolioSuccessMessage: String? = null,
    val errorMessage: String? = null,
    val saveSucceeded: Boolean = false
)

@HiltViewModel
class EditProfileViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
    private val portfolioRepository: PortfolioRepository,
    private val storageRepository: StorageRepository,
    private val accountProfileLocalDataSource: AccountProfileLocalDataSource,
    private val contentResolver: ContentResolver
) : ViewModel() {

    private val _uiState = MutableStateFlow(EditProfileUiState())
    val uiState: StateFlow<EditProfileUiState> = _uiState.asStateFlow()

    private var originalProfile: Profile? = null

    val cantonesDisponibles: List<String> = listOf(
        "Manta", "Portoviejo", "Jaramijó", "Montecristi", "Chone", "Otro"
    )
    val oficiosDisponibles: List<String> = listaOficios
    val experienciaDisponible: List<String> = listaExperiencia

    init {
        loadCurrentProfile()
    }

    fun loadCurrentProfile() {
        _uiState.update { it.copy(isLoading = true, errorMessage = null, saveSucceeded = false) }
        viewModelScope.launch {
            val userId = authRepository.getCurrentUserId().getOrNull()
            if (userId == null) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = "Inicia sesión para editar tu perfil.")
                }
                return@launch
            }

            val email = authRepository.getCurrentUserEmail()
                ?: accountProfileLocalDataSource.getAccountEmail(userId)
                ?: ""

            val profileRes = withContext(Dispatchers.IO) { profileRepository.getProfile(userId) }
            profileRes
                .onSuccess { profile ->
                    originalProfile = profile
                    val avatarUrl = profile.avatarPath?.takeIf { it.isNotBlank() }?.let {
                        storageRepository.getPublicImageUrl(it)
                    }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            role = profile.role,
                            email = email,
                            displayName = profile.displayName,
                            bio = profile.bio.orEmpty(),
                            location = profile.location.orEmpty(),
                            birthDateDisplay = profile.birthDate.toDisplayDate(),
                            identification = profile.identification.orEmpty(),
                            occupation = profile.occupation.orEmpty(),
                            experienceYears = profile.experienceYears.orEmpty(),
                            minPriceText = profile.minPrice?.let(::formatPriceInput).orEmpty(),
                            maxPriceText = profile.maxPrice?.let(::formatPriceInput).orEmpty(),
                            currentAvatarUrl = avatarUrl,
                            pendingAvatarUri = null,
                            removeAvatarRequested = false,
                            isPortfolioLoading = profile.role == UserRole.PROVIDER,
                            portfolioItems = emptyList(),
                            portfolioErrorMessage = null,
                            errorMessage = null
                        )
                    }
                    if (profile.role == UserRole.PROVIDER) {
                        viewModelScope.launch { loadPortfolioItems(profile.id) }
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.localizedMessage ?: "No se pudo cargar tu perfil."
                        )
                    }
                }
        }
    }

    fun onDisplayNameChanged(value: String) = updateForm { copy(displayName = value) }
    fun onBioChanged(value: String) = updateForm { copy(bio = value) }
    fun onLocationChanged(value: String) = updateForm { copy(location = value) }
    fun onBirthDateChanged(value: String) = updateForm { copy(birthDateDisplay = value) }
    fun onIdentificationChanged(value: String) = updateForm { copy(identification = value) }
    fun onOccupationChanged(value: String) = updateForm { copy(occupation = value) }
    fun onExperienceYearsChanged(value: String) = updateForm { copy(experienceYears = value) }

    fun onMinPriceChanged(value: String) {
        val sanitized = value.filter { it.isDigit() || it == '.' }
        updateForm { copy(minPriceText = sanitized) }
    }

    fun onMaxPriceChanged(value: String) {
        val sanitized = value.filter { it.isDigit() || it == '.' }
        updateForm { copy(maxPriceText = sanitized) }
    }

    fun onAvatarSelected(uri: Uri?) {
        if (uri == null) return
        updateForm { copy(pendingAvatarUri = uri, removeAvatarRequested = false) }
    }

    fun onRemoveAvatar() {
        updateForm { copy(pendingAvatarUri = null, currentAvatarUrl = null, removeAvatarRequested = true) }
    }

    fun onPortfolioTitleChanged(value: String) {
        _uiState.update { it.copy(portfolioTitle = value, portfolioErrorMessage = null, portfolioSuccessMessage = null) }
    }

    fun onPortfolioDescriptionChanged(value: String) {
        _uiState.update { it.copy(portfolioDescription = value, portfolioErrorMessage = null, portfolioSuccessMessage = null) }
    }

    fun onPortfolioPhotosSelected(uris: List<Uri>) {
        _uiState.update {
            it.copy(
                selectedPortfolioPhotos = uris.distinct().take(MAX_PORTFOLIO_PHOTOS),
                portfolioErrorMessage = null,
                portfolioSuccessMessage = null
            )
        }
    }

    fun removeSelectedPortfolioPhoto(uri: Uri) {
        _uiState.update {
            it.copy(selectedPortfolioPhotos = it.selectedPortfolioPhotos - uri)
        }
    }

    fun addPortfolioItem() {
        val current = _uiState.value
        val profile = originalProfile
        if (profile?.role != UserRole.PROVIDER || current.isAddingPortfolioItem) return
        if (current.portfolioTitle.isBlank()) {
            _uiState.update { it.copy(portfolioErrorMessage = "Escribe el nombre del trabajo.") }
            return
        }
        if (current.selectedPortfolioPhotos.isEmpty()) {
            _uiState.update { it.copy(portfolioErrorMessage = "Selecciona al menos una foto del trabajo.") }
            return
        }
        if (current.isPortfolioLoading) return

        _uiState.update {
            it.copy(
                isAddingPortfolioItem = true,
                portfolioErrorMessage = null,
                portfolioSuccessMessage = null
            )
        }
        viewModelScope.launch {
            var createdItemId: String? = null
            val uploadedImagePaths = mutableListOf<String>()
            try {
                val portfolio = withContext(Dispatchers.IO) {
                    portfolioRepository.getPortfolioByProvider(profile.id).getOrThrow()
                        ?: portfolioRepository.createPortfolio(
                            providerId = profile.id,
                            title = "Portafolio de ${profile.displayName}",
                            description = null
                        ).getOrThrow()
                }
                val existingItems = withContext(Dispatchers.IO) {
                    portfolioRepository.getItems(portfolio.id).getOrThrow()
                }
                val item = withContext(Dispatchers.IO) {
                    portfolioRepository.createItem(
                        portfolioId = portfolio.id,
                        servicePostId = null,
                        title = current.portfolioTitle.trim(),
                        description = current.portfolioDescription.trim().ifBlank { null },
                        position = (existingItems.maxOfOrNull { it.position } ?: -1) + 1
                    ).getOrThrow()
                }
                createdItemId = item.id

                current.selectedPortfolioPhotos.forEachIndexed { index, uri ->
                    val bytes = withContext(Dispatchers.IO) { compressPortfolioPhoto(uri) }
                        ?: error("No se pudo procesar una de las fotos seleccionadas.")
                    val storagePath = "portfolios/${profile.id}/${item.id}/${UUID.randomUUID()}.jpg"
                    val uploadedPath = withContext(Dispatchers.IO) {
                        storageRepository.uploadImage(storagePath, bytes, "image/jpeg").getOrThrow()
                    }
                    uploadedImagePaths.add(uploadedPath)
                    withContext(Dispatchers.IO) {
                        portfolioRepository.addItemImage(item.id, uploadedPath, index).getOrThrow()
                    }
                }

                loadPortfolioItems(profile.id)
                _uiState.update {
                    it.copy(
                        isAddingPortfolioItem = false,
                        portfolioTitle = "",
                        portfolioDescription = "",
                        selectedPortfolioPhotos = emptyList(),
                        portfolioSuccessMessage = "Trabajo agregado al portafolio."
                    )
                }
            } catch (error: Exception) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                val itemCleanupFailed = createdItemId?.let { itemId ->
                    withContext(Dispatchers.IO) { portfolioRepository.deleteItem(itemId) }.isFailure
                } ?: false
                val storageCleanupFailed = uploadedImagePaths.map { path ->
                    withContext(Dispatchers.IO) { storageRepository.deleteImage(path) }.isFailure
                }.any { it }
                val cleanupMessage = if (storageCleanupFailed || itemCleanupFailed) {
                    " No se pudo limpiar todo el contenido parcial; revisa el portafolio antes de reintentar."
                } else {
                    ""
                }
                _uiState.update {
                    it.copy(
                        isAddingPortfolioItem = false,
                        portfolioErrorMessage = (error.localizedMessage
                            ?: "No se pudo agregar el trabajo al portafolio.") + cleanupMessage
                    )
                }
            }
        }
    }

    private suspend fun loadPortfolioItems(providerId: String) {
        _uiState.update { it.copy(isPortfolioLoading = true, portfolioErrorMessage = null) }
        val portfolioResult = withContext(Dispatchers.IO) {
            portfolioRepository.getPortfolioByProvider(providerId)
        }
        val portfolio = portfolioResult.getOrElse { error ->
            _uiState.update {
                it.copy(
                    isPortfolioLoading = false,
                    portfolioErrorMessage = error.localizedMessage ?: "No se pudo cargar el portafolio."
                )
            }
            return
        }
        if (portfolio == null) {
            _uiState.update { it.copy(isPortfolioLoading = false, portfolioItems = emptyList()) }
            return
        }

        val itemsResult = withContext(Dispatchers.IO) {
            portfolioRepository.getItems(portfolio.id)
        }
        val items = itemsResult.getOrElse { error ->
            _uiState.update {
                it.copy(
                    isPortfolioLoading = false,
                    portfolioErrorMessage = error.localizedMessage ?: "No se pudieron cargar los trabajos."
                )
            }
            return
        }

        var imageLoadError: String? = null
        val loadedItems = items.sortedBy { it.position }.map { item ->
            val imagesResult = withContext(Dispatchers.IO) {
                portfolioRepository.getItemImages(item.id)
            }
            val imageUrls = imagesResult.getOrNull()
                ?.sortedBy { it.position }
                ?.map { storageRepository.getPublicImageUrl(it.storagePath) }
                .orEmpty()
            if (imagesResult.isFailure) {
                imageLoadError = "Algunas fotos del portafolio no se pudieron cargar."
            }
            ProviderPortfolioItem(
                id = item.id,
                title = item.title?.ifBlank { null } ?: "Trabajo realizado",
                description = item.description.orEmpty(),
                imageUrls = imageUrls
            )
        }
        _uiState.update {
            it.copy(
                isPortfolioLoading = false,
                portfolioItems = loadedItems,
                portfolioErrorMessage = imageLoadError
            )
        }
    }

    fun saveProfile() {
        val current = _uiState.value
        val base = originalProfile
        if (base == null || current.isSaving) return

        val trimmedName = current.displayName.trim()
        if (trimmedName.isBlank()) {
            _uiState.update { it.copy(errorMessage = "El nombre completo no puede estar vacío.") }
            return
        }

        val birthDateIso = if (current.birthDateDisplay.isBlank()) {
            null
        } else {
            current.birthDateDisplay.trim().toIsoDate() ?: run {
                _uiState.update {
                    it.copy(errorMessage = "La fecha de nacimiento debe tener formato DD/MM/AAAA.")
                }
                return
            }
        }

        var parsedMin: Double? = base.minPrice
        var parsedMax: Double? = base.maxPrice
        if (base.role == UserRole.PROVIDER) {
            if (current.occupation.isBlank()) {
                _uiState.update { it.copy(errorMessage = "Selecciona tu oficio principal.") }
                return
            }
            val hasMin = current.minPriceText.isNotBlank()
            val hasMax = current.maxPriceText.isNotBlank()
            if (hasMin || hasMax) {
                val minVal = current.minPriceText.toDoubleOrNull()
                val maxVal = current.maxPriceText.toDoubleOrNull()
                if (minVal == null || maxVal == null || minVal < 0 || maxVal <= minVal) {
                    _uiState.update {
                        it.copy(errorMessage = "Ingresa un rango de precios válido (mínimo menor que máximo).")
                    }
                    return
                }
                parsedMin = minVal
                parsedMax = maxVal
            } else {
                parsedMin = null
                parsedMax = null
            }
        }

        _uiState.update { it.copy(isSaving = true, errorMessage = null, saveSucceeded = false) }

        viewModelScope.launch {
            val previousAvatarPath = base.avatarPath
            var newlyUploadedAvatarPath: String? = null
            val finalAvatarPath: String? = when {
                current.pendingAvatarUri != null -> {
                    val bytes = withContext(Dispatchers.IO) { compressAvatar(current.pendingAvatarUri) }
                    if (bytes == null) {
                        _uiState.update {
                            it.copy(isSaving = false, errorMessage = "No se pudo procesar la imagen seleccionada.")
                        }
                        return@launch
                    }
                    val uploadPath = "avatars/${base.id}/${UUID.randomUUID()}.jpg"
                    val uploadRes = withContext(Dispatchers.IO) {
                        storageRepository.uploadImage(uploadPath, bytes, "image/jpeg")
                    }
                    if (uploadRes.isFailure) {
                        _uiState.update {
                            it.copy(
                                isSaving = false,
                                errorMessage = "No se pudo subir la foto de perfil. ${uploadRes.exceptionOrNull()?.localizedMessage.orEmpty()}"
                            )
                        }
                        return@launch
                    }
                    newlyUploadedAvatarPath = uploadRes.getOrThrow()
                    newlyUploadedAvatarPath
                }
                current.removeAvatarRequested -> null
                else -> previousAvatarPath
            }

            val updated = base.copy(
                displayName = trimmedName,
                bio = current.bio.trim().ifBlank { null },
                avatarPath = finalAvatarPath,
                location = current.location.trim().ifBlank { null },
                birthDate = birthDateIso,
                identification = current.identification.trim().ifBlank { null },
                occupation = if (base.role == UserRole.PROVIDER) {
                    current.occupation.trim().ifBlank { null }
                } else {
                    base.occupation
                },
                experienceYears = if (base.role == UserRole.PROVIDER) {
                    current.experienceYears.trim().ifBlank { null }
                } else {
                    base.experienceYears
                },
                minPrice = if (base.role == UserRole.PROVIDER) parsedMin else base.minPrice,
                maxPrice = if (base.role == UserRole.PROVIDER) parsedMax else base.maxPrice
            )

            val updateResult = withContext(Dispatchers.IO) { profileRepository.updateProfile(updated) }
            updateResult
                .onSuccess { savedProfile ->
                    originalProfile = savedProfile
                    if ((newlyUploadedAvatarPath != null || current.removeAvatarRequested) &&
                        !previousAvatarPath.isNullOrBlank() &&
                        previousAvatarPath != savedProfile.avatarPath
                    ) {
                        withContext(Dispatchers.IO) { storageRepository.deleteImage(previousAvatarPath) }
                    }
                    val newAvatarUrl = savedProfile.avatarPath?.takeIf { it.isNotBlank() }?.let {
                        storageRepository.getPublicImageUrl(it)
                    }
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            currentAvatarUrl = newAvatarUrl,
                            pendingAvatarUri = null,
                            removeAvatarRequested = false,
                            errorMessage = null,
                            saveSucceeded = true
                        )
                    }
                }
                .onFailure { error ->
                    if (newlyUploadedAvatarPath != null) {
                        withContext(Dispatchers.IO) { storageRepository.deleteImage(newlyUploadedAvatarPath) }
                    }
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = error.localizedMessage ?: "No se pudieron guardar los cambios."
                        )
                    }
                }
        }
    }

    fun onSaveHandled() {
        _uiState.update { it.copy(saveSucceeded = false) }
    }

    private fun updateForm(transform: EditProfileUiState.() -> EditProfileUiState) {
        _uiState.update { it.transform().copy(errorMessage = null, saveSucceeded = false) }
    }

    private fun compressAvatar(uri: Uri): ByteArray? = runCatching {
        val raw = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
        val maxPx = 720
        var sample = 1
        while ((bounds.outWidth / sample) > maxPx * 2 || (bounds.outHeight / sample) > maxPx * 2) {
            sample *= 2
        }
        val decoded = BitmapFactory.decodeByteArray(
            raw, 0, raw.size, BitmapFactory.Options().apply { inSampleSize = sample }
        ) ?: return null
        val scaled = if (decoded.width > maxPx || decoded.height > maxPx) {
            val ratio = decoded.width.toFloat() / decoded.height.toFloat()
            val (w, h) = if (ratio > 1f) maxPx to (maxPx / ratio).toInt() else (maxPx * ratio).toInt() to maxPx
            Bitmap.createScaledBitmap(decoded, w.coerceAtLeast(1), h.coerceAtLeast(1), true).also {
                if (it != decoded) decoded.recycle()
            }
        } else {
            decoded
        }
        ByteArrayOutputStream().use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 80, out)
            scaled.recycle()
            out.toByteArray()
        }
    }.getOrNull()

    private fun compressPortfolioPhoto(uri: Uri): ByteArray? = runCatching {
        val raw = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
        val maxPx = 1280
        var sample = 1
        while ((bounds.outWidth / sample) > maxPx * 2 || (bounds.outHeight / sample) > maxPx * 2) {
            sample *= 2
        }
        val decoded = BitmapFactory.decodeByteArray(
            raw, 0, raw.size, BitmapFactory.Options().apply { inSampleSize = sample }
        ) ?: return null
        val scaled = if (decoded.width > maxPx || decoded.height > maxPx) {
            val ratio = decoded.width.toFloat() / decoded.height.toFloat()
            val (width, height) = if (ratio > 1f) {
                maxPx to (maxPx / ratio).toInt()
            } else {
                (maxPx * ratio).toInt() to maxPx
            }
            Bitmap.createScaledBitmap(decoded, width.coerceAtLeast(1), height.coerceAtLeast(1), true)
                .also { if (it != decoded) decoded.recycle() }
        } else {
            decoded
        }
        ByteArrayOutputStream().use { output ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, output)
            scaled.recycle()
            output.toByteArray()
        }
    }.getOrNull()

    private fun formatPriceInput(value: Double): String =
        if (value % 1.0 == 0.0) value.toInt().toString() else String.format(Locale.US, "%.2f", value)

    private fun String.toIsoDate(): String? = runCatching {
        val parser = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).apply { isLenient = false }
        val date = parser.parse(this) ?: return null
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)
    }.getOrNull()

    private fun String?.toDisplayDate(): String = runCatching {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        val date = parser.parse(this ?: return "") ?: return ""
        SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(date)
    }.getOrDefault("")
}

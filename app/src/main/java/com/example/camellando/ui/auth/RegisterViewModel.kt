
package com.example.camellando.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.camellando.data.model.ProviderRegistrationDetails
import com.example.camellando.data.model.UserRole
import com.example.camellando.data.repository.AuthRepository
import com.example.camellando.data.repository.EmailAlreadyRegisteredException
import com.example.camellando.data.repository.IdentificationAlreadyRegisteredException
import com.example.camellando.data.repository.ProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

@HiltViewModel
class RegisterViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(RegisterUiState())
    val uiState: StateFlow<RegisterUiState> = _uiState.asStateFlow()

    fun onNombreChanged(v: String) = updateForm { copy(nombre = v) }
    fun onApellidoChanged(v: String) = updateForm { copy(apellido = v) }
    fun onNacimientoChanged(v: String) = updateForm { copy(nacimiento = v) }
    fun onIdentificacionChanged(v: String) = updateForm { copy(identificacion = v) }
    fun onCorreoChanged(v: String) = updateForm { copy(correo = v) }
    fun onContrasenaChanged(v: String) = updateForm { copy(contrasena = v) }
    fun onRepetirContrasenaChanged(v: String) = updateForm { copy(repetirContrasena = v) }

    fun startGoogleProfileCompletion() {
        _uiState.update {
            it.copy(
                isGoogleProfileCompletion = true,
                isProfileLoading = true,
                registerSucceeded = false,
                successRole = null,
                emailErrorMessage = null,
                birthDateErrorMessage = null,
                identificationErrorMessage = null
            )
        }
        viewModelScope.launch {
            val userId = authRepository.getCurrentUserId().getOrNull()
            val email = authRepository.getCurrentUserEmail().orEmpty()
            val profile = userId?.let { profileRepository.getProfile(it).getOrNull() }
            if (profile == null) {
                _uiState.update {
                    it.copy(
                        isProfileLoading = false,
                        errorMessage = "No se pudo cargar tu perfil de Google. Intenta iniciar sesión nuevamente."
                    )
                }
                return@launch
            }

            val nameParts = profile.displayName.trim().split(Regex("\\s+"), limit = 2)
            _uiState.update {
                it.copy(
                    nombre = nameParts.firstOrNull().orEmpty(),
                    apellido = nameParts.getOrNull(1).orEmpty(),
                    correo = email,
                    nacimiento = profile.birthDate.toDisplayDate(),
                    identificacion = profile.identification.orEmpty(),
                    isGoogleProfileCompletion = true,
                    isProfileLoading = false,
                    errorMessage = null
                )
            }
        }
    }

    fun cancelGoogleProfileCompletion() {
        _uiState.update {
            it.copy(isGoogleProfileCompletion = false, isProfileLoading = false)
        }
    }

    fun onRegistrationNavigationHandled() {
        _uiState.update {
            it.copy(
                registerSucceeded = false,
                successRole = null,
                requiresEmailConfirmation = false,
                isGoogleProfileCompletion = false,
                isProfileLoading = false,
                emailErrorMessage = null,
                birthDateErrorMessage = null,
                identificationErrorMessage = null
            )
        }
    }

    fun validateCommonFields(): Boolean {
        val state = _uiState.value
        val email = state.correo.trim()
        val identification = state.identificacion
        val birthDate = state.nacimiento.toIsoDate()
        val birthDateError = when {
            state.nacimiento.isBlank() -> null
            birthDate == null -> "La fecha de nacimiento no tiene un formato válido."
            !birthDate.isAtLeastRequiredAge() -> "Debes tener al menos 18 años para crear una cuenta."
            else -> null
        }

        val requiredFieldsError = when {
            state.nombre.isBlank() || state.apellido.isBlank() ||
                state.nacimiento.isBlank() ||
                state.identificacion.isBlank() || email.isBlank() || (!state.isGoogleProfileCompletion && (
                state.contrasena.isBlank()
                )) ->
                "Completa todos los campos obligatorios."

            else -> null
        }

        val emailError = if (email.isBlank()) {
            if (state.isGoogleProfileCompletion) "No se pudo obtener el correo de Google." else null
        } else {
            when {
                !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches() ->
                    "Ingresa un correo válido."

                /*validar que el correo termne en @gmail.com
                !email.endsWith("@gmail.com", ignoreCase = true) ->
                    "El correo debe terminar en @gmail.com."*/

                else -> null
            }
        }
        val identificationError = identification.takeIf(String::isNotBlank)
            ?.let(::validateEcuadorianIdentification)

        if (requiredFieldsError != null || birthDateError != null || emailError != null || identificationError != null) {
            _uiState.update {
                it.copy(
                    errorMessage = requiredFieldsError,
                    birthDateErrorMessage = birthDateError,
                    emailErrorMessage = emailError,
                    identificationErrorMessage = identificationError,
                    passwordErrorMessage = null,
                    repeatPasswordErrorMessage = null,
                    registerSucceeded = false
                )
            }
            return false
        }

        if (!state.isGoogleProfileCompletion) {
            val passwordError = validatePassword(state.contrasena)
            val repeatPasswordError = when {
                state.repetirContrasena.isBlank() -> "Confirma tu contraseña."
                state.contrasena != state.repetirContrasena -> "Las contraseñas no coinciden."
                else -> null
            }
            if (passwordError != null || repeatPasswordError != null) {
                _uiState.update {
                    it.copy(
                        errorMessage = null,
                        birthDateErrorMessage = null,
                        emailErrorMessage = null,
                        identificationErrorMessage = null,
                        passwordErrorMessage = passwordError,
                        repeatPasswordErrorMessage = repeatPasswordError,
                        registerSucceeded = false
                    )
                }
                return false
            }
        }

        _uiState.update {
            it.copy(
                errorMessage = null,
                birthDateErrorMessage = null,
                emailErrorMessage = null,
                identificationErrorMessage = null,
                passwordErrorMessage = null,
                repeatPasswordErrorMessage = null
            )
        }
        return true
    }

    fun registerClient() {
        if (validateCommonFields()) submitRegistration(UserRole.CLIENT)
    }

    fun registerProvider(details: ProviderRegistrationDetails) {
        if (validateCommonFields()) submitRegistration(UserRole.PROVIDER, details)
    }

    private fun submitRegistration(
        role: UserRole,
        providerDetails: ProviderRegistrationDetails? = null
    ) {
        val state = _uiState.value
        val email = state.correo.trim()
        val displayName = "${state.nombre.trim()} ${state.apellido.trim()}"
        val birthDate = requireNotNull(state.nacimiento.toIsoDate())

        if (state.isGoogleProfileCompletion) {
            completeGoogleProfile(role, providerDetails, state, birthDate)
            return
        }

        _uiState.update {
            it.copy(
                isLoading = true,
                errorMessage = null,
                birthDateErrorMessage = null,
                registerSucceeded = false,
                requiresEmailConfirmation = false
            )
        }
        viewModelScope.launch {
            authRepository.signUp(
                email = email,
                password = state.contrasena,
                displayName = displayName,
                role = role,
                location = LOCATION_MANTA,
                birthDate = birthDate,
                identification = state.identificacion.trim(),
                occupation = providerDetails?.occupation,
                experienceYears = providerDetails?.experienceYears,
                minPrice = providerDetails?.minPrice,
                maxPrice = providerDetails?.maxPrice
            ).onSuccess { createdUserId ->
                val activeUserId = authRepository.getCurrentUserId().getOrNull()
                if (activeUserId != null) {
                    profileRepository.ensureProfileExistsFromAuth(activeUserId)
                }
                val requiresEmailConfirmation = activeUserId == null
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        registerSucceeded = true,
                        successRole = role,
                        requiresEmailConfirmation = requiresEmailConfirmation
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        identificationErrorMessage = if (error is IdentificationAlreadyRegisteredException) {
                            "Esta cédula ya está registrada."
                        } else null,
                        emailErrorMessage = if (error is EmailAlreadyRegisteredException) {
                            "Este correo ya está registrado. Inicia sesión con esa cuenta."
                        } else null,
                        errorMessage = if (
                            error is EmailAlreadyRegisteredException ||
                            error is IdentificationAlreadyRegisteredException
                        ) null else
                            "No se pudo crear la cuenta. Verifica tus datos e inténtalo de nuevo."
                    )
                }
            }
        }
    }

    private fun completeGoogleProfile(
        role: UserRole,
        providerDetails: ProviderRegistrationDetails?,
        state: RegisterUiState,
        birthDate: String
    ) {
        _uiState.update {
            it.copy(isLoading = true, errorMessage = null, registerSucceeded = false)
        }
        viewModelScope.launch {
            val userId = authRepository.getCurrentUserId().getOrNull()
            val profile = userId?.let { profileRepository.getProfile(it).getOrNull() }
            if (profile == null) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = "No se encontró el perfil de esta cuenta.")
                }
                return@launch
            }

            val updatedProfile = profile.copy(
                displayName = "${state.nombre.trim()} ${state.apellido.trim()}",
                role = role,
                location = LOCATION_MANTA,
                birthDate = birthDate,
                identification = state.identificacion.trim(),
                occupation = providerDetails?.occupation,
                experienceYears = providerDetails?.experienceYears,
                minPrice = providerDetails?.minPrice,
                maxPrice = providerDetails?.maxPrice
            )
            profileRepository.updateProfile(updatedProfile)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            registerSucceeded = true,
                            successRole = role,
                            requiresEmailConfirmation = false
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            identificationErrorMessage = if (error is IdentificationAlreadyRegisteredException) {
                                "Esta cédula ya está registrada."
                            } else null,
                            errorMessage = if (error is IdentificationAlreadyRegisteredException) null else
                                "No se pudo guardar tu perfil. ${error.localizedMessage.orEmpty()}"
                        )
                    }
                }
        }
    }

    private fun updateForm(transform: RegisterUiState.() -> RegisterUiState) {
        _uiState.update {
            val updatedState = it.transform()
            updatedState.copy(
                errorMessage = null,
                birthDateErrorMessage = if (updatedState.nacimiento != it.nacimiento) null else it.birthDateErrorMessage,
                emailErrorMessage = null,
                identificationErrorMessage = null,
                passwordErrorMessage = null,
                repeatPasswordErrorMessage = null,
                registerSucceeded = false
            )
        }
    }

    private fun validatePassword(password: String): String? = when {
        password != password.trim() ->
            "La contraseña no debe empezar ni terminar con espacios."

        password.length < MIN_PASSWORD_LENGTH ->
            "La contraseña debe tener al menos $MIN_PASSWORD_LENGTH caracteres."

        password.none(Char::isUpperCase) ->
            "Incluye al menos una letra mayúscula."

        password.none(Char::isLowerCase) ->
            "Incluye al menos una letra minúscula."

        password.none(Char::isDigit) ->
            "Incluye al menos un número."

        password.none { !it.isLetterOrDigit() && !it.isWhitespace() } ->
            "Incluye al menos un carácter especial, como !, @ o #."

        else -> null
    }

    private fun validateEcuadorianIdentification(identification: String): String? {
        if (identification.length != CEDULA_LENGTH || identification.any { it !in '0'..'9' }) {
            return "La identificación debe tener exactamente 10 dígitos."
        }

        val digits = identification.map { it.digitToInt() }
        val sum = digits.take(CEDULA_LENGTH - 1).mapIndexed { index, digit ->
            if (index % 2 == 0) {
                val doubled = digit * 2
                if (doubled > 9) doubled - 9 else doubled
            } else {
                digit
            }
        }.sum()
        val expectedCheckDigit = (10 - (sum % 10)) % 10

        return if (digits.last() == expectedCheckDigit) {
            null
        } else {
            "La identificación no es válida. Revisa el dígito verificador."
        }
    }

    private fun String.toIsoDate(): String? = runCatching {
        val formatter = java.time.format.DateTimeFormatter.ofPattern("dd/MM/uuuu")
            .withResolverStyle(java.time.format.ResolverStyle.STRICT)
        java.time.LocalDate.parse(this, formatter).toString()
    }.getOrNull()

    private fun String.isAtLeastRequiredAge(): Boolean = runCatching {
        val birthDate = java.time.LocalDate.parse(this)
        val today = java.time.LocalDate.now(java.time.ZoneId.of("America/Guayaquil"))
        !birthDate.isAfter(today) &&
            java.time.Period.between(birthDate, today).years >= MINIMUM_REGISTRATION_AGE
    }.getOrDefault(false)

    private fun String?.toDisplayDate(): String = runCatching {
        val formatter = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        formatter.isLenient = false
        val parsed = formatter.parse(this ?: return "") ?: return ""
        java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault()).format(parsed)
    }.getOrDefault("")

    private companion object {
        const val LOCATION_MANTA = "Manta"
        const val MIN_PASSWORD_LENGTH = 8
        const val CEDULA_LENGTH = 10
        const val MINIMUM_REGISTRATION_AGE = 18
    }
}

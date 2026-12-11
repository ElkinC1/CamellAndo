package com.example.camellando.data.repository.remote

import com.example.camellando.data.model.AuthSessionState
import com.example.camellando.data.model.UserRole
import com.example.camellando.data.model.dto.CreateProfileDto
import com.example.camellando.data.repository.AuthRepository
import com.example.camellando.data.repository.EmailAlreadyRegisteredException
import com.example.camellando.data.repository.asIdentificationAlreadyRegistered
import com.example.camellando.data.repository.repositorySafeCall
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class SupabaseAuthRepository @Inject constructor(
    private val supabase: SupabaseClient
) : AuthRepository {

    override suspend fun signUp(
        email: String,
        password: String,
        displayName: String,
        role: UserRole,
        location: String,
        birthDate: String,
        identification: String,
        occupation: String?,
        experienceYears: String?,
        minPrice: Double?,
        maxPrice: Double?
    ): Result<String> = repositorySafeCall {
        try {
            val profileMetadata = CreateProfileDto(
                displayName = displayName,
                role = role.name,
                location = location,
                birthDate = birthDate,
                identification = identification,
                occupation = occupation,
                experienceYears = experienceYears,
                minPrice = minPrice,
                maxPrice = maxPrice
            ).toAuthMetadata()

            val createdUser = supabase.auth.signUpWith(Email) {
                this.email = email
                this.password = password
                data = profileMetadata
            }

            // Supabase oculta si una cuenta confirmada existe y devuelve identities vacío.
            if (createdUser?.identities?.isEmpty() == true) {
                throw EmailAlreadyRegisteredException()
            }

            createdUser?.id
                ?: supabase.auth.currentUserOrNull()?.id
                ?: error("Supabase no devolvió el ID del usuario registrado.")
        } catch (exception: Exception) {
            throw exception.asIdentificationAlreadyRegistered()
        }
    }

    override suspend fun signIn(
        email: String,
        password: String
    ): Result<String> = repositorySafeCall {
        supabase.auth.signInWith(Email) {
            this.email = email
            this.password = password
        }

        supabase.auth.currentUserOrNull()?.id
            ?: error("El inicio de sesión terminó sin una sesión de usuario.")
    }

    override suspend fun signInWithGoogle(): Result<Unit> = repositorySafeCall {
        supabase.auth.signInWith(Google)
    }

    override suspend fun signOut(): Result<Unit> =
        repositorySafeCall {
            supabase.auth.signOut()
        }

    override suspend fun getCurrentUserId(): Result<String?> =
        repositorySafeCall {
            supabase.auth.currentUserOrNull()?.id
        }

    override suspend fun getCurrentUserEmail(): String? =
        supabase.auth.currentUserOrNull()?.email?.takeIf { it.isNotBlank() }

    override suspend fun isGoogleSession(): Boolean {
        val user = supabase.auth.currentUserOrNull() ?: return false
        val hasGoogleIdentity = user.identities?.any {
            it.provider.equals("google", ignoreCase = true)
        } == true
        val appProvider = user.appMetadata?.get("provider")?.toString()
        return hasGoogleIdentity || (appProvider?.contains("google", ignoreCase = true) == true)
    }

    override suspend fun updatePassword(newPassword: String): Result<Unit> =
        repositorySafeCall {
            require(newPassword.length >= 6) { "La contraseña debe tener al menos 6 caracteres." }
            supabase.auth.updateUser {
                password = newPassword
            }
            Unit
        }

    override suspend fun sendPasswordResetEmail(email: String): Result<Unit> =
        repositorySafeCall {
            require(email.isNotBlank()) { "No se encontró un correo electrónico asociado." }
            supabase.auth.resetPasswordForEmail(
                email = email.trim(),
                redirectUrl = "com.example.camellando://auth-callback?flow=recovery"
            )
            Unit
        }

    override fun observeSession(): Flow<AuthSessionState> =
        supabase.auth.sessionStatus.map { status ->
            when (status) {
                SessionStatus.Initializing ->
                    AuthSessionState.Checking

                is SessionStatus.Authenticated -> {
                    val userId = status.session.user?.id
                    if (userId == null) {
                        AuthSessionState.SessionUnavailable
                    } else {
                        AuthSessionState.SignedIn(userId)
                    }
                }

                is SessionStatus.NotAuthenticated ->
                    AuthSessionState.SignedOut

                is SessionStatus.RefreshFailure ->
                    AuthSessionState.SessionUnavailable
            }
        }
}

package com.example.camellando.data.repository

import com.example.camellando.data.model.AuthSessionState
import com.example.camellando.data.model.UserRole
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    suspend fun signUp(
        email: String,
        password: String,
        displayName: String,
        role: UserRole,
        location: String,
        birthDate: String,
        identification: String,
        occupation: String? = null,
        experienceYears: String? = null,
        minPrice: Double? = null,
        maxPrice: Double? = null
    ): Result<String>

    suspend fun signIn(email: String, password: String): Result<String>
    suspend fun signInWithGoogle(): Result<Unit>
    suspend fun signOut(): Result<Unit>
    suspend fun getCurrentUserId(): Result<String?>
    suspend fun getCurrentUserEmail(): String?
    suspend fun isGoogleSession(): Boolean
    suspend fun updatePassword(newPassword: String): Result<Unit>
    suspend fun sendPasswordResetEmail(email: String): Result<Unit>
    fun observeSession(): Flow<AuthSessionState>
}

class EmailAlreadyRegisteredException : Exception("El correo ya está registrado.")

class IdentificationAlreadyRegisteredException : Exception("La identificación ya está registrada.")

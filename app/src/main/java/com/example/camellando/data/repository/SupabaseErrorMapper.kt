package com.example.camellando.data.repository

import io.github.jan.supabase.auth.exception.AuthRestException
import io.github.jan.supabase.postgrest.exception.PostgrestRestException

/** Converts database uniqueness errors for profiles.identification to a domain-level error. */
internal fun Throwable.asIdentificationAlreadyRegistered(): Throwable {
    var current: Throwable? = this
    while (current != null) {
        val isUniqueViolation = when (current) {
            is PostgrestRestException -> current.code == POSTGRES_UNIQUE_VIOLATION
            is AuthRestException -> {
                val authError = listOfNotNull(
                    current.error,
                    current.errorDescription,
                    current.message
                ).joinToString(" ")
                authError.contains(POSTGRES_UNIQUE_VIOLATION) ||
                    authError.contains(IDENTIFICATION_INDEX, ignoreCase = true) ||
                    authError.contains(IDENTIFICATION_INDEX_WITH_SPACES, ignoreCase = true) ||
                    authError.contains(AUTH_DATABASE_ERROR_SAVING_USER, ignoreCase = true)
            }
            else -> {
                val message = current.message.orEmpty()
                message.contains(POSTGRES_UNIQUE_VIOLATION) ||
                    message.contains(IDENTIFICATION_INDEX, ignoreCase = true) ||
                    message.contains(IDENTIFICATION_INDEX_WITH_SPACES, ignoreCase = true)
            }
        }
        if (isUniqueViolation) return IdentificationAlreadyRegisteredException()
        current = current.cause
    }
    return this
}

private const val POSTGRES_UNIQUE_VIOLATION = "23505"
private const val IDENTIFICATION_INDEX = "profiles_identification_unique_idx"
private const val IDENTIFICATION_INDEX_WITH_SPACES = "profiles identification unique idx"
private const val AUTH_DATABASE_ERROR_SAVING_USER = "database error saving new user"

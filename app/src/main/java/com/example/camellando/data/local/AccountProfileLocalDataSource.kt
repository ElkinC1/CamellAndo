package com.example.camellando.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.camellando.data.model.AccountStatus
import com.example.camellando.data.model.Profile
import com.example.camellando.data.model.UserRole
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private val Context.accountProfileDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "camellando_account_profiles"
)

@Serializable
data class AccountPrivacyPreferences(
    val showLocationOnProfile: Boolean = true,
    val allowDirectMessages: Boolean = true,
    val rememberSessionOnDevice: Boolean = true
)

@Serializable
private data class CachedProfilePayload(
    val id: String,
    val displayName: String,
    val role: String,
    val bio: String? = null,
    val avatarPath: String? = null,
    val accountStatus: String = "ACTIVE",
    val cvPath: String? = null,
    val cvVisible: Boolean = false,
    val createdAt: String = "",
    val location: String? = null,
    val birthDate: String? = null,
    val identification: String? = null,
    val occupation: String? = null,
    val experienceYears: String? = null,
    val minPrice: Double? = null,
    val maxPrice: Double? = null
) {
    fun toDomain(): Profile = Profile(
        id = id,
        displayName = displayName,
        role = runCatching { UserRole.valueOf(role.uppercase()) }.getOrDefault(UserRole.CLIENT),
        bio = bio,
        avatarPath = avatarPath,
        accountStatus = runCatching { AccountStatus.valueOf(accountStatus.uppercase()) }
            .getOrDefault(AccountStatus.ACTIVE),
        cvPath = cvPath,
        cvVisible = cvVisible,
        createdAt = createdAt,
        location = location,
        birthDate = birthDate,
        identification = identification,
        occupation = occupation,
        experienceYears = experienceYears,
        minPrice = minPrice,
        maxPrice = maxPrice
    )

    companion object {
        fun fromDomain(profile: Profile): CachedProfilePayload = CachedProfilePayload(
            id = profile.id,
            displayName = profile.displayName,
            role = profile.role.name,
            bio = profile.bio,
            avatarPath = profile.avatarPath,
            accountStatus = profile.accountStatus.name,
            cvPath = profile.cvPath,
            cvVisible = profile.cvVisible,
            createdAt = profile.createdAt,
            location = profile.location,
            birthDate = profile.birthDate,
            identification = profile.identification,
            occupation = profile.occupation,
            experienceYears = profile.experienceYears,
            minPrice = profile.minPrice,
            maxPrice = profile.maxPrice
        )
    }
}

/**
 * Almacenamiento local por cuenta (keyed by userId) para conservar los datos de perfil
 * y las preferencias de privacidad/seguridad de cada cuenta en el dispositivo.
 */
@Singleton
class AccountProfileLocalDataSource @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    private val dataStore = context.accountProfileDataStore
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    companion object {
        private val KEY_ACTIVE_USER_ID = stringPreferencesKey("active_user_id")
        private fun keyProfile(userId: String) = stringPreferencesKey("profile_$userId")
        private fun keyEmail(userId: String) = stringPreferencesKey("email_$userId")
        private fun keyUpdatedAt(userId: String) = longPreferencesKey("profile_updated_at_$userId")
        private fun keyPrivacy(userId: String) = stringPreferencesKey("privacy_$userId")
        private fun keyShowLocation(userId: String) = booleanPreferencesKey("show_location_$userId")
    }

    suspend fun saveProfile(profile: Profile, email: String? = null) {
        if (profile.id.isBlank()) return
        val encoded = json.encodeToString(CachedProfilePayload.fromDomain(profile))
        dataStore.edit { prefs ->
            prefs[KEY_ACTIVE_USER_ID] = profile.id
            prefs[keyProfile(profile.id)] = encoded
            prefs[keyUpdatedAt(profile.id)] = System.currentTimeMillis()
            if (!email.isNullOrBlank()) {
                prefs[keyEmail(profile.id)] = email.trim()
            }
        }
    }

    suspend fun getProfile(userId: String): Profile? {
        if (userId.isBlank()) return null
        val prefs = dataStore.data.first()
        val raw = prefs[keyProfile(userId)] ?: return null
        return runCatching {
            json.decodeFromString<CachedProfilePayload>(raw).toDomain()
        }.getOrNull()
    }

    suspend fun getAccountEmail(userId: String): String? {
        if (userId.isBlank()) return null
        val prefs = dataStore.data.first()
        return prefs[keyEmail(userId)]?.takeIf { it.isNotBlank() }
    }

    suspend fun setActiveUserId(userId: String?) {
        dataStore.edit { prefs ->
            if (userId.isNullOrBlank()) {
                prefs.remove(KEY_ACTIVE_USER_ID)
            } else {
                prefs[KEY_ACTIVE_USER_ID] = userId
            }
        }
    }

    suspend fun getActiveUserId(): String? {
        val prefs = dataStore.data.first()
        return prefs[KEY_ACTIVE_USER_ID]?.takeIf { it.isNotBlank() }
    }

    suspend fun getPrivacyPreferences(userId: String): AccountPrivacyPreferences {
        if (userId.isBlank()) return AccountPrivacyPreferences()
        val prefs = dataStore.data.first()
        val raw = prefs[keyPrivacy(userId)]
        if (raw != null) {
            runCatching { json.decodeFromString<AccountPrivacyPreferences>(raw) }
                .getOrNull()
                ?.let { return it }
        }
        return AccountPrivacyPreferences(
            showLocationOnProfile = prefs[keyShowLocation(userId)] ?: true
        )
    }

    fun observePrivacyPreferences(userId: String): Flow<AccountPrivacyPreferences> =
        dataStore.data.map { prefs ->
            if (userId.isBlank()) return@map AccountPrivacyPreferences()
            val raw = prefs[keyPrivacy(userId)]
            if (raw != null) {
                runCatching { json.decodeFromString<AccountPrivacyPreferences>(raw) }
                    .getOrNull()
                    ?.let { return@map it }
            }
            AccountPrivacyPreferences(
                showLocationOnProfile = prefs[keyShowLocation(userId)] ?: true
            )
        }

    suspend fun updatePrivacyPreferences(
        userId: String,
        transform: (AccountPrivacyPreferences) -> AccountPrivacyPreferences
    ): AccountPrivacyPreferences {
        if (userId.isBlank()) return AccountPrivacyPreferences()
        var updated = AccountPrivacyPreferences()
        dataStore.edit { prefs ->
            val currentRaw = prefs[keyPrivacy(userId)]
            val current = currentRaw?.let {
                runCatching { json.decodeFromString<AccountPrivacyPreferences>(it) }.getOrNull()
            } ?: AccountPrivacyPreferences(
                showLocationOnProfile = prefs[keyShowLocation(userId)] ?: true
            )
            updated = transform(current)
            prefs[keyPrivacy(userId)] = json.encodeToString(updated)
            prefs[keyShowLocation(userId)] = updated.showLocationOnProfile
        }
        return updated
    }
}

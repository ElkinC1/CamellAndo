package com.example.camellando.data.repository.remote

import com.example.camellando.data.local.AccountProfileLocalDataSource
import com.example.camellando.data.model.AccountStatus
import com.example.camellando.data.model.Profile
import com.example.camellando.data.model.UserRole
import com.example.camellando.data.model.dto.ProfileDto
import com.example.camellando.data.model.dto.UpdateAccountStatusDto
import com.example.camellando.data.model.dto.UpdateProfileDto
import com.example.camellando.data.model.mapper.toDomain
import com.example.camellando.data.repository.ProfileRepository
import com.example.camellando.data.repository.asIdentificationAlreadyRegistered
import com.example.camellando.data.repository.repositorySafeCall
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive
import javax.inject.Inject

@Serializable
private data class InsertOwnProfileDto(
    val id: String,
    @SerialName("display_name")
    val displayName: String,
    val role: String,
    @SerialName("account_status")
    val accountStatus: String = AccountStatus.ACTIVE.name,
    val location: String? = null,
    @SerialName("birth_date")
    val birthDate: String? = null,
    val identification: String? = null,
    val occupation: String? = null,
    @SerialName("experience_years")
    val experienceYears: String? = null,
    @SerialName("min_price")
    val minPrice: Double? = null,
    @SerialName("max_price")
    val maxPrice: Double? = null
)

class SupabaseProfileRepository @Inject constructor(
    private val supabase: SupabaseClient,
    private val accountProfileLocalDataSource: AccountProfileLocalDataSource
) : ProfileRepository {

    private val _profileUpdates = MutableSharedFlow<Profile>(extraBufferCapacity = 16)
    override val profileUpdates: Flow<Profile> = _profileUpdates.asSharedFlow()

    override suspend fun getCachedProfile(userId: String): Profile? =
        accountProfileLocalDataSource.getProfile(userId)

    override suspend fun getProfile(userId: String): Result<Profile> {
        val remoteResult = repositorySafeCall {
            supabase
                .from("profiles")
                .select {
                    filter {
                        eq("id", userId)
                    }
                }
                .decodeSingle<ProfileDto>()
                .toDomain()
        }
        val currentUser = supabase.auth.currentUserOrNull()
        if (remoteResult.isSuccess) {
            val profile = remoteResult.getOrThrow()
            if (currentUser?.id == userId) {
                accountProfileLocalDataSource.saveProfile(profile, currentUser.email)
            }
            return remoteResult
        }
        if (currentUser?.id == userId) {
            accountProfileLocalDataSource.getProfile(userId)?.let { cached ->
                return Result.success(cached)
            }
        }
        return remoteResult
    }

    override suspend fun getProfilesByIds(userIds: List<String>): Result<List<Profile>> =
        repositorySafeCall {
            val ids = userIds.distinct().filter { it.isNotBlank() }
            if (ids.isEmpty()) return@repositorySafeCall emptyList()
            supabase
                .from("profiles")
                .select {
                    filter {
                        isIn("id", ids)
                    }
                }
                .decodeList<ProfileDto>()
                .map { it.toDomain() }
        }

    override suspend fun getProviders(): Result<List<Profile>> =
        repositorySafeCall {
            supabase
                .from("profiles")
                .select {
                    filter {
                        eq("role", UserRole.PROVIDER.name)
                    }
                }
                .decodeList<ProfileDto>()
                .map { it.toDomain() }
        }

    override suspend fun updateProfile(profile: Profile): Result<Profile> {
        val result = repositorySafeCall {
            try {
                val updateDto = UpdateProfileDto(
                    displayName = profile.displayName,
                    role = profile.role.name,
                    bio = profile.bio,
                    avatarPath = profile.avatarPath,
                    cvPath = profile.cvPath,
                    cvVisible = profile.cvVisible,
                    location = profile.location,
                    birthDate = profile.birthDate,
                    identification = profile.identification,
                    occupation = profile.occupation,
                    experienceYears = profile.experienceYears,
                    minPrice = profile.minPrice,
                    maxPrice = profile.maxPrice
                )

                supabase
                    .from("profiles")
                    .update(updateDto) {
                        filter {
                            eq("id", profile.id)
                        }
                        select()
                    }
                    .decodeSingle<ProfileDto>()
                    .toDomain()
            } catch (exception: Exception) {
                throw exception.asIdentificationAlreadyRegistered()
            }
        }
        result.onSuccess { updated ->
            val currentUser = supabase.auth.currentUserOrNull()
            if (currentUser?.id == updated.id) {
                accountProfileLocalDataSource.saveProfile(updated, currentUser.email)
            }
            _profileUpdates.tryEmit(updated)
        }
        return result
    }

    override suspend fun updateAccountStatus(
        userId: String,
        status: AccountStatus
    ): Result<Unit> {
        val result = repositorySafeCall {
            supabase
                .from("profiles")
                .update(UpdateAccountStatusDto(status.name)) {
                    filter {
                        eq("id", userId)
                    }
                    select()
                }
                .decodeSingle<ProfileDto>()
                .toDomain()
        }
        result.onSuccess { updated ->
            val currentUser = supabase.auth.currentUserOrNull()
            if (currentUser?.id == updated.id) {
                accountProfileLocalDataSource.saveProfile(updated, currentUser.email)
            }
            _profileUpdates.tryEmit(updated)
        }
        return result.map { Unit }
    }

    override suspend fun ensureProfileExistsFromAuth(userId: String): Result<Profile> {
        val existing = getProfile(userId)
        val currentUser = supabase.auth.currentUserOrNull()
        val metadata = currentUser?.takeIf { it.id == userId }?.userMetadata

        fun metaString(key: String): String? =
            (metadata?.get(key) as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }

        fun metaDouble(key: String): Double? =
            metadata?.get(key)?.jsonPrimitive?.doubleOrNull

        if (existing.isSuccess) {
            val currentProfile = existing.getOrThrow()
            // Si la fila existe pero algún campo enviado en el registro no se copió por el trigger, completarlo.
            val metaLocation = metaString("location")
            val metaBirth = metaString("birth_date")
            val metaId = metaString("identification")
            val metaOcc = metaString("occupation")
            val metaExp = metaString("experience_years")
            val metaMin = metaDouble("min_price")
            val metaMax = metaDouble("max_price")
            val metaName = metaString("display_name") ?: metaString("full_name") ?: metaString("name")
            val metaRole = metaString("role")?.let { raw ->
                runCatching { UserRole.valueOf(raw.uppercase()) }.getOrNull()
            }

            val needsSync = (currentProfile.displayName.isBlank() && !metaName.isNullOrBlank()) ||
                (currentProfile.location.isNullOrBlank() && !metaLocation.isNullOrBlank()) ||
                (currentProfile.birthDate.isNullOrBlank() && !metaBirth.isNullOrBlank()) ||
                (currentProfile.identification.isNullOrBlank() && !metaId.isNullOrBlank()) ||
                (currentProfile.occupation.isNullOrBlank() && !metaOcc.isNullOrBlank()) ||
                (currentProfile.experienceYears.isNullOrBlank() && !metaExp.isNullOrBlank()) ||
                (currentProfile.minPrice == null && metaMin != null) ||
                (currentProfile.maxPrice == null && metaMax != null) ||
                (metaRole != null && currentProfile.role != metaRole)

            if (needsSync) {
                val merged = currentProfile.copy(
                    displayName = currentProfile.displayName.ifBlank { metaName.orEmpty() },
                    role = metaRole ?: currentProfile.role,
                    location = currentProfile.location ?: metaLocation,
                    birthDate = currentProfile.birthDate ?: metaBirth,
                    identification = currentProfile.identification ?: metaId,
                    occupation = currentProfile.occupation ?: metaOcc,
                    experienceYears = currentProfile.experienceYears ?: metaExp,
                    minPrice = currentProfile.minPrice ?: metaMin,
                    maxPrice = currentProfile.maxPrice ?: metaMax
                )
                return updateProfile(merged)
            }
            return existing
        }

        if (currentUser?.id != userId) {
            return existing
        }

        val fallbackName = metaString("display_name")
            ?: metaString("full_name")
            ?: metaString("name")
            ?: currentUser.email?.substringBefore("@").orEmpty().ifBlank { "Usuario" }
        val role = metaString("role")?.let { raw ->
            runCatching { UserRole.valueOf(raw.uppercase()) }.getOrNull()
        } ?: UserRole.CLIENT

        val insertResult = repositorySafeCall {
            val dto = InsertOwnProfileDto(
                id = userId,
                displayName = fallbackName,
                role = role.name,
                location = metaString("location"),
                birthDate = metaString("birth_date"),
                identification = metaString("identification"),
                occupation = metaString("occupation"),
                experienceYears = metaString("experience_years"),
                minPrice = metaDouble("min_price"),
                maxPrice = metaDouble("max_price")
            )
            supabase
                .from("profiles")
                .upsert(dto) {
                    select()
                }
                .decodeSingle<ProfileDto>()
                .toDomain()
        }

        insertResult.onSuccess { created ->
            accountProfileLocalDataSource.saveProfile(created, currentUser.email)
            _profileUpdates.tryEmit(created)
        }
        return insertResult
    }
}

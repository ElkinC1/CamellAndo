package com.example.camellando.data.repository

import com.example.camellando.data.model.AccountStatus
import com.example.camellando.data.model.Profile
import kotlinx.coroutines.flow.Flow

interface ProfileRepository {
    val profileUpdates: Flow<Profile>
    suspend fun getProfile(userId: String): Result<Profile>
    suspend fun getCachedProfile(userId: String): Profile?
    suspend fun getProfilesByIds(userIds: List<String>): Result<List<Profile>>
    suspend fun getProviders(): Result<List<Profile>>
    suspend fun updateProfile(profile: Profile): Result<Profile>
    suspend fun updateAccountStatus(userId: String, status: AccountStatus): Result<Unit>
    suspend fun ensureProfileExistsFromAuth(userId: String): Result<Profile>
}

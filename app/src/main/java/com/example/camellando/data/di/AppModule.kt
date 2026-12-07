package com.example.camellando.data.di

import android.content.ContentResolver
import android.content.Context
import com.example.camellando.BuildConfig
import com.example.camellando.data.repository.AuthRepository
import com.example.camellando.data.repository.ChatRepository
import com.example.camellando.data.repository.ContractReviewRepository
import com.example.camellando.data.repository.NotificationRepository
import com.example.camellando.data.repository.OfferRepository
import com.example.camellando.data.repository.PortfolioRepository
import com.example.camellando.data.repository.ProfileRepository
import com.example.camellando.data.repository.ServiceContractRepository
import com.example.camellando.data.repository.ServicePostRepository
import com.example.camellando.data.repository.StorageRepository
import com.example.camellando.data.repository.UserReportRepository
import com.example.camellando.data.repository.remote.SupabaseAuthRepository
import com.example.camellando.data.repository.remote.SupabaseChatRepository
import com.example.camellando.data.repository.remote.SupabaseContractReviewRepository
import com.example.camellando.data.repository.remote.SupabaseNotificationRepository
import com.example.camellando.data.repository.remote.SupabaseOfferRepository
import com.example.camellando.data.repository.remote.SupabasePortfolioRepository
import com.example.camellando.data.repository.remote.SupabaseProfileRepository
import com.example.camellando.data.repository.remote.SupabaseServiceContractRepository
import com.example.camellando.data.repository.remote.SupabaseServicePostRepository
import com.example.camellando.data.repository.remote.SupabaseStorageRepository
import com.example.camellando.data.repository.remote.SupabaseUserReportRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.annotations.SupabaseExperimental
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.FlowType
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.storage.Storage
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: SupabaseAuthRepository): AuthRepository

    @Binds
    @Singleton
    abstract fun bindServicePostRepository(impl: SupabaseServicePostRepository): ServicePostRepository

    @Binds
    @Singleton
    abstract fun bindStorageRepository(impl: SupabaseStorageRepository): StorageRepository

    @Binds
    @Singleton
    abstract fun bindProfileRepository(impl: SupabaseProfileRepository): ProfileRepository

    @Binds
    @Singleton
    abstract fun bindNotificationRepository(impl: SupabaseNotificationRepository): NotificationRepository

    @Binds
    @Singleton
    abstract fun bindOfferRepository(impl: SupabaseOfferRepository): OfferRepository

    @Binds
    @Singleton
    abstract fun bindChatRepository(impl: SupabaseChatRepository): ChatRepository

    @Binds
    @Singleton
    abstract fun bindPortfolioRepository(impl: SupabasePortfolioRepository): PortfolioRepository

    @Binds
    @Singleton
    abstract fun bindServiceContractRepository(
        impl: SupabaseServiceContractRepository
    ): ServiceContractRepository

    @Binds
    @Singleton
    abstract fun bindContractReviewRepository(
        impl: SupabaseContractReviewRepository
    ): ContractReviewRepository

    @Binds
    @Singleton
    abstract fun bindUserReportRepository(impl: SupabaseUserReportRepository): UserReportRepository
}

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @OptIn(SupabaseExperimental::class)
    @Provides
    @Singleton
    fun provideSupabaseClient(): SupabaseClient = createSupabaseClient(
        supabaseUrl = BuildConfig.SUPABASE_URL,
        supabaseKey = BuildConfig.SUPABASE_PUBLISHABLE_KEY
    ) {
        install(Auth) {
            flowType = FlowType.PKCE
            scheme = "com.example.camellando"
            host = "auth-callback"
            checkSessionOnRequest = true
        }

        install(Postgrest)
        install(Storage) {
            requireValidSession = true
        }
        install(Realtime)
    }

    @Provides
    @Singleton
    fun provideContentResolver(
        @ApplicationContext context: Context
    ): ContentResolver = context.contentResolver
}

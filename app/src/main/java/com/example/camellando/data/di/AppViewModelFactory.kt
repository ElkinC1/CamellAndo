package com.example.camellando.data.di

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.camellando.data.repository.AuthRepository
import com.example.camellando.data.repository.ProfileRepository
import com.example.camellando.data.repository.StorageRepository
import com.example.camellando.ui.auth.LoginViewModel
import com.example.camellando.ui.auth.RegisterViewModel
import com.example.camellando.ui.auth.ServiceProfileSetupViewModel
import com.example.camellando.ui.profile.ProviderCvViewModel
import com.example.camellando.ui.profile.ClientProfileViewModel
import com.example.camellando.ui.profile.ProfileSettingsViewModel

/**
 * Factory manual únicamente para ViewModels pendientes de migración.
 * HomeViewModel y CreatePostViewModel se gestionan e inyectan mediante Hilt.
 */
class AppViewModelFactory(
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
    private val storageRepository: StorageRepository
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        when {
            modelClass.isAssignableFrom(LoginViewModel::class.java) ->
                LoginViewModel(authRepository, profileRepository) as T

            modelClass.isAssignableFrom(RegisterViewModel::class.java) ->
                RegisterViewModel(authRepository, profileRepository) as T

            modelClass.isAssignableFrom(ServiceProfileSetupViewModel::class.java) ->
                ServiceProfileSetupViewModel() as T

            modelClass.isAssignableFrom(ProviderCvViewModel::class.java) ->
                ProviderCvViewModel(authRepository, profileRepository, storageRepository) as T

            modelClass.isAssignableFrom(ClientProfileViewModel::class.java) ->
                ClientProfileViewModel(authRepository, profileRepository) as T

            modelClass.isAssignableFrom(ProfileSettingsViewModel::class.java) ->
                ProfileSettingsViewModel(authRepository) as T

            else -> throw IllegalArgumentException(
                "ViewModel no registrado en AppViewModelFactory: ${modelClass.name}"
            )
        }
}

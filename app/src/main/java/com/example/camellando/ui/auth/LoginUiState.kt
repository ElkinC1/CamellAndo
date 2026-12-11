package com.example.camellando.ui.auth

import com.example.camellando.data.model.UserRole

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val isPasswordVisible: Boolean = false,
    val isLoading: Boolean = false,
    val isGoogleLoading: Boolean = false,
    val loginSucceeded: Boolean = false,
    val authenticatedRole: UserRole? = null,
    val requiresGoogleProfileCompletion: Boolean = false,
    val showForgotPasswordDialog: Boolean = false,
    val resetEmail: String = "",
    val isSendingResetEmail: Boolean = false,
    val resetSuccessMessage: String? = null,
    val resetErrorMessage: String? = null,
    val isPasswordRecovery: Boolean = false,
    val newPassword: String = "",
    val confirmNewPassword: String = "",
    val isUpdatingRecoveredPassword: Boolean = false,
    val passwordRecoveryMessage: String? = null,
    val errorMessage: String? = null
)

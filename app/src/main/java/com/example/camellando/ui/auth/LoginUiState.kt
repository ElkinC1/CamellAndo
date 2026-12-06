package com.example.camellando.ui.auth

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val isPasswordVisible: Boolean = false,
    val isLoading: Boolean = false,
    val isGoogleLoading: Boolean = false,
    val loginSucceeded: Boolean = false,
    val requiresGoogleProfileCompletion: Boolean = false,
    val errorMessage: String? = null
)

package com.example.camellando.ui.auth

data class RegisterUiState(
    val nombre: String = "",
    val apellido: String = "",
    val nacimiento: String = "",
    val birthDateErrorMessage: String? = null,
    val identificacion: String = "",
    val correo: String = "",
    val contrasena: String = "",
    val repetirContrasena: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val emailErrorMessage: String? = null,
    val identificationErrorMessage: String? = null,
    val passwordErrorMessage: String? = null,
    val repeatPasswordErrorMessage: String? = null,
    val registerSucceeded: Boolean = false,
    val successRole: com.example.camellando.data.model.UserRole? = null,
    val requiresEmailConfirmation: Boolean = false,
    val isGoogleProfileCompletion: Boolean = false,
    val isProfileLoading: Boolean = false
)

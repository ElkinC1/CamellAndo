package com.example.camellando.data.auth

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthDeepLinkCoordinator @Inject constructor() {
    private val _passwordRecoveryPending = MutableStateFlow(false)
    val passwordRecoveryPending: StateFlow<Boolean> = _passwordRecoveryPending.asStateFlow()

    fun markPasswordRecoveryPending() {
        _passwordRecoveryPending.value = true
    }

    fun clearPasswordRecoveryPending() {
        _passwordRecoveryPending.value = false
    }
}

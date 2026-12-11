package com.example.camellando.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.camellando.data.local.AccountProfileLocalDataSource
import com.example.camellando.data.model.AuthSessionState
import com.example.camellando.data.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SessionViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val accountProfileLocalDataSource: AccountProfileLocalDataSource
) : ViewModel() {

    private val _sessionState = MutableStateFlow<AuthSessionState>(AuthSessionState.Checking)
    val sessionState = _sessionState.asStateFlow()

    private var checkedInitialSession = false

    init {
        viewModelScope.launch {
            authRepository.observeSession()
                .catch { _sessionState.value = AuthSessionState.SessionUnavailable }
                .collect { state ->
                    if (!checkedInitialSession && state != AuthSessionState.Checking) {
                        checkedInitialSession = true
                        if (state is AuthSessionState.SignedIn) {
                            val prefs = accountProfileLocalDataSource.getPrivacyPreferences(state.userId)
                            if (!prefs.rememberSessionOnDevice) {
                                _sessionState.value = AuthSessionState.SignedOut
                                accountProfileLocalDataSource.setActiveUserId(null)
                                authRepository.signOut()
                                return@collect
                            }
                        }
                    }
                    when (state) {
                        is AuthSessionState.SignedIn ->
                            accountProfileLocalDataSource.setActiveUserId(state.userId)
                        AuthSessionState.SignedOut ->
                            accountProfileLocalDataSource.setActiveUserId(null)
                        else -> Unit
                    }
                    _sessionState.value = state
                }
        }
    }
}

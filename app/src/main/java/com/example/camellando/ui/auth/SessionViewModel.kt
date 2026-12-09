package com.example.camellando.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
    authRepository: AuthRepository
) : ViewModel() {

    private val _sessionState = MutableStateFlow<AuthSessionState>(AuthSessionState.Checking)
    val sessionState = _sessionState.asStateFlow()

    init {
        viewModelScope.launch {
            authRepository.observeSession()
                .catch { _sessionState.value = AuthSessionState.SessionUnavailable }
                .collect { _sessionState.value = it }
        }
    }
}

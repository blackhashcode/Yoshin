package com.yoshin.app.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yoshin.app.data.repository.AuthRepository
import com.yoshin.app.data.repository.LoginResult
import com.yoshin.app.domain.PhoneNumbers
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class LoginError { INVALID_PHONE, INVALID_PIN, WRONG_CREDENTIALS, TOO_MANY_ATTEMPTS, NOT_A_PATIENT, OFFLINE, SERVER }

data class LoginUiState(
    val phone: String = "",
    val pin: String = "",
    val submitting: Boolean = false,
    val error: LoginError? = null,
)

@HiltViewModel
class LoginViewModel @Inject constructor(private val authRepository: AuthRepository) : ViewModel() {

    private val _state = MutableStateFlow(LoginUiState())
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    fun onPhoneChange(value: String) = _state.update { it.copy(phone = value.take(20), error = null) }

    fun onPinChange(value: String) =
        _state.update { it.copy(pin = value.filter(Char::isDigit).take(6), error = null) }

    /** Navigation to home happens when the session appears; this only reports problems. */
    fun submit() {
        val current = _state.value
        if (current.submitting) return
        val phone = PhoneNumbers.normalize(current.phone)
        when {
            phone == null -> _state.update { it.copy(error = LoginError.INVALID_PHONE) }
            !PhoneNumbers.isValidPin(current.pin) -> _state.update { it.copy(error = LoginError.INVALID_PIN) }
            else -> viewModelScope.launch {
                _state.update { it.copy(submitting = true, error = null) }
                val error = when (authRepository.login(phone, current.pin)) {
                    LoginResult.Success -> null
                    LoginResult.InvalidCredentials -> LoginError.WRONG_CREDENTIALS
                    LoginResult.TooManyAttempts -> LoginError.TOO_MANY_ATTEMPTS
                    LoginResult.NotAPatient -> LoginError.NOT_A_PATIENT
                    LoginResult.Offline -> LoginError.OFFLINE
                    LoginResult.ServerError -> LoginError.SERVER
                }
                _state.update { it.copy(submitting = false, error = error, pin = if (error == null) "" else it.pin) }
            }
        }
    }
}

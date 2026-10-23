package incident.android.viewmodel

import androidx.lifecycle.viewModelScope
import incident.android.R
import incident.android.data.model.ApiResult
import incident.android.data.repository.UserRepository
import incident.android.util.UiText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RegisterUiState(
    val state: RegisterState = RegisterState.Idle
)

class RegisterViewModel(
    private val userRepository: UserRepository
) : BaseViewModel() {
    private val _uiState = MutableStateFlow(RegisterUiState())
    val uiState: StateFlow<RegisterUiState> = _uiState.asStateFlow()

    private companion object {
        const val MIN_PASSWORD_LENGTH = 6
    }

    fun register(username: String, password: String, email: String, confirmPassword: String) {
        val validationError = when {
            username.isBlank() || password.isBlank() || email.isBlank() || confirmPassword.isBlank() ->
                UiText.of(R.string.error_fill_in_all_fields)
            password != confirmPassword -> UiText.of(R.string.error_passwords_do_not_match)
            password.length < MIN_PASSWORD_LENGTH ->
                UiText.of(R.string.error_password_too_short, MIN_PASSWORD_LENGTH.toString())
            !isValidEmail(email) -> UiText.of(R.string.error_invalid_email)
            else -> null
        }
        if (validationError != null) {
            _uiState.update { it.copy(state = RegisterState.Error(validationError)) }
            return
        }

        viewModelScope.launch {
            withLoading {
                val newState = when (val result = userRepository.register(username, password, email, null)) {
                    is ApiResult.Success -> RegisterState.Success
                    else -> RegisterState.Error(UiText.failure(R.string.registration_failed, result))
                }
                _uiState.update { it.copy(state = newState) }
            }
        }
    }

    fun clearRegisterState() {
        _uiState.update { it.copy(state = RegisterState.Idle) }
    }

    private fun isValidEmail(email: String): Boolean =
        android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()
}

sealed class RegisterState {
    object Idle : RegisterState()
    object Success : RegisterState()
    data class Error(val message: UiText) : RegisterState()
}

package incident.android.viewmodel

import androidx.lifecycle.viewModelScope
import incident.android.R
import incident.android.data.model.*
import incident.android.util.UiText
import incident.shared.auth.*
import incident.shared.core.*
import incident.shared.incidents.*
import incident.shared.users.*
import incident.android.data.repository.UserRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class UserViewModel(
    private val userRepository: UserRepository
) : BaseViewModel() {

    data class UserUiState(
        val updateSuccess: Boolean = false,
        val errorMessage: UiText? = null,
        val unauthorizedState: Boolean = false
    )

    private val _uiState = MutableStateFlow(UserUiState())
    val uiState: StateFlow<UserUiState> = _uiState.asStateFlow()

    fun updateProfile(
        username: String,
        email: String,
        newPassword: String?
    ) {
        viewModelScope.launch {
            withLoading {
                _uiState.update { it.copy(errorMessage = null, updateSuccess = false, unauthorizedState = false) }

                val updateRequest = UpdateUserRequest(
                    username = username,
                    email = email,
                    password = newPassword,
                    avatar = null
                )

                val newState = when (val result = userRepository.updateCurrentUser(updateRequest)) {
                    is ApiResult.Success -> UserUiState(updateSuccess = true)
                    is ApiResult.Unauthorized -> UserUiState(unauthorizedState = true)
                    else -> UserUiState(errorMessage = UiText.failure(R.string.profile_update_failed, result))
                }
                _uiState.update { newState }
            }
        }
    }

    fun resetUpdateState() {
        _uiState.update { UserUiState() }
    }
}

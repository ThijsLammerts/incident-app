package incident.android.viewmodel

import androidx.annotation.StringRes
import androidx.lifecycle.viewModelScope
import incident.android.R
import incident.android.data.model.*
import incident.shared.auth.*
import incident.shared.core.*
import incident.shared.incidents.*
import incident.shared.users.*
import incident.android.data.repository.UserRepository
import incident.android.data.store.TokenPreferences
import incident.android.util.UiText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class UserManagementViewModel(
    private val repository: UserRepository,
    private val tokenPreferences: TokenPreferences
) : BaseViewModel() {

    data class UserManagementUiState(
        val userRole: Role? = null,
        val users: List<UserResponse> = emptyList(),
        val unauthorizedState: Boolean = false,
        val showLoadMore: Boolean = false,
        val toastMessage: UiText? = null
    )

    private val _uiState = MutableStateFlow(UserManagementUiState())
    val uiState: StateFlow<UserManagementUiState> = _uiState.asStateFlow()

    private var currentPage = 0
    private val pageSize = 10

    init {
        loadUserRole()
        loadUsers()
    }

    private fun loadUserRole() {
        viewModelScope.launch {
            _uiState.update { it.copy(userRole = tokenPreferences.getUserRole()) }
        }
    }

    // Shows why the request failed, or asks to log in again when the session expired
    private fun handleFailure(@StringRes whatFailed: Int, result: ApiResult<*>) {
        _uiState.update {
            if (result is ApiResult.Unauthorized) it.copy(unauthorizedState = true)
            else it.copy(toastMessage = UiText.failure(whatFailed, result))
        }
    }

    fun loadUsers() {
        viewModelScope.launch {
            withLoading {
                when (val result = repository.getAllUsers()) {
                    is ApiResult.Success -> {
                        _uiState.update {
                            it.copy(
                                users = result.data,
                                showLoadMore = result.data.size >= pageSize,
                                toastMessage = null
                            )
                        }
                    }
                    else -> handleFailure(R.string.users_load_failed, result)
                }
            }
        }
    }

    fun loadMoreUsers() {
        viewModelScope.launch {
            withLoading {
                currentPage++
                when (val result = repository.getAllUsers()) {
                    is ApiResult.Success -> {
                        val combined = uiState.value.users + result.data
                        _uiState.update { it.copy(users = combined, showLoadMore = result.data.size >= pageSize) }
                    }
                    else -> {
                        currentPage--
                        handleFailure(R.string.users_load_failed, result)
                    }
                }
            }
        }
    }

    fun changeUserRole(userId: Long, newRole: Role) {
        viewModelScope.launch {
            withLoading {
                when (val result = repository.updateUserRole(userId, newRole)) {
                    is ApiResult.Success -> {
                        val updated = uiState.value.users.map { user ->
                            if (user.id == userId.toString()) user.copy(role = newRole) else user
                        }
                        _uiState.update { it.copy(users = updated, toastMessage = UiText.of(R.string.role_updated)) }
                    }
                    else -> handleFailure(R.string.role_update_failed, result)
                }
            }
        }
    }

    fun deleteUser(userId: Long) {
        viewModelScope.launch {
            withLoading {
                when (val result = repository.deleteUser(userId)) {
                    is ApiResult.Success -> {
                        val updated = uiState.value.users.filter { it.id != userId.toString() }
                        _uiState.update { it.copy(users = updated, toastMessage = UiText.of(R.string.user_deleted)) }
                    }
                    else -> handleFailure(R.string.user_delete_failed, result)
                }
            }
        }
    }

    fun clearToastMessage() {
        _uiState.update { it.copy(toastMessage = null) }
    }
}

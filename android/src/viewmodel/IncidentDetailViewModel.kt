package incident.android.viewmodel

import androidx.annotation.StringRes
import androidx.lifecycle.viewModelScope
import incident.android.R
import incident.android.data.model.*
import incident.shared.auth.*
import incident.shared.core.*
import incident.shared.incidents.*
import incident.shared.users.*
import incident.android.data.repository.IncidentRepository
import incident.android.data.repository.UserRepository
import incident.android.data.store.TokenPreferences
import incident.android.util.UiText
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class IncidentDetailUiState(
    val userRole: Role? = null,
    val currentIncident: IncidentResponse? = null,
    val reportedUser: UserResponse? = null,
    val userFetchTimeout: Boolean = false,
    val unauthorizedState: Boolean = false,
    val toastMessage: UiText? = null
)

class IncidentDetailViewModel(
    private val incidentRepository: IncidentRepository,
    private val tokenPreferences: TokenPreferences,
    private val userRepository: UserRepository
) : BaseViewModel() {

    private val _uiState = MutableStateFlow(IncidentDetailUiState())
    val uiState: StateFlow<IncidentDetailUiState> = _uiState.asStateFlow()

    private var userFetchJob: Job? = null

    init {
        loadUserRole()
    }

    private fun loadUserRole() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                userRole = tokenPreferences.getUserRole()
            )
        }
    }

    private fun showToast(message: UiText) {
        _uiState.value = _uiState.value.copy(toastMessage = message)
    }

    // Shows why the request failed, or asks to log in again when the session expired
    private fun handleFailure(@StringRes whatFailed: Int, result: ApiResult<*>) {
        if (result is ApiResult.Unauthorized) {
            _uiState.value = _uiState.value.copy(unauthorizedState = true)
        } else {
            showToast(UiText.failure(whatFailed, result))
        }
    }

    fun getIncidentById(incidentId: Long) {
        viewModelScope.launch {
            withLoading {
                when (val result = incidentRepository.getIncidentById(incidentId)) {
                    is ApiResult.Success -> {
                        val incident = result.data
                        _uiState.value = _uiState.value.copy(currentIncident = incident)
                        val reportedBy = incident.reportedBy
                        if (!incident.isAnonymous && reportedBy != null) {
                            fetchReportedUser(reportedBy)
                        }
                    }
                    else -> handleFailure(R.string.incident_load_failed, result)
                }
            }
        }
    }

    fun clearCurrentIncident() {
        _uiState.value = _uiState.value.copy(currentIncident = null)
        clearReportedUser()
    }

    fun fetchReportedUser(userId: Long) {
        userFetchJob?.cancel()
        _uiState.value = _uiState.value.copy(userFetchTimeout = false)

        userFetchJob = viewModelScope.launch {
            withLoading {
                when (val result = userRepository.getUserById(userId)) {
                    is ApiResult.Success -> {
                        _uiState.value = _uiState.value.copy(reportedUser = result.data)
                    }
                    is ApiResult.Unauthorized -> _uiState.value = _uiState.value.copy(unauthorizedState = true)
                    is ApiResult.HttpError -> _uiState.value = _uiState.value.copy(userFetchTimeout = true)
                    is ApiResult.NetworkError -> _uiState.value = _uiState.value.copy(userFetchTimeout = true)
                    is ApiResult.Timeout -> _uiState.value = _uiState.value.copy(userFetchTimeout = true)
                    is ApiResult.Unknown -> _uiState.value = _uiState.value.copy(userFetchTimeout = true)
                }
            }
        }
    }

    fun clearReportedUser() {
        userFetchJob?.cancel()
        _uiState.value = _uiState.value.copy(
            reportedUser = null,
            userFetchTimeout = false
        )
    }

    fun updatePriority(incidentId: Long, priority: Priority) {
        viewModelScope.launch {
            withLoading {
                when (val result = incidentRepository.changeIncidentPriority(incidentId, priority)) {
                    is ApiResult.Success -> {
                        getIncidentById(incidentId)
                        showToast(UiText.of(R.string.priority_updated))
                    }
                    else -> handleFailure(R.string.priority_update_failed, result)
                }
            }
        }
    }

    fun updateStatus(incidentId: Long, status: Status) {
        viewModelScope.launch {
            withLoading {
                when (val result = incidentRepository.changeIncidentStatus(incidentId, status)) {
                    is ApiResult.Success -> {
                        getIncidentById(incidentId)
                        showToast(UiText.of(R.string.status_updated))
                    }
                    else -> handleFailure(R.string.status_update_failed, result)
                }
            }
        }
    }

    fun deleteIncident(incidentId: Long) {
        viewModelScope.launch {
            withLoading {
                when (val result = incidentRepository.deleteIncident(incidentId)) {
                    is ApiResult.Success -> showToast(UiText.of(R.string.incident_deleted_successfully))
                    else -> handleFailure(R.string.incident_delete_failed, result)
                }
            }
        }
    }

    fun updateLocation(incidentId: Long, latitude: Double, longitude: Double) {
        viewModelScope.launch {
            withLoading {
                val updateRequest = UpdateIncidentRequest(
                    latitude = latitude,
                    longitude = longitude
                )
                when (val result = incidentRepository.updateIncident(incidentId, updateRequest)) {
                    is ApiResult.Success -> {
                        getIncidentById(incidentId)
                        showToast(UiText.of(R.string.location_updated))
                    }
                    else -> handleFailure(R.string.location_update_failed, result)
                }
            }
        }
    }

    fun clearToastMessage() {
        _uiState.value = _uiState.value.copy(toastMessage = null)
    }

    override fun onCleared() {
        super.onCleared()
        userFetchJob?.cancel()
    }
}

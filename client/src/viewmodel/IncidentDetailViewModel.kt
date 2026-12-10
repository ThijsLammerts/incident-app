package incident.client.viewmodel

import incident.client.resources.*
import org.jetbrains.compose.resources.StringResource
import androidx.lifecycle.viewModelScope
import incident.client.data.model.*
import incident.shared.auth.*
import incident.shared.core.*
import incident.shared.incidents.*
import incident.shared.users.*
import incident.client.data.repository.IncidentRepository
import incident.client.data.api.SessionManager
import incident.client.util.UiText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class IncidentDetailUiState(
    val userRole: Role? = null,
    val currentIncident: IncidentResponse? = null,
    // sent along with the incident; null for an anonymous report
    val reportedUser: ReporterResponse? = null,
    val unauthorizedState: Boolean = false,
    val toastMessage: UiText? = null
)

class IncidentDetailViewModel(
    private val incidentRepository: IncidentRepository,
    private val session: SessionManager
) : BaseViewModel() {

    private val _uiState = MutableStateFlow(IncidentDetailUiState())
    val uiState: StateFlow<IncidentDetailUiState> = _uiState.asStateFlow()

    init {
        loadUserRole()
    }

    private fun loadUserRole() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                userRole = session.userRole()
            )
        }
    }

    private fun showToast(message: UiText) {
        _uiState.value = _uiState.value.copy(toastMessage = message)
    }

    // Shows why the request failed, or asks to log in again when the session expired
    private fun handleFailure(whatFailed: StringResource, result: ApiResult<*>) {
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
                        _uiState.value = _uiState.value.copy(
                            currentIncident = incident,
                            reportedUser = incident.reporter.takeUnless { incident.isAnonymous }
                        )
                    }
                    else -> handleFailure(Res.string.incident_load_failed, result)
                }
            }
        }
    }

    fun clearCurrentIncident() {
        _uiState.value = _uiState.value.copy(currentIncident = null)
        clearReportedUser()
    }

    fun clearReportedUser() {
        _uiState.value = _uiState.value.copy(reportedUser = null)
    }

    fun updatePriority(incidentId: Long, priority: Priority) {
        viewModelScope.launch {
            withLoading {
                when (val result = incidentRepository.changeIncidentPriority(incidentId, priority)) {
                    is ApiResult.Success -> {
                        getIncidentById(incidentId)
                        showToast(UiText.of(Res.string.priority_updated))
                    }
                    else -> handleFailure(Res.string.priority_update_failed, result)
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
                        showToast(UiText.of(Res.string.status_updated))
                    }
                    else -> handleFailure(Res.string.status_update_failed, result)
                }
            }
        }
    }

    fun deleteIncident(incidentId: Long) {
        viewModelScope.launch {
            withLoading {
                when (val result = incidentRepository.deleteIncident(incidentId)) {
                    is ApiResult.Success -> showToast(UiText.of(Res.string.incident_deleted_successfully))
                    else -> handleFailure(Res.string.incident_delete_failed, result)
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
                        showToast(UiText.of(Res.string.location_updated))
                    }
                    else -> handleFailure(Res.string.location_update_failed, result)
                }
            }
        }
    }

    fun clearToastMessage() {
        _uiState.value = _uiState.value.copy(toastMessage = null)
    }
}

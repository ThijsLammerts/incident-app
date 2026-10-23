package incident.android.viewmodel

import android.content.Context
import androidx.annotation.StringRes
import androidx.lifecycle.viewModelScope
import incident.android.R
import incident.android.util.UiText
import incident.android.util.IncidentDisplayHelper
import incident.android.util.IncidentFilterHelper
import incident.shared.incidents.Category
import incident.shared.incidents.IncidentResponse
import incident.shared.incidents.Priority
import incident.shared.incidents.Status
import incident.shared.users.UserResponse
import incident.android.data.model.ApiResult
import incident.shared.users.Role
import incident.android.data.repository.AuthRepository
import incident.android.data.repository.IncidentRepository
import incident.android.data.repository.UserRepository
import incident.android.data.store.IncidentDataStore
import incident.android.data.store.TokenPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MyIncidentListUiState(
    val user: UserResponse? = null,
    val incidents: List<IncidentResponse> = emptyList(),
    // incidents after search and filters; the statistics keep using all incidents
    val filteredIncidents: List<IncidentResponse> = emptyList(),
    val searchQuery: String = "",
    val selectedPriorityFilter: Set<Priority> = emptySet(),
    val selectedStatusFilter: Set<Status> = emptySet(),
    val selectedCategoryFilter: Set<Category> = emptySet(),
    val logoutEvent: Boolean = false,
    val userRole: Role? = null,
    val toastMessage: UiText? = null
) {
    val hasActiveFilters: Boolean
        get() = IncidentFilterHelper.hasActiveFilters(
            searchQuery, selectedPriorityFilter, selectedStatusFilter, selectedCategoryFilter
        )
}

class MyIncidentListViewModel(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val incidentRepository: IncidentRepository,
    private val tokenPreferences: TokenPreferences,
    private val incidentDataStore: IncidentDataStore,
    // application context, only used to look up translated names for searching
    private val appContext: Context
) : BaseViewModel() {
    private val _uiState = MutableStateFlow(MyIncidentListUiState())
    val uiState: StateFlow<MyIncidentListUiState> = _uiState.asStateFlow()

    // Updates the state and recomputes the filtered incidents from it
    private fun updateAndFilter(block: (MyIncidentListUiState) -> MyIncidentListUiState) {
        _uiState.update { current ->
            val state = block(current)
            state.copy(
                filteredIncidents = IncidentFilterHelper.filterIncidents(
                    incidents = state.incidents,
                    searchQuery = state.searchQuery,
                    priorityFilter = state.selectedPriorityFilter,
                    statusFilter = state.selectedStatusFilter,
                    categoryFilter = state.selectedCategoryFilter,
                    displayName = { IncidentDisplayHelper.displayName(appContext, it) }
                )
            )
        }
    }

    fun updateSearchQuery(query: String) = updateAndFilter { it.copy(searchQuery = query) }

    fun updatePriorityFilter(priorities: Set<Priority>) = updateAndFilter { it.copy(selectedPriorityFilter = priorities) }

    fun updateStatusFilter(statuses: Set<Status>) = updateAndFilter { it.copy(selectedStatusFilter = statuses) }

    fun updateCategoryFilter(categories: Set<Category>) = updateAndFilter { it.copy(selectedCategoryFilter = categories) }

    fun clearAllFilters() = updateAndFilter {
        it.copy(
            searchQuery = "",
            selectedPriorityFilter = emptySet(),
            selectedStatusFilter = emptySet(),
            selectedCategoryFilter = emptySet()
        )
    }

    init {
        loadUserRole()
        loadUserData()
    }

    private fun loadUserRole() {
        viewModelScope.launch {
            val role = tokenPreferences.getUserRole()
            _uiState.update { it.copy(userRole = role) }
        }
    }

    private fun loadUserData() {
        viewModelScope.launch {
            withLoading {
                when (val userResult = userRepository.getCurrentUser()) {
                    is ApiResult.Success -> {
                        _uiState.update { it.copy(user = userResult.data, toastMessage = null) }
                        loadUserIncidents()
                    }

                    is ApiResult.HttpError, is ApiResult.NetworkError -> {
                        showFailure(R.string.user_data_load_failed, userResult)
                        logout()
                    }
                    is ApiResult.Timeout, is ApiResult.Unknown -> {
                        _uiState.update { it.copy(user = null) }
                        showFailure(R.string.user_data_load_failed, userResult)
                    }
                    is ApiResult.Unauthorized -> logout()
                }
            }
        }
    }

    private fun loadUserIncidents() {
        viewModelScope.launch {
            withLoading {
                when (val incidentsResult = incidentRepository.getMyIncidents()) {
                    is ApiResult.Success -> {
                        updateAndFilter { it.copy(incidents = incidentsResult.data, toastMessage = null) }
                    }
                    is ApiResult.Unauthorized -> logout()
                    // the list keeps showing what was loaded before
                    else -> showFailure(R.string.incidents_load_failed, incidentsResult)
                }
            }
        }
    }

    private fun showFailure(@StringRes whatFailed: Int, result: ApiResult<*>) {
        _uiState.update { it.copy(toastMessage = UiText.failure(whatFailed, result)) }
    }

    fun logout() {
        viewModelScope.launch {
            withLoading {
                try {
                    authRepository.logout()
                } finally {
                    updateAndFilter { it.copy(user = null, incidents = emptyList(), logoutEvent = true) }
                }
            }
        }
    }

    fun resetLogoutEvent() {
        _uiState.update { it.copy(logoutEvent = false) }
    }

    fun saveSelectedIncident(incident: IncidentResponse) {
        viewModelScope.launch {
            incidentDataStore.saveSelectedIncident(incident)
        }
    }

    fun refreshIncidents() {
        loadUserIncidents()
    }

    fun clearToastMessage() {
        _uiState.update { it.copy(toastMessage = null) }
    }
}

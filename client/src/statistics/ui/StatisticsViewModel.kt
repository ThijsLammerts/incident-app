package incident.client.statistics.ui

import androidx.lifecycle.viewModelScope
import incident.client.ai.data.AiRepository
import incident.client.core.network.ApiResult
import incident.client.core.network.SessionManager
import incident.client.core.ui.BaseViewModel
import incident.client.core.util.UiText
import incident.client.core.util.currentLanguage
import incident.client.incidents.data.IncidentRepository
import incident.client.resources.*
import incident.shared.ai.StatisticsAnalysisResponse
import incident.shared.incidents.IncidentResponse
import incident.shared.users.Role
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StatisticsUiState(
    val userRole: Role? = null,
    val unauthorizedState: Boolean = false,
    val toastMessage: UiText? = null,
    // every incident; the statistics are computed from all of them (see IncidentStatistics)
    val allIncidents: List<IncidentResponse> = emptyList(),
    // the analysis of the figures written by the AI assistant, on request
    val analysis: AnalysisState = AnalysisState.Idle,
    // the analysis of the incidents themselves (descriptions, places, handling), on request
    val incidentAnalysis: AnalysisState = AnalysisState.Idle
)

sealed interface AnalysisState {
    data object Idle : AnalysisState
    data object Loading : AnalysisState
    data class Done(val response: StatisticsAnalysisResponse) : AnalysisState
    data class Failed(val message: UiText) : AnalysisState
}

/**
 * The statistics of the officials. Unlike the list and the map, which page and filter on the
 * server, the figures need every incident, so this loads them all with GET /api/incidents.
 */
class StatisticsViewModel(
    private val incidentRepository: IncidentRepository,
    private val session: SessionManager,
    private val aiRepository: AiRepository
) : BaseViewModel() {

    private val _uiState = MutableStateFlow(StatisticsUiState())
    val uiState: StateFlow<StatisticsUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        viewModelScope.launch {
            _uiState.update { it.copy(userRole = session.userRole()) }
        }
    }

    // (Re)loads all incidents; a call while a load is still running is ignored
    fun refreshIncidents() {
        if (loadJob?.isActive == true) return
        loadJob = viewModelScope.launch {
            withLoading {
                when (val result = incidentRepository.getAllIncidents()) {
                    is ApiResult.Success -> _uiState.update { it.copy(allIncidents = result.data) }
                    is ApiResult.Unauthorized -> _uiState.update { it.copy(unauthorizedState = true) }
                    else -> _uiState.update {
                        it.copy(toastMessage = UiText.failure(Res.string.incidents_load_failed, result))
                    }
                }
            }
        }
    }

    // Sends the current figures to the AI assistant (on the server) for an analysis
    fun analyse() = runAnalysis(
        current = { it.analysis },
        set = { ui, state -> ui.copy(analysis = state) },
        request = aiRepository::analyseStatistics
    )

    // Sends all incidents (on the server) to the AI assistant for an analysis of their contents
    fun analyseIncidents() = runAnalysis(
        current = { it.incidentAnalysis },
        set = { ui, state -> ui.copy(incidentAnalysis = state) },
        request = aiRepository::analyseIncidents
    )

    private fun runAnalysis(
        current: (StatisticsUiState) -> AnalysisState,
        set: (StatisticsUiState, AnalysisState) -> StatisticsUiState,
        request: suspend (language: String) -> ApiResult<StatisticsAnalysisResponse>
    ) {
        if (current(_uiState.value) is AnalysisState.Loading) return
        _uiState.update { set(it, AnalysisState.Loading) }
        viewModelScope.launch {
            val state = when (val result = request(currentLanguage())) {
                is ApiResult.Success -> AnalysisState.Done(result.data)
                is ApiResult.Unauthorized -> {
                    _uiState.update { it.copy(unauthorizedState = true) }
                    AnalysisState.Idle
                }
                is ApiResult.HttpError if result.code == 503 -> AnalysisState.Failed(UiText.of(Res.string.ai_unavailable))
                else -> AnalysisState.Failed(UiText.failure(Res.string.analysis_failed, result))
            }
            _uiState.update { set(it, state) }
        }
    }

    fun clearToastMessage() {
        _uiState.update { it.copy(toastMessage = null) }
    }
}

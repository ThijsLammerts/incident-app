package incident.client.data.repository

import incident.client.data.api.AiApi
import incident.client.data.model.ApiResult
import incident.shared.ai.SimilarIncidentsResponse
import incident.shared.ai.StatisticsAnalysisResponse

// An interface so the ViewModels can be tested without the server
interface AiRepository {
    suspend fun getSimilarIncidents(incidentId: Long, language: String): ApiResult<SimilarIncidentsResponse>
    suspend fun analyseStatistics(language: String): ApiResult<StatisticsAnalysisResponse>
}

class DefaultAiRepository(private val aiApi: AiApi) : AiRepository {
    override suspend fun getSimilarIncidents(incidentId: Long, language: String) =
        aiApi.getSimilarIncidents(incidentId, language)

    override suspend fun analyseStatistics(language: String) =
        aiApi.analyseStatistics(language)
}

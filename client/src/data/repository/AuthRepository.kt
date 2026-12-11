package incident.client.data.repository

import incident.client.data.local.LocalIncidentStore
import incident.client.data.api.AuthApi
import incident.client.data.api.SessionManager
import incident.client.data.model.ApiResult
import incident.client.data.model.map

interface AuthRepository {
    suspend fun login(username: String, password: String): ApiResult<Unit>
    suspend fun getSavedToken(): String?
    // [keepLocalData]: the session ended (not an explicit logout), so the offline copy and unsent changes stay for when the user logs in again
    suspend fun logout(keepLocalData: Boolean = false)
}

class DefaultAuthRepository(
    private val authApi: AuthApi,
    private val session: SessionManager,
    private val localStore: LocalIncidentStore
) : AuthRepository {
    override suspend fun login(username: String, password: String): ApiResult<Unit> {
        val result = authApi.login(username, password)
        if (result is ApiResult.Success) {
            session.tokenStore.saveTokens(result.data.token, result.data.refreshToken)
            // another user on this device: remove the previous user's local data first
            localStore.onLogin(username)
        }
        return result.map { }
    }

    override suspend fun getSavedToken(): String? = session.accessToken()

    override suspend fun logout(keepLocalData: Boolean) {
        session.logout()
        // the local copy (and unsent offline changes) belongs to the user who logs out
        if (!keepLocalData) localStore.clearAll()
    }
}

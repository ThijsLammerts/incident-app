package incident.android.data.repository

import incident.android.data.api.AuthApi
import incident.android.data.api.SessionManager
import incident.android.data.model.ApiResult
import incident.android.data.model.map

interface AuthRepository {
    suspend fun login(username: String, password: String): ApiResult<Unit>
    suspend fun getSavedToken(): String?
    suspend fun logout()
}

class DefaultAuthRepository(
    private val authApi: AuthApi,
    private val session: SessionManager
) : AuthRepository {
    override suspend fun login(username: String, password: String): ApiResult<Unit> {
        val result = authApi.login(username, password)
        if (result is ApiResult.Success) {
            session.tokenStore.saveTokens(result.data.token, result.data.refreshToken)
        }
        return result.map { }
    }

    override suspend fun getSavedToken(): String? = session.accessToken()

    override suspend fun logout() {
        session.logout()
    }
}

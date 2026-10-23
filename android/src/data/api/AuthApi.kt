package incident.android.data.api

import incident.android.data.model.ApiResult
import incident.android.util.performRequest
import incident.shared.auth.LoginRequest
import incident.shared.auth.TokenResponse
import io.ktor.client.*
import io.ktor.client.request.*
import io.ktor.http.*

class AuthApi(
    private val client: HttpClient,
    private val session: SessionManager,
    serverConfig: ServerConfig
) {
    private val baseUrl = "${serverConfig.apiUrl}/auth"

    // Wrong credentials give ApiResult.Unauthorized (401), too many attempts HttpError(429)
    suspend fun login(username: String, password: String): ApiResult<TokenResponse> =
        performRequest<TokenResponse>(session, requiresAuth = false) {
            client.post("$baseUrl/login") {
                contentType(ContentType.Application.Json)
                setBody(LoginRequest(username, password))
            }
        }
}

package incident.android.data.api

import incident.android.data.model.ApiResult
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import java.io.IOException

/**
 * The incident photos are only shown to the reporter and to officials, so Coil must send the access
 * token as well, just like performRequest; only to this backend, never to other hosts. A 401 means
 * the token expired: refresh it and try once more.
 *
 * OkHttp runs interceptors on its own background threads, so blocking on the session is fine here.
 */
class AuthImageInterceptor(
    private val serverConfig: ServerConfig,
    private val session: SessionManager
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (!request.url.toString().startsWith(serverConfig.apiUrl + "/")) return chain.proceed(request)

        val token = runBlocking { session.accessToken() } ?: return chain.proceed(request)
        val response = chain.proceed(request.withToken(token))
        if (response.code != 401) return response

        val refreshed = try {
            runBlocking { session.refresh(token) }
        } catch (e: IOException) {
            return response
        }
        if (refreshed !is ApiResult.Success) return response
        response.close()
        return chain.proceed(request.withToken(refreshed.data))
    }

    private fun Request.withToken(token: String): Request =
        newBuilder().header("Authorization", "Bearer $token").build()
}

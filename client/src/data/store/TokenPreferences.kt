package incident.client.data.store

import incident.client.platform.KeyValueStore

/**
 * Where the tokens of the logged in user are kept; an interface so the session logic can be tested
 * without platform storage.
 */
interface TokenStore {
    suspend fun getToken(): String?
    suspend fun getRefreshToken(): String?
    suspend fun saveTokens(token: String, refreshToken: String?)
    suspend fun clearToken()
}

/** [TokenStore] on the platform's key-value storage (DataStore `user_prefs` on Android). */
class TokenPreferences(private val store: KeyValueStore) : TokenStore {
    companion object {
        const val TOKEN_KEY = "auth_token"
        const val REFRESH_TOKEN_KEY = "refresh_token"
    }

    override suspend fun saveTokens(token: String, refreshToken: String?) {
        store.put(TOKEN_KEY, token)
        // an older server sends no refresh token: then the session ends with the access token
        if (refreshToken != null) store.put(REFRESH_TOKEN_KEY, refreshToken) else store.remove(REFRESH_TOKEN_KEY)
    }

    override suspend fun getToken(): String? = store.get(TOKEN_KEY)

    override suspend fun getRefreshToken(): String? = store.get(REFRESH_TOKEN_KEY)

    override suspend fun clearToken() {
        store.remove(TOKEN_KEY, REFRESH_TOKEN_KEY)
    }
}

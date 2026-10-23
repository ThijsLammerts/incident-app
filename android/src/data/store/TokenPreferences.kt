package incident.android.data.store

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("user_prefs")

/**
 * Where the tokens of the logged in user are kept; an interface so the session logic can be tested
 * without Android storage.
 */
interface TokenStore {
    suspend fun getToken(): String?
    suspend fun getRefreshToken(): String?
    suspend fun saveTokens(token: String, refreshToken: String?)
    suspend fun clearToken()
}

class TokenPreferences(private val context: Context) : TokenStore {
    companion object {
        val TOKEN_KEY = stringPreferencesKey("auth_token")
        val REFRESH_TOKEN_KEY = stringPreferencesKey("refresh_token")
    }

    override suspend fun saveTokens(token: String, refreshToken: String?) {
        context.dataStore.edit { prefs ->
            prefs[TOKEN_KEY] = token
            // an older server sends no refresh token: then the session ends with the access token
            if (refreshToken != null) prefs[REFRESH_TOKEN_KEY] = refreshToken else prefs.remove(REFRESH_TOKEN_KEY)
        }
    }

    override suspend fun getToken(): String? = context.dataStore.data.map { prefs -> prefs[TOKEN_KEY] }.first()

    override suspend fun getRefreshToken(): String? =
        context.dataStore.data.map { prefs -> prefs[REFRESH_TOKEN_KEY] }.first()

    override suspend fun clearToken() {
        context.dataStore.edit { prefs ->
            prefs.remove(TOKEN_KEY)
            prefs.remove(REFRESH_TOKEN_KEY)
        }
    }
}

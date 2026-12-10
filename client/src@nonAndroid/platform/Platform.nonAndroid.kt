package incident.client.platform

import androidx.compose.runtime.Composable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * Synchronous string storage of one platform (java.util.prefs on desktop, localStorage in the
 * browser), wrapped by [ObservableKeyValueStore].
 */
internal interface KeyValueBackend {
    fun read(key: String): String?
    fun write(key: String, value: String)
    fun delete(key: String)
}

/** [KeyValueStore] over a [KeyValueBackend] that also notifies observers of changes made through it. */
internal class ObservableKeyValueStore(private val backend: KeyValueBackend) : KeyValueStore {
    /** Bumped on every write so [observe] re-reads the backend. */
    private val version = MutableStateFlow(0)

    override fun observe(key: String): Flow<String?> =
        version.map { backend.read(key) }.distinctUntilChanged()

    override suspend fun get(key: String): String? = backend.read(key)

    override suspend fun put(key: String, value: String) {
        backend.write(key, value)
        version.update { it + 1 }
    }

    override suspend fun remove(vararg keys: String) {
        keys.forEach(backend::delete)
        version.update { it + 1 }
    }
}

/** Desktop and web follow the OS/browser language and have no settings screen to open. */
@Composable
actual fun rememberOpenLanguageSettings(): (() -> Unit)? = null

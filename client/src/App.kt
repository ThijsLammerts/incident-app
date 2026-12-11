package incident.client

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import coil3.ImageLoader
import coil3.annotation.ExperimentalCoilApi
import coil3.compose.setSingletonImageLoaderFactory
import coil3.network.ktor3.KtorNetworkFetcherFactory
import incident.client.data.api.ServerConfig
import incident.client.data.api.SessionManager
import incident.client.data.api.sendAccessTokenForImages
import incident.client.navigation.AppNavigation
import incident.client.data.local.Connectivity
import incident.client.data.local.LocalIncidentStore
import incident.client.data.sync.SyncManager
import incident.client.ui.components.SyncNoticesDialog
import incident.client.ui.components.SyncStatusBanner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import incident.client.platform.RequestLocalNetworkPermission
import incident.client.platform.createHttpClient
import incident.client.ui.components.ToastHost
import incident.client.ui.theme.IncidentsComposeTheme
import incident.client.util.DisplayNames
import org.koin.compose.koinInject

/**
 * Root composable shared by the Android, desktop and web apps. Koin must have been started (see
 * [incident.client.di.initKoin]) before.
 *
 * Coil loads every image (incident photos, map tiles) through its own Ktor client that adds the
 * access token for requests to the backend, so the private incident photos can be shown.
 */
@OptIn(ExperimentalCoilApi::class)
@Composable
fun App() {
    val serverConfig = koinInject<ServerConfig>()
    val session = koinInject<SessionManager>()
    setSingletonImageLoaderFactory { context ->
        val imageClient = createHttpClient {}.apply { sendAccessTokenForImages(serverConfig, session) }
        ImageLoader.Builder(context)
            .components { add(KtorNetworkFetcherFactory(imageClient)) }
            .build()
    }

    // The translated enum names used for searching are read once, before the first screen
    // offline support: send the queued offline changes while the app is open, and show the state
    val syncManager = koinInject<SyncManager>()
    val localStore = koinInject<LocalIncidentStore>()
    val connectivity = koinInject<Connectivity>()
    LaunchedEffect(syncManager) { syncManager.start(this) }
    val offline by connectivity.offline.collectAsState()
    val pendingChanges by localStore.pendingCount.collectAsState(initial = 0)
    val notices by localStore.notices.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    val displayNames = koinInject<DisplayNames>()
    var namesLoaded by remember { mutableStateOf(false) }
    LaunchedEffect(displayNames) {
        displayNames.load()
        namesLoaded = true
    }

    IncidentsComposeTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            ToastHost {
                RequestLocalNetworkPermission()
                Column(Modifier.fillMaxSize()) {
                    SyncStatusBanner(offline = offline, pendingChanges = pendingChanges)
                    // the banner already took the status bar area: the screens below must not add it again
                    val belowBanner = if (offline || pendingChanges > 0) Modifier.consumeWindowInsets(WindowInsets.statusBars) else Modifier
                    Box(Modifier.weight(1f).then(belowBanner)) {
                        if (namesLoaded) AppNavigation()
                    }
                }
                SyncNoticesDialog(notices) { scope.launch { localStore.clearNotices() } }
            }
        }
    }
}

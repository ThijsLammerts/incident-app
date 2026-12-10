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
                if (namesLoaded) AppNavigation()
            }
        }
    }
}

package incident.web

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import incident.client.App
import incident.client.di.initKoin
import kotlinx.browser.window

/**
 * Web entry point (Kotlin/Wasm). Served by the server itself on a default port (as when deployed,
 * https on 443), the API is on the same origin. Otherwise (the dev server on e.g. 8081) the backend
 * is expected on port 8080 of the host the page was loaded from, so the app also works when opened
 * from another device on the network.
 */
@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    val location = window.location
    val serverUrl = if (location.port.isEmpty()) location.origin
    else "${location.protocol}//${location.hostname}:8080"
    initKoin(serverUrl = serverUrl)
    ComposeViewport {
        App()
    }
}

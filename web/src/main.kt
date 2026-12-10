package incident.web

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import incident.client.App
import incident.client.di.initKoin
import kotlinx.browser.window

/**
 * Web entry point (Kotlin/Wasm). The backend is expected on port 8080 of the host the page was
 * loaded from, so the app also works when opened from another device on the network.
 */
@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    initKoin(serverUrl = "${window.location.protocol}//${window.location.hostname}:8080")
    ComposeViewport {
        App()
    }
}

package incident.web

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import incident.client.App
import incident.client.core.network.ServerConfig
import incident.client.di.initKoin
import kotlinx.browser.window
import org.w3c.dom.url.URLSearchParams

/** Port of the local development web server (`./kotlin run -m web --port 8081`). */
private const val DEV_WEB_PORT = "8081"

/** Web entry point (Kotlin/Wasm). See [serverUrl] for which backend it talks to. */
@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    initKoin(serverUrl = serverUrl())
    ComposeViewport {
        App()
    }
}

/**
 * The backend this page talks to:
 * - `?server=<url>`, e.g. `http://127.0.0.1:8081/?server=http://127.0.0.1:8080` for a local backend,
 *   but only on a page served from this computer: a link to a hosted page could otherwise send the
 *   user's password to a server of the link's choosing;
 * - else, on the development web server (port 8081), the hosted server on Nodge;
 * - else the address the page came from: the server serves the web app itself when deployed
 *   (`WEB_DIR`, https on the default port), so the API is on the same origin.
 */
private fun serverUrl(): String {
    val location = window.location
    val isLocalPage = location.hostname == "localhost" || location.hostname == "127.0.0.1"
    val requested = URLSearchParams(location.search.toJsString()).get("server")
        ?.trim()?.trimEnd('/')
        ?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
    return when {
        requested != null && isLocalPage -> requested
        location.port == DEV_WEB_PORT -> ServerConfig.HOSTED_SERVER_URL
        else -> location.origin
    }
}

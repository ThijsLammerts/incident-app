package incident.desktop

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import incident.client.App
import incident.client.di.initKoin

/**
 * Desktop entry point. The backend runs on the same computer by default; another address can be
 * given with the INCIDENT_SERVER_URL environment variable.
 */
fun main() {
    initKoin(serverUrl = System.getenv("INCIDENT_SERVER_URL") ?: "http://127.0.0.1:8080")
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "Incidents",
            state = rememberWindowState(width = 480.dp, height = 900.dp)
        ) {
            App()
        }
    }
}

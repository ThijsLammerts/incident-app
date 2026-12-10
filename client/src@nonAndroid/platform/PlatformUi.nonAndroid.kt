package incident.client.platform

import androidx.compose.runtime.Composable

@Composable
actual fun hasLocalNetworkPermission(): Boolean = true

@Composable
actual fun RequestLocalNetworkPermission() = Unit

@Composable
actual fun rememberOpenAppSettings(): (() -> Unit)? = null

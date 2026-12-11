package incident.client.core.util

import androidx.compose.ui.text.intl.Locale

/** The language the app shows its texts in ("nl" or "en"), e.g. for answers written by the server. */
fun currentLanguage(): String = if (Locale.current.language == "nl") "nl" else "en"

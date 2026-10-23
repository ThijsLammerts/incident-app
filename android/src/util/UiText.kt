package incident.android.util

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import incident.android.R
import incident.android.data.model.ApiResult
import kotlinx.serialization.Serializable

/**
 * A text for the user, as a reference to a string resource instead of a finished string. ViewModels
 * use it for their messages, so the screen shows them in the language of the device (values/ or
 * values-nl/) and the ViewModels need no Context.
 */
@Serializable
sealed interface UiText {

    @Serializable
    data class Resource(@StringRes val id: Int, val args: List<String> = emptyList()) : UiText

    // Several texts after each other, e.g. what failed followed by why
    @Serializable
    data class Combined(val parts: List<UiText>) : UiText

    fun asString(context: Context): String = when (this) {
        is Resource -> context.getString(id, *args.toTypedArray())
        is Combined -> parts.joinToString(" ") { it.asString(context) }
    }

    @Composable
    fun asString(): String = asString(LocalContext.current)

    companion object {
        fun of(@StringRes id: Int, vararg args: String): UiText = Resource(id, args.toList())

        /**
         * "<what failed> <why>", e.g. "The priority could not be changed. Cannot reach the server."
         */
        fun failure(@StringRes whatFailed: Int, result: ApiResult<*>): UiText =
            Combined(listOf(of(whatFailed), result.failureReason()))

        fun failure(whatFailed: UiText, result: ApiResult<*>): UiText =
            Combined(listOf(whatFailed, result.failureReason()))
    }
}

// Why a request failed, as far as it matters to the user
enum class FailureKind {
    NETWORK, TIMEOUT, SESSION_EXPIRED, INVALID_REQUEST, FORBIDDEN, NOT_FOUND, TOO_MANY_REQUESTS, SERVER, UNKNOWN
}

fun ApiResult<*>.failureKind(): FailureKind = when (this) {
    is ApiResult.NetworkError -> FailureKind.NETWORK
    is ApiResult.Timeout -> FailureKind.TIMEOUT
    ApiResult.Unauthorized -> FailureKind.SESSION_EXPIRED
    is ApiResult.HttpError -> when (code) {
        400 -> FailureKind.INVALID_REQUEST
        403 -> FailureKind.FORBIDDEN
        404 -> FailureKind.NOT_FOUND
        429 -> FailureKind.TOO_MANY_REQUESTS
        else -> FailureKind.SERVER
    }
    is ApiResult.Unknown, is ApiResult.Success -> FailureKind.UNKNOWN
}

/**
 * Why a request failed, in words for the user. The technical details (exception messages) are not
 * shown; they are logged by performRequest.
 */
fun ApiResult<*>.failureReason(): UiText = UiText.of(
    when (failureKind()) {
        FailureKind.NETWORK -> R.string.error_network
        FailureKind.TIMEOUT -> R.string.error_timeout
        FailureKind.SESSION_EXPIRED -> R.string.error_session_expired
        FailureKind.INVALID_REQUEST -> R.string.error_invalid_request
        FailureKind.FORBIDDEN -> R.string.error_forbidden
        FailureKind.NOT_FOUND -> R.string.error_not_found
        FailureKind.TOO_MANY_REQUESTS -> R.string.error_too_many_requests
        FailureKind.SERVER -> R.string.error_server
        FailureKind.UNKNOWN -> R.string.error_unknown
    }
)

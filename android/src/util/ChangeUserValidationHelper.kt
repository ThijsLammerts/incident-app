package incident.android.util

import android.content.Context
import android.widget.Toast
import incident.android.R
import java.util.regex.Pattern

object ChangeUserValidationHelper {

    fun validateUserProfile(
        context: Context,
        username: String,
        email: String,
        currentPassword: String,
        newPassword: String,
        confirmPassword: String
    ): Boolean {
        val isChangingPassword = currentPassword.isNotBlank() ||
                newPassword.isNotBlank() ||
                confirmPassword.isNotBlank()

        val error = when {
            username.isBlank() -> UiText.of(R.string.error_username_required)
            username.length < MIN_USERNAME_LENGTH ->
                UiText.of(R.string.error_username_too_short, MIN_USERNAME_LENGTH.toString())
            email.isBlank() -> UiText.of(R.string.error_email_required)
            !isValidEmail(email) -> UiText.of(R.string.error_invalid_email)
            !isChangingPassword -> null
            currentPassword.isBlank() -> UiText.of(R.string.error_current_password_required)
            newPassword.isBlank() -> UiText.of(R.string.error_new_password_required)
            newPassword.length < MIN_PASSWORD_LENGTH ->
                UiText.of(R.string.error_password_too_short, MIN_PASSWORD_LENGTH.toString())
            confirmPassword.isBlank() -> UiText.of(R.string.error_confirm_password_required)
            newPassword != confirmPassword -> UiText.of(R.string.error_passwords_do_not_match)
            else -> null
        }

        error?.let { Toast.makeText(context, it.asString(context), Toast.LENGTH_LONG).show() }
        return error == null
    }

    private const val MIN_USERNAME_LENGTH = 3
    private const val MIN_PASSWORD_LENGTH = 6

    private fun isValidEmail(email: String): Boolean {
        val emailRegex = Pattern.compile(
            "^[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,6}$",
            Pattern.CASE_INSENSITIVE
        )
        return emailRegex.matcher(email).matches()
    }
}
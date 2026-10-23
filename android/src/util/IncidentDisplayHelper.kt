package incident.android.util

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import incident.android.R
import incident.shared.incidents.Category
import incident.shared.incidents.Priority
import incident.shared.incidents.Status
import incident.shared.users.Role
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

object IncidentDisplayHelper {
    fun getStatusColor(status: Status): Color {
        return when (status) {
            Status.REPORTED -> Color(0xFFFFC107)
            Status.ASSIGNED -> Color(0xFFFF6B35)
            Status.RESOLVED -> Color(0xFF4CAF50)
        }
    }

    // Server timestamps are UTC
    fun formatDateForDisplay(dateTime: LocalDateTime): String {
        val local = dateTime.toInstant(TimeZone.UTC).toLocalDateTime(TimeZone.currentSystemDefault())
        val day = local.date.day.toString().padStart(2, '0')
        val month = local.date.month.number.toString().padStart(2, '0')
        return "$day-$month-${local.date.year}"
    }

    fun formatDateForDisplay(dateString: String): String {
        return try {
            val normalized = if (!dateString.endsWith("Z")) "${dateString}Z" else dateString
            val instant = Instant.parse(normalized)
            val localDateTime = instant.toLocalDateTime(TimeZone.currentSystemDefault())

            val day = localDateTime.date.day.toString().padStart(2, '0')
            val month = localDateTime.date.month.number.toString().padStart(2, '0')
            val year = localDateTime.date.year

            "$day-$month-$year"
        } catch (e: Exception) {
            dateString
        }
    }


    // Display names in the language of the device (values/ and values-nl/ strings)
    @Composable
    fun formatCategoryText(category: Category): String = stringResource(categoryNameRes(category))

    @Composable
    fun formatStatusText(status: Status): String = stringResource(statusNameRes(status))

    @Composable
    fun formatPriorityText(priority: Priority): String = stringResource(priorityNameRes(priority))

    @Composable
    fun formatRoleText(role: Role): String = stringResource(roleNameRes(role))

    // For code outside of Compose, e.g. searching in a ViewModel
    fun displayName(context: Context, value: Enum<*>): String = when (value) {
        is Category -> context.getString(categoryNameRes(value))
        is Status -> context.getString(statusNameRes(value))
        is Priority -> context.getString(priorityNameRes(value))
        is Role -> context.getString(roleNameRes(value))
        else -> value.name
    }

    @StringRes
    fun roleNameRes(role: Role): Int = when (role) {
        Role.USER -> R.string.role_user
        Role.OFFICIAL -> R.string.role_official
        Role.ADMIN -> R.string.role_admin
    }

    @StringRes
    fun statusNameRes(status: Status): Int = when (status) {
        Status.REPORTED -> R.string.status_reported
        Status.ASSIGNED -> R.string.status_assigned
        Status.RESOLVED -> R.string.status_resolved
    }

    @StringRes
    fun priorityNameRes(priority: Priority): Int = when (priority) {
        Priority.LOW -> R.string.priority_low
        Priority.NORMAL -> R.string.priority_normal
        Priority.HIGH -> R.string.priority_high
        Priority.CRITICAL -> R.string.priority_critical
    }

    @StringRes
    fun categoryNameRes(category: Category): Int = when (category) {
        Category.CRIME -> R.string.category_crime
        Category.ENVIRONMENT -> R.string.category_environment
        Category.COMMUNAL -> R.string.category_communal
        Category.TRAFFIC -> R.string.category_traffic
        Category.CAR_NUISANCE -> R.string.category_car_nuisance
        Category.OTHER -> R.string.category_other
    }
}
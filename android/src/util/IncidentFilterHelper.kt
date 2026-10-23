package incident.android.util

import incident.shared.incidents.Category
import incident.shared.incidents.IncidentResponse
import incident.shared.incidents.Priority
import incident.shared.incidents.Status

object IncidentFilterHelper {

    fun filterIncidents(
        incidents: List<IncidentResponse>,
        searchQuery: String = "",
        priorityFilter: Set<Priority> = emptySet(),
        statusFilter: Set<Status> = emptySet(),
        categoryFilter: Set<Category> = emptySet(),
        // the name shown in the app (e.g. "Verkeer" for TRAFFIC), so users can search for what they see
        displayName: (Enum<*>) -> String = { it.name }
    ): List<IncidentResponse> {

        // plates are stored without dashes, so "Z-797-HL", "z797hl" and "797" all find Z797HL
        val plateQuery = searchQuery.filterNot { it == '-' || it.isWhitespace() }

        return incidents.filter { incident ->
            val matchesSearch = searchQuery.isBlank() ||
                    incident.description.contains(searchQuery, ignoreCase = true) ||
                    listOf(incident.category, incident.priority, incident.status).any { value ->
                        value.name.contains(searchQuery, ignoreCase = true) ||
                                displayName(value).contains(searchQuery, ignoreCase = true)
                    } ||
                    matchesVehicle(incident, searchQuery, plateQuery)

            val matchesPriority = priorityFilter.isEmpty() ||
                    priorityFilter.contains(incident.priority)

            val matchesStatus = statusFilter.isEmpty() ||
                    statusFilter.contains(incident.status)

            val matchesCategory = categoryFilter.isEmpty() ||
                    categoryFilter.contains(incident.category)

            matchesSearch && matchesPriority && matchesStatus && matchesCategory
        }
    }

    // license plate, or brand and model as shown in the list ("NISSAN QASHQAI")
    private fun matchesVehicle(incident: IncidentResponse, searchQuery: String, plateQuery: String): Boolean {
        val matchesPlate = plateQuery.isNotEmpty() &&
                incident.licensePlate?.contains(plateQuery, ignoreCase = true) == true
        val brandAndModel = incident.vehicle?.let { listOfNotNull(it.brand, it.model).joinToString(" ") }
        val matchesBrandOrModel = brandAndModel?.contains(searchQuery.trim(), ignoreCase = true) == true
        return matchesPlate || matchesBrandOrModel
    }

    fun hasActiveFilters(
        searchQuery: String = "",
        priorityFilter: Set<Priority> = emptySet(),
        statusFilter: Set<Status> = emptySet(),
        categoryFilter: Set<Category> = emptySet()
    ): Boolean {
        return searchQuery.isNotEmpty() ||
                priorityFilter.isNotEmpty() ||
                statusFilter.isNotEmpty() ||
                categoryFilter.isNotEmpty()
    }
}

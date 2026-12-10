package incident.client.util

import incident.shared.incidents.Category
import incident.shared.incidents.IncidentStatistics
import incident.shared.incidents.IncidentResponse
import incident.shared.incidents.Priority
import incident.shared.incidents.Status
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.hours

/** Unit tests for [IncidentStatistics.from]; common tests that run on every client platform. */
class IncidentStatisticsTest {

    /** Fixed "current time" so overdue checks and the per-day window are deterministic. */
    private val now = LocalDateTime(2026, 12, 4, 12, 0)

    /**
     * Builds an [IncidentResponse] with sensible defaults: reported today at 09:00, due in the
     * future (so not overdue), unresolved. Tests override only the fields they care about.
     */
    private fun incident(
        id: Long,
        status: Status = Status.REPORTED,
        category: Category = Category.OTHER,
        priority: Priority = Priority.LOW,
        createdAt: LocalDateTime = LocalDateTime(2026, 12, 4, 9, 0),
        completedAt: LocalDateTime? = null,
        dueAt: LocalDateTime = LocalDateTime(2026, 12, 10, 9, 0)
    ) = IncidentResponse(
        reportedBy = 1L,
        category = category,
        description = "test $id",
        latitude = 0.0,
        longitude = 0.0,
        images = emptyList(),
        priority = priority,
        status = status,
        createdAt = createdAt,
        updatedAt = createdAt,
        completedAt = completedAt,
        dueAt = dueAt,
        isAnonymous = false,
        id = id
    )

    /** Without incidents all counts are zero, there is no average, but the trend still has 14 (empty) days. */
    @Test
    fun `empty list gives zero counts and no average`() {
        val stats = IncidentStatistics.from(emptyList(), now)

        assertEquals(0, stats.total)
        assertEquals(0, stats.open)
        assertEquals(0, stats.overdue)
        assertNull(stats.averageResolutionTime)
        assertEquals(IncidentStatistics.DAYS_IN_TREND, stats.perDay.size)
        assertEquals(0, stats.perDay.sumOf { it.second })
    }

    /** A resolved incident past its due date is neither open nor overdue. */
    @Test
    fun `counts open, overdue and status split`() {
        val stats = IncidentStatistics.from(
            listOf(
                incident(1, Status.REPORTED),
                incident(2, Status.ASSIGNED, dueAt = LocalDateTime(2026, 12, 1, 9, 0)), // overdue
                incident(3, Status.RESOLVED, dueAt = LocalDateTime(2026, 12, 1, 9, 0),  // resolved: not overdue
                    completedAt = LocalDateTime(2026, 12, 4, 11, 0))
            ),
            now
        )

        assertEquals(3, stats.total)
        assertEquals(2, stats.open)
        assertEquals(1, stats.overdue)
        assertEquals(
            listOf(Status.REPORTED to 1, Status.ASSIGNED to 1, Status.RESOLVED to 1),
            stats.byStatus
        )
    }

    /** (2 h + 4 h) / 2 = 3 h; the unresolved incident is ignored. */
    @Test
    fun `average resolution time uses resolved incidents only`() {
        val stats = IncidentStatistics.from(
            listOf(
                incident(1, Status.RESOLVED, createdAt = LocalDateTime(2026, 12, 4, 8, 0),
                    completedAt = LocalDateTime(2026, 12, 4, 10, 0)), // 2 h
                incident(2, Status.RESOLVED, createdAt = LocalDateTime(2026, 12, 4, 6, 0),
                    completedAt = LocalDateTime(2026, 12, 4, 10, 0)), // 4 h
                incident(3, Status.ASSIGNED)
            ),
            now
        )

        assertEquals(3.hours, stats.averageResolutionTime)
    }

    /** Categories are sorted by count descending; priorities stay in enum order (LOW..CRITICAL). */
    @Test
    fun `categories are ranked largest first and priorities keep natural order`() {
        val stats = IncidentStatistics.from(
            listOf(
                incident(1, category = Category.TRAFFIC, priority = Priority.CRITICAL),
                incident(2, category = Category.TRAFFIC, priority = Priority.CRITICAL),
                incident(3, category = Category.CRIME, priority = Priority.LOW)
            ),
            now
        )

        assertEquals(Category.TRAFFIC to 2, stats.byCategory.first())
        assertEquals(Category.CRIME to 1, stats.byCategory[1])
        assertEquals(Priority.entries.toList(), stats.byPriority.map { it.first })
        assertEquals(Priority.CRITICAL to 2, stats.byPriority.last())
    }

    /** The window runs from 21 Nov to 4 Dec inclusive; a report from 1 Nov falls outside it. */
    @Test
    fun `per day covers the last 14 days ending today and ignores older reports`() {
        val stats = IncidentStatistics.from(
            listOf(
                incident(1, createdAt = LocalDateTime(2026, 12, 4, 9, 0)),
                incident(2, createdAt = LocalDateTime(2026, 12, 4, 10, 0)),
                incident(3, createdAt = LocalDateTime(2026, 11, 21, 9, 0)), // first day of the window
                incident(4, createdAt = LocalDateTime(2026, 11, 1, 9, 0))   // outside the window
            ),
            now
        )

        assertEquals(LocalDate(2026, 11, 21), stats.perDay.first().first)
        assertEquals(LocalDate(2026, 12, 4) to 2, stats.perDay.last())
        assertEquals(1, stats.perDay.first().second)
        assertEquals(3, stats.perDay.sumOf { it.second })
    }
}

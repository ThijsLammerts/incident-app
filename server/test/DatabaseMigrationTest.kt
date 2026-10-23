package incident.server

import incident.server.core.DatabaseFactory
import incident.server.incidents.IncidentImagesTable
import incident.server.incidents.IncidentsTable
import incident.server.users.UsersTable
import org.flywaydb.core.api.CoreMigrationType as MigrationType
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import kotlin.test.Test
import kotlin.test.assertEquals

class DatabaseMigrationTest {
    private val tables = arrayOf(UsersTable, IncidentsTable, IncidentImagesTable)

    @Test
    fun `migrations create exactly the schema of the Exposed tables`() {
        val database = DatabaseFactory.init(url = "jdbc:h2:mem:migrations-new;DB_CLOSE_DELAY=-1")

        // Fails when a table object is changed without a matching migration (or the other way round)
        val missingChanges = transaction(database) {
            @Suppress("DEPRECATION")
            SchemaUtils.statementsRequiredToActualizeScheme(*tables)
        }
        assertEquals(emptyList(), missingChanges)
    }

    @Test
    fun `PostgreSQL migrations create exactly the schema of the Exposed tables`() {
        val url = PostgresTestDatabase.fresh()
        val database = DatabaseFactory.init(url = url, user = PostgresTestDatabase.user, password = PostgresTestDatabase.password)

        val missingChanges = transaction(database) {
            @Suppress("DEPRECATION")
            SchemaUtils.statementsRequiredToActualizeScheme(*tables)
        }
        assertEquals(emptyList(), missingChanges)
    }

    @Test
    fun `a database from before Flyway is baselined instead of created again`() {
        val url = "jdbc:h2:mem:migrations-existing;DB_CLOSE_DELAY=-1"
        // the schema as SchemaUtils created it before Flyway was introduced
        val oldDatabase = Database.connect(url, driver = DatabaseFactory.H2_DRIVER)
        transaction(oldDatabase) { SchemaUtils.create(*tables) }

        // V1 would fail with "table already exists" if it was executed
        DatabaseFactory.init(url = url)

        val applied = DatabaseFactory.flyway(url).info().applied()
        assertEquals(listOf("1" to MigrationType.BASELINE), applied.map { it.version.version to it.type })
    }
}

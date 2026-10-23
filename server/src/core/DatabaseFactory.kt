package incident.server.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.flywaydb.core.Flyway
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.transactions.suspendTransaction

/**
 * Single place where the JDBC connection is configured and the schema is migrated.
 *
 * Only the four [init] parameters are database-specific, so moving from H2 to a real database
 * (PostgreSQL) is a matter of passing another url/driver/credentials; the tables and the
 * repositories stay exactly the same.
 */
object DatabaseFactory {

    // --- H2, in memory --------------------------------------------------------------------------
    // Everything is lost when the connection closes, so DB_CLOSE_DELAY=-1 keeps the database alive
    // as long as the JVM lives. Ideal for demos and tests: every start begins with an empty schema.
    const val H2_IN_MEMORY_URL = "jdbc:h2:mem:incidents;DB_CLOSE_DELAY=-1"

    // --- H2, stored in a file -------------------------------------------------------------------
    // Survives restarts: H2 creates ./data/incidents.mv.db relative to the working directory.
    // Use it by passing this url to init(), e.g. DatabaseFactory.init(url = H2_FILE_URL).
    // AUTO_SERVER=TRUE additionally allows a second process (a database tool) to connect.
    const val H2_FILE_URL = "jdbc:h2:file:./data/incidents;AUTO_SERVER=TRUE"

    const val H2_DRIVER = "org.h2.Driver"

    // --- PostgreSQL -----------------------------------------------------------------------------
    // Add the driver dependencies (org.postgresql:postgresql and org.flywaydb:flyway-database-postgresql)
    // and call, for example:
    //   DatabaseFactory.init(
    //       url = "jdbc:postgresql://localhost:5432/incidents",
    //       driver = "org.postgresql.Driver",
    //       user = "postgres",
    //       password = "secret"
    //   )
    // The migrations are written for H2; check them (e.g. TEXT, TIMESTAMP(9)) before using them on
    // another database. The credentials normally come from the configuration or the environment.

    /**
     * Brings the schema up to date with the Flyway migrations in resources/db/migration and then
     * connects Exposed to the database.
     *
     * A schema change (new column, renamed column, ...) is a new migration file
     * V<n>__description.sql next to the existing ones, together with the change of the Exposed
     * table object. Flyway records the applied migrations in the table flyway_schema_history.
     */
    fun init(
        url: String = H2_IN_MEMORY_URL,
        driver: String = H2_DRIVER,
        user: String = "",
        password: String = ""
    ): Database {
        migrate(url, user, password)
        return Database.connect(url = url, driver = driver, user = user, password = password)
    }

    private fun migrate(url: String, user: String, password: String) {
        Flyway.configure()
            .dataSource(url, user, password)
            .locations("classpath:db/migration")
            // A database created before Flyway was introduced already has the schema of V1, but no
            // flyway_schema_history: record it as version 1 instead of running V1 on it.
            .baselineOnMigrate(true)
            .baselineVersion("1")
            .load()
            .migrate()
    }
}

/**
 * Runs [block] in a suspending transaction on the IO dispatcher: JDBC calls are blocking, so they
 * must not occupy the threads that Ktor uses to handle requests.
 */
suspend fun <T> dbQuery(block: suspend JdbcTransaction.() -> T): T =
    withContext(Dispatchers.IO) {
        suspendTransaction(statement = block)
    }

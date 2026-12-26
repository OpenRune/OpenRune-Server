package org.rsmod.api.db.jdbc

import dev.or2.central.db.FlywayMigrator
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres
import java.sql.DriverManager
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.db.DatabaseConfig
import org.rsmod.api.db.DatabaseConnection
import org.rsmod.api.server.config.ServerConfig

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Execution(ExecutionMode.SAME_THREAD)
class GameDatabaseReconnectTest {
    private lateinit var postgres: EmbeddedPostgres
    private lateinit var database: GameDatabase

    @BeforeAll
    fun startPostgres() {
        postgres = EmbeddedPostgres.start()
        FlywayMigrator.migrate(url(), "postgres", "postgres")
        execute("INSERT INTO realms (realm_id, name) VALUES (9001, 'Test')")
        execute(
            "INSERT INTO worlds (world_id, host, activity, realm_id) VALUES (9001, 'a', 'a', 9001)"
        )
    }

    @AfterAll
    fun stopPostgres() {
        postgres.close()
    }

    @BeforeEach
    fun connect() {
        val config = DatabaseConfig(url(), "postgres", "postgres", false)
        val serverConfig =
            ServerConfig(
                name = "test",
                gamePort = 1,
                revision = 1,
                environment = "TEST",
                world = 9001,
                worldTypes = listOf("main"),
            )
        database = GameDatabase({ config }, { serverConfig })
        database.connect(GameConnection { config })
    }

    @AfterEach
    fun close() {
        runCatching { database.close() }
    }

    @Test
    fun `a suspending transaction works after postgres dropped the connection`() = runBlocking {
        val before = database.withTransaction(::backendPid)
        dropBackend(before)
        val after = database.withTransaction(::backendPid)
        assertEquals(1, liveBackends(after))
    }

    @Test
    fun `a blocking transaction works after postgres dropped the connection`() {
        val before = database.withTransactionBlocking(block = ::backendPid)
        dropBackend(before)
        val after = database.withTransactionBlocking(block = ::backendPid)
        assertEquals(1, liveBackends(after))
    }

    @Test
    fun `a healthy connection is reused`() {
        val before = database.withTransactionBlocking(block = ::backendPid)
        assertEquals(before, database.withTransactionBlocking(block = ::backendPid))
    }

    @Test
    fun `a closed database does not reconnect`() {
        database.close()
        assertThrows(IllegalStateException::class.java) {
            database.withTransactionBlocking(block = ::backendPid)
        }
    }

    private fun url(): String = postgres.getJdbcUrl("postgres", "postgres")

    private fun backendPid(connection: DatabaseConnection): Int =
        connection.prepareStatement("SELECT pg_backend_pid()").use { statement ->
            statement.executeQuery().use { rows ->
                rows.next()
                rows.getInt(1)
            }
        }

    private fun dropBackend(pid: Int) {
        queryInt("SELECT pg_terminate_backend($pid)::int")
        repeat(100) {
            if (liveBackends(pid) == 0) return
            Thread.sleep(20)
        }
        error("Backend $pid did not stop.")
    }

    private fun liveBackends(pid: Int): Int =
        queryInt("SELECT count(*) FROM pg_stat_activity WHERE pid = $pid")

    private fun execute(sql: String) {
        DriverManager.getConnection(url(), "postgres", "postgres").use { connection ->
            connection.createStatement().use { it.execute(sql) }
        }
    }

    private fun queryInt(sql: String): Int =
        DriverManager.getConnection(url(), "postgres", "postgres").use { connection ->
            connection.createStatement().use { statement ->
                statement.executeQuery(sql).use { rows ->
                    rows.next()
                    rows.getInt(1)
                }
            }
        }
}

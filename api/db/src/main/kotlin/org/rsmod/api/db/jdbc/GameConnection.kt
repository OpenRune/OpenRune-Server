package org.rsmod.api.db.jdbc

import jakarta.inject.Inject
import jakarta.inject.Provider
import java.sql.Connection
import java.sql.DriverManager
import java.util.Properties
import org.rsmod.api.db.DatabaseConfig

public class GameConnection
@Inject
constructor(
    private val configProvider: Provider<DatabaseConfig>,
) {
    public fun connect(): Connection {
        val config = configProvider.get()
        val connection =
            DriverManager.getConnection(
                config.jdbcUrl,
                Properties().apply {
                    setProperty("user", config.user)
                    setProperty("password", config.password)
                    setProperty("tcpKeepAlive", "true")
                    setProperty("connectTimeout", CONNECT_TIMEOUT_SECS)
                },
            )
        connection.autoCommit = false
        return connection
    }

    private companion object {
        private const val CONNECT_TIMEOUT_SECS = "5"
    }
}

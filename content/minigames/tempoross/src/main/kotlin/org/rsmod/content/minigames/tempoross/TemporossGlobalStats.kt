package org.rsmod.content.minigames.tempoross

import jakarta.inject.Inject
import jakarta.inject.Provider
import jakarta.inject.Singleton
import org.rsmod.api.db.DatabaseConnection
import org.rsmod.api.db.jdbc.GameDatabase

/**
 * Cross-world Tempoross totals for the Spirit Angler stats board. The single row in
 * `tempoross_global_stats` is the source of truth; the in-memory values are only a cache for the
 * game thread when the database is temporarily unavailable.
 */
@Singleton
class TemporossGlobalStats @Inject constructor(private val database: Provider<GameDatabase>) {
    var totalSubdues: Int = 0
        get() {
            ensureLoaded()
            return field
        }
        private set

    var fastestTicks: Int = 0
        get() {
            ensureLoaded()
            return field
        }
        private set

    private val loadLock = Any()

    @Volatile private var loaded = false

    fun recordSubdue(ticks: Int) {
        ensureLoaded()
        totalSubdues += 1
        if (ticks > 0 && (fastestTicks == 0 || ticks < fastestTicks)) {
            fastestTicks = ticks
        }
        persist(ticks)
    }

    /** Pulls the latest row so a board opened after another world's kill sees it. */
    fun refresh() {
        synchronized(loadLock) {
            runCatching { read { connection -> readInto(connection) } }
                .onSuccess { loaded = true }
        }
    }

    private fun ensureLoaded() {
        if (loaded) return
        refresh()
    }

    private fun persist(ticks: Int) {
        if (ticks <= 0) return
        runCatching {
            database.get().withTransactionBlocking { connection ->
                connection.prepareStatement(CREATE_TABLE).use { it.execute() }
                connection.prepareStatement(UPSERT_STATS).use { statement ->
                    statement.setInt(1, ticks)
                    statement.setInt(2, ticks)
                    statement.setInt(3, ticks)
                    statement.executeUpdate()
                }
            }
        }
    }

    private fun read(block: (DatabaseConnection) -> Unit) {
        database.get().withTransactionBlocking { connection ->
            connection.prepareStatement(CREATE_TABLE).use { it.execute() }
            block(connection)
        }
    }

    private fun readInto(connection: DatabaseConnection) {
        connection.prepareStatement(SELECT_STATS).use { statement ->
            statement.executeQuery().use { result ->
                if (result.next()) {
                    totalSubdues = result.getInt(1)
                    fastestTicks = result.getInt(2)
                }
            }
        }
    }

    private companion object {
        private const val CREATE_TABLE =
            "CREATE TABLE IF NOT EXISTS tempoross_global_stats (" +
                "id SMALLINT PRIMARY KEY CHECK (id = 1), " +
                "total_subdues INTEGER NOT NULL DEFAULT 0, " +
                "fastest_ticks INTEGER NOT NULL DEFAULT 0)"

        private const val SELECT_STATS =
            "SELECT total_subdues, fastest_ticks FROM tempoross_global_stats WHERE id = 1"

        private const val UPSERT_STATS =
            "INSERT INTO tempoross_global_stats (id, total_subdues, fastest_ticks) " +
                "VALUES (1, 1, ?) " +
                "ON CONFLICT (id) DO UPDATE SET " +
                "total_subdues = tempoross_global_stats.total_subdues + 1, " +
                "fastest_ticks = CASE " +
                "WHEN tempoross_global_stats.fastest_ticks = 0 " +
                "OR ? < tempoross_global_stats.fastest_ticks THEN ? " +
                "ELSE tempoross_global_stats.fastest_ticks END"
    }
}

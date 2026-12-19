package org.rsmod.server.logging

import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.filter.Filter
import ch.qos.logback.core.spi.FilterReply

private const val MIGRATION_MESSAGE = "Flyway applied"

/**
 * Drops central's `Flyway applied 0 migration(s)` startup line.
 *
 * `dev.or2.central.db.FlywayMigrator` logs it unconditionally, so both this world and the embedded
 * central print a migration line on every boot even when the schema was already current. Real
 * migrations (and every failure, which logs at warn or error) still come through.
 */
class NoopMigrationFilter : Filter<ILoggingEvent>() {
    override fun decide(event: ILoggingEvent): FilterReply {
        val migrationsApplied = event.argumentArray?.lastOrNull()
        val noop =
            migrationsApplied == 0 && event.message?.contains(MIGRATION_MESSAGE) == true
        return if (noop) FilterReply.DENY else FilterReply.NEUTRAL
    }
}

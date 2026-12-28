package org.rsmod.server.shared.loader

import com.github.michaelbull.logging.InlineLogger
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import org.rsmod.server.logging.LogMarkers

private val SLOW_PLUGIN_THRESHOLD = 500.milliseconds

/**
 * Names every plugin that spent at least half a second in [stage], slowest first, as one indented
 * block under the summary line for that stage. [LogMarkers.SLOW] prints it in red so a boot
 * regression is visible at a glance.
 */
fun reportSlowPlugins(logger: InlineLogger, timings: List<Pair<String, Duration>>, stage: String) {
    val slow =
        timings.filter { it.second >= SLOW_PLUGIN_THRESHOLD }.sortedByDescending { it.second }
    if (slow.isEmpty()) {
        return
    }
    logger.warn(LogMarkers.SLOW) {
        buildString {
            append("Slow $stage:")
            for ((name, duration) in slow) {
                append("\n\t- $name took ${duration.humanize()}")
            }
        }
    }
}

private fun Duration.humanize(): String {
    val millis = inWholeMilliseconds
    val seconds = millis / 1_000
    val remainder = millis % 1_000
    return if (seconds > 0) "${seconds}s ${remainder}ms" else "${remainder}ms"
}

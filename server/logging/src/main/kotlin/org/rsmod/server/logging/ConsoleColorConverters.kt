package org.rsmod.server.logging

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.pattern.ClassicConverter
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.pattern.CompositeConverter
import ch.qos.logback.core.util.CachingDateFormatter

private val ESC = Char(27).toString()
private val ANSI_RESET = "$ESC[0m"
private val ANSI_GRAY = "$ESC[90m"
private val ANSI_GREEN = "$ESC[32m"
private val ANSI_YELLOW = "$ESC[33m"
private val ANSI_BOLD_RED = "$ESC[1;31m"

private const val DEFAULT_TIMESTAMP_FORMAT = "HH:mm:ss"

/**
 * Whether the console appenders emit ANSI escapes.
 *
 * Terminals that cannot render them (and users who do not want them) opt out through `NO_COLOR`,
 * `TERM=dumb` or `-Dopenrune.logging.color=never`; `always` forces colour back on.
 */
internal object ConsoleColor {
    val enabled: Boolean = resolve()

    fun paint(text: String, color: String): String =
        if (enabled) color + text + ANSI_RESET else text

    private fun resolve(): Boolean =
        when (System.getProperty("openrune.logging.color", "auto").lowercase()) {
            "never",
            "false",
            "off" -> false
            "always",
            "true",
            "on" -> true
            else -> System.getenv("NO_COLOR").isNullOrEmpty() && System.getenv("TERM") != "dumb"
        }
}

/** `%ts` or `%ts{date-pattern}` — greyed timestamp, `HH:mm:ss` by default. */
class TimestampColorConverter : ClassicConverter() {
    private lateinit var formatter: CachingDateFormatter

    override fun start() {
        formatter = CachingDateFormatter(firstOption ?: DEFAULT_TIMESTAMP_FORMAT)
        super.start()
    }

    override fun convert(event: ILoggingEvent): String =
        ConsoleColor.paint(formatter.format(event.timeStamp), ANSI_GRAY)
}

/** `%lvl` — the level padded to five columns and coloured by severity. */
class LevelColorConverter : ClassicConverter() {
    override fun convert(event: ILoggingEvent): String =
        ConsoleColor.paint(event.level.toString().padEnd(5), event.level.consoleColor())
}

/**
 * `%hlmsg` — the message, coloured on warnings and errors (and on anything carrying
 * [LogMarkers.SLOW]) and left plain otherwise.
 */
class MessageColorConverter : ClassicConverter() {
    override fun convert(event: ILoggingEvent): String {
        val message = event.formattedMessage
        if (event.markerList?.any { it.contains(LogMarkers.SLOW) } == true) {
            return ConsoleColor.paint(message, ANSI_BOLD_RED)
        }
        return when (event.level.toInt()) {
            Level.ERROR_INT,
            Level.WARN_INT -> ConsoleColor.paint(message, event.level.consoleColor())
            else -> message
        }
    }
}

/**
 * `%dim(...)` — greys out whatever it wraps.
 *
 * Logback 1.5.18 parses a `%n` that directly follows a composite converter's closing parenthesis as
 * literal text, so a pattern using this must not end with it.
 */
class DimConverter : CompositeConverter<ILoggingEvent>() {
    override fun transform(event: ILoggingEvent, inner: String): String =
        ConsoleColor.paint(inner, ANSI_GRAY)
}

private fun Level.consoleColor(): String =
    when (toInt()) {
        Level.ERROR_INT -> ANSI_BOLD_RED
        Level.WARN_INT -> ANSI_YELLOW
        Level.INFO_INT -> ANSI_GREEN
        else -> ANSI_GRAY
    }

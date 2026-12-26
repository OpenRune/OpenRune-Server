package org.rsmod.content.skills.sailing.barracuda

import com.github.michaelbull.logging.InlineLogger
import jakarta.inject.Singleton
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardCopyOption
import java.util.Properties

/**
 * 3778). A completion that reached its rank counts towards the trial's total and that rank's, and
 * its time beats the rank's best when it's faster; the Jubbly Jive's live board shows the total as
 * exactly the three ranks added up, so a run that missed its rank isn't counted.
 *
 * The totals are kept in [file] (written to a temporary file, then moved over it).
 */
@Singleton
public class TrialScoreboards {
    public class Record {
        public var completions: Int = 0
        public val ranks: IntArray = IntArray(3)
        public val best: IntArray = IntArray(3)
    }

    /** Where the totals are kept; tests point it somewhere of their own. */
    public var file: Path = DEFAULT_FILE
        set(value) {
            field = value
            records = null
        }

    private var records: HashMap<String, Record>? = null

    public fun of(course: TrialCourse): Record = load().getOrPut(course.key) { Record() }

    /** A completion of [course] at [rank] (1-3) in [ticks]; counted only when [achieved]. */
    public fun record(course: TrialCourse, rank: Int, ticks: Int, achieved: Boolean) {
        if (!achieved || rank !in 1..3) {
            return
        }
        val entry = of(course)
        entry.completions++
        entry.ranks[rank - 1]++
        if (entry.best[rank - 1] == 0 || ticks < entry.best[rank - 1]) {
            entry.best[rank - 1] = ticks
        }
        save()
    }

    private fun load(): HashMap<String, Record> {
        records?.let {
            return it
        }
        val loaded = HashMap<String, Record>()
        if (Files.isRegularFile(file)) {
            val props = Properties()
            try {
                Files.newInputStream(file).use { props.load(it) }
            } catch (e: IOException) {
                logger.warn(e) { "Could not read the Barracuda Trials scoreboards from $file" }
            }
            for (name in props.stringPropertyNames()) {
                val key = name.substringBeforeLast('.')
                val field = name.substringAfterLast('.')
                val value = props.getProperty(name).toIntOrNull() ?: continue
                val entry = loaded.getOrPut(key) { Record() }
                when {
                    field == "completions" -> entry.completions = value
                    field.startsWith("rank") -> field.removePrefix("rank").toIntOrNull()?.takeIf { it in 1..3 }?.let { entry.ranks[it - 1] = value }
                    field.startsWith("best") -> field.removePrefix("best").toIntOrNull()?.takeIf { it in 1..3 }?.let { entry.best[it - 1] = value }
                }
            }
        }
        records = loaded
        return loaded
    }

    private fun save() {
        val props = Properties()
        for ((key, entry) in load()) {
            props.setProperty("$key.completions", entry.completions.toString())
            for (rank in 1..3) {
                props.setProperty("$key.rank$rank", entry.ranks[rank - 1].toString())
                props.setProperty("$key.best$rank", entry.best[rank - 1].toString())
            }
        }
        try {
            file.toAbsolutePath().parent?.let { Files.createDirectories(it) }
            val temp = file.resolveSibling("${file.fileName}.tmp")
            Files.newOutputStream(temp).use { props.store(it, "Barracuda Trials scoreboards") }
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (e: IOException) {
            logger.warn(e) { "Could not save the Barracuda Trials scoreboards to $file" }
        }
    }

    public companion object {
        public val DEFAULT_FILE: Path = Paths.get(".data", "saves", "barracuda-trials.properties")
        private val logger = InlineLogger()
    }
}

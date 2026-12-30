package dev.openrune

import com.github.michaelbull.logging.InlineLogger
import dev.openrune.cache.tools.progress.CacheProgress
import dev.openrune.cache.tools.progress.ProgressTracker
import java.time.Duration
import java.time.temporal.ChronoUnit
import me.tongfei.progressbar.ProgressBar
import me.tongfei.progressbar.ProgressBarStyle

/**
 * One bar per phase, labelled with the phase name. A phase that packs nothing draws no bar and logs
 * a single `Packing configs: up to date` line instead.
 */
class CombinedProgress : CacheProgress {

    private val logger = InlineLogger()

    private var bar: ProgressBar? = null
    private var phase: Phase? = null
    private var running = false

    override fun buildStarted(revision: Int, serverPass: Boolean) {
        running = true
        phase = null
    }

    override fun begin(label: String, total: Long): ProgressTracker {
        if (!running || total <= 0) return ProgressTracker.None
        openPhase(label)
        val current = phase ?: return ProgressTracker.None
        current.total += total
        val active = bar ?: openBar(label).also { bar = it }
        active.maxHint(current.total)
        return SectionTracker(active)
    }

    override fun summary(label: String, packed: Int, skipped: Int) {
        if (!running) return
        openPhase(label)
        val current = phase ?: return
        current.packed += packed
        current.skipped += skipped
        current.summarized = true
    }

    override fun buildFinished() {
        running = false
        closePhase()
    }

    private fun openPhase(label: String) {
        if (phase?.label == label) return
        closePhase()
        phase = Phase(label)
    }

    private fun closePhase() {
        val current = phase ?: return
        val active = bar
        if (active != null) {
            active.maxHint(current.total)
            active.stepTo(current.done)
            active.close()
            bar = null
            barOpen = false
        } else if (current.summarized && current.packed == 0 && current.skipped > 0) {
            logger.info { "${current.label}: up to date" }
        }
        phase = null
    }

    private fun openBar(label: String): ProgressBar {
        barOpen = true
        return ProgressBar(
            label,
            phase?.total ?: 0,
            REFRESH_MS,
            System.err,
            ProgressBarStyle.ASCII,
            "",
            1,
            false,
            null,
            ChronoUnit.SECONDS,
            0L,
            Duration.ZERO,
        )
    }

    private inner class SectionTracker(private val active: ProgressBar) : ProgressTracker {
        override fun step() {
            val current = phase ?: return
            current.done++
            active.stepTo(current.done)
        }

        override fun close() {}
    }

    private class Phase(val label: String) {
        var total: Long = 0
        var done: Long = 0
        var packed: Int = 0
        var skipped: Int = 0
        var summarized: Boolean = false
    }

    companion object {
        private const val REFRESH_MS = 120
        private const val LINE_WIDTH = 120

        @Volatile
        private var barOpen = false

        /** Clears the live bar's line so the next log record starts at column 0. */
        fun eraseActiveBarLine() {
            if (!barOpen) return
            System.err.print("\r" + " ".repeat(LINE_WIDTH) + "\r")
            System.err.flush()
        }
    }
}

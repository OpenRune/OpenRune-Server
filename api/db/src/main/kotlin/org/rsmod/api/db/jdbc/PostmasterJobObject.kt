package org.rsmod.api.db.jdbc

import com.github.michaelbull.logging.InlineLogger
import com.sun.jna.Library
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.WString
import java.nio.file.Files
import java.nio.file.Path

/**
 * Ties the embedded postmaster's lifetime to this JVM's using a Windows job object.
 *
 * `GameBootstrap` stops the database on every orderly exit, but an orderly exit is not always
 * available: `gradlew run` forks the server as a grandchild of the Gradle daemon, so cancelling
 * the build terminates it with `TerminateProcess` and no shutdown hook ever runs. The postmaster
 * is a separate process that does not die with its parent, so it survives holding the data
 * directory.
 *
 * A job object created with `JOB_OBJECT_LIMIT_KILL_ON_JOB_CLOSE` closes with the JVM's last handle
 * to it, and Windows then kills every process in the job. Putting the postmaster in one makes even
 * an unsurvivable kill clean, because the kernel does the cleanup rather than our code.
 *
 * Best-effort by design: every failure path leaves the previous behaviour (a surviving postmaster
 * that the next boot reuses) rather than interfering with startup.
 */
internal object PostmasterJobObject {
    private val logger = InlineLogger()

    private const val PID_FILE = "postmaster.pid"

    private const val JOB_OBJECT_EXTENDED_LIMIT_INFORMATION = 9
    private const val JOB_OBJECT_LIMIT_KILL_ON_JOB_CLOSE = 0x2000

    private const val PROCESS_TERMINATE = 0x0001
    private const val PROCESS_SET_QUOTA = 0x0100

    /**
     * `JOBOBJECT_EXTENDED_LIMIT_INFORMATION` on x64: a 64-byte basic limit block, 48 bytes of I/O
     * counters, then four pointer-sized memory limits. `LimitFlags` is the third basic field, after
     * two 8-byte time limits.
     */
    private const val EXTENDED_LIMIT_INFO_SIZE = 144L
    private const val LIMIT_FLAGS_OFFSET = 16L

    private val windows: Boolean
        get() = System.getProperty("os.name").startsWith("Windows", ignoreCase = true)

    /**
     * Held for the life of the JVM on purpose. Closing this handle is exactly what kills the
     * members, so it must outlive every process placed in it.
     */
    private val jobHandle: Pointer? by lazy { createKillOnCloseJob() }

    /** Puts [dataDir]'s postmaster in the job, so it cannot outlive this JVM. */
    fun tieToJvmLifetime(dataDir: Path) {
        if (!windows) {
            return
        }
        val pid = readPid(dataDir) ?: return
        val job = jobHandle ?: return
        val process = kernel32?.OpenProcess(PROCESS_SET_QUOTA or PROCESS_TERMINATE, false, pid)
        if (process == null) {
            logger.debug { "Could not open postmaster $pid to tie it to this JVM." }
            return
        }
        try {
            if (kernel32?.AssignProcessToJobObject(job, process) == true) {
                logger.debug { "Postmaster $pid will be killed with this JVM." }
            } else {
                logger.debug {
                    "Could not tie postmaster $pid to this JVM (error ${Native.getLastError()}); " +
                        "a hard kill may leave it running."
                }
            }
        } finally {
            kernel32?.CloseHandle(process)
        }
    }

    private fun readPid(dataDir: Path): Int? {
        val pidFile = dataDir.resolve(PID_FILE)
        if (!Files.isRegularFile(pidFile)) {
            return null
        }
        return runCatching { Files.readAllLines(pidFile).firstOrNull()?.trim()?.toIntOrNull() }
            .getOrNull()
    }

    private fun createKillOnCloseJob(): Pointer? {
        val lib = kernel32 ?: return null
        val job = lib.CreateJobObjectW(null, null)
        if (job == null) {
            logger.debug { "Could not create a job object; postmaster cleanup stays best-effort." }
            return null
        }
        val info = Memory(EXTENDED_LIMIT_INFO_SIZE)
        info.clear()
        info.setInt(LIMIT_FLAGS_OFFSET, JOB_OBJECT_LIMIT_KILL_ON_JOB_CLOSE)
        val applied =
            lib.SetInformationJobObject(
                job,
                JOB_OBJECT_EXTENDED_LIMIT_INFORMATION,
                info,
                EXTENDED_LIMIT_INFO_SIZE.toInt(),
            )
        if (!applied) {
            logger.debug { "Could not set kill-on-close on the job (${Native.getLastError()})." }
            lib.CloseHandle(job)
            return null
        }
        return job
    }

    private val kernel32: Kernel32? by lazy {
        if (!windows) {
            null
        } else {
            runCatching { Native.load("kernel32", Kernel32::class.java) }
                .onFailure { logger.debug(it) { "kernel32 unavailable." } }
                .getOrNull()
        }
    }

    /**
     * Only the handful of calls needed here; `jna-platform` carries a full `Kernel32` mapping but
     * is not otherwise on the classpath and is not worth pulling in for five functions.
     */
    @Suppress("FunctionName", "FunctionNaming")
    private interface Kernel32 : Library {
        fun CreateJobObjectW(attributes: Pointer?, name: WString?): Pointer?

        fun SetInformationJobObject(
            job: Pointer,
            infoClass: Int,
            info: Pointer,
            infoLength: Int,
        ): Boolean

        fun OpenProcess(access: Int, inheritHandle: Boolean, processId: Int): Pointer?

        fun AssignProcessToJobObject(job: Pointer, process: Pointer): Boolean

        fun CloseHandle(handle: Pointer): Boolean
    }
}

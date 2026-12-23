package org.rsmod.api.net.rsprot

internal class LingeringClose(
    private val delayMillis: Long,
    private val schedule: (task: Runnable, delayMillis: Long) -> Unit,
    private val close: () -> Unit,
) {
    var requested: Boolean = false
        private set

    fun request() {
        if (requested) {
            return
        }
        requested = true
        schedule(Runnable { close() }, delayMillis)
    }
}

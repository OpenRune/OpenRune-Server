package org.rsmod.content.bosses.corp

/**
 * Tracks who started a Corporeal Beast fight and whether another player interfered. OSRS
 * invalidates kill credit for the ironman room when anyone other than the player who started the
 * fight damages the beast or is attacked by it.
 */
class CorpFightCredit {
    var starter: Long? = null
        private set

    var interfered: Boolean = false
        private set

    fun damage(uuid: Long) {
        involve(uuid)
    }

    fun attacked(uuid: Long) {
        involve(uuid)
    }

    fun markInterfered() {
        interfered = true
    }

    fun reset() {
        starter = null
        interfered = false
    }

    private fun involve(uuid: Long) {
        val current = starter
        if (current == null) {
            starter = uuid
            return
        }
        if (current != uuid) {
            interfered = true
        }
    }
}

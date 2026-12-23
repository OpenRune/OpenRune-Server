package org.rsmod.content.skills.runecrafting.altar

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.table.runecrafting.RunecraftingAltarsRow
import org.rsmod.events.SuspendEvent

/**
 * Takes over an altar's exit portal for a player who came in from the Guardians of the Rift or who
 * is in a private copy of the altar.
 */
class AltarExitEvent(val altar: RunecraftingAltarsRow) : SuspendEvent<ProtectedAccess> {
    override val id: Long = ID

    companion object {
        const val ID = 0L
    }
}

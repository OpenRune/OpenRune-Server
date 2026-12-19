package org.rsmod.content.skills.thieving

import org.rsmod.api.player.hook.PlayerNpcOpHook
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.table.thieving.ThievingStallRow
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.interact.InteractionOp

internal var Player.stolenStallRow by intVarp(StallTheft.VARP)

/**
 * Owners of a stall ignore the player for ten minutes after they steal from it, which has to run
 * ahead of the owner's own handlers: the shop and the dialogue they answer belong to their area's
 * script, not to this one.
 */
class StallOwnerRefusalHook : PlayerNpcOpHook {
    private val owners: Map<Int, Set<Int>> by lazy {
        ThievingStallRow.all().associate { stall ->
            stall.rowId to stall.owners.mapTo(HashSet()) { it.id }
        }
    }

    override fun claims(player: Player, npc: Npc, op: InteractionOp): Boolean =
        npc.type.id in refusing(player)

    override suspend fun ProtectedAccess.op(npc: Npc, op: InteractionOp) {
        if (npc.type.id !in refusing(player)) return
        startDialogue(npc) { chatNpc(angry, StallTheft.REFUSAL) }
    }

    private fun refusing(player: Player): Set<Int> {
        val row = player.stolenStallRow
        return if (row == 0) emptySet() else owners[row] ?: emptySet()
    }
}

internal object StallTheft {
    const val VARP = "varp.thieving_stall_theft_row"
    const val TIMER = "timer.thieving_stall_theft"
    const val REFUSAL_TICKS = 1000

    // UNVERIFIED: the line an owner gives while they are refusing to deal with a thief.
    const val REFUSAL = "I'm not doing business with a thief like you!"
}

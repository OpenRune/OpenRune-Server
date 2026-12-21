package org.rsmod.content.skills.thieving

import jakarta.inject.Inject
import org.rsmod.api.attr.AttributeKey
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.opPlayer2
import org.rsmod.api.player.hook.PlayerNpcOpHook
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.table.thieving.ThievingStallRow
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.interact.InteractionOp
import org.rsmod.map.zone.ZoneKey

/**
 * Owners of a stall refuse to deal with the player for ten minutes after they steal from it, which
 * has to run ahead of the owner's own handlers: the shop and the dialogue they answer belong to
 * their area's script, not to this one.
 */
class StallOwnerRefusalHook
@Inject
constructor(
    private val npcRepo: NpcRepository,
    private val aiPlayerInteractions: AiPlayerInteractions,
) : PlayerNpcOpHook {
    override fun claims(player: Player, npc: Npc, op: InteractionOp): Boolean =
        StallTheft.refusingStall(player, npc.type.id) != null

    override suspend fun ProtectedAccess.op(npc: Npc, op: InteractionOp) {
        val stall = StallTheft.refusingStall(player, npc.type.id) ?: return
        startDialogue(npc) { chatNpc(angry, StallTheft.REFUSAL) }
        val guards = stall.guards.mapTo(HashSet()) { it.id }
        npcRepo
            .findAll(ZoneKey.from(player.coords), zoneRadius = 1)
            .filter { it.type.id in guards }
            .minByOrNull { it.coords.chebyshevDistance(player.coords) }
            ?.opPlayer2(player, aiPlayerInteractions)
    }
}

internal object StallTheft {
    const val TIMER = "timer.thieving_stall_theft"
    const val MINUTE_TICKS = 100
    const val LOCKOUT_MINUTES = 10
    const val REFUSAL = "You're the one who stole something from me! Guards, guards!"

    /**
     * Minutes of logged-in time left on each stall's lockout, keyed by its dbrow id. Every affected
     * merchant counts down separately and the remainder survives a logout without draining through
     * it, which no single varbit or timer can hold for all of them at once.
     */
    private val LOCKOUTS =
        AttributeKey<MutableMap<String, Int>>(persistenceKey = "thieving_stall_lockouts")

    private var stallsByOwner: Map<Int, ThievingStallRow> = emptyMap()

    fun bindOwners(stalls: List<ThievingStallRow>) {
        stallsByOwner = buildMap {
            for (stall in stalls) {
                for (owner in stall.owners) {
                    put(owner.id, stall)
                }
            }
        }
    }

    fun refusingStall(player: Player, npcId: Int): ThievingStallRow? {
        val stall = stallsByOwner[npcId] ?: return null
        val remaining = player.attr[LOCKOUTS]?.get(stall.rowId.toString()) ?: return null
        return stall.takeIf { remaining > 0 }
    }

    fun isRefusing(player: Player): Boolean = player.attr[LOCKOUTS]?.isNotEmpty() == true

    fun lock(player: Player, stall: ThievingStallRow) {
        if (stall.owners.isEmpty()) return
        val lockouts =
            player.attr[LOCKOUTS] ?: HashMap<String, Int>().also { player.attr[LOCKOUTS] = it }
        lockouts[stall.rowId.toString()] = LOCKOUT_MINUTES
    }

    /** Takes a minute off every lockout, returning `true` while any of them are still running. */
    fun countDown(player: Player): Boolean {
        val lockouts = player.attr[LOCKOUTS] ?: return false
        val entries = lockouts.entries.iterator()
        while (entries.hasNext()) {
            val entry = entries.next()
            val remaining = entry.value - 1
            if (remaining <= 0) entries.remove() else entry.setValue(remaining)
        }
        if (lockouts.isEmpty()) {
            player.attr.remove(LOCKOUTS)
            return false
        }
        return true
    }
}

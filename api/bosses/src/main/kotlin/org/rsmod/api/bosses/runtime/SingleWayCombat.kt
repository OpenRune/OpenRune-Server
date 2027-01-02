package org.rsmod.api.bosses.runtime

import jakarta.inject.Inject
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.npc.mapMultiway
import org.rsmod.api.npc.owner.isSpawnOwnedBy
import org.rsmod.api.npc.vars.typePlayerUidVarn
import org.rsmod.api.player.isInPvnCombat
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.player.vars.typeNpcUidVarp
import org.rsmod.api.registry.region.RegionRegistry
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player

/**
 * Holds monsters with a fixed spawn to the single-way rule that `NvPCombatScript` applies to every
 * other npc. Summons, owned spawns and instances are left out, as those fights may gang up.
 */
class SingleWayCombat @Inject constructor(private val areas: AreaChecker) {
    fun mayAttack(npc: Npc, target: Player): Boolean {
        if (!target.isInPvnCombat()) return true
        val attacker = target.aggressiveNpc ?: return true
        if (attacker.slotId == npc.slotId) {
            // A monster gets a new uid when it changes form, and the player must still know it.
            target.aggressiveNpc = npc.uid
            return true
        }
        return !appliesTo(npc, target)
    }

    fun recordAttack(npc: Npc, target: Player) {
        if (!appliesTo(npc, target)) return
        npc.attackingPlayer = target.uid
        target.lastCombat = target.currentMapClock
        target.aggressiveNpc = npc.uid
    }

    private fun appliesTo(npc: Npc, target: Player): Boolean =
        npc.respawns &&
            !npc.isSpawnOwnedBy(target) &&
            !RegionRegistry.inWorkingArea(npc.coords) &&
            !npc.mapMultiway(areas)

    private var Npc.attackingPlayer by typePlayerUidVarn("varn.attacking_player")
    private var Player.lastCombat: Int by intVarp("varp.lastcombat")
    private var Player.aggressiveNpc by typeNpcUidVarp("varp.aggressive_npc")
}

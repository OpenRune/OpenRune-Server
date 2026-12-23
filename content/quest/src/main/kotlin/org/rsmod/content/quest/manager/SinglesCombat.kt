package org.rsmod.content.quest.manager

import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.npc.mapMultiway
import org.rsmod.api.npc.vars.intVarn
import org.rsmod.api.npc.vars.typePlayerUidVarn
import org.rsmod.api.player.isInPvnCombat
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.player.vars.typeNpcUidVarp
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player

private var Npc.lastAttack: Int by intVarn("varn.lastattack")
private var Npc.attackingPlayer by typePlayerUidVarn("varn.attacking_player")
private var Player.lastCombat: Int by intVarp("varp.lastcombat")
private var Player.aggressiveNpc by typeNpcUidVarp("varp.aggressive_npc")

/** Outside multiway combat, an npc may not join in on a player another npc is fighting. */
internal fun canEngageInSingles(npc: Npc, target: Player, areas: AreaChecker): Boolean {
    if (npc.mapMultiway(areas) || !target.isInPvnCombat()) return true
    val engaged = target.aggressiveNpc ?: return true
    return engaged == npc.uid
}

/** Marks the scripted npc and [target] as fighting, or makes the npc give up on a taken target. */
internal fun StandardNpcAccess.engageInSingles(target: Player, areas: AreaChecker): Boolean {
    if (!canEngageInSingles(npc, target, areas)) {
        resetMode()
        return false
    }
    npc.claimInSingles(target, mapClock)
    return true
}

/** Makes [target] the npc's own, also when another npc was fighting them. */
internal fun Npc.claimInSingles(target: Player, mapClock: Int) {
    lastAttack = mapClock
    attackingPlayer = target.uid
    target.lastCombat = mapClock
    target.aggressiveNpc = uid
}

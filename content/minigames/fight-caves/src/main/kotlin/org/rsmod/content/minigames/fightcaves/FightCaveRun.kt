package org.rsmod.content.minigames.fightcaves

import org.rsmod.api.instances.InstanceSession
import org.rsmod.game.entity.npc.NpcUid
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.map.CoordGrid

internal class FightCaveRun(
    val player: PlayerUid,
    val session: InstanceSession,
    val rotation: Int,
    val exit: CoordGrid,
    val deathExit: CoordGrid,
) {
    /** When the fight clock began; null until the first wave of this visit. */
    var startCycle: Int? = null

    var wave: Int = 0
    var completedWaves: Int = 0

    /** No further wave may start: the run was won, lost or paused. */
    var finished: Boolean = false
    var paused: Boolean = false
    var jadKilled: Boolean = false
    var rewarded: Boolean = false
    var healersReady: Boolean = false

    /** Healers fighting the player, with the cycle from which each may heal again. */
    val taggedHealers: MutableMap<NpcUid, Int> = hashMapOf()

    /** The cycle from which each Yt-MejKot that has healed may heal again. */
    val mejKotHealCycles: MutableMap<NpcUid, Int> = hashMapOf()
}

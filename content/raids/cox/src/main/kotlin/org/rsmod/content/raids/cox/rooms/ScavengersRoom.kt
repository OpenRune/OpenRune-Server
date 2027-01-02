package org.rsmod.content.raids.cox.rooms

import org.rsmod.content.raids.cox.layout.CoxMapRoom
import org.rsmod.content.raids.cox.raid.CoxMonsterKind
import org.rsmod.content.raids.cox.raid.CoxRaid
import org.rsmod.content.raids.cox.raid.CoxRaids
import org.rsmod.content.raids.cox.raid.CoxRoom
import org.rsmod.content.raids.cox.raid.distance
import org.rsmod.content.raids.cox.raid.floorFree
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

/**
 * The scavenger rooms, from tsps `Scavengers.ChambersOfXeric.js`.
 *
 * rsprox captures: one scavenger solo and two in a larger raid, 2 tiles apart near the room's
 * middle; one gone is replaced 2 ticks after it dies, within 3 tiles of where it fell, so the room
 * never empties.
 */
class ScavengersRoom(raid: CoxRaid, record: CoxMapRoom, raids: CoxRaids) : CoxRoom(raid, record, raids) {
    private val beasts = mutableListOf<Npc>()

    override fun load() {
        val room = record ?: return
        val middle = raids.world(raid, raid.map.roomTile(room, room.placed.sourceZoneX * 8 + HALF, room.type.zoneZ * 8 + HALF))
        val count = if (raid.scale <= 1) 1 else 2
        repeat(SPAWN_TRIES) {
            if (beasts.size >= count) return
            val at = middle.translate(deps.random.of(-SPREAD, SPREAD), deps.random.of(-SPREAD, SPREAD))
            if (!freeSquare(at) || beasts.any { distance(it.coords, at) <= 2 }) return@repeat
            spawn(at)?.let(beasts::add)
        }
    }

    private fun spawn(at: CoordGrid): Npc? =
        spawnNpc(BEASTS[deps.random.of(0, BEASTS.size - 1)], at, CoxMonsterKind.Single)

    private fun freeSquare(tile: CoordGrid): Boolean {
        for (dx in 0 until 2) {
            for (dz in 0 until 2) {
                val at = tile.translate(dx, dz)
                if (!deps.collision.floorFree(at) || raids.roomAt(raid, at) !== this) return false
            }
        }
        return true
    }

    override fun combatPoints(): Int = 5 * beasts.sumOf { it.baseHitpointsLvl } * 105 / 100

    override fun onNpcDeath(npc: Npc, killer: Player?) {
        val index = beasts.indexOfFirst { it === npc }
        if (index < 0) return
        val near = npc.coords
        later(RESPAWN_TICKS) {
            if (beasts.getOrNull(index) !== npc) return@later
            val at = (0 until RESPAWN_TRIES).map { near.translate(deps.random.of(-RESPAWN_RANGE, RESPAWN_RANGE), deps.random.of(-RESPAWN_RANGE, RESPAWN_RANGE)) }.firstOrNull(::freeSquare) ?: near
            spawn(at)?.let { beasts[index] = it }
        }
    }

    private companion object {
        val BEASTS = listOf("npc.raids_scavenger_beast_a", "npc.raids_scavenger_beast_b")
        const val HALF = 16
        const val SPREAD = 5
        const val SPAWN_TRIES = 200
        const val RESPAWN_TICKS = 2
        const val RESPAWN_RANGE = 3
        const val RESPAWN_TRIES = 20
    }
}

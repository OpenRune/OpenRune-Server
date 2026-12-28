package org.rsmod.content.minigames.pyramidplunder

import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.opPlayer2
import org.rsmod.api.npc.owner.assignSpawnOwner
import org.rsmod.api.npc.owner.clearSpawnOwner
import org.rsmod.api.npc.owner.ownedBy
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.LineValidator
import org.rsmod.routefinder.collision.CollisionFlagMap

/** What wakes up inside the containers. It only ever goes for whoever disturbed it. */
@Singleton
class PlunderMonsters
@Inject
constructor(
    private val npcRepo: NpcRepository,
    private val npcList: NpcList,
    private val clock: MapClock,
    private val interactions: AiPlayerInteractions,
    private val collision: CollisionFlagMap,
) {
    private val lineValidator = LineValidator(collision)

    fun spawn(player: Player, type: String) {
        val npc = Npc(type, tileBeside(player.coords))
        npc.respawns = false
        npcRepo.add(npc, PlunderRuns.RUN_TICKS)
        npc.assignSpawnOwner(player, clock.cycle)
        npc.opPlayer2(player, interactions)
    }

    fun despawn(player: Player) {
        val monsters = npcList.ownedBy(player).filter { npc -> TYPES.any(npc.type::isType) }
        for (npc in monsters.toList()) {
            npc.clearSpawnOwner()
            npcRepo.del(npc, Int.MAX_VALUE)
        }
    }

    private fun tileBeside(coords: CoordGrid): CoordGrid =
        NEIGHBOURS.map { (x, z) -> coords.translate(x, z) }
            .firstOrNull { isReachable(coords, it) } ?: coords

    private fun isReachable(from: CoordGrid, to: CoordGrid): Boolean =
        lineValidator.hasLineOfWalk(from.level, from.x, from.z, to.x, to.z)

    companion object {
        const val SCARAB_SWARM = "npc.ntk_scarab_swarm"

        val MUMMIES =
            listOf(
                "npc.ntk_mummy_1",
                "npc.ntk_mummy_2",
                "npc.ntk_mummy_3",
                "npc.ntk_mummy_4",
                "npc.ntk_mummy_5",
            )

        private val NEIGHBOURS = listOf(0 to -1, -1 to 0, 1 to 0, 0 to 1)
        private val TYPES = MUMMIES + SCARAB_SWARM
    }
}

package org.rsmod.content.minigames.gotr.quest

import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.registry.region.RegionRegistry
import org.rsmod.content.minigames.gotr.RiftFightDeps
import org.rsmod.content.quest.area.misthalin.SceneRegion
import org.rsmod.game.entity.Player
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.game.region.Region

/** Keeps the private temples going in which the player learns to defend the real one. */
@Singleton
class LessonTemples
@Inject
constructor(
    private val registry: RegionRegistry,
    private val fightDeps: RiftFightDeps,
    private val worldQueues: WorldQueueList,
) {
    private val temples = HashMap<Int, LessonTemple>()

    internal fun of(player: Player): LessonTemple? =
        if (RegionRegistry.inWorkingArea(player.coords)) temples[registry[player.coords]?.uid]
        else null

    /** Sets up a new copy the way [player] left the last one. */
    internal fun open(region: Region, player: Player): LessonTemple {
        val temple = LessonTemple(SceneRegion(region), fightDeps)
        temple.setUp(player)
        temples[region.uid] = temple
        keepGoing(region, temple, ticks = 0)
        return temple
    }

    private fun keepGoing(region: Region, temple: LessonTemple, ticks: Int) {
        worldQueues.add(1) {
            val isDeserted = ticks >= ARRIVAL_TICKS && registry.isEmpty(region)
            if (region.slot == Region.INVALID_SLOT || isDeserted) {
                temples.remove(region.uid)
            } else {
                temple.tick()
                keepGoing(region, temple, ticks + 1)
            }
        }
    }

    private companion object {
        const val ARRIVAL_TICKS = 5
    }
}

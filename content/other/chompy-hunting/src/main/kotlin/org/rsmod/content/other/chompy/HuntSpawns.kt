package org.rsmod.content.other.chompy

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.npc.owner.assignSpawnOwner
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap

class HuntSpawns
@Inject
constructor(
    private val npcRepo: NpcRepository,
    private val locRepo: LocRepository,
    private val worldRepo: WorldRepository,
    private val collision: CollisionFlagMap,
) {
    private val tetherIds by lazy { TETHERS.map { it.asRSCM(RSCMType.LOC) }.toSet() }

    internal fun StandardNpcAccess.sendBird(owner: Player, kind: HuntBird) {
        val tile =
            mapFindSquareLineOfSight(npc.coords, MIN_LANDING, MAX_LANDING, collision) ?: return
        val bird = Npc(checkNotNull(ServerCacheManager.getNpc(kind.bird)), tile)
        bird.ignoreCombatInteractions = true
        npcRepo.add(bird, ChompyBirdScript.MAX_LIFETIME)
        bird.assignSpawnOwner(owner, npc.currentMapClock)
        bird.anim(kind.flyDownAnim)
        bird.say("Sqwirk!")
        bird.timer("timer.chompy_bird", ChompyBirdScript.LANDING_TICKS)
        worldRepo.soundArea(bird, "synth.chompy_bird_squak")
    }

    fun tether(coords: CoordGrid, loc: String, duration: Int) {
        if (locRepo.findExact(coords, LocShape.CentrepieceStraight) != null) {
            return
        }
        locRepo.add(coords, loc, duration, LocAngle.West, LocShape.CentrepieceStraight)
    }

    fun untether(coords: CoordGrid) {
        val loc = locRepo.findAll(coords).firstOrNull { it.id in tetherIds } ?: return
        locRepo.del(loc, Int.MAX_VALUE)
    }

    private companion object {
        const val MIN_LANDING = 3
        const val MAX_LANDING = 10
        val TETHERS =
            listOf("loc.100_jubbly_rock_and_string_brown", "loc.100_jubbly_rock_and_string_white")
    }
}

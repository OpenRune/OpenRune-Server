package org.rsmod.content.skills.hunter

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onAiTimer
import org.rsmod.api.table.hunter.HunterFalconryRulesRow
import org.rsmod.game.entity.Npc
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.proj.ProjAnim
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class FalconerPerchScript
@Inject
constructor(
    private val locRepo: LocRepository,
    private val worldRepo: WorldRepository,
    private val worldQueues: WorldQueueList,
    private val random: GameRandom,
) : PluginScript() {
    private val rules = HunterFalconryRulesRow.getRow("dbrow.hunter_falconry_rules")
    private val perches = rules.perches.map { Perch(it.t0, spotanim(it.t1), spotanim(it.t2)) }

    override fun ScriptContext.startup() {
        onAiTimer(FALCONER) { npc.sendToPerch() }
        onAiTimer(FALCONER_NO_BIRD) { npc.callFromPerch() }
    }

    private fun Npc.sendToPerch() {
        val (perch, post) = perchInReach(PERCH_EMPTY) ?: return
        aiTimer(rules.perchTicks)
        faceSquare(perch.coords)
        spotanim(LAUNCH_SPOTANIM, height = HAND_HEIGHT)
        transmog(checkNotNull(ServerCacheManager.getNpc(FALCONER_NO_BIRD.asRSCM(RSCMType.NPC))), Int.MAX_VALUE)
        val travel = TRAVEL_SPOTANIM.asRSCM(RSCMType.SPOTANIM)
        val end = flightEnd(coords, perch.coords)
        worldRepo.projAnim(ProjAnim(travel, HAND_HEIGHT, LAND_HEIGHT, FLIGHT_START, end, 0, 0, 0, 0, coords, perch.coords))
        worldRepo.soundArea(this, WINGS_SYNTH)
        worldRepo.spotanimMap(perch.land, perch.coords, PERCH_HEIGHT, end)
        worldQueues.add(2 + end / CYCLES_PER_TICK) { post.become(PERCH_OCCUPIED) }
    }

    private fun Npc.callFromPerch() {
        val (perch, post) = perchInReach(PERCH_OCCUPIED) ?: return
        aiTimer(rules.handTicks)
        faceSquare(perch.coords)
        post.become(PERCH_EMPTY)
        worldRepo.spotanimMap(perch.leave, perch.coords, PERCH_HEIGHT)
        val travel = TRAVEL_SPOTANIM.asRSCM(RSCMType.SPOTANIM)
        val end = flightEnd(coords, perch.coords)
        worldRepo.projAnim(
            ProjAnim(travel, PERCH_HEIGHT, HAND_HEIGHT, FLIGHT_START, end, 0, 0, 0, slotId + 1, perch.coords, coords)
        )
        worldRepo.soundArea(this, WINGS_SYNTH)
        worldQueues.add(1 + end / CYCLES_PER_TICK) { resetTransmog() }
    }

    private fun Npc.perchInReach(internal: String): Pair<Perch, LocInfo>? {
        val type = checkNotNull(ServerCacheManager.getObject(internal.asRSCM(RSCMType.LOC)))
        val inReach =
            perches
                .filter { coords.chebyshevDistance(it.coords) <= rules.perchRange }
                .mapNotNull { perch -> locRepo.findExact(perch.coords, type)?.let { perch to it } }
        // UNVERIFIED: he waits until a perch is in reach (guess from flights of 20 to 81 ticks)
        if (inReach.isEmpty()) {
            aiTimer(1)
            return null
        }
        // UNVERIFIED: each perch in reach is as likely (guess)
        return inReach[random.of(inReach.size)]
    }

    private fun flightEnd(from: CoordGrid, to: CoordGrid): Int {
        val dx = abs(from.x - to.x)
        val dz = abs(from.z - to.z)
        return FLIGHT_START + FLIGHT_STEP * (max(dx, dz) + min(dx, dz) / 2)
    }

    private fun spotanim(internal: String): SpotanimType = SpotanimType(internal.asRSCM(RSCMType.SPOTANIM))

    private fun LocInfo.become(internal: String) {
        locRepo.add(coords, internal, Int.MAX_VALUE, angle, shape)
    }

    private class Perch(val coords: CoordGrid, val land: SpotanimType, val leave: SpotanimType)

    private companion object {
        const val FALCONER = "npc.hunting_npc_falconer"
        const val FALCONER_NO_BIRD = "npc.hunting_npc_falconer_nobird"
        const val PERCH_EMPTY = "loc.matthias_falconry_postempty"
        const val PERCH_OCCUPIED = "loc.matthias_falconry_post"
        const val LAUNCH_SPOTANIM = "spotanim.falcon_launch_anim"
        const val TRAVEL_SPOTANIM = "spotanim.falcon_travel_anim"
        const val WINGS_SYNTH = "synth.eagle_fly"
        const val HAND_HEIGHT = 150
        const val LAND_HEIGHT = 30
        const val PERCH_HEIGHT = 25
        const val FLIGHT_START = 24
        const val FLIGHT_STEP = 8
        const val CYCLES_PER_TICK = 30
    }
}

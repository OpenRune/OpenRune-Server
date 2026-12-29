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
import org.rsmod.content.skills.hunter.FalconryScript.Companion.FLIGHT_START
import org.rsmod.content.skills.hunter.FalconryScript.Companion.FLIGHT_STEP
import org.rsmod.content.skills.hunter.FalconryScript.Companion.HAND_HEIGHT
import org.rsmod.content.skills.hunter.FalconryScript.Companion.LAUNCH_SPOTANIM
import org.rsmod.content.skills.hunter.FalconryScript.Companion.TRAVEL_SPOTANIM
import org.rsmod.game.entity.Npc
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.proj.ProjAnim
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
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
    private val spotanims = rules.perchSpotanims.associate { it.t0 to PerchSpotanims(spotanim(it.t1), spotanim(it.t2)) }

    override fun ScriptContext.startup() {
        onAiTimer(FALCONER) { npc.sendToPerch() }
        onAiTimer(FALCONER_NO_BIRD) { npc.callFromPerch() }
    }

    private fun Npc.sendToPerch() {
        val (perch, post) = perchInReach(PERCH_EMPTY) ?: return
        aiTimer(rules.perchTicks)
        faceSquare(post.coords)
        spotanim(LAUNCH_SPOTANIM, height = HAND_HEIGHT)
        transmog(checkNotNull(ServerCacheManager.getNpc(FALCONER_NO_BIRD.asRSCM(RSCMType.NPC))), Int.MAX_VALUE)
        val travel = TRAVEL_SPOTANIM.asRSCM(RSCMType.SPOTANIM)
        val end = flightEnd(coords, post.coords)
        worldRepo.projAnim(ProjAnim(travel, HAND_HEIGHT, LAND_HEIGHT, FLIGHT_START, end, 0, 0, 0, 0, coords, post.coords))
        worldRepo.soundArea(this, WINGS_SYNTH)
        worldRepo.spotanimMap(perch.land, post.coords, PERCH_HEIGHT, end)
        worldQueues.add(2 + end / CYCLES_PER_TICK) { post.become(PERCH_OCCUPIED) }
    }

    private fun Npc.callFromPerch() {
        val (perch, post) = perchInReach(PERCH_OCCUPIED) ?: return
        aiTimer(type.timer)
        faceSquare(post.coords)
        post.become(PERCH_EMPTY)
        worldRepo.spotanimMap(perch.leave, post.coords, PERCH_HEIGHT)
        val travel = TRAVEL_SPOTANIM.asRSCM(RSCMType.SPOTANIM)
        val end = flightEnd(coords, post.coords)
        worldRepo.projAnim(
            ProjAnim(travel, PERCH_HEIGHT, HAND_HEIGHT, FLIGHT_START, end, 0, 0, 0, slotId + 1, post.coords, coords)
        )
        worldRepo.soundArea(this, WINGS_SYNTH)
        worldQueues.add(1 + end / CYCLES_PER_TICK) { resetTransmog() }
    }

    private fun Npc.perchInReach(internal: String): Pair<PerchSpotanims, LocInfo>? {
        val post = internal.asRSCM(RSCMType.LOC)
        val inReach =
            zonesInReach()
                .flatMap { locRepo.findAll(it) }
                .filter { it.id == post && coords.chebyshevDistance(it.coords) <= rules.perchRange }
                .mapNotNull { loc -> spotanims[loc.angle.id]?.let { it to loc } }
                .toList()
        // UNVERIFIED: he waits until a perch is in reach (guess from flights of 20 to 81 ticks)
        if (inReach.isEmpty()) {
            aiTimer(1)
            return null
        }
        // UNVERIFIED: the perch at 2370, 3611 is one of them (Grid Master capture only)
        // UNVERIFIED: each perch in reach is as likely (guess)
        return inReach[random.of(inReach.size)]
    }

    private fun Npc.zonesInReach(): Sequence<ZoneKey> {
        val from = ZoneKey.from(coords.translate(-rules.perchRange, -rules.perchRange))
        val to = ZoneKey.from(coords.translate(rules.perchRange, rules.perchRange))
        return (from.x..to.x).asSequence().flatMap { x -> (from.z..to.z).map { z -> ZoneKey(x, z, coords.level) } }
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

    private class PerchSpotanims(val land: SpotanimType, val leave: SpotanimType)

    internal companion object {
        const val FALCONER = "npc.hunting_npc_falconer"
        const val FALCONER_NO_BIRD = "npc.hunting_npc_falconer_nobird"
        const val PERCH_EMPTY = "loc.matthias_falconry_postempty"
        const val PERCH_OCCUPIED = "loc.matthias_falconry_post"
        const val WINGS_SYNTH = "synth.eagle_fly"
        const val LAND_HEIGHT = 30
        const val PERCH_HEIGHT = 25
        const val CYCLES_PER_TICK = 30
    }
}

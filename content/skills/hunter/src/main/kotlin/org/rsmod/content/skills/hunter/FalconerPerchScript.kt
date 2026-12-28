package org.rsmod.content.skills.hunter

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onAiTimer
import org.rsmod.api.table.hunter.HunterFalconryRulesRow
import org.rsmod.game.entity.Npc
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.proj.ProjAnim
import org.rsmod.game.queue.WorldQueueList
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
    private val rules by lazy { HunterFalconryRulesRow.getRow("dbrow.hunter_falconry_rules") }

    override fun ScriptContext.startup() {
        onAiTimer(FALCONER) { npc.sendToPerch() }
        onAiTimer(FALCONER_NO_BIRD) { npc.callFromPerch() }
    }

    private fun Npc.sendToPerch() {
        val perch = perches(PERCH_EMPTY).randomOrNull() ?: return
        faceSquare(perch.coords)
        spotanim(LAUNCH_SPOTANIM, height = HAND_HEIGHT)
        transmog(checkNotNull(ServerCacheManager.getNpc(FALCONER_NO_BIRD.asRSCM(RSCMType.NPC))), Int.MAX_VALUE)
        val travel = TRAVEL_SPOTANIM.asRSCM(RSCMType.SPOTANIM)
        worldRepo.projAnim(
            ProjAnim(travel, HAND_HEIGHT, LAND_HEIGHT, FLIGHT_START, SEND_END, 0, 0, 0, 0, coords, perch.coords)
        )
        worldRepo.soundArea(this, WINGS_SYNTH)
        worldRepo.spotanimMap(spotanimType(LAND_SPOTANIM), perch.coords, PERCH_HEIGHT, SEND_END)
        worldQueues.add(FLIGHT_TICKS) { perch.become(PERCH_OCCUPIED) }
    }

    private fun Npc.callFromPerch() {
        val perch = perches(PERCH_OCCUPIED).randomOrNull() ?: return
        faceSquare(perch.coords)
        perch.become(PERCH_EMPTY)
        worldRepo.spotanimMap(spotanimType(LEAVE_SPOTANIM), perch.coords, PERCH_HEIGHT)
        val travel = TRAVEL_SPOTANIM.asRSCM(RSCMType.SPOTANIM)
        worldRepo.projAnim(
            ProjAnim(travel, PERCH_HEIGHT, HAND_HEIGHT, FLIGHT_START, CALL_END, 0, 0, 0, slotId + 1, perch.coords, coords)
        )
        worldRepo.soundArea(this, WINGS_SYNTH)
        worldQueues.add(FLIGHT_TICKS) { resetTransmog() }
    }

    private fun perches(internal: String): List<LocInfo> {
        val type = checkNotNull(ServerCacheManager.getObject(internal.asRSCM(RSCMType.LOC)))
        return rules.perches.mapNotNull { locRepo.findExact(it, type) }
    }

    private fun List<LocInfo>.randomOrNull(): LocInfo? = if (isEmpty()) null else this[random.of(size)]

    private fun LocInfo.become(internal: String) {
        locRepo.add(coords, internal, Int.MAX_VALUE, angle, shape)
    }

    private fun spotanimType(internal: String): SpotanimType = SpotanimType(internal.asRSCM(RSCMType.SPOTANIM))

    private companion object {
        const val FALCONER = "npc.hunting_npc_falconer"
        const val FALCONER_NO_BIRD = "npc.hunting_npc_falconer_nobird"
        const val PERCH_EMPTY = "loc.matthias_falconry_postempty"
        const val PERCH_OCCUPIED = "loc.matthias_falconry_post"
        const val LAUNCH_SPOTANIM = "spotanim.falcon_launch_anim"
        const val TRAVEL_SPOTANIM = "spotanim.falcon_travel_anim"
        const val LAND_SPOTANIM = "spotanim.falcon_hit_post3"
        const val LEAVE_SPOTANIM = "spotanim.falcon_launch_anim3"
        const val WINGS_SYNTH = "synth.eagle_fly"
        const val HAND_HEIGHT = 150
        const val LAND_HEIGHT = 30
        const val PERCH_HEIGHT = 25
        const val FLIGHT_START = 24
        const val SEND_END = 56
        const val CALL_END = 72
        const val FLIGHT_TICKS = 3
    }
}

package org.rsmod.content.minigames.roguesden

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import org.rsmod.api.invtx.invDel
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onAiOpPlayer1
import org.rsmod.api.script.onApNpcU
import org.rsmod.api.script.onNpcQueue
import org.rsmod.api.script.onOpNpcU
import org.rsmod.api.script.onPlayerQueue
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal const val GUARD_QUEUE = "queue.roguesden_guard"

class GuardScript
@Inject
constructor(
    private val guards: RogueGuards,
    private val exit: MazeExit,
    private val worldRepo: WorldRepository,
) : PluginScript() {
    private val powderSpotanim =
        SpotanimType("spotanim.roguesden_flash_powder".asRSCM(RSCMType.SPOTANIM))

    override fun ScriptContext.startup() {
        val powder = ServerCacheManager.getItemOrDefault(RoguesDen.FLASH_POWDER)
        for (type in RogueGuards.TYPES) {
            val guard = ServerCacheManager.getNpcOrDefault(type)
            onOpNpcU(guard, powder) { throwPowder(it.npc) }
            onApNpcU(guard, powder) {
                if (isWithinApRange(it.npc, THROW_RANGE)) throwPowder(it.npc)
            }
            onAiOpPlayer1(guard) { punch(it.target) }
        }
        onNpcQueue(DAZED_QUEUE) {
            spotanim("spotanim.stunned_blackjack", height = 92)
            queue(RECOVERED_QUEUE, DAZED_TICKS)
        }
        onNpcQueue(RECOVERED_QUEUE) { defaultMode() }
        onPlayerQueue(GUARD_QUEUE) { knockOut() }
    }

    private suspend fun ProtectedAccess.throwPowder(guard: Npc) {
        if (invDel(inv, RoguesDen.FLASH_POWDER, 1).failure) return
        faceEntitySquare(guard)
        anim("seq.human_stake2")
        soundSynth("synth.thrown")
        val flight = worldRepo.projAnim(player, guard, powderSpotanim, "projanim.arrow")
        soundSynth("synth.flashpowder", delay = flight.clientCycles)
        guard.spotanim("spotanim.windstrike_impact", delay = flight.clientCycles, height = 124)
        guards.blind(guard, flight.serverCycles)
        guard.clearQueue(RECOVERED_QUEUE)
        // The queue waits for the guard, who doesn't get a turn before the powder hits.
        guard.queue(DAZED_QUEUE, 1)
        delay(1)
    }

    private fun StandardNpcAccess.punch(player: Player) {
        if (player.isDelayed) return
        anim("seq.human_unarmedpunch")
        worldRepo.soundArea(coords, "synth.hacksword_slash")
        player.strongQueue(GUARD_QUEUE, 1)
    }

    private suspend fun ProtectedAccess.knockOut() {
        stopAction()
        arriveDelay()
        anim("seq.human_death")
        delay(KNOCK_OUT_TICKS)
        exit.returnToLobby(this)
    }

    private companion object {
        const val DAZED_QUEUE = "queue.roguesden_guard_dazed"
        const val RECOVERED_QUEUE = "queue.roguesden_guard_recovered"
        const val THROW_RANGE = 6
        const val DAZED_TICKS = 9
        const val KNOCK_OUT_TICKS = 2
    }
}

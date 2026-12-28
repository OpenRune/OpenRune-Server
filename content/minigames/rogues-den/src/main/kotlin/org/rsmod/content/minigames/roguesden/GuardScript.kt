package org.rsmod.content.minigames.roguesden

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import org.rsmod.api.invtx.invDel
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onApNpcU
import org.rsmod.api.script.onNpcQueue
import org.rsmod.api.script.onPlayerQueue
import org.rsmod.game.entity.Npc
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
        for (guard in RogueGuards.TYPES) {
            onApNpcU(ServerCacheManager.getNpcOrDefault(guard), powder) { throwPowder(it.npc) }
        }
        onNpcQueue(DAZED_QUEUE) { spotanim("spotanim.stunned_blackjack", height = 92) }
        onPlayerQueue(GUARD_QUEUE) { knockOut() }
    }

    private suspend fun ProtectedAccess.throwPowder(guard: Npc) {
        if (!isWithinApRange(guard, THROW_RANGE)) return
        if (invDel(inv, RoguesDen.FLASH_POWDER, 1).failure) return
        faceEntitySquare(guard)
        anim("seq.human_stake2")
        soundSynth("synth.thrown")
        val flight = worldRepo.projAnim(player, guard, powderSpotanim, "projanim.arrow")
        soundSynth("synth.flashpowder", delay = flight.clientCycles)
        guard.spotanim("spotanim.windstrike_impact", delay = flight.clientCycles, height = 124)
        guard.queue(DAZED_QUEUE, flight.serverCycles)
        guards.blind(guard)
        delay(1)
    }

    // UNVERIFIED: the wiki has the guards knock players unconscious, but nobody recorded it.
    private suspend fun ProtectedAccess.knockOut() {
        val guard = guards.watching(player) ?: return
        guard.facePlayer(player)
        guard.anim("seq.human_unarmedpunch")
        anim("seq.human_death")
        delay(KNOCK_OUT_TICKS)
        exit.returnToLobby(this)
    }

    private companion object {
        const val DAZED_QUEUE = "queue.roguesden_guard_dazed"
        const val THROW_RANGE = 3
        const val KNOCK_OUT_TICKS = 2
    }
}

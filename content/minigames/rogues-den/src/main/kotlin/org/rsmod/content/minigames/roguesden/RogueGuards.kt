package org.rsmod.content.minigames.roguesden

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import dev.openrune.types.aconverted.SpotanimType
import dev.openrune.types.hunt.HuntVis
import jakarta.inject.Inject
import org.rsmod.api.hunt.Hunt
import org.rsmod.api.npc.access.StandardNpcAccess
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.opPlayer1
import org.rsmod.api.npc.vars.intVarn
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onAiOpPlayer1
import org.rsmod.api.script.onAiTimer
import org.rsmod.api.script.onApNpcU
import org.rsmod.api.script.onPlayerQueue
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private var Npc.calmUntil by intVarn("varn.roguesden_guard_calm_until")

/** Rogue Guards knock out whoever comes near, unless flash powder has dazed them. */
class RogueGuards
@Inject
constructor(
    private val maze: Maze,
    private val hunt: Hunt,
    private val world: WorldRepository,
    private val worldQueues: WorldQueueList,
    private val aiPlayerInteractions: AiPlayerInteractions,
) : PluginScript() {
    override fun ScriptContext.startup() {
        val powder = checkNotNull(ServerCacheManager.getItem(FLASH_POWDER))
        for (guard in GUARDS) {
            val type = checkNotNull(ServerCacheManager.getNpc(guard))
            onAiTimer(type) { watch(npc) }
            onAiOpPlayer1(type) { knockOut(it.target) }
            onApNpcU(type, powder) { throwPowder(it.npc) }
        }
        onPlayerQueue(CAUGHT_QUEUE) { fallOver() }
    }

    private fun watch(npc: Npc) {
        if (npc.calmUntil > npc.currentMapClock) {
            return
        }
        if (npc.calmUntil != 0) {
            npc.calmUntil = 0
            npc.defaultMode()
        }
        if (npc.mode == NpcMode.OpPlayer1) {
            return
        }
        val prey = hunt.findPlayers(npc.coords, NOTICE_RANGE, HuntVis.LineOfSight)
        prey.firstOrNull { it.isInMaze }?.let { npc.opPlayer1(it, aiPlayerInteractions) }
    }

    private fun StandardNpcAccess.knockOut(player: Player) {
        npc.anim("seq.human_unarmedpunch")
        world.soundArea(npc.coords, "synth.hacksword_slash", radius = 5)
        player.strongQueue(CAUGHT_QUEUE, 1)
        npc.defaultMode()
        npc.calmUntil = npc.currentMapClock + KNOCK_OUT_REST
    }

    private suspend fun ProtectedAccess.fallOver() {
        if (!player.isInMaze) {
            return
        }
        arriveDelay()
        anim("seq.human_death")
        with(maze) { caught() }
    }

    private fun ProtectedAccess.throwPowder(guard: Npc) {
        if (!isWithinApRange(guard, THROW_RANGE) || invDel(inv, FLASH_POWDER, 1).failure) {
            return
        }
        anim("seq.human_stake2")
        val flash = SpotanimType(POWDER_SPOTANIM.asRSCM(RSCMType.SPOTANIM))
        val projectile = world.projAnim(player, guard, flash, "projanim.roguesden_flash_powder")
        soundSynth("synth.thrown")
        soundSynth("synth.flashpowder", delay = projectile.endTime)
        guard.spotanim(THROWN_SPOTANIM, delay = projectile.endTime, height = 124)
        val impact = projectile.durations.serverDelay
        guard.resetMode()
        guard.mode = NpcMode.None
        guard.calmUntil = guard.currentMapClock + impact + DAZED_TICKS
        guard.delay(impact)
        worldQueues.add(impact) { guard.spotanim(DAZED_SPOTANIM, height = 92) }
    }

    private companion object {
        val GUARDS = listOf("npc.roguesden_guard1", "npc.roguesden_guard2", "npc.roguesden_guard3")
        const val CAUGHT_QUEUE = "queue.roguesden_caught"

        const val NOTICE_RANGE = 3
        const val THROW_RANGE = 6
        const val DAZED_TICKS = 10

        /** Long enough for the player to be gone. */
        const val KNOCK_OUT_REST = 6

        const val POWDER_SPOTANIM = "spotanim.roguesden_flash_powder"
        const val THROWN_SPOTANIM = "spotanim.windstrike_impact"
        const val DAZED_SPOTANIM = "spotanim.stunned_blackjack"
    }
}

package org.rsmod.content.minigames.fightcaves

import dev.or2.central.account.Rights
import jakarta.inject.Inject
import org.rsmod.api.instances.BossInstanceRegistry
import org.rsmod.api.instances.InstanceArea
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.InstanceScript
import org.rsmod.api.player.dialogue.BaseMesAnims
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onCommand
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.table.MusicRow
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.ScriptContext

class FightCavesInstance
@Inject
internal constructor(
    registry: BossInstanceRegistry,
    private val controller: FightCavesController,
    private val rewards: FightCavesRewards,
) : InstanceScript(registry) {
    override fun settingsRow(): String = "dbrow.instance_fight_caves"

    override fun area(): InstanceArea = InstanceArea.copyRegions(centerRegionId = REGION)

    override fun destroyWhenEmpty(): Boolean = true

    override fun runsPreludeOnFreshRun(): Boolean = true

    override fun recordsKillTime(player: Player): Boolean = false

    override fun ScriptContext.configure() {
        onEnterPrelude { result, enter ->
            val session =
                when (result) {
                    is InstanceManager.Result.Created -> result.session
                    is InstanceManager.Result.Joined -> result.session
                    is InstanceManager.Result.Failed -> return@onEnterPrelude
                }
            val resumed = player.fcWave in 1..FightCaves.FINAL_WAVE
            enter()
            if (resumed) {
                manager.resolveCoord(session, FightCaves.RESUME_POINT)?.let {
                    telejump(it, TeleportType.Exempt)
                }
            }
            musicPlay(MusicRow.getRow("dbrow.music_tzhaar"))
            controller.begin(player, session)
            chatNpcSpecific(
                FightCaves.MASTER_NAME,
                FightCaves.MASTER,
                BaseMesAnims.angry,
                "You're on your own now JalYt, prepare to fight for your life!",
            )
        }
        onEnterObject { defaultInstanceEntry() }
        onExitObject { leaveCave() }
        onInstancePlayerJoin { player.npcViewDistance = NPC_VIEW_DISTANCE }
        onInstancePlayerLeave {
            player.npcViewDistance = null
            controller.onPlayerLeft(player, instanceId)
        }
        onInstanceEnded { controller.onInstanceEnded(instanceId) }
        onPlayerLogin {
            if (player.fcWave in 1..FightCaves.FINAL_WAVE) {
                controller.launchWhenFree(player) { defaultInstanceEntry() }
            }
        }
        onCommand("fcwave") {
            requiredRights = Rights.ADMINISTRATOR
            desc = "Jump to a Fight Caves wave, or set the wave your next run starts on"
            invalidArgs = "Use as ::fcwave <1-63>"
            cheat {
                val wave =
                    args.getOrNull(0)?.toIntOrNull()?.takeIf { it in 1..FightCaves.FINAL_WAVE }
                if (wave == null) {
                    player.mes("Use as ::fcwave <1-63>")
                    return@cheat
                }
                controller.jumpTo(player, wave)
            }
        }
    }

    private suspend fun ProtectedAccess.leaveCave() {
        val leave = choice2("Yes - really leave.", true, "No, I'll stay.", false, title = "Really leave?")
        if (!leave) return
        val run = controller.runFor(player) ?: return
        val won = run.jadKilled
        with(controller) { leave(run) }
        if (won) {
            with(rewards) { victoryTalk() }
            return
        }
        rewards.giveConsolation(player, run.completedWaves, run.exit)
        with(rewards) { consolationTalk(run.completedWaves) }
    }

    private companion object {
        private const val REGION = 9551
        private const val NPC_VIEW_DISTANCE = 64
    }
}

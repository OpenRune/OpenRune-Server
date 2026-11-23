package org.rsmod.content.minigames.tempoross.scripts

import jakarta.inject.Inject
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.instances.events.InstancePlayerLeaveUnboundEvent
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.script.onOpNpc3
import org.rsmod.content.minigames.tempoross.TemporossEncounterManager
import org.rsmod.content.minigames.tempoross.configs.TemporossConstants
import org.rsmod.game.MapClock
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class TemporossLobbyScript
@Inject
constructor(
    private val encounters: TemporossEncounterManager,
    private val worldClock: MapClock,
) : PluginScript() {

    override fun ScriptContext.startup() {
        onEvent<GameLifecycle.LateCycle> { encounters.tick(worldClock.cycle) }
        onEvent<InstancePlayerLeaveUnboundEvent> {
            if (key == TemporossConstants.INSTANCE_KEY) {
                encounters.onPlayerLeave(player, instanceId)
            }
        }

        onOpLoc1(TemporossConstants.LADDER) { encounters.boardDeck(player, worldClock.cycle) }
        onOpLoc2(TemporossConstants.LADDER) { encounters.boardDeck(player, worldClock.cycle) }
        onOpLoc3(TemporossConstants.LADDER) { encounters.startSolo(player, worldClock.cycle) }

        for (host in HOSTS) {
            onOpNpc3(host) { leave() }
        }
    }

    private suspend fun ProtectedAccess.leave() {
        if (encounters.gameForPlayer(player) == null) return
        val exit = encounters.forfeit(player, worldClock.cycle)
        telejump(exit, TeleportType.Exempt)
        mes("You sail back to the Ruins of Unkah.")
    }

    private companion object {
        private val HOSTS =
            listOf(
                "npc.tempoross_instance_host_w",
                "npc.tempoross_instance_host_n",
                "npc.tempoross_instance_host_e",
                "npc.tempoross_instance_host_s",
            )
    }
}

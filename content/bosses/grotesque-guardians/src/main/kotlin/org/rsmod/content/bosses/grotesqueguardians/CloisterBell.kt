package org.rsmod.content.bosses.grotesqueguardians

import jakarta.inject.Inject
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal class CloisterBell
@Inject
constructor(
    private val instances: InstanceManager,
    private val fight: GuardiansFight,
    private val worldRepo: WorldRepository,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.slayer_roof_bell_noquickstart") { ring(it.loc) }
        onOpLoc1("loc.slayer_roof_bell_quickstart") { ring(it.loc) }
        onOpLoc2("loc.slayer_roof_bell_quickstart") { ring(it.loc) }
    }

    private suspend fun ProtectedAccess.ring(bell: BoundLocInfo) {
        val session = instances.sessionForPlayer(player) ?: return
        if (fight.isRunning(session)) {
            mes("Concentrate on your fight!")
            return
        }
        if (!GuardiansTask.isAssigned(player)) {
            mesbox(
                "You must have an assigned slayer task of Gargoyles or Grotesque Guardians to " +
                    "awaken the Guardians."
            )
            return
        }
        anim("seq.human_sword_slash")
        locAnim(worldRepo, bell, "seq.gg_bell_swinging")
        soundSynth("synth.godwars_gong", delay = GONG_DELAY_CYCLES)
        mesboxNp("You ring the bell, the sound echoes out across the roof...")
        delay(WAKE_TICKS)
        ifClose()
        if (!fight.isRunning(session)) fight.begin(player, session)
    }

    private companion object {
        private const val GONG_DELAY_CYCLES = 20
        private const val WAKE_TICKS = 2
    }
}

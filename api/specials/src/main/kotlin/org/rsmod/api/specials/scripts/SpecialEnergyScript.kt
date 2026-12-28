package org.rsmod.api.specials.scripts

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import kotlin.math.min
import org.rsmod.api.config.constants
import org.rsmod.api.death.PlayerDeathCleanupHook
import org.rsmod.api.player.ring
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.script.onPlayerEquip
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.api.script.onPlayerUnequip
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.isType
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

public class SpecialEnergyScript() : PluginScript(), PlayerDeathCleanupHook {
    private val Player.newAccount by boolVarBit("varbit.new_player_account")
    private var Player.specialAttackEnergy by intVarp("varp.sa_energy")

    override fun ScriptContext.startup() {
        val lightbearerId = LIGHTBEARER.asRSCM(RSCMType.OBJ)
        onPlayerLogin { player.initRegenTimer() }
        onPlayerSoftTimer(REGEN_TIMER) { player.specRegen() }
        onPlayerEquip {
            if (item.id == lightbearerId) {
                val remaining = player.softTimerMap.remainingCycles(REGEN_TIMER, player.currentMapClock)
                if (remaining > LIGHTBEARER_INTERVAL) {
                    player.softTimer(REGEN_TIMER, LIGHTBEARER_INTERVAL)
                }
            }
        }
        onPlayerUnequip {
            if (item.id == lightbearerId) {
                player.softTimer(REGEN_TIMER, constants.spec_regen_interval)
            }
        }
    }

    override fun cleanup(player: Player) {
        if (player.ring.isType(LIGHTBEARER)) {
            player.softTimer(REGEN_TIMER, LIGHTBEARER_INTERVAL)
        }
    }

    private fun Player.initRegenTimer() {
        if (newAccount) {
            specialAttackEnergy = constants.sa_max_energy
        }
        restartRegenTimer()
    }

    private fun Player.specRegen() {
        val increased = min(constants.sa_max_energy, specialAttackEnergy + 100)
        if (increased > specialAttackEnergy) {
            specialAttackEnergy = increased
        }
        restartRegenTimer()
    }

    private fun Player.restartRegenTimer() {
        val interval =
            if (ring.isType(LIGHTBEARER)) LIGHTBEARER_INTERVAL else constants.spec_regen_interval
        softTimer(REGEN_TIMER, interval)
    }

    private companion object {
        const val REGEN_TIMER = "timer.spec_regen"
        const val LIGHTBEARER = "obj.lightbearer"
        const val LIGHTBEARER_INTERVAL = constants.spec_regen_interval / 2
    }
}

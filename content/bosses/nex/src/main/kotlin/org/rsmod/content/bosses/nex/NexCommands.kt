package org.rsmod.content.bosses.nex

import dev.or2.central.account.Rights
import jakarta.inject.Inject
import org.rsmod.api.bosses.runtime.runAbility
import org.rsmod.api.bosses.runtime.encounter
import org.rsmod.api.player.output.mes
import org.rsmod.api.script.onCommand
import org.rsmod.game.cheat.Cheat
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class NexCommands @Inject constructor(private val fight: NexFight) : PluginScript() {

    override fun ScriptContext.startup() {
        onCommand("nexphase") {
            requiredRights = Rights.ADMINISTRATOR
            desc = "Jump Nex to a phase"
            invalidArgs = "Use as ::nexphase <smoke|shadow|blood|ice|zaros>"
            cheat { phase() }
        }
        onCommand("nexspecial") {
            requiredRights = Rights.ADMINISTRATOR
            desc = "Run a Nex special now"
            invalidArgs = "Use as ::nexspecial <${SPECIALS.keys.joinToString("|")}>"
            cheat { special() }
        }
        onCommand("nexhp") {
            requiredRights = Rights.ADMINISTRATOR
            desc = "Set Nex's hitpoints"
            invalidArgs = "Use as ::nexhp <hitpoints>"
            cheat { hp() }
        }
        onCommand("nexend") {
            requiredRights = Rights.ADMINISTRATOR
            desc = "End the Nex fight"
            cheat { end() }
        }
    }

    private fun Cheat.nearest(): NexState? {
        val state =
            fight.allStates().filter { it.boss.coords.level == player.coords.level }.minByOrNull {
                it.boss.coords.chebyshevDistance(player.coords)
            }
        if (state == null) player.mes("No active Nex fight nearby.")
        return state
    }

    private fun Cheat.phase() {
        val state = nearest() ?: return
        val phase = NexPhase.byKey(args[0].lowercase()) ?: return player.mes("Unknown phase ${args[0]}.")
        for (mage in state.mages.values) if (mage.isSlotAssigned) fight.deps.npcRepo.del(mage, Int.MAX_VALUE)
        state.mages.clear()
        val base = state.boss.baseHitpointsLvl
        val floor = fight.rows.getValue(phase).floorPerMille
        state.boss.hitpoints = (base * floor / 1000 + base / 20).coerceIn(1, base)
        fight.enterPhase(state, phase)
        player.mes("Nex is now in the ${phase.key} phase.")
    }

    private fun Cheat.special() {
        val state = nearest() ?: return
        val ability = SPECIALS[args[0].lowercase()] ?: return player.mes("Unknown special ${args[0]}.")
        fight.deps.runAbility(state.boss, player, ability)
    }

    private fun Cheat.hp() {
        val state = nearest() ?: return
        state.boss.hitpoints = args[0].toInt().coerceIn(1, state.boss.baseHitpointsLvl)
        player.mes("Nex hitpoints set to ${state.boss.hitpoints}.")
    }

    private fun Cheat.end() {
        val state = nearest() ?: return
        fight.stop(state.boss)
        fight.deps.encounter(state.boss).interrupt(fight.now)
        player.mes("Nex fight ended.")
    }

    private companion object {
        val SPECIALS =
            mapOf(
                "virus" to NexAbilities.VIRUS,
                "dash" to NexAbilities.DASH,
                "smash" to NexAbilities.SMASH,
                "darkness" to NexAbilities.DARKNESS,
                "siphon" to NexAbilities.SIPHON,
                "sacrifice" to NexAbilities.SACRIFICE,
                "prison" to NexAbilities.PRISON,
                "containment" to NexAbilities.CONTAINMENT,
            )
    }
}

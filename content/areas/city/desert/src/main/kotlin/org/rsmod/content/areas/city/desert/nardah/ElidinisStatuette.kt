package org.rsmod.content.areas.city.desert.nardah

import jakarta.inject.Inject
import org.rsmod.api.config.Constants
import org.rsmod.api.mechanics.toxins.impl.PlayerBleed
import org.rsmod.api.mechanics.toxins.impl.PlayerPoison
import org.rsmod.api.mechanics.toxins.impl.PlayerVenom
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.specials.energy.SpecialAttackEnergy
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The statuette only stands on its plinth once the Spirits of the Elid varbit is complete. */
class ElidinisStatuette @Inject constructor(private val specialEnergy: SpecialAttackEnergy) :
    PluginScript() {
    private var Player.elidQuest by intVarBit("varbit.elidquest")

    override fun ScriptContext.startup() {
        onPlayerLogin { player.placeStatuette() }
        onOpLoc1("loc.elid_statuette_placed") { pray() }
    }

    private fun Player.placeStatuette() {
        if (QuestRequirements.hasCompleted(this, "quest_spiritsoftheelid")) {
            elidQuest = QUEST_COMPLETE
        }
    }

    private suspend fun ProtectedAccess.pray() {
        arriveDelay()
        anim("seq.human_pray")
        soundSynth("synth.prayer_recharge")
        statRestore("stat.hitpoints")
        statBoost("stat.hitpoints", constant = HITPOINTS_BOOST, percent = 0)
        statRestore("stat.prayer")
        specialEnergy.addSpecialEnergy(player, SpecialAttackEnergy.MAX_ENERGY)
        player.runEnergy = Constants.run_max_energy
        PlayerVenom.clear(player)
        PlayerPoison.clear(player)
        PlayerBleed.clear(player)
        publish(PlayerActivityEvent(player, "elidinis_statuette"))
    }

    private companion object {
        const val QUEST_COMPLETE = 60
        const val HITPOINTS_BOOST = 7
    }
}

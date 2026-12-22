package org.rsmod.content.skills.magic.utility

import jakarta.inject.Inject
import org.rsmod.api.combat.commons.magic.MagicSpell
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLocT
import org.rsmod.content.skills.farming.Compost
import org.rsmod.content.skills.farming.FarmingPatches
import org.rsmod.content.skills.farming.FarmingService
import org.rsmod.content.skills.farming.PatchDef
import org.rsmod.content.skills.farming.TreatResult
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The ultracompost upgrade needs the ash covered tome, which is not in yet. */
class FertileSoilScript
@Inject
constructor(private val farming: FarmingService, private val casts: SpellCasts) : PluginScript() {
    override fun ScriptContext.startup() {
        val spell = casts.find("obj.83_treat_soil")
        for (patch in FarmingPatches.all) {
            for (loc in patch.locs) {
                onOpLocT(loc, spell.component) { cast(spell, patch) }
            }
        }
        onOpLocT("component.magic_spellbook:fertile_soil") {
            when (it.type.name) {
                "Compost Bin",
                "Big Compost Bin" -> mes("No, that would be silly.")
                "Barren patch" -> refuse("No, I think I'd better compost it the old-fashioned way.")
                else -> refuse("Um... I don't want to fertilize that!")
            }
        }
    }

    private suspend fun ProtectedAccess.refuse(line: String) {
        startDialogue { chatPlayer(neutral, line) }
    }

    private fun ProtectedAccess.cast(spell: MagicSpell, patch: PatchDef) {
        if (actionDelay > mapClock) {
            return
        }
        when (farming.treat(player, patch, Compost.SUPER) { casts.takeRunes(player, spell) }) {
            TreatResult.WEEDS -> mes("The patch needs to be raked first.")
            TreatResult.ALREADY -> mes("This patch has already been treated.")
            TreatResult.DEAD -> mes("You can't treat this crop with compost now.")
            TreatResult.GROWN -> mes("Composting it isn't going to make it any bigger.")
            TreatResult.UNPAID,
            TreatResult.STALE -> Unit
            TreatResult.TREATED -> {
                actionDelay = mapClock + CAST_TICKS
                anim("seq.quest_lunar_spell_raining_fertile_soil")
                spotanim("spotanim.quest_lunar_spellbook_fertile_soil_spot_anim")
                statAdvance("stat.magic", spell.castXp)
                farming.awardPatchXp(player, patch, FARMING_XP)
                mes("You treat the ${patch.kind.label} with supercompost.")
                publish(PlayerActivityEvent(player, "fertile_soil:${patch.kind.label}"))
            }
        }
    }

    private companion object {
        const val CAST_TICKS = 5
        const val FARMING_XP = 18.0
    }
}

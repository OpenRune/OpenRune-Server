package org.rsmod.content.bosses.moons.neypotzli

import jakarta.inject.Inject
import org.rsmod.api.config.constants
import org.rsmod.api.player.output.UpdateRun
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLocU
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class NeypotzliCooking
@Inject
constructor(private val hooks: Set<@JvmSuppressWildcards NeypotzliHook>) : PluginScript() {
    private val foods = listOf(Food(RAW_BREAM) { cookBream() }, Food(RAW_LIZARD) { cookLizard() })

    override fun ScriptContext.startup() {
        onOpLoc1(STOVE) { cook(foods) }
        onOpLoc2(STOVE) { makeCuppa() }
        for (food in foods) {
            onOpLocU(STOVE, food.raw) { cook(listOf(food)) }
        }
    }

    private suspend fun ProtectedAccess.cook(menu: List<Food>) {
        if (!neypotzliOpen(hooks)) return
        if (statBase("stat.cooking") < COOKING_LEVEL) {
            mes("You need a Cooking level of $COOKING_LEVEL to cook this.")
            return
        }
        if (menu.none { inv.count(it.raw) > 0 }) {
            mes("You haven't got anything to cook.")
            return
        }
        while (true) {
            val food = menu.firstOrNull { inv.count(it.raw) > 0 } ?: return
            anim("seq.human_cooking_walkmerge_norestart")
            soundSynth("synth.fry")
            food.cook(this)
            delay(1)
        }
    }

    private fun ProtectedAccess.cookBream() {
        val both = inv.count(RAW_BREAM) > 1 && player.rollsExtra(random, "stat.cooking")
        if (both) mes("Your cooking knowledge allows you to cook two fish at once!")
        repeat(if (both) 2 else 1) { invReplace(inv, RAW_BREAM, 1, "obj.bream_fish_cooked") }
        val xp = if (both) TWO_BREAM_XP else BREAM_XP
        TrainingXpSource.note(player, "cooking:neypotzli")
        statAdvance("stat.cooking", neypotzliXp(statBase("stat.cooking"), xp))
    }

    private fun ProtectedAccess.cookLizard() {
        invReplace(inv, RAW_LIZARD, 1, COOKED_LIZARD)
        TrainingXpSource.note(player, "cooking:neypotzli")
        statAdvance("stat.cooking", LIZARD_XP)
        val rolled = (1..LIZARD_EXTRA_CUTS).takeWhile { player.rollsExtra(random, "stat.cooking") }
        val extra = rolled.size.coerceAtMost(inv.freeSpace())
        if (extra == 0) return
        invAdd(inv, COOKED_LIZARD, extra)
        mes("Your cooking knowledge allows you to cut extra meat from the lizard!")
    }

    private fun ProtectedAccess.makeCuppa() {
        anim("seq.human_eat")
        soundSynth("synth.liquid")
        player.runEnergy = constants.run_max_energy
        UpdateRun.energy(player, constants.run_max_energy)
        spam("You drink the tea and find yourself feeling energised!")
    }

    private class Food(val raw: String, val cook: ProtectedAccess.() -> Unit)

    private companion object {
        private const val STOVE = "loc.pmoon_range"
        private const val COOKING_LEVEL = 30
        private const val RAW_BREAM = "obj.bream_fish_raw"
        private const val RAW_LIZARD = "obj.raw_lizard"
        private const val COOKED_LIZARD = "obj.cooked_lizard"
        private const val BREAM_XP = 60
        private const val TWO_BREAM_XP = 90

        // UNVERIFIED: the wiki's number. Its number for bream is flat too, but that one grows with level.
        private const val LIZARD_XP = 60.0
        private const val LIZARD_EXTRA_CUTS = 2
    }
}

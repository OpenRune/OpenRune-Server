package org.rsmod.content.skills.fishing.scripts

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.table.cooking.CookingFoodsRow
import org.rsmod.api.table.fishing.FishingSpotRow
import org.rsmod.objtx.TransactionResult
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class FishOffcutsScript @Inject constructor() : PluginScript() {
    override fun ScriptContext.startup() {
        val cuttable = CookingFoodsRow.all().mapTo(HashSet()) { it.input.internalName } - UNCUTTABLE_FISH
        val rawFish = FishingSpotRow.all().map { it.fish.internalName }.filterTo(HashSet()) { it in cuttable }

        for (fish in rawFish) {
            val offcut = if (fish in FINE_OFFCUT_FISH) FINE_FISH_OFFCUTS else FISH_OFFCUTS
            onOpHeldU(KNIFE, fish) { cutFish(fish, offcut) }
        }
    }

    private fun ProtectedAccess.cutFish(fish: String, offcut: String) {
        val result = invReplace(inv, fish, 1, offcut)
        if (result.failure) {
            if (result.err == TransactionResult.NotEnoughSpace) {
                // UNVERIFIED: Inventory-space refusal wording for a failed cut (guess).
                mes("You don't have enough inventory space to do that.")
            }
            return
        }
        TrainingXpSource.note(player, "cooking:offcuts")
        statAdvance("stat.cooking", CUT_XP)
        // UNVERIFIED: Successful cut message wording (guess).
        spam("You cut the fish into offcuts.")
    }

    private companion object {
        private const val KNIFE = "obj.knife"
        private const val FISH_OFFCUTS = "obj.brut_fish_cuts"
        private const val FINE_FISH_OFFCUTS = "obj.sailing_fine_fish_offcuts"
        private const val CUT_XP = 2.0

        private val UNCUTTABLE_FISH =
            setOf(
                "obj.mort_slimey_eel",
                "obj.raw_cave_eel",
                "obj.raw_lava_eel",
                "obj.hunting_raw_fish_special",
                "obj.tbwt_raw_karambwanji",
            )

        private val FINE_OFFCUT_FISH =
            setOf(
                "obj.raw_shark",
                "obj.raw_seaturtle",
                "obj.raw_anglerfish",
                "obj.raw_dark_crab",
                "obj.raw_mantaray",
                "obj.raw_yellowfin",
                "obj.raw_halibut",
                "obj.raw_bluefin",
                "obj.raw_jumbo_squid",
                "obj.raw_marlin",
            )
    }
}

package org.rsmod.content.skills.herblore

import org.rsmod.api.player.front
import org.rsmod.api.player.output.ClientScripts
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.random.GameRandom
import org.rsmod.api.table.herblore.HerbloreFinishedRow
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.isType

object AmuletOfChemistry {
    const val PROC_CHANCE_PERCENT = 5
    const val MAX_CHARGES = 5
    const val CHARGES_VARBIT = "varbit.herblore_amulet_chemistry_charges"
    const val STOP_ON_CRUMBLE_VARBIT = "varbit.alchemy_anim_toggles"

    const val AMULET = "obj.amulet_of_chemistry"

    private val ALWAYS_FOUR_DOSE_UNF_POTS = setOf("obj.torstol")
    private val DOSE_PATTERN = Regex("^obj\\.(\\d)dose(.+)$")
    private val PLUS_DOSE_PATTERN = Regex("^obj\\.(.+)\\+(\\d+)$")

    data class BrewResult(
        val output: String,
        val extraDoseApplied: Boolean,
        val crumbled: Boolean,
        val alchemists: Boolean = false,
    )

    fun isWearing(player: Player): Boolean {
        return player.front?.isType(AMULET) == true
    }

    fun rollBrewOutput(player: Player, random: GameRandom, potion: HerbloreFinishedRow): BrewResult {
        val baseOutput = potion.outputPotion.internalName
        if (AlchemistsAmulet.wornCharges(player) > 0) {
            return rollAlchemists(random, potion, baseOutput)
        }
        if (!isWearing(player)) {
            return BrewResult(baseOutput, extraDoseApplied = false, crumbled = false)
        }

        val unfPot = potion.unfPot.internalName
        if (!canApplyChemistry(unfPot, baseOutput)) {
            return BrewResult(baseOutput, extraDoseApplied = false, crumbled = false)
        }

        val upgraded = upgradeOutput(baseOutput) ?: return BrewResult(baseOutput, extraDoseApplied = false, crumbled = false)

        if (!random.randomBoolean(100 / PROC_CHANCE_PERCENT)) {
            return BrewResult(baseOutput, extraDoseApplied = false, crumbled = false)
        }

        return BrewResult(upgraded, extraDoseApplied = true, crumbled = player.chemistryChargeCount() == 1)
    }

    private fun rollAlchemists(
        random: GameRandom,
        potion: HerbloreFinishedRow,
        baseOutput: String,
    ): BrewResult {
        val none = BrewResult(baseOutput, extraDoseApplied = false, crumbled = false)
        if (!canApplyChemistry(potion.unfPot.internalName, baseOutput)) return none
        val upgraded = upgradeOutput(baseOutput) ?: return none
        if (random.of(100) >= AlchemistsAmulet.PROC_CHANCE_PERCENT) return none
        return BrewResult(upgraded, extraDoseApplied = true, crumbled = false, alchemists = true)
    }

    fun applyBrewOutput(player: Player, result: BrewResult) {
        if (!result.extraDoseApplied) return
        if (result.alchemists) {
            AlchemistsAmulet.spendWornCharge(player)
            return
        }
        player.chemistryCharges = player.chemistryChargeCount() - 1
        if (result.crumbled) {
            player.front = null
            ClientScripts.pvpIconsComLevelRange(player, player.combatLevel)
        }
    }

    /** Parses dose count from `obj.Ndose…` or `obj.name+N` potion ids. */
    fun parseDose(internal: String): Int? {
        DOSE_PATTERN.matchEntire(internal)?.let { return it.groupValues[1].toInt() }
        PLUS_DOSE_PATTERN.matchEntire(internal)?.let { return it.groupValues[2].toInt() }
        return null
    }

    /**
     * Amulet only works when the input potion has fewer than 4 doses (stamina, divine, antivenom+, …).
     * Standard unfinished-vial brews (no dose on input) still upgrade 3-dose outputs to 4-dose.
     */
    fun canApplyChemistry(unfPot: String, output: String): Boolean {
        if (unfPot in ALWAYS_FOUR_DOSE_UNF_POTS) {
            return false
        }
        val inputDose = parseDose(unfPot)
        if (inputDose != null) {
            if (inputDose >= 4) {
                return false
            }
        } else {
            val outputDose = parseDose(output) ?: return false
            if (outputDose != 3) {
                return false
            }
        }
        return upgradeOutput(output) != null
    }

    fun upgradeOutput(output: String): String? {
        val dose = parseDose(output) ?: return null
        if (dose >= 4) {
            return null
        }
        PLUS_DOSE_PATTERN.matchEntire(output)?.let { match ->
            return "obj.${match.groupValues[1]}+${dose + 1}"
        }
        DOSE_PATTERN.matchEntire(output)?.let { match ->
            return "obj.${dose + 1}dose${match.groupValues[2]}"
        }
        return null
    }

    fun resetCharges(player: Player) {
        player.chemistryCharges = MAX_CHARGES
    }
}

private var Player.chemistryCharges by intVarBit(AmuletOfChemistry.CHARGES_VARBIT)

internal var Player.chemistryStopOnCrumble by boolVarBit(AmuletOfChemistry.STOP_ON_CRUMBLE_VARBIT)

fun Player.shouldStopBrewingOnChemistryCrumble(): Boolean = chemistryStopOnCrumble

// A stored 0 is a full allowance: the player's first amulet and the one after a crumble start full.
fun Player.chemistryChargeCount(): Int {
    val max = AmuletOfChemistry.MAX_CHARGES
    return chemistryCharges.takeIf { it > 0 }?.coerceAtMost(max) ?: max
}

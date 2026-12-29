package org.rsmod.content.skills.fletching

import dev.openrune.types.ItemServerType
import dev.openrune.types.StatType
import org.rsmod.api.table.Tuple2
import org.rsmod.content.skills.Material
import org.rsmod.game.inv.Inventory

/**
 * One fletching recipe, normalised from whichever generated row type produced it.
 *
 * All five tables share this shape, which is what lets a single queued action drive every flow
 * instead of one loop per family.
 */
data class FletchingRecipe(
    val inputs: List<Material>,
    val output: ItemServerType,
    val outputAmount: Int,
    val statReq: List<Tuple2<StatType, Int>>,
    val xp: Double,
    val ticks: Int,
    val category: String,
    val message: String,
    /** Held, never consumed, so deliberately not one of [inputs]. Null when none is needed. */
    val tool: String? = null,
    val menu: Int? = null,
    val sound: String? = null,
    val firstTicks: Int = ticks,
    val menuSlot: Int = 0,
    val menuLabel: String? = null,
    val menuTitle: String? = null,
    val knifeAfter: Int? = null,
    val outputMax: Int? = null,
    val slayerUnlock: Int? = null,
    val quest: String? = null,
    val questVar: String? = null,
    val questStage: Int = 0,
    val exactTool: Boolean = false,
) {
    val isSet: Boolean
        get() = outputMax == null && outputAmount > 1 && inputs.all { it.count % outputAmount == 0 }

    private fun perUnit(material: Material): Int = material.count / outputAmount

    /** Bow strings on the spool count towards a recipe just as held ones do. */
    private fun Inventory.supply(material: Material, spool: Int): Int {
        val held = count(material.obj.internalName)
        return if (material.obj.internalName == BOW_STRING) held + spool else held
    }

    fun unitsAvailable(inv: Inventory, spool: Int = 0): Int =
        if (isSet) {
            minOf(outputAmount, inputs.minOf { inv.supply(it, spool) / perUnit(it) })
        } else if (inputs.all { inv.supply(it, spool) >= it.count }) {
            outputAmount
        } else {
            0
        }

    fun craftsAvailable(inv: Inventory, spool: Int = 0): Int =
        if (isSet) {
            val units = inputs.minOf { inv.supply(it, spool) / perUnit(it) }
            (units + outputAmount - 1) / outputAmount
        } else {
            inputs.minOf { inv.supply(it, spool) / it.count }
        }

    fun amountMade(inv: Inventory, spool: Int = 0, roll: (Int, Int) -> Int): Int {
        val units = unitsAvailable(inv, spool)
        val max = outputMax ?: return units
        return if (units <= 0) 0 else roll(outputAmount, max)
    }

    fun xpFor(made: Int): Double =
        if (isSet || outputMax != null) xp * made / outputAmount else xp

    fun inputCount(material: Material, made: Int): Int =
        if (isSet) made * perUnit(material) else material.count

    fun repeatTicks(made: Int, fletchingKnife: Boolean): Int {
        val after = knifeAfter
        return if (fletchingKnife && after != null && made >= after) ticks - 1 else ticks
    }

    val toolOptions: Set<String>
        get() {
            val tool = tool ?: return emptySet()
            return if (exactTool) setOf(tool) else FletchingDefinitions.toolVariants(tool)
        }
}

fun FletchingRecipe.hasMaterials(inv: Inventory, spool: Int = 0): Boolean =
    unitsAvailable(inv, spool) > 0

internal const val BOW_STRING = "obj.bow_string"

/**
 * The tool is held rather than consumed, so it is a presence check and never limits how many can be
 * made - which is why it is not folded into [FletchingRecipe.craftsAvailable].
 */
fun FletchingRecipe.hasTool(inv: Inventory): Boolean {
    if (tool == null) return true
    return toolOptions.any { inv.count(it) > 0 }
}

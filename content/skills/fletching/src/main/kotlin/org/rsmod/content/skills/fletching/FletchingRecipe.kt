/*
 * Ported from Lost City's skill_fletching scripts (https://github.com/LostCityRS/Content),
 * Copyright (c) 2023-2026 Lost City, MIT License. See THIRD_PARTY_LICENSES.md.
 */
package org.rsmod.content.skills.fletching

import dev.openrune.types.ItemServerType
import dev.openrune.types.StatType
import org.rsmod.api.table.Tuple2
import org.rsmod.api.table.fletching.FletchingRecipesRow
import org.rsmod.content.skills.Material

data class FletchingRecipe(
    val inputs: List<Material>,
    val level: Int,
    val fineXp: Int,
    val output: String,
    val outputAmount: Int,
    val tool: String?,
    /** Ticks between crafts. */
    val ticks: Int,
    val anim: String,
    val sound: String?,
    val message: String,
    /** The skill-multi action type, or null to craft on the click with no menu. */
    val menu: Int?,
    /** When set, each craft yields a random amount from [outputAmount] to this, inclusive. */
    val outputMax: Int? = null,
    /** A Slayer reward bit (see `SlayerUnlockRow`) the player must have bought first. */
    val slayerUnlock: Int? = null,
    /** Ticks from the menu pick to the first craft. */
    val firstTicks: Int = ticks,
    val menuSlot: Int = 0,
    /** Crafts made at normal speed before the Fletching knife takes a tick off each one after. */
    val knifeAfter: Int? = null,
    /** The quest that unlocks this, reached once [questVar] is at least [questStage]. */
    val quest: String? = null,
    val questVar: String? = null,
    val questStage: Int = 0,
    /** The make menu's label, when it is not the output's name. */
    val menuLabel: String? = null,
    /** Only [tool] itself works; no other tool can stand in for it. */
    val exactTool: Boolean = false,
    /** The make menu's title, when it is not the default. */
    val menuTitle: String? = null,
) {
    /** What can serve as [tool]; the Fletching knife cuts for a knife unless [exactTool]. */
    val toolOptions: List<String>
        get() {
            val tool = tool ?: return emptyList()
            return if (exactTool) listOf(tool) else toolEquivalents(tool)
        }

    /**
     * Ticks to the next craft once [made] crafts are done. The Fletching knife, held or worn, takes
     * a tick off every craft after the first [knifeAfter].
     */
    fun repeatTicks(made: Int, fletchingKnife: Boolean): Int {
        val after = knifeAfter
        return if (fletchingKnife && after != null && made >= after) ticks - 1 else ticks
    }

    /**
     * A set recipe (arrows, darts, bolts, ogre arrows) needs a whole number of each input per unit
     * made, so it may craft a partial set from whatever is left, paying experience pro rata.
     */
    val isSet: Boolean
        get() = outputMax == null && outputAmount > 1 && inputs.all { it.count % outputAmount == 0 }

    private fun perUnit(material: Material): Int = material.count / outputAmount

    fun unitsAvailable(count: (String) -> Int): Int =
        if (isSet) {
            minOf(outputAmount, inputs.minOf { count(it.internal) / perUnit(it) })
        } else if (inputs.all { count(it.internal) >= it.count }) {
            outputAmount
        } else {
            0
        }

    fun craftsAvailable(count: (String) -> Int): Int =
        if (isSet) {
            val units = inputs.minOf { count(it.internal) / perUnit(it) }
            (units + outputAmount - 1) / outputAmount
        } else {
            inputs.minOf { count(it.internal) / it.count }
        }

    /** How many one craft makes, rolling [outputMax] recipes with [roll] (min..max inclusive). */
    fun amountMade(count: (String) -> Int, roll: (Int, Int) -> Int): Int {
        val units = unitsAvailable(count)
        val max = outputMax ?: return units
        return if (units <= 0) 0 else roll(outputAmount, max)
    }

    fun fineXpFor(made: Int): Double =
        if (isSet || outputMax != null) {
            fineXp.toDouble() * made / outputAmount
        } else {
            fineXp.toDouble()
        }

    fun inputCount(material: Material, made: Int): Int =
        if (isSet) made * perUnit(material) else material.count
}

fun FletchingRecipesRow.toRecipe(): FletchingRecipe {
    val inputObjs = objValues(input)
    val amounts = intValues(inputAmount)
    return FletchingRecipe(
        inputs = inputObjs.mapIndexed { i, obj -> Material(obj.internalName, amounts.getOrElse(i) { 1 }) },
        level = levelOf(statReq),
        fineXp = intValues(xp).first(),
        output = objValues(output).first().internalName,
        outputAmount = intValues(outputAmount).firstOrNull() ?: 1,
        tool = objValues(tool).firstOrNull()?.internalName,
        ticks = intValues(ticks).firstOrNull() ?: 0,
        anim = strValues(anim).first(),
        sound = strValues(sound).firstOrNull(),
        message = strValues(message).first(),
        menu = intValues(menu).firstOrNull(),
        outputMax = intValues(outputMax).firstOrNull(),
        slayerUnlock = intValues(slayerUnlock).firstOrNull(),
        firstTicks = intValues(firstTicks).firstOrNull() ?: intValues(ticks).firstOrNull() ?: 0,
        menuSlot = intValues(menuSlot).firstOrNull() ?: 0,
        knifeAfter = intValues(knifeAfter).firstOrNull(),
        quest = strValues(quest).firstOrNull(),
        questVar = strValues(questVar).firstOrNull(),
        questStage = intValues(questStage).firstOrNull() ?: 0,
        menuLabel = strValues(menuLabel).firstOrNull(),
        exactTool = boolValues(exactTool).firstOrNull() ?: false,
        menuTitle = strValues(menuTitle).firstOrNull(),
    )
}

// Codegen types a column as a value or a list depending on the packed rows.
private fun objValues(value: ItemServerType?): List<ItemServerType> = listOfNotNull(value)

private fun objValues(value: List<ItemServerType>): List<ItemServerType> = value

private fun intValues(value: Int?): List<Int> = listOfNotNull(value)

private fun intValues(value: List<Int>): List<Int> = value

private fun strValues(value: String?): List<String> = listOfNotNull(value)

private fun strValues(value: List<String>): List<String> = value

private fun boolValues(value: Boolean?): List<Boolean> = listOfNotNull(value)

private fun boolValues(value: List<Boolean>): List<Boolean> = value

private fun levelOf(value: List<Tuple2<StatType, Int>>): Int = value.first().t1

private fun levelOf(value: Tuple2<StatType, Int>): Int = value.t1

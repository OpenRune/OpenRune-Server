package org.rsmod.content.skills.smithing.util

import kotlin.math.abs
import kotlin.random.Random
import org.rsmod.api.table.smithing.SmithingBarsRow
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory
import org.rsmod.map.CoordGrid

object SmithingBonuses {
    const val SMITHING_CATALYST = "obj.smithing_catalyst"
    private const val COAL = "obj.coal"

    private val VARROCK_ARMOUR_BY_TIER = listOf(
        "obj.varrock_armour_easy", "obj.varrock_armour_medium",
        "obj.varrock_armour_hard", "obj.varrock_armour_elite"
    )

    private val EDGEVILLE_FURNACE = CoordGrid(0, 48, 54, 33, 40)

    fun isEdgevilleFurnace(locInternal: String, coords: CoordGrid): Boolean {
        if (locInternal.contains("edgeville", ignoreCase = true)) {
            return true
        }
        if (coords.level != EDGEVILLE_FURNACE.level) {
            return false
        }
        return abs(coords.x - EDGEVILLE_FURNACE.x) <= 3 && abs(coords.z - EDGEVILLE_FURNACE.z) <= 3
    }

    fun Player.varrockArmourTier(): Int? {
        for ((index, armour) in VARROCK_ARMOUR_BY_TIER.withIndex()) {
            if (armour in worn) {
                return index + 1
            }
        }
        return null
    }

    fun maxBarLevelForVarrockTier(tier: Int): Int = when (tier) {
        1 -> 30 // steel
        2 -> 50 // mithril
        3 -> 70 // adamantite
        else -> Int.MAX_VALUE
    }

    fun isBarEligibleForVarrockArmour(bar: SmithingBarsRow, tier: Int): Boolean =
        bar.statReq.first().t1 <= maxBarLevelForVarrockTier(tier)

    fun rollVarrockDoubleBar(): Boolean = Random.nextInt(100) < 10

    fun Inventory.hasSmithingCatalyst(): Boolean = contains(SMITHING_CATALYST)

    fun requiresCoal(bar: SmithingBarsRow): Boolean =
        bar.input.getOrNull(1)?.internalName == COAL &&
            (bar.input.getOrNull(1)?.let { bar.inputAmount.getOrNull(1) } ?: 0) > 0

    fun hasCoalSmeltBoost(
        inventory: Inventory,
        bar: SmithingBarsRow,
        regularFurnace: Boolean,
    ): Boolean = regularFurnace && requiresCoal(bar) && inventory.hasSmithingCatalyst()

    fun shouldConsumeSmithingCatalyst(
        inventory: Inventory,
        bar: SmithingBarsRow,
        regularFurnace: Boolean,
    ): Boolean = hasCoalSmeltBoost(inventory, bar, regularFurnace)

    fun effectiveCoalAmount(
        inventory: Inventory,
        bar: SmithingBarsRow,
        regularFurnace: Boolean = true,
    ): Int {
        val secondaryAmt = bar.input.getOrNull(1)?.let { bar.inputAmount.getOrNull(1) } ?: 0
        if (!hasCoalSmeltBoost(inventory, bar, regularFurnace)) {
            return secondaryAmt
        }
        return (secondaryAmt / 2).coerceAtLeast(1)
    }
}

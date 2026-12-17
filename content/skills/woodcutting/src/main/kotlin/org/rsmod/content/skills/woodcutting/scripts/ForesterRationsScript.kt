package org.rsmod.content.skills.woodcutting.scripts

import jakarta.inject.Inject
import org.rsmod.api.enums.ForestryRationEnums.forestry_ration_food_multipliers
import org.rsmod.api.enums.ForestryRationEnums.forestry_ration_leaf_yields
import org.rsmod.api.player.events.skilling.SkillingInput
import org.rsmod.api.player.events.skilling.SkillingProduct
import org.rsmod.api.player.events.skilling.SkillingProductSource
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.skilling.SkillingAwardResult
import org.rsmod.api.player.skilling.awardSkillingProduct
import org.rsmod.api.player.stat.cookingLvl
import org.rsmod.api.player.stat.skillCycles
import org.rsmod.api.player.stat.woodcuttingLvl
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onPlayerQueueWithArgs
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.content.skills.Material
import org.rsmod.content.skills.SkillMultiConfig
import org.rsmod.content.skills.SkillMultiEntry
import org.rsmod.content.skills.SkillingActionType
import org.rsmod.content.skills.openSkillMulti
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class ForesterRationsScript @Inject constructor(private val xpMods: XpModifiers) : PluginScript() {
    override fun ScriptContext.startup() {
        val foods = forestry_ration_food_multipliers.filterValuesNotNull()
        for ((leaf, base) in forestry_ration_leaf_yields.filterValuesNotNull()) {
            for ((food, multiplier) in foods) {
                onOpHeldU(leaf, food) {
                    chooseAmount(leaf.internalName, food.internalName, base * multiplier)
                }
            }
        }
        onPlayerQueueWithArgs<Batch>(QUEUE) { makeSet(it.args) }
    }

    private suspend fun ProtectedAccess.chooseAmount(leaf: String, food: String, rations: Int) {
        if (!canMake()) return
        val entry = SkillMultiEntry(RATION, listOf(Material(leaf), Material(food)))
        val batch = Batch(leaf, food, rations, 1)
        if (entry.maxCount(inv) == 1) {
            queueSet(batch)
            return
        }
        openSkillMulti(
            SkillMultiConfig(
                actionType = SkillingActionType.MAKE_SETS,
                verb = "make",
                titleOverride = "How many sets of $rations would you like to make?",
                entries = listOf(entry),
            )
        ) { selection ->
            queueSet(batch.copy(remaining = selection.amount))
        }
    }

    private fun ProtectedAccess.canMake(): Boolean {
        if (player.cookingLvl < LEVEL || player.woodcuttingLvl < LEVEL) {
            mes("You need level $LEVEL Cooking and Woodcutting to make Forester's rations.")
            return false
        }
        if (
            player.hasMovedThisCycle ||
                player.routeDestination.isNotEmpty() ||
                player.routeRequest != null
        ) {
            mes("You can't make Forester's rations while moving.")
            return false
        }
        return true
    }

    private fun ProtectedAccess.queueSet(batch: Batch) {
        clearWeakQueue(QUEUE)
        // The queue processor counts the current tick when a handler schedules another set.
        weakQueue(QUEUE, player.skillCycles("stat.cooking", SET_TICKS) + 1, batch)
    }

    private fun ProtectedAccess.makeSet(batch: Batch) {
        if (!canMake()) return
        val product =
            SkillingProduct(
                player = player,
                skill = "stat.cooking",
                item = RATION,
                count = batch.rations,
                experience = COOKING_XP * xpMods.get(player, "stat.cooking"),
                source = SkillingProductSource.Crafting("Forester's rations"),
                inputs = listOf(SkillingInput(batch.leaf), SkillingInput(batch.food)),
            )
        when (awardSkillingProduct(product)) {
            SkillingAwardResult.Success -> {
                spam("You make ${product.count} Forester's rations.")
                if (batch.remaining > 1) queueSet(batch.copy(remaining = batch.remaining - 1))
            }
            SkillingAwardResult.InventoryFull -> mes("You don't have room for the rations.")
            SkillingAwardResult.Cancelled -> {
                if (!product.cancelled) mes("You no longer have the ingredients for the rations.")
            }
        }
    }

    private data class Batch(
        val leaf: String,
        val food: String,
        val rations: Int,
        val remaining: Int,
    )

    private companion object {
        const val RATION = "obj.forestry_ration"
        const val QUEUE = "queue.forestry_make_rations"
        const val LEVEL = 35
        const val COOKING_XP = 51.1
        const val SET_TICKS = 3
    }
}

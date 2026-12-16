/*
 * Ported from Lost City's skill_fletching scripts (https://github.com/LostCityRS/Content),
 * Copyright (c) 2023-2026 Lost City, MIT License. See THIRD_PARTY_LICENSES.md.
 */
package org.rsmod.content.skills.fletching

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onPlayerQueueWithArgs
import org.rsmod.api.table.QuestRow
import org.rsmod.api.table.fletching.FletchingRecipesRow
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.skills.SkillMultiConfig
import org.rsmod.content.skills.SkillMultiEntry
import org.rsmod.content.skills.SkillingActionType
import org.rsmod.content.skills.openSkillMulti
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class FletchingScript : PluginScript() {
    override fun ScriptContext.startup() {
        val recipes = FletchingRecipesRow.all().map { it.toRecipe() }
        for (group in groupByClickPair(recipes)) {
            onOpHeldU(group.first, group.second) {
                if (inv[it.firstSlot]?.id != it.first.id || inv[it.secondSlot]?.id != it.second.id) {
                    return@onOpHeldU
                }
                fletch(group.recipes)
            }
        }
        onPlayerQueueWithArgs<FletchingTask>(QUEUE) { processTask(it.args) }
    }

    private suspend fun ProtectedAccess.fletch(recipes: List<FletchingRecipe>) {
        val single = recipes.singleOrNull()
        if (single != null && single.menu == null) {
            if (meetsRequirements(single)) {
                fletchInstantly(single)
            }
            return
        }
        val type = SkillingActionType.fromId(recipes.first().menu ?: SkillingActionType.MAKE.id)
        val config =
            SkillMultiConfig(
                actionType = type,
                verb = if (type == SkillingActionType.STRING) "string" else "make",
                entries = recipes.map { SkillMultiEntry(it.output, it.inputs, it.menuLabel) },
                maxCountProvider = { inventory, entry ->
                    val recipe = recipes.first { it.output == entry.internal }
                    if (recipe.tool != null && recipe.toolOptions.none { inventory.contains(it) }) {
                        0
                    } else {
                        recipe.craftsAvailable { inventory.count(it) }
                    }
                },
                eventsAfterSetup = type == SkillingActionType.DEFAULT,
                eventsEndAtMaxCount = type == SkillingActionType.DEFAULT,
                padLabels = type == SkillingActionType.DEFAULT,
                titleOverride = recipes.firstNotNullOfOrNull { it.menuTitle },
            )
        openSkillMulti(config) { selection ->
            val recipe = recipes.first { it.output == selection.entry.internal }
            if (meetsRequirements(recipe)) {
                startFletching(recipe, selection.amount)
            }
        }
    }

    private fun ProtectedAccess.startFletching(recipe: FletchingRecipe, amount: Int) {
        val capped = minOf(amount, recipe.craftsAvailable { inv.count(it) })
        if (capped <= 0) {
            return
        }
        if (recipe.ticks <= 0) {
            repeat(capped) {
                if (!fletchInstantly(recipe)) {
                    return
                }
            }
            return
        }
        beginCycle(recipe)
        // A click handled before this tick's queues are processed would otherwise run a tick early.
        val compensation = if (player.currentMapClock != player.processedMapClock) 1 else 0
        weakQueue(QUEUE, recipe.firstTicks + compensation, FletchingTask(recipe, capped))
    }

    private fun ProtectedAccess.processTask(task: FletchingTask) {
        if (!fletchOnce(task.recipe)) {
            resetAnim()
            return
        }
        val remaining = task.remaining - 1
        val made = task.made + 1
        if (remaining <= 0) {
            return
        }
        if (!canFletch(task.recipe)) {
            resetAnim()
            return
        }
        beginCycle(task.recipe)
        val delay = task.recipe.repeatTicks(made, hasFletchingKnife())
        weakQueue(QUEUE, delay + QUEUE_HANDLER_COMPENSATION, task.copy(remaining = remaining, made = made))
    }

    private fun ProtectedAccess.hasFletchingKnife(): Boolean =
        inv.contains(FLETCHING_KNIFE) || worn.contains(FLETCHING_KNIFE)

    private fun ProtectedAccess.beginCycle(recipe: FletchingRecipe) {
        anim(recipe.anim)
        recipe.sound?.let { soundSynth(it) }
    }

    private fun ProtectedAccess.fletchInstantly(recipe: FletchingRecipe): Boolean {
        if (!canFletch(recipe)) {
            return false
        }
        beginCycle(recipe)
        return fletchOnce(recipe)
    }

    private fun ProtectedAccess.fletchOnce(recipe: FletchingRecipe): Boolean {
        if (!canFletch(recipe)) {
            return false
        }
        val made = recipe.amountMade({ inv.count(it) }) { min, max -> random.of(min, max) }
        val success =
            player.invTransaction(player.inv) {
                val inventory = select(player.inv)
                for (material in recipe.inputs) {
                    delete(inventory, material.internal.asRSCM(RSCMType.OBJ), recipe.inputCount(material, made))
                }
                add(inventory, recipe.output.asRSCM(RSCMType.OBJ), made)
            }.success
        if (!success) {
            mes("You don't have enough inventory space.", ChatType.Spam)
            return false
        }
        statAdvance(STAT, recipe.fineXpFor(made) / FINE_XP_DIVISOR)
        mes(recipe.message.replace("{count}", made.toString()), ChatType.Spam)
        return true
    }

    private fun ProtectedAccess.canFletch(recipe: FletchingRecipe): Boolean {
        if (stat(STAT) < recipe.level || !hasUnlocked(recipe)) {
            return false
        }
        if (recipe.tool != null && recipe.toolOptions.none { inv.contains(it) }) {
            return false
        }
        return recipe.unitsAvailable { inv.count(it) } > 0
    }

    private suspend fun ProtectedAccess.meetsRequirements(recipe: FletchingRecipe): Boolean {
        if (stat(STAT) < recipe.level) {
            mesbox("You need a Fletching level of ${recipe.level} to make that.")
            return false
        }
        if (!hasSlayerUnlock(recipe)) {
            mesbox("You don't know how to make that. A Slayer master could teach you.")
            return false
        }
        val quest = recipe.quest
        if (quest != null && !hasReachedQuest(recipe)) {
            val name = QuestRow.getRow("dbrow.$quest").displayname
            mesbox("You need to progress further in $name to make that.")
            return false
        }
        return true
    }

    private fun ProtectedAccess.hasUnlocked(recipe: FletchingRecipe): Boolean =
        hasSlayerUnlock(recipe) && hasReachedQuest(recipe)

    private fun ProtectedAccess.hasSlayerUnlock(recipe: FletchingRecipe): Boolean {
        val bit = recipe.slayerUnlock ?: return true
        val varp = if (bit < 32) SLAYER_UNLOCKS else SLAYER_UNLOCKS_EXTRA
        return (vars[varp] and (1 shl (bit % 32))) != 0
    }

    private fun ProtectedAccess.hasReachedQuest(recipe: FletchingRecipe): Boolean {
        val quest = recipe.quest ?: return true
        val progress = recipe.questVar ?: return QuestRequirements.hasCompleted(player, quest)
        return QuestRequirements.hasReached(player, quest, progress, recipe.questStage)
    }

    private companion object {
        const val QUEUE = "queue.fletching_make"
        const val STAT = "stat.fletching"
        const val FINE_XP_DIVISOR = 10.0
        const val SLAYER_UNLOCKS = "varp.slayer_rewards_unlocks"
        const val SLAYER_UNLOCKS_EXTRA = "varp.slayer_rewards_unlocks1"

        const val FLETCHING_KNIFE = "obj.fletching_knife"

        const val QUEUE_HANDLER_COMPENSATION = 1
    }
}

data class FletchingTask(val recipe: FletchingRecipe, val remaining: Int, val made: Int = 0)

internal class ClickGroup(val first: String, val second: String) {
    val recipes = mutableListOf<FletchingRecipe>()
}

internal fun groupByClickPair(recipes: List<FletchingRecipe>): Collection<ClickGroup> {
    val groups = LinkedHashMap<Set<String>, ClickGroup>()
    for (recipe in recipes) {
        for ((first, second) in recipe.clickPairs()) {
            val group = groups.getOrPut(setOf(first, second)) { ClickGroup(first, second) }
            if (recipe !in group.recipes) {
                group.recipes += recipe
            }
        }
    }
    groups.values.forEach { group -> group.recipes.sortBy { it.menuSlot } }
    return groups.values
}

private fun FletchingRecipe.clickPairs(): List<Pair<String, String>> {
    val objs = inputs.map { it.internal }
    val combined = objs.indices.flatMap { i -> (i + 1 until objs.size).map { objs[i] to objs[it] } }
    if (tool == null) return combined
    // The tool goes on the main input (knife on logs, hammer on a stock); with more than one
    // input, using the inputs on each other works too while the tool is held.
    return toolOptions.map { held -> held to objs.first() } + combined
}

private val TOOL_EQUIVALENTS: Map<String, List<String>> =
    mapOf("obj.knife" to listOf("obj.knife", "obj.fletching_knife"))

internal fun toolEquivalents(tool: String): List<String> = TOOL_EQUIVALENTS[tool] ?: listOf(tool)

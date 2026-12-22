package org.rsmod.content.skills.fletching

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.StatType
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onPlayerQueueWithArgs
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.api.table.QuestRow
import org.rsmod.api.table.Tuple2
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.skills.Material
import org.rsmod.content.skills.SkillMultiConfig
import org.rsmod.content.skills.SkillMultiEntry
import org.rsmod.content.skills.SkillingActionType
import org.rsmod.content.skills.openSkillMulti
import org.rsmod.plugin.scripts.ScriptContext

private const val FLETCH_QUEUE = "queue.fletching_produce"
private const val SLAYER_UNLOCKS = "varp.slayer_rewards_unlocks"
private const val SLAYER_UNLOCKS_EXTRA = "varp.slayer_rewards_unlocks1"
private const val UNLOCK_BITS_PER_VARP = 32
private const val SPOOL = "obj.bowstring_spool"

data class FletchingTask(val recipe: FletchingRecipe, val amount: Int, val created: Int)

fun ScriptContext.registerFletchingQueue(xpMods: XpModifiers) {
    onPlayerQueueWithArgs<FletchingTask>(FLETCH_QUEUE) { processFletchTick(it.args, xpMods) }
}

/**
 * Silent requirement check used to build the candidate list for the make-X menu.
 * [meetsRequirements] below shows a message box on failure, which is only appropriate for the
 * single recipe the player actually chose - running it over every candidate here would fire a
 * blocking dialog for each recipe the player doesn't yet qualify for.
 */
private fun ProtectedAccess.hasRequirements(recipe: FletchingRecipe): Boolean =
    hasStatReqs(recipe.statReq) && hasSlayerUnlock(recipe) && hasReachedQuest(recipe)

private fun ProtectedAccess.hasStatReqs(reqs: List<Tuple2<StatType, Int>>): Boolean =
    reqs.all { statBase(it.t0.internalName) >= it.t1 }

private suspend fun ProtectedAccess.meetsRequirements(recipe: FletchingRecipe): Boolean {
    if (!meetsStatReqs(recipe.statReq)) return false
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

private suspend fun ProtectedAccess.meetsStatReqs(reqs: List<Tuple2<StatType, Int>>): Boolean {
    for (req in reqs) {
        val stat = req.t0
        val level = req.t1
        if (statBase(stat.internalName) < level) {
            val name = stat.displayName.ifEmpty { stat.internalName.removePrefix("stat.") }
            mesbox("You need a $name level of $level.")
            return false
        }
    }
    return true
}

private fun ProtectedAccess.hasSlayerUnlock(recipe: FletchingRecipe): Boolean {
    val bit = recipe.slayerUnlock ?: return true
    val varp = if (bit < UNLOCK_BITS_PER_VARP) SLAYER_UNLOCKS else SLAYER_UNLOCKS_EXTRA
    return (vars[varp] and (1 shl (bit % UNLOCK_BITS_PER_VARP))) != 0
}

private fun ProtectedAccess.hasReachedQuest(recipe: FletchingRecipe): Boolean {
    val quest = recipe.quest ?: return true
    val progress = recipe.questVar ?: return QuestRequirements.hasCompleted(player, quest)
    return QuestRequirements.hasReached(player, quest, progress, recipe.questStage)
}

/** "You need a hammer to make that." The tool is named by its cache display name. */
private fun missingToolMessage(tool: String): String =
    "You need a ${Material(tool).obj.name.lowercase()} to make that."

/** Some gem tip rows also carry a crafting requirement, so the fletching one is picked by name. */
private fun FletchingRecipe.fletchingLevel(): Int =
    statReq.firstOrNull { it.t0.internalName == "stat.fletching" }?.t1 ?: 0

/** Spool strings are only usable while the spool itself is carried. */
private fun ProtectedAccess.spoolSupply(): Int =
    if (inv.count(SPOOL) > 0) player.spoolStrings else 0

private fun ProtectedAccess.hasFletchingKnife(): Boolean =
    inv.contains(FletchingDefinitions.FLETCHING_KNIFE) ||
        worn.contains(FletchingDefinitions.FLETCHING_KNIFE)

suspend fun ProtectedAccess.startFletching(
    recipe: FletchingRecipe,
    amount: Int,
    xpMods: XpModifiers,
) {
    if (!meetsRequirements(recipe)) return
    val tool = recipe.tool
    if (tool != null && !recipe.hasTool(inv)) {
        mes(missingToolMessage(tool))
        return
    }
    if (!recipe.hasMaterials(inv, spoolSupply())) {
        mes("You don't have the materials needed to make that.")
        return
    }
    val capped = minOf(amount, recipe.craftsAvailable(inv, spoolSupply()))
    if (capped <= 0) return

    if (recipe.ticks <= 0) {
        repeat(capped) {
            beginCycle(recipe, looping = false)
            if (!fletchOnce(recipe, xpMods)) return
        }
        return
    }

    beginCycle(recipe, looping = capped > 1)
    weakQueue(FLETCH_QUEUE, recipe.firstTicks.coerceAtLeast(1), FletchingTask(recipe, capped, 0))
}

/**
 * Opens the standard make-X menu for whichever recipes the player can currently make, and starts
 * the chosen one. Every fletching flow funnels through here; a recipe with no `menu` column crafts
 * straight away instead, which is how darts, bolts and the one-off assemblies behave in game.
 */
suspend fun ProtectedAccess.openFletchMenu(
    recipes: List<FletchingRecipe>,
    xpMods: XpModifiers,
    preferredFeather: String? = null,
) {
    // Sorted by menu slot, then by level, because a trigger can now gather recipes from more than
    // one place in the table - a knife on teak logs reaches both the teak stock and the hunter's
    // spear - and the make-X menu should still read in the order the client expects.
    val held = recipes.map { it.withHeldFeather(inv, preferredFeather) }
    val affordable =
        held
            .filter { hasRequirements(it) && it.craftsAvailable(inv, spoolSupply()) > 0 }
            .sortedWith(compareBy({ it.menuSlot }, { it.fletchingLevel() }))
    val candidates = affordable.filter { it.hasTool(inv) }
    if (candidates.isEmpty()) {
        // Nothing can be offered, but the player still clicked two things that go together. Run
        // the one they have the materials for through the single-recipe path so the level, slayer
        // and quest checks get to say why, rather than the click doing nothing at all.
        val blocked =
            held.filter { it.craftsAvailable(inv, spoolSupply()) > 0 }
                .minByOrNull { it.fletchingLevel() }
        if (blocked != null) {
            startFletching(blocked, 1, xpMods)
            return
        }
        held.firstNotNullOfOrNull { it.tool }?.let { mes(missingToolMessage(it)) }
        return
    }

    val single = candidates.singleOrNull()
    if (single != null && single.menu == null) {
        startFletching(single, 1, xpMods)
        return
    }

    // Two recipes can share an output name (e.g. multiple routes to obj.arrow_shaft), so the
    // entry itself - internal name plus materials - is the disambiguating key back to the recipe
    // that produced it, not the output name alone.
    val entries =
        candidates.map { SkillMultiEntry(it.output.internalName, it.inputs, it.menuLabel) }
    val recipeByEntry = entries.zip(candidates).toMap()
    val actionType = SkillingActionType.fromId(candidates.first().menu ?: 0)

    openSkillMulti(
        SkillMultiConfig(
            actionType = actionType,
            verb = if (actionType == SkillingActionType.STRING) "string" else "make",
            entries = entries,
            maxCountProvider = { inventory, entry ->
                recipeByEntry[entry]?.craftsAvailable(inventory, spoolSupply()) ?: 0
            },
            titleOverride = candidates.firstNotNullOfOrNull { it.menuTitle },
            eventsEndAtMaxCount = actionType == SkillingActionType.DEFAULT,
            eventsAfterSetup = actionType == SkillingActionType.DEFAULT,
            padLabels = actionType == SkillingActionType.DEFAULT,
        )
    ) { selection ->
        val recipe = recipeByEntry[selection.entry] ?: return@openSkillMulti
        startFletching(recipe, selection.amount, xpMods)
    }
}

/**
 * The shared animation loops, so it suits a run of actions and a lone one takes the one-shot
 * variant. Its tick gate covers the rows that animate nothing; a row with an animation of its own
 * is exempt, the dart rows being 0-tick yet animated.
 */
private fun ProtectedAccess.beginCycle(recipe: FletchingRecipe, looping: Boolean) {
    val specific = FletchingAnims.forOutput(recipe.output)
    if (specific != null) {
        anim(specific)
    } else if (recipe.ticks > 0) {
        anim(if (looping) FletchingAnims.GENERIC else FletchingAnims.GENERIC_SINGLE)
    }
    recipe.sound?.let { soundSynth(it) }
}

private fun loopingAnim(recipe: FletchingRecipe, amount: Int): Boolean =
    FletchingAnims.forOutput(recipe.output) == null && recipe.ticks > 0 && amount > 1

private fun ProtectedAccess.fletchOnce(recipe: FletchingRecipe, xpMods: XpModifiers): Boolean {
    val spool = spoolSupply()
    if (!recipe.hasMaterials(inv, spool)) return false
    val made = recipe.amountMade(inv, spool) { min, max -> random.of(min, max) }
    if (made <= 0) return false

    // Strings the spool covers never enter the inventory, so they are taken off the varbit once
    // the transaction has gone through rather than deleted alongside the held materials.
    var fromSpool = 0
    val transaction =
        player.invTransaction(inv) {
            val inventory = select(inv)
            for (material in recipe.inputs) {
                val needed = recipe.inputCount(material, made)
                var taking = needed
                if (material.obj.internalName == BOW_STRING) {
                    val held = minOf(needed, inv.count(BOW_STRING))
                    fromSpool = needed - held
                    taking = held
                }
                if (taking > 0) {
                    delete(inventory, material.obj.internalName.asRSCM(RSCMType.OBJ), taking)
                }
            }
            add(inventory, recipe.output.internalName.asRSCM(RSCMType.OBJ), made)
        }
    if (!transaction.success) {
        mes("You don't have enough inventory space to make that.")
        return false
    }
    if (fromSpool > 0) {
        player.spoolStrings -= fromSpool
    }

    statAdvance("stat.fletching", recipe.xpFor(made) * xpMods.get(player, "stat.fletching"))
    if (recipe.message.isNotEmpty()) {
        mes(recipe.message.replace("{count}", made.toString()), ChatType.Spam)
    }
    publish(PlayerActivityEvent(player, "fletched:${recipe.output.internalName}", made))
    return true
}

private fun ProtectedAccess.processFletchTick(task: FletchingTask, xpMods: XpModifiers) {
    val recipe = task.recipe
    val looping = loopingAnim(recipe, task.amount)

    if (!hasRequirements(recipe) || !recipe.hasTool(inv) || !fletchOnce(recipe, xpMods)) {
        resetAnim()
        return
    }

    val created = task.created + 1
    if (created >= task.amount || !recipe.hasMaterials(inv, spoolSupply())) {
        // Only the looping animation needs stopping; a one-shot would be cut short instead.
        if (looping) resetAnim()
        return
    }

    beginCycle(recipe, looping)
    // A queue submitted while the queue list is being processed is decremented on that same
    // cycle, so a re-queue arrives a cycle sooner than the opening one in startFletching.
    weakQueue(
        FLETCH_QUEUE,
        recipe.repeatTicks(created, hasFletchingKnife()) + 1,
        FletchingTask(recipe, task.amount, created),
    )
}

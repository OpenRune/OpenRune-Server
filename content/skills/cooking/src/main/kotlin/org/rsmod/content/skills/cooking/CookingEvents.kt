package org.rsmod.content.skills.cooking

import jakarta.inject.Inject
import org.rsmod.api.player.events.skilling.SkillingInput
import org.rsmod.api.player.events.skilling.SkillingProduct
import org.rsmod.api.player.events.skilling.SkillingProductSource
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.skilling.SkillingAwardResult
import org.rsmod.api.player.skilling.awardSkillingProduct
import org.rsmod.api.player.stat.cookingLvl
import org.rsmod.api.player.stat.skillCycles
import org.rsmod.api.script.onOpContentLoc1
import org.rsmod.api.script.onOpContentMixedLocU
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLocCategoryU
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onPlayerQueueWithArgs
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.api.table.cooking.CookingFoodsRow
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.skills.Material
import org.rsmod.content.skills.SkillMultiConfig
import org.rsmod.content.skills.SkillMultiEntry
import org.rsmod.content.skills.SkillingActionType
import org.rsmod.content.skills.openSkillMulti
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import skillSuccess

class CookingEvents @Inject constructor(
    private val xpMods: XpModifiers,
) : PluginScript() {

    private val foods = CookingFoodsRow.all()

    enum class RangeType(val burnReduction: Int) {
        STANDARD(0),
        LUMBRIDGE(5),
        HOSIDIUS(5),
    }

    private val rangeTypeByContent = mapOf(
        "content.cooking_range_standard" to RangeType.STANDARD,
        "content.cooking_range_lumbridge" to RangeType.LUMBRIDGE,
        "content.cooking_range_hosidius" to RangeType.HOSIDIUS
    )

    private sealed class CookingSurface {
        data class Fire(val locInternal: String) : CookingSurface()

        data class Range(val rangeType: RangeType, val locInternal: String) : CookingSurface()
    }

    override fun ScriptContext.startup() {
        foods.forEach { food ->
            onOpLocCategoryU("category.cooking_fire", food.raw.internalName) {
                cookUsedFood(food, CookingSurface.Fire(it.type.internalName))
            }
        }
        rangeTypeByContent.forEach { (content, rangeType) ->
            foods.forEach { food ->
                onOpContentMixedLocU(content, food.raw.internalName) {
                    val surface = CookingSurface.Range(rangeType, it.type.internalName)
                    if (canUseRange(surface)) cookUsedFood(food, surface)
                }
            }
        }

        onOpLoc1("loc.fire_cook") {
            openCookingMenu(CookingSurface.Fire(it.type.internalName))
        }
        rangeTypeByContent.forEach { (content, rangeType) ->
            onOpContentLoc1(content) {
                val surface = CookingSurface.Range(rangeType, it.type.internalName)
                if (canUseRange(surface)) openCookingMenu(surface)
            }
        }

        onOpLoc1("loc.sailing_facility_range") {
            openCookingMenu(CookingSurface.Range(RangeType.STANDARD, it.type.internalName))
        }
        foods.forEach { food ->
            onOpLocU("loc.sailing_facility_range", food.raw.internalName) {
                cookUsedFood(food, CookingSurface.Range(RangeType.STANDARD, it.type.internalName))
            }
        }

        onPlayerQueueWithArgs<CookTask>("queue.cooking_cook") { processCookTick(it.args) }
    }

    private suspend fun ProtectedAccess.canUseRange(surface: CookingSurface.Range): Boolean {
        return surface.rangeType != RangeType.LUMBRIDGE || canUseLumbridgeRange()
    }

    private fun ProtectedAccess.burnReduction(surface: CookingSurface, food: CookingFoodsRow): Int {
        var reduction =
            when (surface) {
                is CookingSurface.Range -> surface.rangeType.burnReduction
                is CookingSurface.Fire -> 0
            }

        if (food.supportsGauntlet == true && "obj.gauntlets_of_cooking" in player.worn) {
            reduction += 6
        }

        return reduction
    }

    private fun ProtectedAccess.isBurned(food: CookingFoodsRow, surface: CookingSurface): Boolean {
        if (hasCookingCape()) return false

        val isRange = surface is CookingSurface.Range
        val baseStop = if (isRange) food.stopBurnRange else food.stopBurnFire
        val stopBurn = baseStop - burnReduction(surface, food)

        if (player.cookingLvl >= stopBurn) return false
        val (low, high) = food.low to food.high
        return !player.skillSuccess(
            "stat.cooking",
            low,
            high,
            player.cookingLvl,
            food.input.internalName,
        )
    }

    private fun cookAnim(surface: CookingSurface) =
        when (surface) {
            is CookingSurface.Range -> "seq.human_cooking"
            is CookingSurface.Fire -> "seq.human_firecooking"
        }

    private suspend fun ProtectedAccess.cookUsedFood(food: CookingFoodsRow, surface: CookingSurface) {
        if (player.cookingLvl < food.level) {
            mes("You need a Cooking level of ${food.level} to cook ${food.raw.name}.")
            return
        }
        openCookingMenu(surface, listOf(food))
    }

    private suspend fun ProtectedAccess.openCookingMenu(
        surface: CookingSurface,
        cookable: List<CookingFoodsRow> = foods.filter {
            inv.contains(it.raw.internalName) && player.cookingLvl >= it.level
        },
    ) {
        if (cookable.isEmpty()) {
            if (surface is CookingSurface.Range) {
                mesbox("You haven't got anything to cook.")
            } else {
                mes("You have nothing to cook on this fire.")
            }
            return
        }

        if (cookable.size == 1 && inv.count(cookable.first().raw.internalName) == 1) {
            cookInstant(cookable.first(), surface)
            return
        }

        if (cookable.size == 1) {
            val food = cookable.first()
            openSkillMulti(SkillMultiConfig(
                actionType = SkillingActionType.COOK,
                verb = "cook",
                entries = listOf(SkillMultiEntry(food.raw.internalName)),
                padLabels = true,
                eventsEndAtMaxCount = true,
                quantityVarp = COOK_QUANTITY_VARP,
            )) { selection ->
                cookFood(food, surface, selection.amount)
            }
            return
        }

        openSkillMulti(SkillMultiConfig(
            actionType = SkillingActionType.COOK,
            verb = "cook",
            entries = cookable.map { food ->
                SkillMultiEntry(food.cooked.internalName, listOf(
                    Material(food.raw.internalName),
                ))
            },
            padLabels = true,
            eventsEndAtMaxCount = true,
            quantityVarp = COOK_QUANTITY_VARP,
        )) { selection ->
            val food = cookable.firstOrNull {
                it.cooked.internalName == selection.entry.internal
            } ?: return@openSkillMulti
            cookFood(food, surface, selection.amount)
        }
    }

    private fun ProtectedAccess.cookInstant(food: CookingFoodsRow, surface: CookingSurface) {
        anim(cookAnim(surface))
        applyCook(food, surface)
    }

    private fun ProtectedAccess.cookFood(food: CookingFoodsRow, surface: CookingSurface, amount: Int) {
        if (player.cookingLvl < food.level) {
            mes("You need a Cooking level of ${food.level} to cook ${food.raw.name}.")
            return
        }
        anim(cookAnim(surface))
        weakQueue("queue.cooking_cook", 1, CookTask(food, surface, amount, 0))
    }

    private fun ProtectedAccess.processCookTick(task: CookTask) {
        val food = task.food

        if (!inv.contains(food.raw.internalName)) return

        if (player.cookingLvl < food.level) {
            mes("You need a Cooking level of ${food.level} to cook ${food.raw.name}.")
            return
        }

        applyCook(food, task.surface)

        val cooked = task.cooked + 1
        if (cooked < task.amount && inv.contains(food.raw.internalName)) {
            anim(cookAnim(task.surface))
            val cycle = player.skillCycles("stat.cooking", food.cookTicks ?: DEFAULT_COOK_TICKS)
            // Keep the first short interval; later queues compensate for the same-pass decrement.
            val delay = maxOf(cycle + if (cooked == 1) 0 else 1, MIN_REQUEUE_TICKS)
            weakQueue("queue.cooking_cook", delay, CookTask(food, task.surface, task.amount, cooked))
        }
    }

    private fun ProtectedAccess.applyCook(food: CookingFoodsRow, surface: CookingSurface) {
        val burned = isBurned(food, surface)

        val product =
            SkillingProduct(
                player = player,
                skill = "stat.cooking",
                item = if (burned) food.burnt.internalName else food.cooked.internalName,
                experience = if (burned) 0.0 else food.xp * xpMods.get(player, "stat.cooking"),
                grantsExperience = !burned,
                source = SkillingProductSource.Cooking(food, burned),
                inputs = listOf(SkillingInput(food.raw.internalName)),
            )
        if (awardSkillingProduct(product) != SkillingAwardResult.Success) {
            return
        }
        if (burned) {
            spam("You accidentally burn the ${food.cooked.name.lowercase()}.")
        } else {
            val article = food.successArticle ?: "the"
            spam("You successfully cook $article ${food.cooked.name.lowercase()}.")
        }
    }

    private data class CookTask(
        val food: CookingFoodsRow,
        val surface: CookingSurface,
        val amount: Int,
        val cooked: Int,
    )

    private companion object {
        const val DEFAULT_COOK_TICKS = 4

        // A queue added mid-processing is decremented on the same tick, so delay 1 re-fires instantly.
        const val MIN_REQUEUE_TICKS = 2

        const val COOK_QUANTITY_VARP = "varp.cooking_skillmulti_quantity"
    }
}

internal suspend fun ProtectedAccess.canUseLumbridgeRange(): Boolean {
    if (QuestRequirements.hasCompleted(player, "quest_cooksassistant")) return true
    startDialogue { chatNpcSpecific("Cook", "npc.cook", angry, "Hey, who said you could use that?") }
    return false
}

internal fun ProtectedAccess.hasCookingCape(): Boolean {
    return "obj.skillcape_cooking" in player.worn ||
        "obj.skillcape_cooking_trimmed" in player.worn
}

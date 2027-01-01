package org.rsmod.content.skills.cooking

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.player.events.skilling.SkillingInput
import org.rsmod.api.player.events.skilling.SkillingProduct
import org.rsmod.api.player.events.skilling.SkillingProductSource
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.skilling.SkillingAwardResult
import org.rsmod.api.player.skilling.awardSkillingProduct
import org.rsmod.api.player.stat.cookingLvl
import org.rsmod.api.player.stat.skillCycles
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.script.onOpContentLoc1
import org.rsmod.api.script.onOpContentLocU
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
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.isType
import org.rsmod.game.type.getInvObj
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import skillSuccess

private val Player.kourendElite by boolVarBit("varbit.kourend_diary_elite_complete")

class CookingEvents @Inject constructor(
    private val xpMods: XpModifiers,
) : PluginScript() {

    // Live lists sinew ahead of the meat it is dried from.
    private val foods = CookingFoodsRow.all().sortedBy { it.outputGameval != SINEW }
    private val foodsByRaw = foods.groupBy { it.raw.internalName }

    private val rangeTypeByContent = mapOf(
        "content.cooking_range_standard" to RangeType.STANDARD,
        "content.cooking_range_lumbridge" to RangeType.LUMBRIDGE,
        "content.cooking_range_hosidius" to RangeType.HOSIDIUS
    )

    override fun ScriptContext.startup() {
        for ((raw, options) in foodsByRaw) {
            if (options.any { it.canCookOn(CookingSurface.Fire) }) {
                onOpLocCategoryU("category.cooking_fire", raw) {
                    cookUsedFood(options, CookingSurface.Fire)
                }
                onOpLocU(TEMPOROSS_FIRE, raw) { cookUsedFood(options, CookingSurface.Fire) }
            }
        }
        for ((cooked, burnt) in BURNABLE_MEAT) {
            onOpLocCategoryU("category.cooking_fire", cooked) {
                burnCookedMeat(it.invSlot, cooked, burnt, CookingSurface.Fire)
            }
        }
        onOpLoc1("loc.fire_cook") { openCookingMenu(CookingSurface.Fire) }
        onOpLoc1(TEMPOROSS_FIRE) { openCookingMenu(CookingSurface.Fire) }

        for ((content, rangeType) in rangeTypeByContent) {
            val surface = CookingSurface.Range(rangeType)
            for ((raw, options) in foodsByRaw) {
                onOpContentMixedLocU(content, raw) {
                    if (canUseRange(surface)) cookUsedFood(options, surface)
                }
            }
            for ((cooked, burnt) in BURNABLE_MEAT) {
                onOpContentMixedLocU(content, cooked) {
                    if (canUseRange(surface)) burnCookedMeat(it.invSlot, cooked, burnt, surface)
                }
            }
            onOpContentLocU(content) { mesbox("You can't cook that.") }
            onOpContentLoc1(content) { if (canUseRange(surface)) openCookingMenu(surface) }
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
        return surface.type != RangeType.LUMBRIDGE || canUseLumbridgeRange()
    }

    private fun ProtectedAccess.isBurned(food: CookingFoodsRow, surface: CookingSurface): Boolean {
        if (hasCookingCape()) return false
        val (low, high) =
            food.cookingChance(
                surface,
                gauntlets = "obj.gauntlets_of_cooking" in player.worn,
                kourendElite = player.kourendElite,
            )
        return !player.skillSuccess(
            "stat.cooking",
            low,
            high,
            player.cookingLvl,
            food.raw.internalName,
        )
    }

    private fun cookAnim(surface: CookingSurface) =
        when (surface) {
            is CookingSurface.Range -> "seq.human_cooking"
            is CookingSurface.Fire -> "seq.human_firecooking"
        }

    private suspend fun ProtectedAccess.cookUsedFood(
        options: List<CookingFoodsRow>,
        surface: CookingSurface,
    ) {
        val food = options.first()
        if (player.cookingLvl < food.level) {
            mes("You need a Cooking level of ${food.level} to cook ${food.raw.name}.")
            return
        }
        openCookingMenu(surface, options.filter { it.canCookOn(surface) })
    }

    private fun ProtectedAccess.burnCookedMeat(
        slot: Int,
        cooked: String,
        burnt: String,
        surface: CookingSurface,
    ) {
        val meat = inv[slot]?.takeIf { it.isType(cooked) } ?: return
        val replacement = checkNotNull(ServerCacheManager.getItem(burnt))
        if (!invReplaceSlot(inv, slot, 1, replacement).success) return
        anim(cookAnim(surface))
        soundSynth("synth.fry")
        spam("You deliberately burn the nicely ${getInvObj(meat).name.lowercase()}.")
    }

    private suspend fun ProtectedAccess.openCookingMenu(
        surface: CookingSurface,
        cookable: List<CookingFoodsRow> = foods.filter {
            it.canCookOn(surface) &&
                inv.contains(it.raw.internalName) &&
                player.cookingLvl >= it.level
        },
    ) {
        if (cookable.isEmpty()) {
            mesbox("You haven't got anything to cook.")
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

        val options = cookable.associateBy { food ->
            SkillMultiEntry(food.cooked.internalName, listOf(Material(food.raw.internalName)))
        }
        openSkillMulti(SkillMultiConfig(
            actionType = SkillingActionType.COOK,
            verb = "cook",
            entries = options.keys.take(MAX_MENU_FOODS),
            padLabels = true,
            eventsEndAtMaxCount = true,
            quantityVarp = COOK_QUANTITY_VARP,
        )) { selection ->
            cookFood(options.getValue(selection.entry), surface, selection.amount)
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
                count = if (burned) 1 else food.outputAmount,
                experience = if (burned) 0.0 else food.experience * xpMods.get(player, "stat.cooking"),
                grantsExperience = !burned && food.xp > 0,
                source = SkillingProductSource.Cooking(food, burned),
                inputs = listOf(SkillingInput(food.raw.internalName)),
            )
        if (awardSkillingProduct(product) != SkillingAwardResult.Success) {
            return
        }
        soundSynth("synth.fry")
        val name = food.cooked.name.lowercase().removePrefix("cooked ")
        when {
            burned -> spam(food.burnMessage ?: "You accidentally burn the $name.")
            // UNVERIFIED: live's line for drying sinew, so none is shown.
            food.outputGameval == SINEW -> Unit
            else -> spam(food.successMessage ?: "You successfully cook the $name.")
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
        const val MAX_MENU_FOODS = 18
        const val SINEW = "obj.xbows_sinew"
        const val TEMPOROSS_FIRE = "loc.tempoross_lobby_fire"

        val BURNABLE_MEAT =
            mapOf(
                "obj.cooked_meat" to "obj.burnt_meat",
                "obj.cooked_chicken" to "obj.burnt_chicken",
            )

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

package org.rsmod.content.skills.cooking

import jakarta.inject.Inject
import kotlin.math.abs
import org.rsmod.api.player.events.skilling.SkillingInput
import org.rsmod.api.player.events.skilling.SkillingProduct
import org.rsmod.api.player.events.skilling.SkillingProductSource
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.skilling.SkillingAwardResult
import org.rsmod.api.player.skilling.awardSkillingProduct
import org.rsmod.api.player.stat.cookingLvl
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.api.table.cooking.CookingAlesRow
import org.rsmod.content.skills.Material
import org.rsmod.content.skills.SkillMultiConfig
import org.rsmod.content.skills.SkillMultiEntry
import org.rsmod.content.skills.openSkillMulti
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class BrewingEvents @Inject constructor(
    private val clock: MapClock,
    private val random: GameRandom,
) : PluginScript() {

    private val ales = CookingAlesRow.all()

    // Persist boot-independent deadlines; Int wraparound is fine because only differences are used.
    private val epochTickOffset = (System.currentTimeMillis() / GAME_TICK_MILLIS).toInt() - clock.cycle

    private data class Brewery(
        val vatVarbit: String,
        val barrelVarbit: String,
        val stuffVarbit: String,
        val pintsDrawn: String,
        val pendingBatch: String,
        val readyTick: String,
    )

    private val breweries = listOf(
        Brewery(
            "varbit.brewing_vat_varbit_1",
            "varbit.brewing_barrel_varbit_1",
            "varbit.brew_hyper_yeast_brewery_1",
            "varp.brewing_pints_drawn_1",
            "varp.brewing_pending_batch_1",
            "varp.brewing_ready_tick_1",
        ),
        Brewery(
            "varbit.brewing_vat_varbit_2",
            "varbit.brewing_barrel_varbit_2",
            "varbit.brew_hyper_yeast_brewery_2",
            "varp.brewing_pints_drawn_2",
            "varp.brewing_pending_batch_2",
            "varp.brewing_ready_tick_2",
        ),
        Brewery(
            "varbit.brewing_vat_varbit_3",
            "varbit.brewing_barrel_varbit_3",
            "varbit.brew_hyper_yeast_brewery_3",
            "varp.brewing_pints_drawn_3",
            "varp.brewing_pending_batch_3",
            "varp.brewing_ready_tick_3",
        ),
        Brewery(
            "varbit.brewing_vat_varbit_4",
            "varbit.brewing_barrel_varbit_4",
            "varbit.brew_hyper_yeast_brewery_4",
            "varp.brewing_pints_drawn_4",
            "varp.brewing_pending_batch_4",
            "varp.brewing_ready_tick_4",
        ),
    )

    private val vatChildLocs = buildList {
        addAll(listOf("loc.vat_empty", "loc.vat_water", "loc.vat_bad_ale", "loc.vat_bad_cider", "loc.vat_barley"))
        val aleNames = listOf(
            "dwarven_stout", "asgarnian_ale", "greenmans_ale", "wizards_mind_bomb",
            "dragon_bitter", "moonlight_mead", "axemans_folly", "chefs_delight",
            "slayers_respite", "cider",
        )
        aleNames.forEach { ale ->
            add("loc.vat_${ale}_hops")
            add("loc.vat_${ale}_brewing_1")
            add("loc.vat_${ale}_brewing_2")
            add("loc.vat_${ale}_normal")
            add("loc.vat_${ale}_mature")
        }
    }

    private val barrelChildLocs = buildList {
        add("loc.barrel_empty")
        add("loc.barrel_unfinished_ale")
        add("loc.barrel_bad_ale")
        add("loc.barrel_bad_cider")
        val aleNames = listOf(
            "dwarven_stout", "asgarnian_ale", "greenmans_ale", "wizards_mind_bomb",
            "dragon_bitter", "moonlight_mead", "axemans_folly", "chefs_delight",
            "slayers_respite", "cider",
        )
        aleNames.forEach { ale ->
            add("loc.barrel_$ale")
            add("loc.barrel_${ale}_mature")
        }
    }

    private val valveLocs = listOf(
        "loc.vat_valve_1",
        "loc.vat_valve_2",
        "loc.vat_valve_3",
    )

    private val valveBaseToBrewery = mapOf(23936 to 0, 23937 to 1, 55339 to 2)
    private val vatBaseToBrewery = mapOf(11670 to 0, 24956 to 1, 55338 to 2)
    private val barrelBaseToBrewery = mapOf(24957 to 0, 20795 to 1, 55340 to 2)

    private fun getBreweryFromVat(baseLocId: Int) = breweries[vatBaseToBrewery[baseLocId] ?: 0]
    private fun getBreweryFromBarrel(baseLocId: Int) = breweries[barrelBaseToBrewery[baseLocId] ?: 0]

    override fun ScriptContext.startup() {
        vatChildLocs.forEach { vat ->
            onOpLoc1(vat) { handleVatClick(it.loc.id) }
            onOpLocU(vat) { handleVatItemUse(it.loc.id, it.objType.internalName, it.invSlot) }
        }

        valveLocs.forEach { valve ->
            onOpLoc1(valve) { turnValve(it.loc.id) }
        }

        barrelChildLocs.forEach { barrel ->
            onOpLoc1(barrel) { collectBeer(it.loc.id, BEER_GLASS) }
            onOpLocU(barrel, BEER_GLASS) { collectBeer(it.loc.id, BEER_GLASS) }
            onOpLocU(barrel, CALQUAT_KEG) { collectBeer(it.loc.id, CALQUAT_KEG) }
        }

        onPlayerLogin { processBatches(player) }
        onPlayerSoftTimer(FERMENT_TIMER) { processBatches(player) }
    }

    private suspend fun ProtectedAccess.handleVatItemUse(baseLocId: Int, obj: String, slot: Int) {
        when (obj) {
            "obj.bucket_water" -> addWater(baseLocId)
            "obj.barley_malt" -> addMalt(baseLocId)
            THE_STUFF -> addTheStuff(baseLocId, slot)
            "obj.ale_yeast" -> addYeast(baseLocId)
            else -> {
                if (ales.any { it.ingredient.internalName == obj }) {
                    addHopsForIngredient(obj, baseLocId)
                } else {
                    mes("Nothing interesting happens.")
                }
            }
        }
    }

    private suspend fun ProtectedAccess.handleVatClick(baseLocId: Int) {
        val brewery = getBreweryFromVat(baseLocId)
        val state = vars[brewery.vatVarbit]

        when {
            state == 0 -> {
                if (inv.count("obj.bucket_water") >= 2) addWater(baseLocId)
                else mes("The vat is empty. You need 2 buckets of water to start.")
            }
            state == 1 -> {
                if (inv.count("obj.barley_malt") >= 2) addMalt(baseLocId)
                else mes("The vat has water. You need 2 barley malt.")
            }
            state == 2 -> {
                val recipe = findRecipeInInventory()
                if (recipe != null) addHops(recipe, baseLocId)
                else mes("The vat has water and malt. Add your hops or ingredient.")
            }
            ales.any { it.vatOffset == state } -> {
                if (inv.contains("obj.ale_yeast")) addYeast(baseLocId)
                else mes("The vat has the ingredients. Add ale yeast to begin brewing.")
            }
            ales.any { it.vatOffset + 1 == state } -> {
                mes("The vat is ready. Turn the valve to transfer to the barrel.")
            }
            else -> mes("The vat is in use.")
        }
    }

    private suspend fun ProtectedAccess.findRecipeInInventory(): CookingAlesRow? {
        val available = ales.filter {
            inv.count(it.ingredient.internalName) >= it.ingredientCount && player.cookingLvl >= it.level
        }
        if (available.isEmpty()) return null
        if (available.size == 1) return available.first()

        var chosen: CookingAlesRow? = null
        openSkillMulti(SkillMultiConfig(
            verb = "brew",
            entries = available.map { SkillMultiEntry(it.result.internalName, listOf(Material(it.ingredient.internalName, it.ingredientCount))) },
        )) { selection ->
            chosen = available.firstOrNull { it.result.internalName == selection.entry.internal }
        }
        return chosen
    }

    private suspend fun ProtectedAccess.addHopsForIngredient(ingredient: String, baseLocId: Int) {
        val brewery = getBreweryFromVat(baseLocId)
        val vatState = vars[brewery.vatVarbit]
        // Cider skips water and malt: the apple mush goes straight into an empty vat.
        if (ingredient == "obj.apple_mush") {
            if (vatState != 0) {
                mes("The vat already has something in it.")
                return
            }
        } else if (vatState != 2) {
            mes("The vat isn't ready for ingredients yet.")
            return
        }
        val matching = ales.filter { it.ingredient.internalName == ingredient && player.cookingLvl >= it.level }
        if (matching.isEmpty()) {
            mes("You don't have the Cooking level to brew anything with that.")
            return
        }
        val recipe = if (matching.size == 1) {
            matching.first()
        } else {
            var chosen: CookingAlesRow? = null
            openSkillMulti(SkillMultiConfig(
                verb = "brew",
                entries = matching.map { SkillMultiEntry(it.result.internalName, listOf(Material(it.ingredient.internalName, it.ingredientCount))) },
            )) { selection ->
                chosen = matching.firstOrNull { it.result.internalName == selection.entry.internal }
            }
            chosen ?: return
        }
        if (inv.count(recipe.ingredient.internalName) < recipe.ingredientCount) {
            mes("You need ${recipe.ingredientCount} of that ingredient.")
            return
        }
        addHops(recipe, baseLocId)
    }

    private suspend fun ProtectedAccess.addWater(baseLocId: Int) {
        arriveDelay()
        val brewery = getBreweryFromVat(baseLocId)
        if (vars[brewery.vatVarbit] != 0) {
            mes("The vat already has something in it.")
            return
        }
        if (inv.count("obj.bucket_water") < 2) {
            mes("You need 2 buckets of water.")
            return
        }
        anim("seq.brewing_pour_water")
        soundSynth("synth.fill_vat")
        delay(1)
        if (invDel(inv, "obj.bucket_water", 2).failure) {
            return
        }
        invAdd(inv, "obj.bucket_empty", 2)
        vars[brewery.vatVarbit] = 1
        objbox("obj.bucket_water", 400, "You add some water to the vat.")
    }

    private suspend fun ProtectedAccess.addMalt(baseLocId: Int) {
        arriveDelay()
        val brewery = getBreweryFromVat(baseLocId)
        if (vars[brewery.vatVarbit] != 1) {
            mes("You need to add water first.")
            return
        }
        if (inv.count("obj.barley_malt") < 2) {
            mes("You need 2 barley malt.")
            return
        }
        anim("seq.brewing_add_ingredient")
        spotanim("spotanim.farming_ingredients_sprinkle_spot", height = 92)
        soundSynth("synth.farming_sprinkle")
        delay(1)
        if (invDel(inv, "obj.barley_malt", 2).failure) {
            return
        }
        vars[brewery.vatVarbit] = 2
        objbox("obj.barley_malt", 400, "You add some barley malt to the vat.")
    }

    private fun ProtectedAccess.addHops(recipe: CookingAlesRow, baseLocId: Int) {
        val brewery = getBreweryFromVat(baseLocId)
        invDel(inv, recipe.ingredient.internalName, recipe.ingredientCount)
        vars[brewery.vatVarbit] = recipe.vatOffset
        mes("You add the ingredient to the vat.")
    }

    private fun ProtectedAccess.addTheStuff(baseLocId: Int, slot: Int) {
        val brewery = vatBaseToBrewery[baseLocId]?.let { breweries[it] }
        if (brewery == null || vars[brewery.vatVarbit] != 2) {
            // UNVERIFIED: message for refusing The stuff after the ale ingredient (wiki description).
            mes("There's nothing to add this to.")
            return
        }
        if (vars[brewery.stuffVarbit] != 0) {
            // UNVERIFIED: duplicate dose refusal message (wiki description).
            mes("You've already added The stuff to this vat.")
            return
        }
        if (!invDel(inv, THE_STUFF, slot = slot).success) {
            return
        }
        vars[brewery.stuffVarbit] = 1
        // UNVERIFIED: exact dose success message (existing server text).
        mes("You add the secret ingredient to the vat.")
    }

    private fun ProtectedAccess.addYeast(baseLocId: Int) {
        val brewery = getBreweryFromVat(baseLocId)
        val state = vars[brewery.vatVarbit]
        val recipe = ales.firstOrNull { it.vatOffset == state }
        if (recipe == null) {
            mes("The vat isn't ready for yeast. Add your ingredient first.")
            return
        }
        invDel(inv, "obj.ale_yeast", 1)
        vars[brewery.vatVarbit] = recipe.vatOffset + 1
        mes("You add the ale yeast. Now turn the valve to transfer to the barrel.")
    }

    private fun ProtectedAccess.turnValve(baseLocId: Int) {
        val brewery = breweries[valveBaseToBrewery[baseLocId] ?: 0]
        val vatState = vars[brewery.vatVarbit]

        val recipe = ales.firstOrNull { it.vatOffset + 1 == vatState }
        if (recipe == null) {
            mes("The vat isn't ready to transfer yet.")
            return
        }
        if (barrelState(brewery) != 0) {
            mes("The barrel is still in use. Collect the beer first.")
            return
        }

        // Negative offsets carry a dose without changing the meaning of old pending batches.
        val treated = vars[brewery.stuffVarbit] != 0
        vars[brewery.pendingBatch] = if (treated) -recipe.barrelOffset else recipe.barrelOffset
        vars[brewery.stuffVarbit] = 0
        vars[brewery.vatVarbit] = 0
        vars[brewery.barrelVarbit] = FERMENTING
        vars[brewery.readyTick] = epochTickOffset + clock.cycle + FERMENT_TICKS
        processBatches(player)
        mes("You turn the valve and the brew transfers to the barrel to ferment.")
    }

    private fun processBatches(player: Player) {
        val now = epochTickOffset + clock.cycle
        var next = Int.MAX_VALUE
        for (brewery in breweries) {
            val batch = player.vars[brewery.pendingBatch]
            if (batch == 0) continue

            val remaining = player.vars[brewery.readyTick] - now
            if (remaining > FERMENT_TICKS) {
                VarPlayerIntMapSetter.set(player, brewery.readyTick, now + FERMENT_TICKS)
                next = minOf(next, FERMENT_TICKS)
                continue
            }
            if (remaining > 0) {
                next = minOf(next, remaining)
                continue
            }

            val normal = abs(batch)
            val matureChance = if (batch < 0) 64 else 5
            val result = if (random.of(100) < matureChance) normal + MATURE_OFFSET else normal
            VarPlayerIntMapSetter.set(player, brewery.barrelVarbit, result)
            VarPlayerIntMapSetter.set(player, brewery.pendingBatch, 0)
            VarPlayerIntMapSetter.set(player, brewery.readyTick, 0)
        }
        if (next == Int.MAX_VALUE) {
            player.clearSoftTimer(FERMENT_TIMER)
        } else {
            player.softTimer(FERMENT_TIMER, next)
        }
    }

    private fun ProtectedAccess.barrelState(brewery: Brewery): Int {
        val state = vars[brewery.barrelVarbit]
        // Old saves could retain the fermenting state after losing the only copy of the recipe.
        if (state == FERMENTING && vars[brewery.pendingBatch] == 0) {
            vars[brewery.barrelVarbit] = 0
            return 0
        }
        return state
    }

    private fun ProtectedAccess.collectBeer(baseLocId: Int, container: String) {
        val brewery = getBreweryFromBarrel(baseLocId)
        val state = barrelState(brewery)

        if (state == 0) {
            mes("The barrel is empty.")
            return
        }
        if (state == FERMENTING) {
            mes("The barrel is still fermenting. Come back later.")
            return
        }

        val normal = ales.firstOrNull { it.barrelOffset == state }
        val mature = ales.firstOrNull { it.barrelOffset + MATURE_OFFSET == state }
        val recipe = normal ?: mature

        if (recipe == null) {
            mes("The barrel is empty.")
            return
        }
        if (!inv.contains(container)) {
            if (container == BEER_GLASS) mes("You need a beer glass to collect the ale.")
            return
        }

        val isMature = mature != null
        val isKeg = container == CALQUAT_KEG
        val drawn = vars[brewery.pintsDrawn]
        val pints = if (isKeg) KEG_PINTS else 1
        val totalDrawn = drawn + pints
        if (totalDrawn > BARREL_PINTS) {
            // UNVERIFIED: partial keg withdrawal and its message (wiki describes full kegs).
            mes("There isn't enough ale left to fill the keg.")
            return
        }
        val result = if (isKeg) {
            recipe.keg[if (isMature) 1 else 0]
        } else if (isMature) {
            recipe.matureResult
        } else {
            recipe.result
        }

        val product =
            SkillingProduct(
                player = player,
                skill = "stat.cooking",
                item = result.internalName,
                // UNVERIFIED: exact XP timing (keeps the first-withdrawal award).
                experience = if (drawn == 0) recipe.xp.toDouble() else 0.0,
                source = SkillingProductSource.Brewing(recipe, isMature),
                inputs = listOf(SkillingInput(container)),
            )
        if (awardSkillingProduct(product) != SkillingAwardResult.Success) {
            return
        }
        if (totalDrawn == BARREL_PINTS) {
            vars[brewery.barrelVarbit] = 0
            vars[brewery.pintsDrawn] = 0
        } else {
            vars[brewery.pintsDrawn] = totalDrawn
        }
        mes("You collect the ale from the barrel.")
    }

    private companion object {
        const val THE_STUFF = "obj.brew_hyper_yeast"
        const val BEER_GLASS = "obj.beer_glass"
        const val CALQUAT_KEG = "obj.calquat_fruit_keg_empty"
        const val BARREL_PINTS = 8
        const val KEG_PINTS = 4
        const val FERMENTING = 2
        const val MATURE_OFFSET = 128
        const val FERMENT_TIMER = "timer.brewing_ferment"
        const val FERMENT_TICKS = 50
        const val GAME_TICK_MILLIS = 600L
    }
}

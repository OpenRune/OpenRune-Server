package org.rsmod.content.skills.cooking.gnome

import dev.openrune.definition.type.widget.IfEvent
import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.player.stat.cookingLvl
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.api.table.cooking.GnomeCookingBasesRow
import org.rsmod.api.table.cooking.GnomeCookingCocktailsRow
import org.rsmod.api.table.cooking.GnomeCookingDishesRow
import org.rsmod.content.skills.Material
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The interface that fills a half baked base or a cocktail shaker with the chosen ingredients. */
class GnomeMenuEvents @Inject constructor(private val xpMods: XpModifiers) : PluginScript() {
    private val bases = GnomeCookingBasesRow.all().associateBy { it.menu }
    private val dishes = GnomeCookingDishesRow.all().associateBy { it.cuisine }
    private val cocktails = GnomeCookingCocktailsRow.all().associateBy { it.cuisine }

    // Held here so that the recipes are read at startup.
    private val cuisine = GnomeCuisine

    override fun ScriptContext.startup() {
        onOpHeld1(COCKTAIL_SHAKER) { openMenu(COCKTAIL_MENU) }
        for (base in bases.values) {
            onOpHeld1(base.halfBakedGameval) { openMenu(base.menu) }
        }
        onIfModalButton("component.aluft_cooking:cuisine_clickzone") { choose(it.comsub) }
        onIfModalButton("component.aluft_cooking:confirmation") { create() }
    }

    private fun ProtectedAccess.openMenu(menu: Int) {
        val recipes = cuisine.menu(menu)
        vars[MENU] = menu
        vars[CHOSEN] = recipes.first().cuisine
        ifOpenMainModal("interface.aluft_cooking")
        ifSetEvents("component.aluft_cooking:cuisine_clickzone", recipes.indices, IfEvent.Op1)
    }

    private fun ProtectedAccess.choose(index: Int) {
        val recipe = cuisine.menu(vars[MENU]).getOrNull(index) ?: return
        vars[CHOSEN] = recipe.cuisine
    }

    // The button is greyed out on the client while the level or an ingredient is missing.
    private suspend fun ProtectedAccess.create() {
        val menu = vars[MENU]
        val recipe = cuisine.menu(menu).firstOrNull { it.cuisine == vars[CHOSEN] } ?: return
        if (player.cookingLvl < recipe.level || !hasAll(recipe.ingredients)) return

        val cocktail = cocktails[recipe.cuisine]
        val dish = dishes[recipe.cuisine]
        val container = bases[menu]?.halfBaked ?: Material(COCKTAIL_SHAKER).obj
        val result = cocktail?.mixed ?: dish?.prepared ?: return
        val slot = inv.objs.indexOfFirst { it?.id == container.id }

        ifClose()
        if (!craftInSlot(slot, result, recipe.ingredients.usedUp())) return
        val xp = bases[menu]?.prepareXp ?: MIX_XP
        TrainingXpSource.note(player, "cooking:${result.internalName}")
        statAdvance("stat.cooking", xp * xpMods.get(player, "stat.cooking"))
        mesbox(cocktail?.mixedText ?: dish?.preparedText ?: return)
    }

    private companion object {
        const val MENU = "varbit.aluft_cooking_type"
        const val CHOSEN = "varbit.gnome_chosen_cuisine"
        const val MIX_XP = 30
    }
}

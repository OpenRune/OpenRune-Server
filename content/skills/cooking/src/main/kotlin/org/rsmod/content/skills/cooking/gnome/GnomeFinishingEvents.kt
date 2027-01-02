package org.rsmod.content.skills.cooking.gnome

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.api.table.cooking.GnomeCookingBasesRow
import org.rsmod.api.table.cooking.GnomeCookingCocktailsRow
import org.rsmod.api.table.cooking.GnomeCookingDishesRow
import org.rsmod.content.skills.Material
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The steps of gnome cuisine that need nothing but the pack: dough, garnishes and pouring. */
class GnomeFinishingEvents @Inject constructor(private val xpMods: XpModifiers) : PluginScript() {

    override fun ScriptContext.startup() {
        for (base in GnomeCookingBasesRow.all()) {
            onOpHeldU(DOUGH, base.mouldGameval) { fillMould(base, it.firstSlot) }
            onOpHeld1(base.burntGameval) { invReplaceSlot(inv, it.slot, 1, base.mould) }
        }
        for (dish in GnomeCookingDishesRow.all()) {
            for (garnish in dish.garnishGamevals) {
                onOpHeldU(dish.bakedGameval, garnish) { garnish(dish, it.firstSlot) }
            }
        }
        for (cocktail in GnomeCookingCocktailsRow.all()) {
            onOpHeld1(cocktail.mixedGameval) { pour(cocktail, it.slot) }
            cocktail.plainGameval?.let { plain -> onOpHeld1(plain) { top(cocktail, it.slot) } }
        }
    }

    private fun ProtectedAccess.fillMould(base: GnomeCookingBasesRow, slot: Int) {
        if (!craftInSlot(slot, base.raw, listOf(Material(base.mouldGameval)))) return
        spam("You put the Gianne dough into the ${base.mould.name.lowercase()}.")
    }

    private suspend fun ProtectedAccess.garnish(dish: GnomeCookingDishesRow, slot: Int) {
        val recipe = GnomeCuisine.recipe(dish.cuisine)
        val garnish = dish.garnishGamevals.zip(dish.garnishCount, ::Material)
        if (!canMake(recipe) || !hasGarnish(garnish)) return
        if (!craftInSlot(slot, recipe.finished, garnish.usedUp())) return
        advanceCooking(dish.finishXp, GnomeCuisine.recipe(dish.cuisine).finished.internalName)
        mesbox(dish.garnishText ?: return)
    }

    private suspend fun ProtectedAccess.pour(cocktail: GnomeCookingCocktailsRow, slot: Int) {
        val garnish = cocktail.garnishGamevals.map(::Material)
        if (!canMake(GnomeCuisine.recipe(cocktail.cuisine))) return
        if (!hasGarnish(garnish + Material(GLASS))) return
        if (!craftInSlot(slot, cocktail.poured, garnish + Material(GLASS))) return
        invAdd(inv, COCKTAIL_SHAKER)
        advanceCooking(cocktail.pourXp, cocktail.poured.internalName)
        // UNVERIFIED: whether pouring the two drinks that still need heating has a text.
        if (garnish.isNotEmpty()) mesbox(POURED)
    }

    // UNVERIFIED: no text is known for adding the toppings of the two heated drinks.
    private fun ProtectedAccess.top(cocktail: GnomeCookingCocktailsRow, slot: Int) {
        val toppings = cocktail.toppingGamevals.map(::Material)
        if (!canMake(GnomeCuisine.recipe(cocktail.cuisine)) || !hasGarnish(toppings)) return
        if (!craftInSlot(slot, cocktail.topped ?: return, toppings)) return
        advanceCooking(cocktail.topXp ?: 0, cocktail.topped!!.internalName)
    }

    // UNVERIFIED: the text for a missing garnish.
    private fun ProtectedAccess.hasGarnish(garnish: List<Material>): Boolean {
        val missing = garnish.firstOrNull { inv.count(it.internal) < it.count } ?: return true
        mes("You need ${missing.obj.name.lowercase()} to finish this.")
        return false
    }

    private fun ProtectedAccess.advanceCooking(xp: Int, item: String) {
        if (xp > 0) {
            TrainingXpSource.note(player, "cooking:$item")
            statAdvance("stat.cooking", xp * xpMods.get(player, "stat.cooking"))
        }
    }

    private companion object {
        const val DOUGH = "obj.gianne_dough"
        const val GLASS = "obj.cocktail_glass_empty"
        const val POURED = "You pour the cocktail and add the finishing touches."
    }
}

package org.rsmod.content.skills.cooking.gnome

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.StructType
import dev.openrune.types.ItemServerType
import org.rsmod.api.enums.GnomeEnums
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.cookingLvl
import org.rsmod.content.skills.Material

const val COCKTAIL_MENU = 0
const val COCKTAIL_SHAKER = "obj.cocktail_shaker"
const val GNOME_SPICE = "obj.gnome_spice"

/** A dish or cocktail as the cooking interface shows it. */
class GnomeRecipe(
    val cuisine: Int,
    val finished: ItemServerType,
    val level: Int,
    val ingredients: List<Material>,
)

object GnomeCuisine {
    private const val PARAM_CUISINE = 1056
    private const val PARAM_FINISHED = 1057
    private const val PARAM_LEVEL = 1060
    private const val PARAM_FIRST_INGREDIENT = 1063
    private const val MAX_INGREDIENTS = 5

    /** The recipes of each menu, in the order the interface lists them. */
    private val menus: Map<Int, List<GnomeRecipe>> by lazy {
        mapOf(
                COCKTAIL_MENU to GnomeEnums.gnome_cocktails,
                1 to GnomeEnums.gnome_battas,
                2 to GnomeEnums.gnome_crunchies,
                3 to GnomeEnums.gnome_bowls,
            )
            .mapValues { (_, recipes) ->
                recipes.sortedBy { it.key }.mapNotNull { it.value }.map(::recipeOf)
            }
    }

    private val byCuisine: Map<Int, GnomeRecipe> by lazy {
        menus.values.flatten().associateBy(GnomeRecipe::cuisine)
    }

    fun menu(menu: Int): List<GnomeRecipe> = menus[menu].orEmpty()

    fun recipe(cuisine: Int): GnomeRecipe = byCuisine.getValue(cuisine)

    private fun recipeOf(structId: Int): GnomeRecipe {
        val struct = checkNotNull(ServerCacheManager.getStruct(structId))
        val ingredients =
            (0 until MAX_INGREDIENTS).mapNotNull { index ->
                val param = PARAM_FIRST_INGREDIENT + index * 2
                val obj = struct.int(param) ?: return@mapNotNull null
                Material(obj(obj).internalName, struct.int(param + 1) ?: 1)
            }
        return GnomeRecipe(
            cuisine = struct.int(PARAM_CUISINE) ?: 0,
            finished = obj(checkNotNull(struct.int(PARAM_FINISHED))),
            level = checkNotNull(struct.int(PARAM_LEVEL)),
            ingredients = ingredients,
        )
    }

    private fun StructType.int(param: Int): Int? = params?.get(param) as? Int

    private fun obj(id: Int): ItemServerType = checkNotNull(ServerCacheManager.getItem(id))
}

internal fun ProtectedAccess.hasAll(materials: List<Material>): Boolean =
    materials.all { inv.count(it.internal) >= it.count }

/** A shaker of gnome spice never runs out. */
internal fun List<Material>.usedUp(): List<Material> = filter { it.internal != GNOME_SPICE }

// UNVERIFIED: the text for a level that dropped between two steps.
internal fun ProtectedAccess.canMake(recipe: GnomeRecipe): Boolean {
    if (player.cookingLvl >= recipe.level) return true
    mes("You need a Cooking level of ${recipe.level} to make ${recipe.finished.name}.")
    return false
}

/** Turns the item in [slot] into [result] for [cost]. Changes nothing if any of it is missing. */
internal fun ProtectedAccess.craftInSlot(
    slot: Int,
    result: ItemServerType,
    cost: List<Material> = emptyList(),
): Boolean {
    val current = inv[slot] ?: return false
    return player
        .invTransaction(inv) {
            val pack = select(inv)
            delete {
                from = pack
                obj = current.id
                strictCount = 1
                strictSlot = slot
            }
            for (material in cost) {
                delete {
                    from = pack
                    obj = material.obj.id
                    strictCount = material.count
                }
            }
            insert {
                into = pack
                obj = result.id
                strictCount = 1
                strictSlot = slot
            }
        }
        .success
}

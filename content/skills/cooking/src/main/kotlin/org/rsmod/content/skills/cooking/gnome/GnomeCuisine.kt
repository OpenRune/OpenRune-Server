package org.rsmod.content.skills.cooking.gnome

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.StructType
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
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
    private val INGREDIENTS =
        listOf(
            "param.gnome_cuisine_ingredient_1" to "param.gnome_cuisine_ingredient_1_count",
            "param.gnome_cuisine_ingredient_2" to "param.gnome_cuisine_ingredient_2_count",
            "param.gnome_cuisine_ingredient_3" to "param.gnome_cuisine_ingredient_3_count",
            "param.gnome_cuisine_ingredient_4" to "param.gnome_cuisine_ingredient_4_count",
            "param.gnome_cuisine_ingredient_5" to "param.gnome_cuisine_ingredient_5_count",
        )

    /** The recipes of each menu, in the order the interface lists them. */
    private val menus: Map<Int, List<GnomeRecipe>> =
        mapOf(
                COCKTAIL_MENU to GnomeEnums.gnome_cocktails,
                1 to GnomeEnums.gnome_battas,
                2 to GnomeEnums.gnome_crunchies,
                3 to GnomeEnums.gnome_bowls,
            )
            .mapValues { (_, recipes) ->
                recipes.sortedBy { it.key }.mapNotNull { it.value }.map(::recipeOf)
            }

    private val byCuisine: Map<Int, GnomeRecipe> =
        menus.values.flatten().associateBy(GnomeRecipe::cuisine)

    fun menu(menu: Int): List<GnomeRecipe> = menus[menu].orEmpty()

    fun recipe(cuisine: Int): GnomeRecipe = byCuisine.getValue(cuisine)

    private fun recipeOf(structId: Int): GnomeRecipe {
        val struct = checkNotNull(ServerCacheManager.getStruct(structId))
        val ingredients =
            INGREDIENTS.mapNotNull { (ingredient, count) ->
                val obj = struct.int(ingredient) ?: return@mapNotNull null
                Material(obj(obj).internalName, struct.int(count) ?: 1)
            }
        return GnomeRecipe(
            cuisine = struct.int("param.gnome_cuisine") ?: 0,
            finished = obj(checkNotNull(struct.int("param.gnome_cuisine_finished"))),
            level = checkNotNull(struct.int("param.gnome_cuisine_level")),
            ingredients = ingredients,
        )
    }

    private fun StructType.int(param: String): Int? =
        params?.get(param.asRSCM(RSCMType.PARAM)) as? Int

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

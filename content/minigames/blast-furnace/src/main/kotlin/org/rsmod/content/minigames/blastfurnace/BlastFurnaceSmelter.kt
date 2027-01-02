package org.rsmod.content.minigames.blastfurnace

internal data class BarRecipe(
    val bar: String,
    val ore: String,
    val oreCount: Int,
    val secondary: String?,
    val secondaryCount: Int,
    val level: Int,
)

internal data class FurnaceOre(val obj: String, val primary: Boolean)

internal data class DepositPlan(
    val amounts: Map<String, Int>,
    val lowLevel: List<String>,
    val furnaceFull: Boolean,
    val dispenserFull: Boolean,
)

internal object BlastFurnaceSmelter {
    const val PRIMARY_CAPACITY = 28
    const val SECONDARY_CAPACITY = 254
    const val DISPENSER_CAPACITY = 28

    /**
     * Smelts everything the pot can make, trying [recipes] in order so a coal bar is preferred over
     * the plain bar sharing its ore. Each bar type stops at [DISPENSER_CAPACITY]; ore that cannot
     * be smelted stays in [pot]. Returns the bars made per bar obj.
     */
    fun smelt(
        recipes: List<BarRecipe>,
        pot: MutableMap<String, Int>,
        dispenser: MutableMap<String, Int>,
        level: Int,
    ): Map<String, Int> {
        val made = linkedMapOf<String, Int>()
        for (recipe in recipes) {
            if (level < recipe.level) {
                continue
            }
            val room = DISPENSER_CAPACITY - dispenser.getOrDefault(recipe.bar, 0)
            var count = minOf(room, pot.getOrDefault(recipe.ore, 0) / recipe.oreCount)
            if (recipe.secondary != null) {
                count = minOf(count, pot.getOrDefault(recipe.secondary, 0) / recipe.secondaryCount)
            }
            if (count <= 0) {
                continue
            }
            pot[recipe.ore] = pot.getOrDefault(recipe.ore, 0) - count * recipe.oreCount
            if (recipe.secondary != null) {
                pot[recipe.secondary] =
                    pot.getOrDefault(recipe.secondary, 0) - count * recipe.secondaryCount
            }
            dispenser[recipe.bar] = dispenser.getOrDefault(recipe.bar, 0) + count
            made[recipe.bar] = made.getOrDefault(recipe.bar, 0) + count
        }
        return made
    }

    /** The lowest Smithing level of any bar that uses [ore], or null if no bar does. */
    fun levelFor(recipes: List<BarRecipe>, ore: String): Int? =
        recipes.filter { it.ore == ore || it.secondary == ore }.minOfOrNull { it.level }

    /**
     * Works out how much of each held ore goes onto the belt. Primary ores share one
     * [PRIMARY_CAPACITY] load and are refused while the dispenser holds a full load of bars; coal
     * and tin fill up to [SECONDARY_CAPACITY] each.
     */
    fun plan(
        ores: List<FurnaceOre>,
        recipes: List<BarRecipe>,
        held: (String) -> Int,
        pot: Map<String, Int>,
        dispenserTotal: Int,
        level: Int,
    ): DepositPlan {
        val amounts = linkedMapOf<String, Int>()
        val lowLevel = mutableListOf<String>()
        var furnaceFull = false
        var dispenserFull = false
        var primaryRoom = PRIMARY_CAPACITY - ores.filter { it.primary }.sumOf { pot[it.obj] ?: 0 }
        for (ore in ores.sortedBy { it.primary }) {
            val count = held(ore.obj)
            if (count <= 0) {
                continue
            }
            val required = levelFor(recipes, ore.obj) ?: continue
            if (level < required) {
                lowLevel += ore.obj
                continue
            }
            if (ore.primary && dispenserTotal >= DISPENSER_CAPACITY) {
                dispenserFull = true
                continue
            }
            val room =
                if (ore.primary) primaryRoom else SECONDARY_CAPACITY - (pot[ore.obj] ?: 0)
            val amount = minOf(count, room)
            if (amount < count) {
                furnaceFull = true
            }
            if (amount <= 0) {
                continue
            }
            amounts[ore.obj] = amount
            if (ore.primary) {
                primaryRoom -= amount
            }
        }
        return DepositPlan(amounts, lowLevel, furnaceFull, dispenserFull)
    }
}

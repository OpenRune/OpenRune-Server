package org.rsmod.content.minigames.blastfurnace

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class BlastFurnaceSmelterTest {
    private val recipes
        get() = BlastFurnace.recipes

    @Test
    fun `iron ore takes one coal for steel and the rest becomes iron`() {
        val pot = mutableMapOf("obj.iron_ore" to 10, "obj.coal" to 6)
        val dispenser = mutableMapOf<String, Int>()
        val made = BlastFurnaceSmelter.smelt(recipes, pot, dispenser, level = 99)
        assertEquals(mapOf("obj.steel_bar" to 6, "obj.iron_bar" to 4), made)
        assertEquals(0, pot["obj.iron_ore"])
        assertEquals(0, pot["obj.coal"])
    }

    @Test
    fun `coal bars use half a regular furnace's coal`() {
        val cases =
            listOf(
                Triple("obj.mithril_ore", "obj.mithril_bar", 2),
                Triple("obj.adamantite_ore", "obj.adamantite_bar", 3),
                Triple("obj.runite_ore", "obj.runite_bar", 4),
            )
        for ((ore, bar, coal) in cases) {
            val pot = mutableMapOf(ore to 5, "obj.coal" to coal * 5 - 1)
            val made = BlastFurnaceSmelter.smelt(recipes, pot, mutableMapOf(), level = 99)
            assertEquals(mapOf(bar to 4), made, bar)
            assertEquals(1, pot[ore], "$bar leaves the ore it lacks coal for")
            assertEquals(coal - 1, pot["obj.coal"], bar)
        }
    }

    @Test
    fun `below the steel level iron ore smelts to iron and keeps the coal`() {
        val pot = mutableMapOf("obj.iron_ore" to 3, "obj.coal" to 3)
        val made = BlastFurnaceSmelter.smelt(recipes, pot, mutableMapOf(), level = 29)
        assertEquals(mapOf("obj.iron_bar" to 3), made)
        assertEquals(3, pot["obj.coal"])
    }

    @Test
    fun `a bar type stops at a full dispenser and the ore waits in the pot`() {
        val pot = mutableMapOf("obj.gold_ore" to 5)
        val dispenser = mutableMapOf("obj.gold_bar" to 26)
        val made = BlastFurnaceSmelter.smelt(recipes, pot, dispenser, level = 99)
        assertEquals(mapOf("obj.gold_bar" to 2), made)
        assertEquals(3, pot["obj.gold_ore"])
        assertEquals(28, dispenser["obj.gold_bar"])
    }

    @Test
    fun `bronze pairs copper with tin and cupronickel takes two copper first`() {
        val pot = mutableMapOf("obj.copper_ore" to 5, "obj.tin_ore" to 10, "obj.nickel_ore" to 1)
        val made = BlastFurnaceSmelter.smelt(recipes, pot, mutableMapOf(), level = 99)
        assertEquals(mapOf("obj.cupronickel_bar" to 1, "obj.bronze_bar" to 3), made)
        assertEquals(7, pot["obj.tin_ore"])
    }

    @Test
    fun `primary ores share one load of 28 while coal fills to 254`() {
        val held = mapOf("obj.iron_ore" to 20, "obj.mithril_ore" to 20, "obj.coal" to 100)
        val plan =
            BlastFurnaceSmelter.plan(
                ores = BlastFurnace.ores,
                recipes = recipes,
                held = { held[it] ?: 0 },
                pot = mapOf("obj.gold_ore" to 4, "obj.coal" to 200),
                dispenserTotal = 0,
                level = 99,
            )
        assertEquals(54, plan.amounts["obj.coal"])
        val primaries = (plan.amounts["obj.iron_ore"] ?: 0) + (plan.amounts["obj.mithril_ore"] ?: 0)
        assertEquals(24, primaries)
        assertTrue(plan.furnaceFull)
    }

    @Test
    fun `a full dispenser refuses ore but still takes coal`() {
        val held = mapOf("obj.iron_ore" to 5, "obj.coal" to 5)
        val plan =
            BlastFurnaceSmelter.plan(
                ores = BlastFurnace.ores,
                recipes = recipes,
                held = { held[it] ?: 0 },
                pot = emptyMap(),
                dispenserTotal = 28,
                level = 99,
            )
        assertEquals(mapOf("obj.coal" to 5), plan.amounts)
        assertTrue(plan.dispenserFull)
        assertFalse(plan.furnaceFull)
    }

    @Test
    fun `ore above the player's level is refused`() {
        val held = mapOf("obj.runite_ore" to 5, "obj.coal" to 20, "obj.iron_ore" to 1)
        val plan =
            BlastFurnaceSmelter.plan(
                ores = BlastFurnace.ores,
                recipes = recipes,
                held = { held[it] ?: 0 },
                pot = emptyMap(),
                dispenserTotal = 0,
                level = 20,
            )
        assertEquals(mapOf("obj.iron_ore" to 1), plan.amounts)
        assertEquals(setOf("obj.runite_ore", "obj.coal"), plan.lowLevel.toSet())
    }

    companion object {
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(240).close()
        }
    }
}

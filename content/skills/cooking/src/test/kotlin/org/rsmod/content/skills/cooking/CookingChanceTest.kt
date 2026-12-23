package org.rsmod.content.skills.cooking

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.table.cooking.CookingFoodsRow

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class CookingChanceTest {
    @Test
    fun `the surface, the gauntlets and the Kourend diary choose the chance`() {
        val shark = food("obj.raw_shark")
        val hosidius = CookingSurface.Range(RangeType.HOSIDIUS)
        val lumbridge = CookingSurface.Range(RangeType.LUMBRIDGE)
        assertEquals(1 to 202, shark.cookingChance(CookingSurface.Fire, false, false))
        assertEquals(1 to 232, shark.cookingChance(lumbridge, false, true))
        assertEquals(15 to 270, shark.cookingChance(CookingSurface.Fire, true, false))
        assertEquals(27 to 282, shark.cookingChance(hosidius, true, false))
        assertEquals(40 to 295, shark.cookingChance(hosidius, true, true))

        val sardine = food("obj.raw_sardine")
        assertEquals(118 to 492, sardine.cookingChance(CookingSurface.Fire, true, true))
        assertEquals(128 to 512, sardine.cookingChance(lumbridge, false, false))
    }

    private fun food(raw: String): CookingFoodsRow =
        CookingFoodsRow.all().single { it.inputGameval == raw }

    private companion object {
        @JvmStatic
        @BeforeAll
        fun loadCache() {
            ServerCacheManager.init(240).close()
        }
    }
}

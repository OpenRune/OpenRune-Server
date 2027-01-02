package org.rsmod.content.skills.hunter

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class GuildHunterOutfitTest {
    private val pieces =
        listOf("obj.hg_hunter_hood", "obj.hg_hunter_top", "obj.hg_hunter_legs", "obj.hg_hunter_boots")

    @ParameterizedTest
    @CsvSource("0, 4, 0", "1, 0, 2", "3, 0, 16", "1, 2, 2", "1, 3, 7", "4, 0, 25")
    fun `the bonus counts what is worn and the set once it is owned`(worn: Int, carried: Int, tenths: Int) {
        val f = HunterFixture()
        pieces.take(worn).forEachIndexed { slot, obj -> f.player.worn.set(slot, InvObj(obj, 1))}
        pieces.drop(worn).take(carried).forEachIndexed { slot, obj -> f.player.inv.set(slot, InvObj(obj, 1))}
        assertEquals(tenths, GuildHunterOutfit.catchBonusTenths(f.player))
    }

    companion object {
        @JvmStatic
        @BeforeAll
        fun cache() = HunterFixture.cache()
    }
}

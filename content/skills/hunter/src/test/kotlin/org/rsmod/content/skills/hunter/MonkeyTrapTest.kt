package org.rsmod.content.skills.hunter

import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.game.MapClock
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.loc.LocInfo
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class MonkeyTrapTest {
    private val f = HunterFixture()
    private val script =
        MonkeyTrapScript(
            mockk(relaxed = true),
            mockk(relaxed = true),
            mockk(relaxed = true),
            mockk(relaxed = true),
            mockk(relaxed = true),
            f.random,
            MapClock(100),
            mockk(relaxed = true),
        )
    private val traps: HashMap<CoordGrid, MonkeyTrapScript.MonkeyTrap> by lazy { f.field(script, "traps") }
    private val boulder = LocInfo(0, CoordGrid(3223, 3222, 0), LocEntity(0))

    private fun place() =
        MonkeyTrapScript.MonkeyTrap(f.player.uid, boulder, 100, 1, 1).also {
            it.state = MonkeyTrapScript.State.Full
            traps[boulder.coords] = it
        }

    private fun tails() = f.player.inv.count(MonkeyTrapScript.PERFECT) + f.player.inv.count(MonkeyTrapScript.DAMAGED)

    @Test
    fun `a full trap checked twice gives one tail`() {
        val trap = place()
        f.run(script, "check", trap)
        f.run(script, "check", trap)
        assertEquals(1, tails())
        assertEquals(0, traps.size)
    }

    @Test
    fun `a full inventory keeps the monkey`() {
        val trap = place()
        f.fill()
        f.run(script, "check", trap)
        assertEquals(0, tails())
        assertEquals(1, traps.size)
    }

    @Test
    fun `an inventory filled during the check keeps the monkey`() {
        val trap = place()
        f.call(script, "check", trap)
        f.fill()
        f.finish()
        assertEquals(0, tails())
        assertEquals(1, traps.size)
    }

    @Test
    fun `a banana eaten while setting lays no trap, and a second set takes no second banana`() {
        val bound = BoundLocInfo(boulder.coords, boulder.entity, boulder.layer, 1, 1, 0)
        f.player.statMap.setBaseLevel("stat.hunter", 99)
        f.player.statMap.setCurrentLevel("stat.hunter", 99)
        f.field<HashSet<PlayerUid>>(script, "mounted").add(f.player.uid)
        f.player.worn[3] = InvObj(MonkeyTrapScript.GREEGREE, 1)
        VarPlayerIntMapSetter.set(f.player, MonkeyTrapScript.MM2_PROGRESS, MonkeyTrapScript.MM2_COMPLETE)
        f.player.inv[0] = InvObj(MonkeyTrapScript.BANANA, 1)
        f.call(script, "set", bound)
        f.player.inv[0] = null
        f.finish()
        assertEquals(0, traps.size)
        f.player.inv[0] = InvObj(MonkeyTrapScript.BANANA, 1)
        f.player.inv[1] = InvObj(MonkeyTrapScript.BANANA, 1)
        f.run(script, "set", bound)
        f.run(script, "set", bound)
        assertEquals(1, traps.size)
        assertEquals(1L, f.total(MonkeyTrapScript.BANANA))
    }

    @ParameterizedTest
    @CsvSource("57, 63, 116", "63, 60, 106", "99, 99, 228", "99, 105, 228")
    fun `the catch chance follows the visible level up to 99`(base: Int, visible: Int, chance: Int) {
        f.player.statMap.setBaseLevel("stat.hunter", base.toByte())
        f.player.statMap.setCurrentLevel("stat.hunter", visible.toByte())
        assertEquals(chance, MonkeyTrapScript.catchChance(f.player))
    }

    companion object {
        @JvmStatic
        @BeforeAll
        fun cache() = HunterFixture.cache()
    }
}

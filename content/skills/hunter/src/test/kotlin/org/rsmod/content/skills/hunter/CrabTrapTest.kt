package org.rsmod.content.skills.hunter

import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.game.MapClock
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.loc.LocInfo
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class CrabTrapTest {
    private val f = HunterFixture()
    private val script =
        CrabTrapScript(
            mockk(relaxed = true),
            mockk(relaxed = true),
            mockk(relaxed = true),
            mockk(relaxed = true),
            mockk(relaxed = true),
            f.random,
            MapClock(100),
            mockk(relaxed = true),
            mockk(relaxed = true),
        )
    private val site by lazy { f.field<List<CrabTrapScript.Site>>(script, "sites").first() }
    private val loc = LocInfo(0, CoordGrid(3223, 3222, 0), LocEntity(0))
    private val trap by lazy { CrabTrapScript.Trap(site, site.varbits.values.first(), loc) }
    private val nails = CrabTrapScript.NAILS.first()

    private fun materials() {
        f.player.statMap.setBaseLevel("stat.construction", 99)
        f.player.statMap.setCurrentLevel("stat.construction", 99)
        f.player.inv[0] = InvObj(CrabTrapScript.HAMMERS.first(), 1)
        f.player.inv[1] = InvObj(CrabTrapScript.SAWS.first(), 1)
        f.player.inv[2] = InvObj(CrabTrapScript.BUCKET, 1)
        f.player.inv[3] = InvObj(CrabTrapScript.PLANK, 1)
        f.player.inv[4] = InvObj(nails, 2)
    }

    @Test
    fun `a trap built twice takes one set of materials`() {
        materials()
        f.player.inv[5] = InvObj(CrabTrapScript.PLANK, 1)
        f.player.inv[6] = InvObj(CrabTrapScript.BUCKET, 1)
        f.player.inv[4] = InvObj(nails, 4)
        f.run(script, "build", trap)
        f.run(script, "build", trap)
        assertEquals(1L, f.total(CrabTrapScript.PLANK))
        assertEquals(2L, f.total(nails))
    }

    @Test
    fun `nails dropped during the build take nothing`() {
        materials()
        f.call(script, "build", trap)
        f.player.inv[4] = null
        f.finish()
        assertEquals(2L, f.total(CrabTrapScript.PLANK) + f.total(CrabTrapScript.BUCKET))
        assertEquals(0, f.player.vars[trap.varbit])
    }

    @Test
    fun `a full trap emptied twice gives one crab`() {
        VarPlayerIntMapSetter.set(f.player, trap.varbit, CrabTrapScript.FULL)
        f.run(script, "empty", trap)
        f.run(script, "empty", trap)
        assertEquals(1, site.catches.values.sumOf { f.player.inv.count(it) })
    }

    @Test
    fun `a full inventory keeps the crab in the trap`() {
        VarPlayerIntMapSetter.set(f.player, trap.varbit, CrabTrapScript.FULL)
        f.fill()
        f.run(script, "empty", trap)
        assertEquals(0, site.catches.values.sumOf { f.player.inv.count(it) })
        assertEquals(CrabTrapScript.FULL, f.player.vars[trap.varbit])
    }

    @Test
    fun `an inventory filled while the trap is emptied keeps the crab in it`() {
        VarPlayerIntMapSetter.set(f.player, trap.varbit, CrabTrapScript.FULL)
        f.call(script, "empty", trap)
        f.fill()
        f.finish()
        assertEquals(0, site.catches.values.sumOf { f.player.inv.count(it) })
        assertEquals(CrabTrapScript.FULL, f.player.vars[trap.varbit])
    }

    @Test
    fun `an emptied trap re-baits once with one bait, and not without bait`() {
        f.player.inv[0] = InvObj(site.bait, 2)
        VarPlayerIntMapSetter.set(f.player, trap.varbit, CrabTrapScript.FULL)
        f.run(script, "empty", trap)
        repeat(2) { f.run(script, "rebait", trap) }
        assertEquals(1L, f.total(site.bait))
        assertEquals(CrabTrapScript.ACTIVE, f.player.vars[trap.varbit])
        f.player.inv[0] = null
        VarPlayerIntMapSetter.set(f.player, trap.varbit, CrabTrapScript.BUILT)
        f.run(script, "rebait", trap)
        assertEquals(CrabTrapScript.BUILT, f.player.vars[trap.varbit])
    }

    companion object {
        @JvmStatic
        @BeforeAll
        fun cache() = HunterFixture.cache()
    }
}

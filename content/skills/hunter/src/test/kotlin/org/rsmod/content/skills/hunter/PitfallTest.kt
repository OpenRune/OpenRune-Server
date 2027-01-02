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
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class PitfallTest {
    private val f = HunterFixture()
    private val script =
        PitfallScript(
            mockk(relaxed = true),
            mockk(relaxed = true),
            mockk(relaxed = true),
            mockk(relaxed = true),
            mockk(relaxed = true),
            f.random,
            MapClock(100),
            mockk(relaxed = true),
            mockk(relaxed = true),
            HunterTrapLimits(),
            mockk(relaxed = true),
            mockk(relaxed = true),
            mockk(relaxed = true),
        )
    private val pit = f.field<List<PitfallScript.Pit>>(script, "pits").first { it.loc == "loc.hunting_pitfall_1" }
    private val creature = pit.kinds.first { it.name == "sabretoothed kyatt" }

    private fun place(caught: PitfallScript.Creature = creature) {
        VarPlayerIntMapSetter.set(f.player, pit.varbit, PitfallScript.STATE_FULL)
        val hunt = PitfallScript.Hunt()
        hunt.pits[pit.index] = PitfallScript.PitTimer(PitfallScript.PitState.Full, 100, CoordGrid(3223, 3222, 0), caught)
        f.field<HashMap<PlayerUid, PitfallScript.Hunt>>(script, "hunts")[f.player.uid] = hunt
    }

    private fun loot() = (creature.loot + creature.furs).distinct().sumOf { f.total(it) }

    @Test
    fun `two creatures in one pit each give their loot once`() {
        place()
        val hunt = f.field<HashMap<PlayerUid, PitfallScript.Hunt>>(script, "hunts").getValue(f.player.uid)
        hunt.pits.getValue(pit.index).next =
            PitfallScript.PitTimer(PitfallScript.PitState.Full, 100, CoordGrid(3223, 3222, 0), creature)
        f.run(script, "dismantle", pit)
        val once = loot()
        assertEquals(PitfallScript.STATE_FULL, f.player.vars[pit.varbit])
        f.run(script, "dismantle", pit)
        f.run(script, "dismantle", pit)
        assertEquals(2 * once, loot())
        assertEquals(PitfallScript.STATE_EMPTY, f.player.vars[pit.varbit])
        assertEquals(0, hunt.pits.size)
    }

    @Test
    fun `a pit set twice takes one log`() {
        val log = DeadfallScript.LOGS.first()
        val bound = BoundLocInfo(CoordGrid(3223, 3222, 0), LocEntity(0), 0, 2, 2, 0)
        f.player.statMap.setBaseLevel("stat.hunter", 99)
        f.player.statMap.setCurrentLevel("stat.hunter", 99)
        f.player.inv.set(0, InvObj(DeadfallScript.KNIVES.first(), 1))
        f.player.inv.set(1, InvObj(log, 1))
        f.player.inv.set(2, InvObj(log, 1))
        f.run(script, "trap", pit, bound)
        f.run(script, "trap", pit, bound)
        assertEquals(1L, f.total(log))
        assertEquals(PitfallScript.STATE_SPIKED, f.player.vars[pit.varbit])
    }

    @Test
    fun `an inventory filled during the dismantle keeps the catch`() {
        place()
        f.call(script, "dismantle", pit)
        f.fill()
        f.finish()
        assertEquals(0L, loot())
        assertEquals(PitfallScript.STATE_FULL, f.player.vars[pit.varbit])
    }

    @Test
    fun `a splinter stack at max keeps the antelope`() {
        val antelope = f.field<List<PitfallScript.Creature>>(script, "creatures").first { it.extra != null }
        val splinter = antelope.extra!!.first
        place(antelope)
        f.player.inv.set(0, InvObj(splinter, Int.MAX_VALUE))
        f.run(script, "dismantle", pit)
        assertEquals(Int.MAX_VALUE.toLong(), f.total(splinter))
        assertEquals(0L, antelope.loot.distinct().sumOf { f.total(it) })
        assertEquals(PitfallScript.STATE_FULL, f.player.vars[pit.varbit])
    }

    @ParameterizedTest
    @CsvSource("jaguar, 2, 0", "jaguar, 3, 20", "leopard, 2, 0", "leopard, 3, 40", "tiger, 1, 20", "tiger, 2, 40", "tiger, 3, 60")
    fun `an outfit takes its part off the damage of any creature`(outfit: String, worn: Int, percent: Int) {
        val pieces = PitfallScript.GEAR.single { (pieces) -> pieces.first().endsWith(outfit) }.first
        pieces.take(worn).forEachIndexed { slot, obj -> f.player.worn.set(slot, InvObj(obj, 1))}
        assertEquals(percent, script.gearReduction(f.player))
    }

    companion object {
        @JvmStatic
        @BeforeAll
        fun cache() = HunterFixture.cache()
    }
}

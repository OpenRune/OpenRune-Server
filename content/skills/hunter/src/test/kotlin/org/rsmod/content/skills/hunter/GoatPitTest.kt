package org.rsmod.content.skills.hunter

import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.game.inv.InvObj

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class GoatPitTest {
    private val f = HunterFixture()
    private val script =
        GoatPitScript(
            mockk(relaxed = true),
            mockk(relaxed = true),
            mockk(relaxed = true),
            mockk(relaxed = true),
            mockk(relaxed = true),
            mockk(relaxed = true),
            mockk(relaxed = true),
            mockk(relaxed = true),
        )

    private fun goats(count: Int) {
        f.player.statMap.setBaseLevel("stat.hunter", 99)
        f.player.statMap.setCurrentLevel("stat.hunter", 99)
        VarPlayerIntMapSetter.set(f.player, GoatPitScript.IN_PIT, count)
    }

    private fun quest() =
        VarPlayerIntMapSetter.set(f.player, GoatPitScript.SHEEP_HERDER_PROGRESS, GoatPitScript.SHEEP_HERDER_COMPLETE)

    private fun loot() = f.player.inv.count(GoatPitScript.HORN) + f.player.inv.count(GoatPitScript.FUR)

    @Test
    fun `cleared goats give one item each, cleared twice`() {
        goats(3)
        f.run(script, "clear")
        f.run(script, "clear")
        assertEquals(3, loot())
        assertEquals(0, f.player.vars[GoatPitScript.IN_PIT])
    }

    @Test
    fun `a full inventory leaves the goats in the pit`() {
        goats(3)
        f.fill()
        f.run(script, "clear")
        assertEquals(0, loot())
        assertEquals(3, f.player.vars[GoatPitScript.IN_PIT])
    }

    @Test
    fun `an inventory filled during the clear keeps the goat`() {
        goats(3)
        f.call(script, "clear")
        f.fill()
        f.finish()
        assertEquals(0, loot())
        assertEquals(3, f.player.vars[GoatPitScript.IN_PIT])
    }

    @Test
    fun `a pit lined twice takes one set of spikes, and none once they are gone`() {
        goats(0)
        quest()
        f.player.inv[0] = InvObj(GoatPitScript.SPIKES, 1)
        f.call(script, "line")
        f.player.inv[0] = null
        f.finish()
        assertEquals(GoatPitScript.EMPTY, f.player.vars[GoatPitScript.STATE])
        repeat(2) { f.player.inv[it] = InvObj(GoatPitScript.SPIKES, 1) }
        repeat(2) { f.run(script, "line") }
        assertEquals(1L, f.total(GoatPitScript.SPIKES))
    }

    @Test
    fun `spikes are taken only into free slots and every take adds up`() {
        quest()
        f.fill()
        f.run(script, "takeSpikes", 5)
        assertEquals(0L, f.total(GoatPitScript.SPIKES))
        f.player.inv.indices.forEach { f.player.inv[it] = null }
        repeat(2) { f.run(script, "takeSpikes", 5) }
        assertEquals(10L, f.total(GoatPitScript.SPIKES))
    }

    @Test
    fun `a cattleprod is taken once, never onto a full inventory or a worn one`() {
        quest()
        f.fill()
        f.run(script, "takeProd")
        assertEquals(0L, f.total(GoatPitScript.PROD))
        f.player.inv.indices.forEach { f.player.inv[it] = null }
        repeat(2) { f.run(script, "takeProd") }
        assertEquals(1L, f.total(GoatPitScript.PROD))
        f.player.inv.indices.forEach { f.player.inv[it] = null }
        f.player.worn[3] = InvObj(GoatPitScript.PROD, 1)
        f.run(script, "takeProd")
        assertEquals(1L, f.total(GoatPitScript.PROD))
    }

    companion object {
        @JvmStatic
        @BeforeAll
        fun cache() = HunterFixture.cache()
    }
}

package org.rsmod.content.bosses.yama

import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.random.DefaultGameRandom
import org.rsmod.game.inv.InvObj

@OptIn(InternalApi::class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class YamaDossierTest {
    private val d = YamaDossier
    private val random = DefaultGameRandom(7L)

    @Test
    fun `opening swaps exactly one dossier for the whole reward`() {
        val f = YamaInvFixture()
        f.give(d.DOSSIER, 2)
        assertTrue(d.open(f.access) { InvObj(CONTRACT, 3) })
        assertEquals(1, f.count(d.DOSSIER))
        assertEquals(3, f.count(CONTRACT))
    }

    @Test
    fun `too little room refuses before rolling and keeps the dossier`() {
        val f = YamaInvFixture()
        f.fill()
        f.player.inv[0] = InvObj(d.DOSSIER)
        f.player.inv[1] = null
        val before = f.snapshot()
        var rolled = false
        assertFalse(d.open(f.access) { rolled = true; InvObj(CONTRACT, 1) })
        assertFalse(rolled)
        assertEquals(before, f.snapshot())
        f.player.inv[2] = null
        assertTrue(d.open(f.access) { InvObj(CONTRACT, 3) })
        assertEquals(0, f.count(d.DOSSIER))
        assertEquals(3, f.count(CONTRACT))
    }

    @Test
    fun `no dossier or a second click on the last one changes nothing`() {
        val f = YamaInvFixture()
        assertFalse(d.open(f.access) { InvObj(CONTRACT, 3) })
        assertEquals(0, f.count(CONTRACT))
        f.give(d.DOSSIER)
        assertTrue(d.open(f.access) { InvObj(CONTRACT, 3) })
        val after = f.snapshot()
        assertFalse(d.open(f.access) { InvObj(CONTRACT, 3) })
        assertEquals(after, f.snapshot())
    }

    @Test
    fun `scroll stack overflow rolls back and leaves the pity unspent`() {
        val f = YamaInvFixture()
        VarPlayerIntMapSetter.set(f.player, KILLS, 150)
        f.give(d.DOSSIER)
        f.give(d.SCROLLS, Int.MAX_VALUE - 10)
        val before = f.snapshot()
        assertFalse(d.open(f.access) { InvObj(d.SCROLLS, 15) })
        assertEquals(before, f.snapshot())
        assertTrue(d.ritePityDue(f.player))
    }

    @Test
    fun `rite pity is due once from 100 kills and only while the rite is unowned and unused`() {
        val f = YamaInvFixture()
        VarPlayerIntMapSetter.set(f.player, KILLS, 99)
        assertFalse(d.ritePityDue(f.player))
        VarPlayerIntMapSetter.set(f.player, KILLS, 100)
        assertTrue(d.ritePityDue(f.player))
        assertEquals(InvObj(d.RITE), d.roll(f.player, random))

        f.bank(d.RITE)
        assertFalse(d.ritePityDue(f.player))
        f.unbank()
        VarPlayerIntMapSetter.set(f.player, RITE_USED, 1)
        assertFalse(d.ritePityDue(f.player))
        VarPlayerIntMapSetter.set(f.player, RITE_USED, 0)

        f.give(d.DOSSIER)
        assertTrue(d.open(f.access) { InvObj(d.RITE) })
        assertEquals(1, f.count(d.RITE))
        f.player.inv[f.player.inv.objs.indexOfFirst { it != null }] = null
        assertFalse(d.ritePityDue(f.player))
    }

    @Test
    fun `a rolled rite becomes 15 to 18 scrolls when owned or used`() {
        val f = YamaInvFixture()
        val rite = InvObj(d.RITE)
        assertEquals(rite, d.resolveRite(f.player, rite, random))
        f.bank(d.RITE)
        assertScrolls(d.resolveRite(f.player, rite, random))
        f.unbank()
        VarPlayerIntMapSetter.set(f.player, RITE_USED, 1)
        assertScrolls(d.resolveRite(f.player, rite, random))
        val contract = InvObj(CONTRACT, 3)
        assertEquals(contract, d.resolveRite(f.player, contract, random))
    }

    private fun assertScrolls(obj: InvObj) {
        assertEquals(InvObj(d.SCROLLS, obj.count), obj)
        assertTrue(obj.count in 15..18)
    }

    companion object {
        private const val CONTRACT = "obj.yama_2h_contract"
        private const val KILLS = "varp.total_yama_kills"
        private const val RITE_USED = "varbit.death_charge_scroll_used"

        @JvmStatic @BeforeAll fun cache() = YamaInvFixture.installCache()

        @JvmStatic @AfterAll fun restore() = YamaInvFixture.restoreCache()
    }
}

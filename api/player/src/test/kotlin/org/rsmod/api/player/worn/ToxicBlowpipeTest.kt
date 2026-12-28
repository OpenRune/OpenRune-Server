package org.rsmod.api.player.worn

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.config.refs.params
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.isType

@ResourceLock("ServerCacheManager")
class ToxicBlowpipeTest {
    @Test
    fun `charges pack dart type count and scales onto the loaded pipe`() {
        val charged = ToxicBlowpipe.withCharges(InvObj(ToxicBlowpipe.EMPTY), 7, 1_000, 500)

        assertTrue(charged.isType(ToxicBlowpipe.LOADED))
        assertEquals(7, ToxicBlowpipe.dartType(charged))
        assertEquals(1_000, ToxicBlowpipe.dartCount(charged))
        assertEquals(500, ToxicBlowpipe.scales(charged))
        assertTrue(ToxicBlowpipe.canWield(charged))
        assertEquals(35, ToxicBlowpipe.dartStrength(charged))
    }

    @Test
    fun `ornament charges stay on the ornament variants`() {
        val charged =
            ToxicBlowpipe.withCharges(InvObj(ToxicBlowpipe.EMPTY_ORNAMENT), 9, 10, 10)
        assertTrue(charged.isType(ToxicBlowpipe.LOADED_ORNAMENT))
        assertEquals(28, ToxicBlowpipe.dartStrength(charged))

        val emptied = ToxicBlowpipe.withCharges(charged, 0, 0, 0)
        assertTrue(emptied.isType(ToxicBlowpipe.EMPTY_ORNAMENT))
        assertFalse(ToxicBlowpipe.canWield(emptied))
    }

    @Test
    fun `pipe stays loaded while either darts or scales remain`() {
        val scalesOnly = ToxicBlowpipe.withCharges(InvObj(ToxicBlowpipe.LOADED), 0, 0, 50)
        assertTrue(scalesOnly.isType(ToxicBlowpipe.LOADED))
        assertFalse(ToxicBlowpipe.canWield(scalesOnly))
        assertEquals(0, ToxicBlowpipe.dartStrength(scalesOnly))

        val dartsOnly = ToxicBlowpipe.withCharges(InvObj(ToxicBlowpipe.LOADED), 6, 20, 0)
        assertTrue(dartsOnly.isType(ToxicBlowpipe.LOADED))
        assertFalse(ToxicBlowpipe.canWield(dartsOnly))
    }

    @Test
    fun `consume shot can save a dart and a scale independently`() {
        val pipe = ToxicBlowpipe.withCharges(InvObj(ToxicBlowpipe.LOADED), 6, 5, 5)

        val saved = ToxicBlowpipe.consumeShot(pipe, savedDart = true, saveScale = true)
        assertEquals(5, ToxicBlowpipe.dartCount(saved))
        assertEquals(5, ToxicBlowpipe.scales(saved))

        val spent = ToxicBlowpipe.consumeShot(pipe, savedDart = false, saveScale = false)
        assertEquals(4, ToxicBlowpipe.dartCount(spent))
        assertEquals(4, ToxicBlowpipe.scales(spent))
    }

    @Test
    fun `lost charged pipe expands into empty pipe scales and darts`() {
        val pipe = ToxicBlowpipe.withCharges(InvObj(ToxicBlowpipe.LOADED), 8, 250, 400)
        val drops = ToxicBlowpipe.lostDrops(pipe)!!

        assertEquals(3, drops.size)
        assertTrue(drops[0].isType(ToxicBlowpipe.EMPTY))
        assertTrue(drops[1].isType(ToxicBlowpipe.SCALES))
        assertEquals(400, drops[1].count)
        assertTrue(drops[2].isType("obj.black_dart"))
        assertEquals(250, drops[2].count)
    }

    @Test
    fun `empty pipe is not expanded on death`() {
        assertNull(ToxicBlowpipe.lostDrops(InvObj(ToxicBlowpipe.EMPTY)))
    }

    @Test
    fun `dart strength ignores vars on weapons that are not blowpipes`() {
        val bow = InvObj("obj.venator_bow", vars = 23)
        assertEquals(0, ToxicBlowpipe.dartStrength(bow))
        val charged = ToxicBlowpipe.withCharges(InvObj(ToxicBlowpipe.EMPTY), 7, 1, 1)
        assertEquals(7, ToxicBlowpipe.dartType(charged))
        assertEquals("obj.dragon_dart", ToxicBlowpipe.dart(7)?.obj)
        assertEquals("obj.amethyst_dart", ToxicBlowpipe.dart(9)?.obj)
    }

    @Test
    fun `amethyst darts have their own blowpipe projectile`() {
        val dart = ServerCacheManager.getItem("obj.amethyst_dart".asRSCM(RSCMType.OBJ))!!
        assertEquals("spotanim.amethyst_dart_travel", dart.paramOrNull(params.proj_travel)?.gameval)
        assertEquals("spotanim.amethyst_dart_launch", dart.paramOrNull(params.proj_launch)?.gameval)
        assertEquals("Thrown", dart.weaponCategory.name)
        val proj =
            ServerCacheManager.getProjectile("projanim.toxic_blowpipe".asRSCM(RSCMType.PROJANIM))!!
        assertEquals(142, proj.startHeight)
        assertEquals(105, proj.progress)
    }

    private companion object {
        @JvmStatic
        @BeforeAll
        fun loadCache() {
            ServerCacheManager.init(243).close()
        }
    }
}

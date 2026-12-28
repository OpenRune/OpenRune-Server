package org.rsmod.content.other.special.weapons.scripts.charge

import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.player.worn.ToxicBlowpipe
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.isType

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class ToxicBlowpipeChargingTest {
    class Deps @Inject constructor(val objRepo: ObjRepository)

    private fun GameTestScope.total(obj: String) = player.inv.count(obj)

    private fun GameTestScope.script(deps: Deps) = ToxicBlowpipeCharging(deps.objRepo)

    @Test
    fun GameTestState.`adding scales and darts loads an empty blowpipe without losing items`() =
        runInjectedGameTest(Deps::class) { deps ->
            player.clearInv()
            player.inv[SLOT] = InvObj(ToxicBlowpipe.EMPTY)
            player.inv[1] = InvObj(ToxicBlowpipe.SCALES, 100)
            player.inv[2] = InvObj("obj.dragon_dart", 40)

            val charging = script(deps)
            player.withProtectedAccess { with(charging) { applyScales(inv, SLOT, 80) } }
            player.withProtectedAccess {
                with(charging) { applyDarts(inv, SLOT, ToxicBlowpipe.dart("obj.dragon_dart")!!, 25) }
            }

            val pipe = player.inv[SLOT]!!
            assertTrue(pipe.isType(ToxicBlowpipe.LOADED))
            assertEquals(80, ToxicBlowpipe.scales(pipe))
            assertEquals(25, ToxicBlowpipe.dartCount(pipe))
            assertEquals(7, ToxicBlowpipe.dartType(pipe))
            assertEquals(20, total(ToxicBlowpipe.SCALES))
            assertEquals(15, total("obj.dragon_dart"))
            assertEquals(100, ToxicBlowpipe.scales(pipe) + total(ToxicBlowpipe.SCALES))
            assertEquals(40, ToxicBlowpipe.dartCount(pipe) + total("obj.dragon_dart"))
        }

    @Test
    fun GameTestState.`charging past capacity takes only the remaining space`() =
        runInjectedGameTest(Deps::class) { deps ->
            player.clearInv()
            player.inv[SLOT] =
                ToxicBlowpipe.withCharges(InvObj(ToxicBlowpipe.LOADED), 6, 16_380, 16_380)
            player.inv[1] = InvObj(ToxicBlowpipe.SCALES, 20)
            player.inv[2] = InvObj("obj.rune_dart", 20)

            val charging = script(deps)
            player.withProtectedAccess { with(charging) { applyScales(inv, SLOT, 20) } }
            player.withProtectedAccess {
                with(charging) { applyDarts(inv, SLOT, ToxicBlowpipe.dart("obj.rune_dart")!!, 20) }
            }

            val pipe = player.inv[SLOT]!!
            assertEquals(ToxicBlowpipe.MAX_CHARGES, ToxicBlowpipe.scales(pipe))
            assertEquals(ToxicBlowpipe.MAX_CHARGES, ToxicBlowpipe.dartCount(pipe))
            assertEquals(17, total(ToxicBlowpipe.SCALES))
            assertEquals(17, total("obj.rune_dart"))
        }

    @Test
    fun GameTestState.`unload returns every dart and keeps scales`() =
        runInjectedGameTest(Deps::class) { deps ->
            player.clearInv()
            player.inv[SLOT] = ToxicBlowpipe.withCharges(InvObj(ToxicBlowpipe.LOADED), 5, 75, 200)

            val charging = script(deps)
            player.withProtectedAccess { with(charging) { unloadIntoInv(inv, SLOT) } }

            val pipe = player.inv[SLOT]!!
            assertEquals(0, ToxicBlowpipe.dartCount(pipe))
            assertEquals(200, ToxicBlowpipe.scales(pipe))
            assertEquals(75, total("obj.adamant_dart"))
            assertTrue(pipe.isType(ToxicBlowpipe.LOADED))
        }

    @Test
    fun GameTestState.`uncharge returns darts and scales and empties the pipe`() =
        runInjectedGameTest(Deps::class) { deps ->
            player.clearInv()
            player.inv[SLOT] = ToxicBlowpipe.withCharges(InvObj(ToxicBlowpipe.LOADED), 1, 12, 34)

            val charging = script(deps)
            player.withProtectedAccess { with(charging) { applyUncharge(inv, SLOT) } }

            assertTrue(player.inv[SLOT].isType(ToxicBlowpipe.EMPTY))
            assertEquals(0, ToxicBlowpipe.scales(player.inv[SLOT]))
            assertEquals(0, ToxicBlowpipe.dartCount(player.inv[SLOT]))
            assertEquals(12, total("obj.bronze_dart"))
            assertEquals(34, total(ToxicBlowpipe.SCALES))
        }

    @Test
    fun GameTestState.`dismantle destroys the empty pipe and returns 20000 scales`() =
        runInjectedGameTest(Deps::class) { deps ->
            player.clearInv()
            player.inv[SLOT] = InvObj(ToxicBlowpipe.EMPTY)

            val charging = script(deps)
            player.withProtectedAccess { with(charging) { applyDismantle(inv, SLOT) } }

            assertEquals(0, total(ToxicBlowpipe.EMPTY))
            assertEquals(ToxicBlowpipe.DISMANTLE_SCALES, total(ToxicBlowpipe.SCALES))
        }

    @Test
    fun GameTestState.`unload with a full inventory does not destroy darts`() =
        runInjectedGameTest(Deps::class) { deps ->
            player.clearInv()
            player.inv[SLOT] = ToxicBlowpipe.withCharges(InvObj(ToxicBlowpipe.LOADED), 4, 11, 22)
            for (slot in 1 until player.inv.size) {
                player.inv[slot] = InvObj("obj.bronze_sword")
            }

            val charging = script(deps)
            player.withProtectedAccess { with(charging) { unloadIntoInv(inv, SLOT) } }

            val pipe = player.inv[SLOT]!!
            assertEquals(11, ToxicBlowpipe.dartCount(pipe))
            assertEquals(22, ToxicBlowpipe.scales(pipe))
            assertEquals(0, total("obj.mithril_dart"))
        }

    @Test
    fun GameTestState.`uncharge with a full inventory does not destroy charges`() =
        runInjectedGameTest(Deps::class) { deps ->
            player.clearInv()
            player.inv[SLOT] = ToxicBlowpipe.withCharges(InvObj(ToxicBlowpipe.LOADED), 3, 8, 9)
            for (slot in 1 until player.inv.size) {
                player.inv[slot] = InvObj("obj.bronze_sword")
            }

            val charging = script(deps)
            player.withProtectedAccess { with(charging) { applyUncharge(inv, SLOT) } }

            val pipe = player.inv[SLOT]!!
            assertTrue(pipe.isType(ToxicBlowpipe.LOADED))
            assertEquals(8, ToxicBlowpipe.dartCount(pipe))
            assertEquals(9, ToxicBlowpipe.scales(pipe))
            assertEquals(0, total("obj.steel_dart"))
            assertEquals(0, total(ToxicBlowpipe.SCALES))
        }

    private companion object {
        const val SLOT = 0
    }
}

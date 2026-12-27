package org.rsmod.content.minigames.shadesofmortton

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.events.interact.HeldUEvents
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.table.ShadePyreRow
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class PyreItemsTest {
    @Test
    fun GameTestState.`oil turns logs into pyre logs and too little oil changes nothing`() =
        runInjectedGameTest(Deps::class, null, SacredOil::class) {
            carry(LOGS, "obj.sacred_oil3")
            pour()
            assertEquals(listOf(InvObj(PYRE_LOGS), InvObj("obj.sacred_oil1")), carried())

            carry(LOGS, "obj.sacred_oil1")
            pour()
            assertEquals(listOf(InvObj(LOGS), InvObj("obj.sacred_oil1")), carried())

            carry(LOGS, "obj.sacred_oil2")
            pour()
            assertEquals(listOf(InvObj(PYRE_LOGS), InvObj("obj.vial_empty")), carried())
        }

    @Test
    fun GameTestState.`soaking a batch stops when no vial has enough oil left`() =
        runInjectedGameTest(Deps::class, null, SacredOil::class) {
            carry(LOGS, LOGS, LOGS, LOGS, LOGS, "obj.sacred_oil4", "obj.sacred_oil3")
            val pyre = ShadePyreRow.all().first { it.logs.internalName == LOGS }
            player.withProtectedAccess {
                weakQueue("queue.shade_pyre_soak", 1, SacredOil.Soaking(pyre, logsLeft = 5))
            }
            advance(30)
            assertEquals(3, player.inv.count(PYRE_LOGS))
            assertEquals(2, player.inv.count(LOGS))
            assertEquals(1, player.inv.count("obj.sacred_oil1"))
            assertEquals(1, player.inv.count("obj.vial_empty"))
            assertEquals(7, carried().filterNotNull().size)
        }

    @Test
    fun GameTestState.`a pyre takes its logs and remains once and pays out once`() =
        runInjectedGameTest(Deps::class, null, Pyres::class) { deps ->
            val pyre = standAtPyre()
            carry(PYRE_LOGS, REMAINS, TINDERBOX, PYRE_LOGS, REMAINS)
            player.opLoc1(pyre)
            advance(6)
            val laden = pyre.turnedInto("loc.temple_pyre_bones_logs")
            assertTrue(locExists(laden))
            assertEquals(1, player.inv.count(PYRE_LOGS))
            assertEquals(1, player.inv.count(REMAINS))

            player.opLoc1(laden)
            advance(3)
            player.opLoc1(laden)
            advance(12)
            assertTrue(locExists(pyre))
            assertEquals(1, rewards(deps, pyre))
            assertEquals(1, player.inv.count(PYRE_LOGS))
            assertEquals(1, player.inv.count(REMAINS))
            assertEquals(1, player.inv.count(TINDERBOX))
        }

    @Test
    fun GameTestState.`someone else can neither load nor light a pyre`() =
        runInjectedGameTest(Deps::class, null, Pyres::class) { deps ->
            val pyre = standAtPyre()
            carry(PYRE_LOGS)
            player.opLoc1(pyre)
            advance(6)
            val laid = pyre.turnedInto("loc.temple_pyre_logs")
            assertTrue(locExists(laid))

            val stranger = registerPlayer(player.coords)
            stranger.inv[0] = InvObj(REMAINS)
            stranger.inv[1] = InvObj(TINDERBOX)
            advance(1)
            stranger.opLoc1(laid)
            advance(5)
            assertTrue(locExists(laid))
            assertEquals(1, stranger.inv.count(REMAINS))

            player.inv[0] = InvObj(REMAINS)
            player.opLoc1(laid)
            advance(5)
            val laden = pyre.turnedInto("loc.temple_pyre_bones_logs")
            assertTrue(locExists(laden))
            stranger.opLoc1(laden)
            advance(12)
            assertTrue(locExists(laden))
            assertEquals(0, rewards(deps, pyre))
        }

    private fun GameTestScope.standAtPyre(): BoundLocInfo {
        player.observerUUID = 1
        player.setBaseLevel("stat.firemaking", 99)
        player.setCurrentLevel("stat.firemaking", 99)
        player.placeAt(PYRE.translateX(-1))
        return placeMapLoc(PYRE, "loc.temple_pyre")
    }

    private fun BoundLocInfo.turnedInto(loc: String): BoundLocInfo =
        copy(entity = entity.copy(id = loc.asRSCM(RSCMType.LOC)))

    private fun rewards(deps: Deps, pyre: BoundLocInfo): Int =
        deps.objs.findAll(pyre.coords.translateZ(3)).count()

    private fun GameTestScope.pour() {
        player.withProtectedAccess {
            val vial = checkNotNull(ServerCacheManager.getItem(checkNotNull(inv[1]).id))
            val logs = checkNotNull(ServerCacheManager.getItem(checkNotNull(inv[0]).id))
            publish(HeldUEvents.Type(vial, 1, logs, 0))
        }
        advance(2)
    }

    private fun GameTestScope.carry(vararg objs: String) {
        player.clearInv()
        objs.forEachIndexed { slot, obj -> player.inv[slot] = InvObj(obj) }
    }

    private fun GameTestScope.carried(): List<InvObj?> =
        player.inv.objs.toList().dropLastWhile { it == null }

    class Deps @Inject constructor(val objs: ObjRepository)

    private companion object {
        val PYRE = CoordGrid(3507, 3276)

        const val LOGS = "obj.logs"
        const val PYRE_LOGS = "obj.logs_pyre"
        const val REMAINS = "obj.shade_bones1"
        const val TINDERBOX = "obj.tinderbox"
    }
}

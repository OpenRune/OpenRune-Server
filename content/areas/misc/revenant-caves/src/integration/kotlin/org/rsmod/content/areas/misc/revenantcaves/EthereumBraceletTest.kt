package org.rsmod.content.areas.misc.revenantcaves

import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.areas.misc.revenantcaves.EthereumBracelet.Companion.CHARGED
import org.rsmod.content.areas.misc.revenantcaves.EthereumBracelet.Companion.ETHER
import org.rsmod.content.areas.misc.revenantcaves.EthereumBracelet.Companion.MAX_ETHER
import org.rsmod.content.areas.misc.revenantcaves.EthereumBracelet.Companion.UNCHARGED
import org.rsmod.content.areas.misc.revenantcaves.EthereumBracelet.Companion.absorbsEther
import org.rsmod.game.inv.InvObj

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class EthereumBraceletTest {
    class Deps
    @Inject
    constructor(val bracelet: EthereumBracelet, val objRepo: ObjRepository)

    private fun GameTestScope.run(
        deps: Deps,
        action: EthereumBraceletScript.(ProtectedAccess) -> Unit,
    ) {
        val script = EthereumBraceletScript(deps.bracelet, deps.objRepo)
        player.withProtectedAccess { script.action(this) }
    }

    private fun GameTestScope.charge(deps: Deps) = run(deps) { it.charge(it.inv, SLOT) }

    private fun GameTestScope.uncharge(deps: Deps) = run(deps) { it.removeEther(it.inv, SLOT) }

    private fun GameTestScope.dismantle(deps: Deps) = run(deps) { it.breakApart(it.inv, SLOT) }

    private fun GameTestScope.onFloor(deps: Deps, obj: String): Int {
        val id = InvObj(obj).id
        return deps.objRepo.findAll(player.coords).filter { it.type == id }.sumOf { it.count }
    }

    @Test
    fun GameTestState.`charging moves all ether into the bracelet`() =
        runInjectedGameTest(Deps::class) { deps ->
            player.clearInv()
            player.inv[1] = InvObj(ETHER, 40)
            player.inv[SLOT] = InvObj(UNCHARGED)

            charge(deps)
            charge(deps)

            assertEquals(0, player.inv.count(ETHER))
            assertEquals(0, player.inv.count(UNCHARGED))
            assertEquals(1, player.inv.count(CHARGED))
            assertEquals(40, deps.bracelet.ether(player.inv[SLOT]))
        }

    @Test
    fun GameTestState.`ether that no longer fits stays in the inventory`() =
        runInjectedGameTest(Deps::class) { deps ->
            player.clearInv()
            player.inv[1] = InvObj(ETHER, Int.MAX_VALUE)
            player.inv[SLOT] = InvObj(UNCHARGED)

            charge(deps)
            charge(deps)

            assertEquals(MAX_ETHER, deps.bracelet.ether(player.inv[SLOT]))
            assertEquals(Int.MAX_VALUE - MAX_ETHER, player.inv.count(ETHER))
        }

    @Test
    fun GameTestState.`uncharging twice returns the ether once`() =
        runInjectedGameTest(Deps::class) { deps ->
            player.clearInv()
            player.inv[SLOT] = InvObj(UNCHARGED)
            deps.bracelet.fill(player.inv, SLOT, 500)

            uncharge(deps)
            uncharge(deps)

            assertEquals(500, player.inv.count(ETHER))
            assertEquals(1, player.inv.count(UNCHARGED))
            assertEquals(0, player.inv.count(CHARGED))
        }

    @Test
    fun GameTestState.`ether lands on the floor when the inventory has no room`() =
        runInjectedGameTest(Deps::class) { deps ->
            player.observerUUID = OBSERVER
            player.fillInv()
            player.inv[SLOT] = InvObj(UNCHARGED)
            deps.bracelet.fill(player.inv, SLOT, 500)

            uncharge(deps)

            assertEquals(0, player.inv.count(ETHER))
            assertEquals(500, onFloor(deps, ETHER))
            assertEquals(1, player.inv.count(UNCHARGED))
        }

    @Test
    fun GameTestState.`ether lands on the floor when the stack would overflow`() =
        runInjectedGameTest(Deps::class) { deps ->
            player.observerUUID = OBSERVER
            player.clearInv()
            player.inv[1] = InvObj(ETHER, Int.MAX_VALUE)
            player.inv[SLOT] = InvObj(UNCHARGED)
            deps.bracelet.fill(player.inv, SLOT, 500)

            uncharge(deps)

            assertEquals(Int.MAX_VALUE, player.inv.count(ETHER))
            assertEquals(500, onFloor(deps, ETHER))
        }

    @Test
    fun GameTestState.`dismantling twice pays out once`() =
        runInjectedGameTest(Deps::class) { deps ->
            player.clearInv()
            player.inv[SLOT] = InvObj(UNCHARGED)

            dismantle(deps)
            dismantle(deps)

            assertEquals(0, player.inv.count(UNCHARGED))
            assertEquals(250, player.inv.count(ETHER))
        }

    @Test
    fun GameTestState.`a charged bracelet can't be dismantled`() =
        runInjectedGameTest(Deps::class) { deps ->
            player.clearInv()
            player.inv[SLOT] = InvObj(UNCHARGED)
            deps.bracelet.fill(player.inv, SLOT, 500)

            dismantle(deps)

            assertEquals(500, deps.bracelet.ether(player.inv[SLOT]))
            assertEquals(0, player.inv.count(ETHER))
        }

    @Test
    fun GameTestState.`the worn bracelet absorbs all of a drop or nothing`() =
        runInjectedGameTest(Deps::class) { deps ->
            player.worn[HANDS] = InvObj(UNCHARGED)

            assertFalse(deps.bracelet.absorb(player, 20))
            player.absorbsEther = true
            assertTrue(deps.bracelet.absorb(player, 20))
            assertEquals(20, deps.bracelet.ether(player.worn[HANDS]))

            deps.bracelet.fill(player.worn, HANDS, MAX_ETHER - 30)
            assertFalse(deps.bracelet.absorb(player, 11))
            assertEquals(MAX_ETHER - 10, deps.bracelet.ether(player.worn[HANDS]))
        }

    @Test
    fun GameTestState.`an attack costs one ether and the last one leaves it uncharged`() =
        runInjectedGameTest(Deps::class) { deps ->
            player.worn[HANDS] = InvObj(UNCHARGED)
            deps.bracelet.fill(player.worn, HANDS, 2)

            assertEquals(7, deps.bracelet.shield(player, 30))
            assertEquals(1, deps.bracelet.ether(player.worn[HANDS]))
            assertEquals(7, deps.bracelet.shield(player, 30))
            assertEquals(1, player.worn.count(UNCHARGED))
            assertEquals(30, deps.bracelet.shield(player, 30))
        }

    @Test
    fun GameTestState.`a death in the wilderness takes every bracelet and all ether once`() =
        runInjectedGameTest(Deps::class) { deps ->
            player.clearInv()
            player.inv[1] = InvObj(ETHER, 100)
            player.inv[SLOT] = InvObj(UNCHARGED)
            deps.bracelet.fill(player.inv, SLOT, 500)
            player.worn[HANDS] = InvObj(UNCHARGED)
            deps.bracelet.fill(player.worn, HANDS, 40)

            assertTrue(deps.bracelet.loseOnDeath(player).isEmpty())
            player.setVarBit("varbit.inside_wilderness", 1)
            val lost = deps.bracelet.loseOnDeath(player)

            assertEquals(2, lost.count { deps.bracelet.isUncharged(it) })
            assertEquals(640, lost.filter { it.id == InvObj(ETHER).id }.sumOf { it.count })
            assertEquals(3, lost.size)
            assertTrue(player.inv.isEmpty())
            assertNull(player.worn[HANDS])
            assertTrue(deps.bracelet.loseOnDeath(player).isEmpty())
        }

    private companion object {
        private const val SLOT = 0
        private const val OBSERVER = 606L
        private val HANDS = Wearpos.Hands.slot
    }
}

package org.rsmod.content.areas.misc.revenantcaves

import com.google.inject.AbstractModule
import com.google.inject.multibindings.Multibinder
import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.death.PlayerDeathDrops
import org.rsmod.api.death.PlayerDeathHandling
import org.rsmod.api.death.PlayerDeathPreviewContext
import org.rsmod.api.death.PlayerGraveHook
import org.rsmod.api.death.UntradeableHandling
import org.rsmod.api.player.ironman.PlayerGamemode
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
import org.rsmod.game.inv.isType

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class EthereumBraceletTest {
    class Deps
    @Inject
    constructor(val bracelet: EthereumBracelet, val objRepo: ObjRepository)

    data class DeathDeps @Inject constructor(val deps: Deps, val drops: PlayerDeathDrops)

    private object GraveModule : AbstractModule() {
        override fun configure() {
            Multibinder.newSetBinder(binder(), PlayerGraveHook::class.java)
        }
    }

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
    fun GameTestState.`the death screen shows what a wilderness death then takes`() =
        runInjectedGameTest(DeathDeps::class, GraveModule) { (deps, drops) ->
            player.clearAllInvs()
            player.observerUUID = OBSERVER
            player.inv[1] = InvObj(ETHER, 100)
            player.inv[SLOT] = InvObj(UNCHARGED)
            deps.bracelet.fill(player.inv, SLOT, 500)
            player.worn[HANDS] = InvObj(UNCHARGED)
            deps.bracelet.fill(player.worn, HANDS, 40)
            player.inv[2] = InvObj("obj.coins", 5)
            val context =
                PlayerDeathPreviewContext.create(
                    player = player,
                    protectItem = false,
                    skulled = false,
                    playerKill = false,
                    wildernessLevel = 21,
                    inInstance = false,
                    inRevenantCaves = true,
                    gamemode = PlayerGamemode.NORMAL,
                )
            val handling =
                PlayerDeathHandling(
                    keepCount = 3,
                    dropReceiver = player,
                    dropDuration = 100,
                    revealDelay = 100,
                    supplyPile = false,
                    untradeableHandling = UntradeableHandling.DROP,
                )
            val hooks = setOf(EtherDeathHook(deps.bracelet))

            val preview = drops.selectDrops(player, context, handling, hooks)

            assertEquals(listOf(InvObj("obj.coins", 5)), preview.kept)
            assertEquals(2, preview.lostTradeable.count { deps.bracelet.isUncharged(it) })
            assertEquals(640, preview.lostTradeable.filter { it.isType(ETHER) }.sumOf { it.count })
            assertEquals(3, player.inv.occupiedSpace())
            assertEquals(540, deps.bracelet.ether(player.inv[SLOT]) + deps.bracelet.ether(player.worn[HANDS]))

            val death = drops.selectDrops(player, context, handling, hooks)
            drops.applyDrops(player, death, handling, player.coords)

            assertEquals(preview, death)
            assertEquals(listOf(InvObj("obj.coins", 5)), player.inv.filterNotNull { true })
            assertTrue(player.worn.isEmpty())
            assertEquals(2, onFloor(deps, UNCHARGED))
            assertEquals(640, onFloor(deps, ETHER))
            assertEquals(0, onFloor(deps, CHARGED))

            val outside = mutableListOf(InvObj(ETHER, 100))
            val safe = context.copy(inWilderness = false)
            assertTrue(EtherDeathHook(deps.bracelet).takeLost(outside, safe).isEmpty())
            assertEquals(1, outside.size)
            player.setVarBit("varbit.inside_wilderness", 1)
            assertEquals(1, EtherDeathHook(deps.bracelet).takeLost(outside, safe).size)
        }

    private companion object {
        private const val SLOT = 0
        private const val OBSERVER = 606L
        private val HANDS = Wearpos.Hands.slot
    }
}

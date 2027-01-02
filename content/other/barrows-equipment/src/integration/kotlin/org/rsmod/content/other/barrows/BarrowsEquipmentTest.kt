package org.rsmod.content.other.barrows

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.player.interact.HeldInteractions
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.events.EventBus
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.isType

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class BarrowsEquipmentTest {
    class Deps
    @Inject
    constructor(
        val events: EventBus,
        val held: HeldInteractions,
        val objRepo: ObjRepository,
    )

    private val hand = Wearpos.RightHand.slot

    private fun GameTestScope.reset() {
        player.clearInv()
        player.worn.fillNulls()
        for (stage in BarrowsStage.all) stage.setWear(player, 0)
    }

    private fun GameTestScope.floor(deps: Deps, obj: String): Int {
        val id = obj.asRSCM(RSCMType.OBJ)
        return deps.objRepo.findAll(player.coords).filter { it.type == id }.sumOf { it.count }
    }

    private fun GameTestScope.onRepair(action: BarrowsRepairScript.(ProtectedAccess) -> Unit) {
        player.withProtectedAccess { BarrowsRepairScript().action(this) }
    }

    private fun GameTestScope.dropBroken(deps: Deps, slot: Int, stage: BarrowsStage) {
        val script = BarrowsItemScript(deps.held)
        player.withProtectedAccess { with(script) { dropBroken(slot, stage) } }
    }

    @Test
    fun GameTestState.`a worn item passes every form in turn and stays worn when it breaks`() =
        runInjectedGameTest(Deps::class) { deps ->
            val wear = BarrowsWearScript(deps.events)
            for (pristine in BarrowsStage.all.filter { it.isPristine }) {
                reset()
                player.worn[hand] = InvObj(pristine.type)
                wear.wearDown(player)
                val seen = mutableListOf(checkNotNull(player.worn[hand]).id)
                assertEquals(1, BarrowsStage.of(player.worn[hand])?.lostPoints(player))
                var points = 1
                while (BarrowsStage.of(player.worn[hand])?.isBroken == false) {
                    player.currentMapClock += 90
                    wear.wearDown(player)
                    points++
                    val id = checkNotNull(player.worn[hand]).id
                    if (seen.last() != id) seen += id
                }
                assertEquals(1_000, points)
                assertEquals(5, seen.size)
                assertEquals(pristine.broken.id, seen.last())
                assertEquals(1, player.worn.count { it != null })
            }
        }

    @Test
    fun GameTestState.`repairing takes the price once and never changes the number of items`() =
        runInjectedGameTest(Deps::class) {
            reset()
            val worn = BarrowsStage.all.filterNot { it.isPristine }.take(27)
            worn.forEachIndexed { slot, stage -> player.inv[slot] = InvObj(stage.type) }
            player.inv[27] = InvObj(COINS, 5_000_000)

            onRepair { access ->
                with(access) {
                    val offer = offer(inv.indices.toList(), atStand = false)
                    assertEquals(27, offer.items.size)
                    assertTrue(repair(offer))
                    assertEquals(5_000_000 - offer.price, player.inv.count(COINS))
                    for (slot in worn.indices) {
                        assertEquals(worn[slot].pristine.id, player.inv[slot]?.id)
                    }

                    val before = player.inv.toList()
                    assertFalse(repair(offer))
                    assertEquals(before, player.inv.toList())
                }
            }
        }

    @Test
    fun GameTestState.`a repair without enough coins or without the item changes nothing`() =
        runInjectedGameTest(Deps::class) {
            reset()
            player.inv[0] = InvObj(AXE_BROKEN)
            player.inv[1] = InvObj(HELM_50)
            player.inv[2] = InvObj(COINS, 99_999)
            player.inv[3] = InvObj(AXE_100)
            checkNotNull(BarrowsStage.of(player.inv[3])).setWear(player, 1)
            onRepair { access ->
                with(access) {
                    assertEquals(100, offer(listOf(3), atStand = false).price)
                    val offer = offer(listOf(0), atStand = false)
                    assertEquals(100_000, offer.price)
                    assertFalse(repair(offer))
                    assertEquals(99_999, player.inv.count(COINS))
                    assertTrue(player.inv[0].isType(AXE_BROKEN))

                    player.inv[2] = InvObj(COINS, 1_000_000)
                    player.inv[0] = null
                    assertFalse(repair(offer))
                    assertEquals(1_000_000, player.inv.count(COINS))
                    assertEquals(null, player.inv[0])
                    assertTrue(player.inv[1].isType(HELM_50))
                }
            }
        }

    @Test
    fun GameTestState.`the armour stand is cheaper with a higher smithing level`() =
        runInjectedGameTest(Deps::class) {
            reset()
            player.inv[0] = InvObj(AXE_BROKEN)
            player.setBaseLevel("stat.smithing", 99)
            player.setCurrentLevel("stat.smithing", 99)
            onRepair { access ->
                with(access) {
                    assertEquals(50_500, offer(listOf(0), atStand = true).price)
                    assertEquals(100_000, offer(listOf(0), atStand = false).price)
                }
            }
        }

    @Test
    fun GameTestState.`dropping leaves one broken item on the floor even when it is repeated`() =
        runInjectedGameTest(Deps::class) { deps ->
            reset()
            player.observerUUID = 1
            val stage = checkNotNull(BarrowsStage.of(InvObj(AXE_75)))
            player.inv[3] = InvObj(AXE_75)
            player.inv[4] = InvObj(HELM_50)
            repeat(2) { dropBroken(deps, slot = 3, stage) }
            assertEquals(1, floor(deps, AXE_BROKEN))
            assertEquals(0, floor(deps, AXE_75))
            assertEquals(null, player.inv[3])

            dropBroken(deps, slot = 4, stage)
            assertEquals(1, floor(deps, AXE_BROKEN))
            assertTrue(player.inv[4].isType(HELM_50))
        }

    private companion object {
        const val COINS = "obj.coins"
        const val AXE_100 = "obj.barrows_dharok_weapon_100"
        const val AXE_75 = "obj.barrows_dharok_weapon_75"
        const val AXE_BROKEN = "obj.barrows_dharok_weapon_broken"
        const val HELM_50 = "obj.barrows_dharok_head_50"
    }
}

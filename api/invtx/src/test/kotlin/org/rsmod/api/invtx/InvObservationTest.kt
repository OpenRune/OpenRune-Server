@file:OptIn(UncheckedType::class, InventoryBackingAccess::class)

package org.rsmod.api.invtx

import dev.openrune.types.InventoryServerType
import dev.openrune.types.util.UncheckedType
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.inv.InventoryBackingAccess
import org.rsmod.game.inv.InventoryMutationObserver
import org.rsmod.game.inv.InventoryMutationObserverHolder

@Execution(ExecutionMode.SAME_THREAD)
class InvObservationTest {
    private val player = Player()
    private val events = ArrayList<PlayerInvChangedEvent>()
    private val varsEvents = ArrayList<PlayerInvVarsChangedEvent>()
    private lateinit var bus: EventBus

    @BeforeEach
    fun setUp() {
        cachedInventoryTransactions =
            InvTransactions(
                certLookup = emptyMap(),
                transformLookup = emptyMap(),
                placeholderLookup = emptyMap(),
                stackableLookup = setOf(COINS),
                dummyitemLookup = emptySet(),
            )
        bus = EventBus()
        cachedEventBus = bus
        events.clear()
        varsEvents.clear()
        bus.subscribeUnbound(PlayerInvChangedEvent::class.java) { events += this }
        bus.subscribeUnbound(PlayerInvVarsChangedEvent::class.java) { varsEvents += this }
        InventoryMutationObserverHolder.instance =
            object : InventoryMutationObserver {
                override fun onCleared(
                    player: Player,
                    inventory: Inventory,
                    removed: List<InvObj>,
                ) {
                    player.publishInventoryCleared(inventory, removed)
                }

                override fun onVarsChanged(
                    player: Player,
                    inventory: Inventory,
                    obj: InvObj,
                    previousVars: Int,
                ) {
                    player.publishInventoryVarsChanged(inventory, obj, previousVars)
                }
            }
    }

    @AfterEach
    fun tearDown() {
        cachedEventBus = null
        InventoryMutationObserverHolder.instance = null
        publishing = false
    }

    @Test
    fun `fillNulls publishes inventory losses`() {
        val inv = ownedInventory(COINS to 25, ORE to 2)
        inv.fillNulls()

        assertEquals(1, events.size)
        assertEquals(
            mapOf(COINS to -25, ORE to -2),
            events.single().deltas.associate { it.obj to it.delta },
        )
        assertTrue(inv.isEmpty())
    }

    @Test
    fun `set publishes quantity changes`() {
        val inv = ownedInventory()
        player.inv = inv
        player.invMap.backing[inv.type.id] = inv
        inv.set(0, InvObj(ORE, 1))
        inv.set(0, null)

        assertEquals(2, events.size)
        assertEquals(listOf(InvDelta(inv, ORE, 1)), events[0].deltas)
        assertEquals(listOf(InvDelta(inv, ORE, -1)), events[1].deltas)
        assertTrue(varsEvents.isEmpty())
    }

    @Test
    fun `charge-only vars updates are recorded`() {
        val inv = ownedInventory()
        player.inv = inv
        player.invMap.backing[inv.type.id] = inv
        inv.restoreSlot(0, InvObj(ORE, 1, vars = 4))
        inv.set(0, InvObj(ORE, 1, vars = 3))

        assertTrue(events.isEmpty())
        assertEquals(1, varsEvents.size)
        assertEquals(InvVarsDelta(inv, ORE, 4, 3), varsEvents.single().deltas.single())
    }

    @Test
    fun `login restore slot writes are not item creation`() {
        val inv = ownedInventory()
        InventoryMutationObserverHolder.withoutObservation {
            inv.restoreSlot(0, InvObj(ORE, 1))
            inv.restoreSlot(1, InvObj(COINS, 50))
        }
        inv.restoreSlot(2, InvObj(ORE, 3))

        assertTrue(events.isEmpty())
        assertTrue(varsEvents.isEmpty())
        assertEquals(InvObj(ORE, 1), inv[0])
        assertEquals(InvObj(COINS, 50), inv[1])
    }

    @Test
    fun `transaction commit publishes once`() {
        val inv = ownedInventory()
        player.inv = inv
        player.invMap.backing[inv.type.id] = inv

        val result = player.invAdd(inv, ORE, 2)
        assertTrue(result.success)
        assertEquals(1, events.size)
        assertEquals(listOf(InvDelta(inv, ORE, 2)), events.single().deltas)
    }

    @Test
    fun `owned inventory transactions publish without invMap lookup`() {
        val inv = ownedInventory()

        val result = inv.add(ORE, 2)
        assertTrue(result.success)
        assertEquals(1, events.size)
        assertEquals(listOf(InvDelta(inv, ORE, 2)), events.single().deltas)
    }

    @Test
    fun `unowned inventory transactions are not player item creation`() {
        val inv = Inventory(InventoryServerType(size = 4), arrayOfNulls(4))
        inv.set(0, InvObj(ORE, 1))

        assertTrue(events.isEmpty())
        assertEquals(InvObj(ORE, 1), inv[0])
    }

    @Test
    fun `suppressed fillNulls is not recorded`() {
        val inv = ownedInventory(ORE to 1)
        InventoryMutationObserverHolder.withoutObservation { inv.fillNulls() }

        assertTrue(events.isEmpty())
        assertTrue(inv.isEmpty())
    }

    private fun ownedInventory(vararg objs: Pair<Int, Int>): Inventory {
        val inv = Inventory(InventoryServerType(size = 4), arrayOfNulls(4))
        objs.forEachIndexed { slot, (id, count) -> inv.restoreSlot(slot, InvObj(id, count)) }
        inv.owner = player
        return inv
    }

    private companion object {
        const val ORE = 1
        const val COINS = 995
    }
}

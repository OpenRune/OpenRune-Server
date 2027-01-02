package org.rsmod.api.player.worn

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.util.Wearpos
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertInstanceOf
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.invtx.InvTransactions
import org.rsmod.api.player.events.PlayerWornEvents
import org.rsmod.api.player.events.interact.HeldEquipEvents
import org.rsmod.api.player.lefthand
import org.rsmod.api.player.quiver
import org.rsmod.api.player.righthand
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.PlayerEvent
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.type.getInvObj
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class HeldEquipOpTest {
    @Test
    fun `equip standard obj into empty wearpos`() = withPlayerInit {
        inv.set(4, InvObj("obj.rune_axe"))

        setMaxLevels(this)

        val operations = HeldEquipOp(EventBus(), emptySet())
        val result = operations.equip(this, invSlot = 4, inventory = inv)
        assertInstanceOf<HeldEquipResult.Success>(result)
        assertEquals(Wearpos.RightHand, result.equipWearpos)
        assertEquals(emptyList<Wearpos>(), result.unequipWearpos)
        assertEquals(InvObj("obj.rune_axe"), righthand)
    }

    @Test
    fun `equip standard obj into occupied wearpos`() = withPlayerInit {
        righthand = InvObj("obj.crystal_axe", vars = 32)
        inv.set(4, InvObj("obj.rune_axe"))

        setMaxLevels(this)

        val operations = HeldEquipOp(EventBus(), emptySet())
        val result = operations.equip(this, invSlot = 4, inventory = inv)
        assertInstanceOf<HeldEquipResult.Success>(result)
        assertEquals(Wearpos.RightHand, result.equipWearpos)
        assertEquals(emptyList<Wearpos>(), result.unequipWearpos)
        assertEquals(InvObj("obj.rune_axe"), righthand)
        assertEquals(InvObj("obj.crystal_axe", vars = 32), inv[4])
    }

    @Test
    fun `equip standard obj into occupied wearpos and full inv`() = withPlayerInit {
        righthand = InvObj("obj.crystal_axe", vars = 32)
        repeat(inv.size) { inv.set(it, InvObj("obj.beer"))}
        inv.set(4, InvObj("obj.rune_axe"))

        setMaxLevels(this)

        val operations = HeldEquipOp(EventBus(), emptySet())
        val result = operations.equip(this, invSlot = 4, inventory = inv)
        assertInstanceOf<HeldEquipResult.Success>(result)
        assertEquals(Wearpos.RightHand, result.equipWearpos)
        assertEquals(emptyList<Wearpos>(), result.unequipWearpos)
        assertEquals(InvObj("obj.rune_axe"), righthand)
        assertEquals(InvObj("obj.crystal_axe", vars = 32), inv[4])
    }

    @Test
    fun `equip stackable obj into occupied wearpos`() = withPlayerInit {
        val arrows = InvObj("obj.rune_arrow", count = 50)
        quiver = arrows
        inv.set(4, arrows)

        setMaxLevels(this)

        val events = EventBus()
        val unequips = events.trackUnequips(arrows)

        val operations = HeldEquipOp(events, emptySet())
        val result = operations.equip(this, invSlot = 4, inventory = inv)
        assertInstanceOf<HeldEquipResult.Success>(result)
        assertEquals(Wearpos.Quiver, result.equipWearpos)
        assertEquals(emptyList<Wearpos>(), result.unequipWearpos)
        assertEquals(InvObj("obj.rune_arrow", count = 100), quiver)
        assertNull(inv[4])
        assertEquals(emptyList<PlayerEvent>(), unequips)
    }

    @Test
    fun `equip overflowing stackable obj into occupied wearpos`() = withPlayerInit {
        quiver = InvObj("obj.rune_arrow", count = Int.MAX_VALUE - 5)
        inv.set(4, InvObj("obj.rune_arrow", count = 10))

        setMaxLevels(this)

        val operations = HeldEquipOp(EventBus(), emptySet())
        val result = operations.equip(this, invSlot = 4, inventory = inv)
        assertInstanceOf<HeldEquipResult.Success>(result)
        assertEquals(Wearpos.Quiver, result.equipWearpos)
        assertEquals(emptyList<Wearpos>(), result.unequipWearpos)
        assertEquals(InvObj("obj.rune_arrow", count = Int.MAX_VALUE), quiver)
        assertEquals(InvObj("obj.rune_arrow", count = 5), inv[4])
    }

    @Test
    fun `equip stackable obj into fully occupied wearpos`() = withPlayerInit {
        quiver = InvObj("obj.rune_arrow", count = Int.MAX_VALUE)
        inv.set(4, InvObj("obj.rune_arrow", count = 10))

        setMaxLevels(this)

        val operations = HeldEquipOp(EventBus(), emptySet())
        val result = operations.equip(this, invSlot = 4, inventory = inv)
        assertInstanceOf<HeldEquipResult.Fail.NotEnoughWornSpace>(result)
        assertEquals(InvObj("obj.rune_arrow", count = Int.MAX_VALUE), quiver)
        assertEquals(InvObj("obj.rune_arrow", count = 10), inv[4])
    }

    @Test
    fun `swap stackable obj with fully occupied wearpos`() = withPlayerInit {
        val arrows = InvObj("obj.rune_arrow", count = Int.MAX_VALUE)
        quiver = arrows
        inv.set(4, InvObj("obj.adamant_arrow", count = Int.MAX_VALUE))

        setMaxLevels(this)

        val events = EventBus()
        val unequips = events.trackUnequips(arrows)
        val operations = HeldEquipOp(events, emptySet())
        val result = operations.equip(this, invSlot = 4, inventory = inv)
        assertInstanceOf<HeldEquipResult.Success>(result)
        assertEquals(Wearpos.Quiver, result.equipWearpos)
        assertEquals(emptyList<Wearpos>(), result.unequipWearpos)
        assertEquals(InvObj("obj.adamant_arrow", count = Int.MAX_VALUE), quiver)
        assertEquals(arrows, inv[4])
        val arrowType = getInvObj(arrows)
        assertEquals(
            listOf(
                HeldEquipEvents.Unequip(this, Wearpos.Quiver, arrowType),
                PlayerWornEvents.Unequip(this, arrowType, Wearpos.Quiver),
            ),
            unequips,
        )
    }

    @Test
    fun `fail swap stackable obj with fully occupied wearpos`() = withPlayerInit {
        quiver = InvObj("obj.rune_arrow", count = Int.MAX_VALUE)
        inv.set(3, InvObj("obj.rune_arrow", count = 50))
        inv.set(4, InvObj("obj.adamant_arrow", count = Int.MAX_VALUE))

        setMaxLevels(this)

        val operations = HeldEquipOp(EventBus(), emptySet())
        val result = operations.equip(this, invSlot = 4, inventory = inv)
        assertInstanceOf<HeldEquipResult.Fail.NotEnoughWornSpace>(result)
        assertEquals(InvObj("obj.rune_arrow", count = Int.MAX_VALUE), quiver)
        assertEquals(InvObj("obj.rune_arrow", count = 50), inv[3])
        assertEquals(InvObj("obj.adamant_arrow", count = Int.MAX_VALUE), inv[4])
    }

    @Test
    fun `equip two-handed obj into occupied left and right hand`() = withPlayerInit {
        righthand = InvObj("obj.abyssal_whip")
        lefthand = InvObj("obj.crystal_shield", vars = 24)
        inv.set(4, InvObj("obj.dragon_claws"))

        setMaxLevels(this)

        val operations = HeldEquipOp(EventBus(), emptySet())
        val result = operations.equip(this, invSlot = 4, inventory = inv)
        assertInstanceOf<HeldEquipResult.Success>(result)
        assertEquals(Wearpos.RightHand, result.equipWearpos)
        assertEquals(listOf(Wearpos.LeftHand), result.unequipWearpos)
        assertEquals(InvObj("obj.dragon_claws"), righthand)
        assertEquals(InvObj("obj.abyssal_whip"), inv[4])
        assertEquals(InvObj("obj.crystal_shield", vars = 24), inv[0])
    }

    @Test
    fun `equip two-handed obj into occupied left and right hand with full inv`() = withPlayerInit {
        righthand = InvObj("obj.abyssal_whip")
        lefthand = InvObj("obj.crystal_shield", vars = 24)
        repeat(inv.size) { inv.set(it, InvObj("obj.beer"))}
        inv.set(4, InvObj("obj.dragon_claws"))

        setMaxLevels(this)

        val operations = HeldEquipOp(EventBus(), emptySet())
        val result = operations.equip(this, invSlot = 4, inventory = inv)
        assertInstanceOf<HeldEquipResult.Fail.NotEnoughInvSpace>(result)
        assertEquals(InvObj("obj.dragon_claws"), inv[4])
        assertEquals(InvObj("obj.abyssal_whip"), righthand)
        assertEquals(InvObj("obj.crystal_shield", vars = 24), lefthand)
    }

    @Test
    fun `equip two-handed obj into occupied left and right hand with 1 inv space`() = withPlayerInit {
        righthand = InvObj("obj.abyssal_whip")
        lefthand = InvObj("obj.crystal_shield", vars = 24)
        repeat(inv.size) { inv.set(it, InvObj("obj.beer"))}
        inv.set(4, InvObj("obj.dragon_claws"))
        inv.set(3, null)

        setMaxLevels(this)

        val operations = HeldEquipOp(EventBus(), emptySet())
        val result = operations.equip(this, invSlot = 4, inventory = inv)
        assertInstanceOf<HeldEquipResult.Success>(result)
        assertEquals(Wearpos.RightHand, result.equipWearpos)
        assertEquals(listOf(Wearpos.LeftHand), result.unequipWearpos)
        assertEquals(InvObj("obj.dragon_claws"), righthand)
        assertEquals(InvObj("obj.abyssal_whip"), inv[4])
        assertEquals(InvObj("obj.crystal_shield", vars = 24), inv[3])
    }

    private fun EventBus.trackUnequips(item: InvObj): List<PlayerEvent> {
        val unequips = mutableListOf<PlayerEvent>()
        subscribeKeyed(HeldEquipEvents.Unequip::class.java, getInvObj(item).contentGroup.toLong()) {
            unequips += this
        }
        subscribeUnbound(PlayerWornEvents.Unequip::class.java) { unequips += this }
        return unequips
    }

    private fun withPlayerInit(action: Player.() -> Unit) {
        val player = Player()
        player.inv = inventory("inv.inv")
        player.worn = inventory("inv.worn")
        player.action()
    }

    private fun inventory(name: String): Inventory {
        val type = checkNotNull(ServerCacheManager.getInventory(name.asRSCM()))
        return Inventory(type, arrayOfNulls(type.size))
    }

    private fun setMaxLevels(player: Player) {
        for (stat in ServerCacheManager.getStats().values) {
            player.statMap.setBaseLevel(stat.internalName, stat.maxLevel.toByte())
            player.statMap.setCurrentLevel(stat.internalName, stat.maxLevel.toByte())
        }
    }

    companion object {
        private val TRANSACTIONS =
            Class.forName("org.rsmod.api.invtx.InvTransactionsScriptKt")
                .getDeclaredField("cachedInventoryTransactions")
                .apply { isAccessible = true }
        private var previousTransactions: Any? = null

        @BeforeAll
        @JvmStatic
        fun loadCache() {
            previousTransactions = TRANSACTIONS.get(null)
            ServerCacheManager.init(242).close()
            TRANSACTIONS.set(null, InvTransactions.from())
        }

        @AfterAll
        @JvmStatic
        fun restoreTransactions() {
            TRANSACTIONS.set(null, previousTransactions)
        }
    }
}

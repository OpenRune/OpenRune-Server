package org.rsmod.content.skills.fishing

import dev.openrune.ServerCacheManager
import dev.openrune.types.ItemServerType
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.attr.AttributeKey
import org.rsmod.api.player.events.interact.HeldBanksideEvents
import org.rsmod.api.player.events.interact.HeldObjEvents
import org.rsmod.api.player.events.skilling.SkillingActionCompleteEvent
import org.rsmod.api.player.events.skilling.SkillingActionContext
import org.rsmod.api.player.events.skilling.SkillingProductSource
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.skills.fishing.scripts.FishBarrelScript
import org.rsmod.content.skills.fishing.scripts.TackleBoxScript
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory

/* Obj transaction system is not thread-safe. */
@Execution(ExecutionMode.SAME_THREAD)
class FishingContainerConservationTest {
    @Test
    fun GameTestState.`28 sharks into 27 free slots leave one in the barrel`() =
        runGameTest(FishBarrelScript::class) {
            seedBarrel(28)
            player.clearInv()
            player.inv[0] = InvObj(BARREL, 1)

            emptyIntoInventory()

            assertEquals(27, player.inv.count(SHARK))
            assertEquals(1, stored())
        }

    @Test
    fun GameTestState.`repeated empty actions conserve every shark`() =
        runGameTest(FishBarrelScript::class) {
            seedBarrel(28)
            player.clearInv()
            player.inv[0] = InvObj(BARREL, 1)

            emptyIntoInventory()
            emptyIntoInventory()
            assertEquals(27, player.inv.count(SHARK))
            assertEquals(1, stored())

            for (slot in 1..27) player.inv[slot] = null
            emptyIntoInventory()

            assertEquals(1, player.inv.count(SHARK))
            assertEquals(0, stored())
        }

    @Test
    fun GameTestState.`an aerial fish is stored once a catch, and never when it is gone or lost`() =
        runGameTest(FishBarrelScript::class) {
            player.clearInv()
            player.inv[0] = InvObj(BARREL, 1)
            player.inv[1] = InvObj(EEL, 1)

            completeCatch(EEL, count = 0)
            assertEquals(0, storedOf(EEL))
            assertEquals(1, player.inv.count(EEL))

            repeat(2) { completeCatch(EEL, count = 1) }
            assertEquals(1, storedOf(EEL))
            assertEquals(0, player.inv.count(EEL))
        }

    @Test
    fun GameTestState.`an aerial fish stays in the inventory when the barrel is full`() =
        runGameTest(FishBarrelScript::class) {
            seedBarrel(28)
            player.clearInv()
            player.inv[0] = InvObj(BARREL, 1)
            player.inv[1] = InvObj(EEL, 1)

            completeCatch(EEL, count = 1)
            player.withProtectedAccess { opHeld1(0) }
            advance()

            assertEquals(28, stored())
            assertEquals(0, storedOf(EEL))
            assertEquals(1, player.inv.count(EEL))
        }

    @Test
    fun GameTestState.`a full bank keeps the barrel contents`() =
        runGameTest(FishBarrelScript::class) {
            seedBarrel(10)
            val bank = fullBank()

            emptyIntoBank()
            emptyIntoBank()

            assertEquals(10, stored())
            assertEquals(0, bank.count(SHARK))
        }

    @Test
    fun GameTestState.`a bank stack overflow keeps the remainder in the barrel`() =
        runGameTest(FishBarrelScript::class) {
            seedBarrel(10)
            val bank = smallBank(tabMain = 1)
            bank[0] = InvObj(SHARK, Int.MAX_VALUE - 4)

            emptyIntoBank()
            emptyIntoBank()

            assertEquals(Int.MAX_VALUE, bank.count(SHARK))
            assertEquals(6, stored())
        }

    @Test
    fun GameTestState.`a bank with room takes the whole barrel`() =
        runGameTest(FishBarrelScript::class) {
            seedBarrel(10)
            val bank = smallBank(tabMain = 0)

            emptyIntoBank()
            assertEquals(1, player.vars["varbit.bank_tab_main"])
            emptyIntoBank()

            assertEquals(10, bank.count(SHARK))
            assertEquals(0, stored())
            assertEquals(1, player.vars["varbit.bank_tab_main"])
        }

    @Test
    fun GameTestState.`a later fish type still stacks after an earlier one cannot be banked`() =
        runGameTest(FishBarrelScript::class) {
            seedBarrel(10)
            player.clearInv()
            player.inv[0] = InvObj(BARREL, 1)
            for (slot in 1..3) player.inv[slot] = InvObj(TUNA, 1)
            player.withProtectedAccess { opHeld1(0) }
            advance()
            check(stored() == 10 && storedOf(TUNA) == 3) { "Barrel not seeded with sharks then tuna." }
            player.setVarBit("varbit.bank_capacity", 1)
            player.setVarBit("varbit.bank_tab_main", 1)
            val bank = player.invMap.getOrPut("inv.bank")
            bank[0] = InvObj(TUNA, 10)

            emptyIntoBank()
            emptyIntoBank()

            assertEquals(13, bank.count(TUNA))
            assertEquals(0, bank.count(SHARK))
            assertEquals(10, stored())
            assertEquals(0, storedOf(TUNA))
        }

    @Test
    fun GameTestState.`empty into a full inventory moves nothing`() =
        runGameTest(TackleBoxScript::class) {
            openBox(freeSlots = 0)
            box[0] = InvObj(BAIT, 50)
            box[1] = InvObj(HARPOON, 1)

            repeat(2) { press(EMPTY) }

            assertEquals(50, box.count(BAIT))
            assertEquals(1, box.count(HARPOON))
            assertEquals(0, player.inv.count(BAIT))
            assertEquals(0, player.inv.count(HARPOON))
        }

    @Test
    fun GameTestState.`empty into a partly full inventory conserves every item`() =
        runGameTest(TackleBoxScript::class) {
            openBox(freeSlots = 1)
            box[0] = InvObj(HARPOON, 1)
            box[1] = InvObj(ROD, 1)
            box[2] = InvObj(POT, 1)
            box[3] = InvObj(BAIT, 50)

            repeat(2) { press(EMPTY) }

            for ((name, total) in mapOf(HARPOON to 1, ROD to 1, POT to 1, BAIT to 50)) {
                assertEquals(total.toLong(), combined(name))
            }
            assertTrue(player.inv.isFull())
        }

    @Test
    fun GameTestState.`empty into a full inventory still merges a stack behind a blocked item`() =
        runGameTest(TackleBoxScript::class) {
            openBox(freeSlots = 0)
            player.inv[1] = InvObj(BAIT, 10)
            box[0] = InvObj(HARPOON, 1)
            box[1] = InvObj(BAIT, 50)

            repeat(2) { press(EMPTY) }

            assertEquals(60, player.inv.count(BAIT))
            assertEquals(0, box.count(BAIT))
            assertEquals(1, box.count(HARPOON))
            assertEquals(0, player.inv.count(HARPOON))
        }

    @Test
    fun GameTestState.`empty returns old fish chunks when inventory space becomes available`() =
        runGameTest(TackleBoxScript::class) {
            openBox(freeSlots = 0)
            val chunks = "obj.fish_chunks"
            box[0] = InvObj(chunks, 5)

            press(EMPTY)

            assertEquals(5, box.count(chunks))
            assertEquals(0, player.inv.count(chunks))

            player.inv[1] = null
            repeat(2) { press(EMPTY) }

            assertEquals(0, box.count(chunks))
            assertEquals(5, player.inv.count(chunks))
        }

    @Test
    fun GameTestState.`fill moves supported items into a box with room`() =
        runGameTest(TackleBoxScript::class) {
            openBox(freeSlots = 27)
            player.inv[1] = InvObj(ROD, 1)
            player.inv[2] = InvObj(BAIT, 20)
            val offcuts = "obj.brut_fish_cuts"
            player.inv[3] = InvObj(offcuts, 3)

            press(FILL)

            assertEquals(1, box.count(ROD))
            assertEquals(20, box.count(BAIT))
            assertEquals(3, box.count(offcuts))
            assertEquals(0, player.inv.count(ROD) + player.inv.count(BAIT) + player.inv.count(offcuts))
        }

    @Test
    fun GameTestState.`fill refuses a new kind past the distinct limit but stacks an existing one`() =
        runGameTest(TackleBoxScript::class) {
            openBox(freeSlots = 27)
            check(box.size > DISTINCT_LIMIT) { "Tackle box smaller than its distinct limit." }
            box[0] = InvObj(FEATHER, 5)
            fillerTypes(DISTINCT_LIMIT - 1).forEachIndexed { i, type -> box[i + 1] = InvObj(type, 1) }
            player.inv[1] = InvObj(FEATHER, 7)
            player.inv[2] = InvObj(BAIT, 100)

            repeat(2) { press(FILL) }

            assertEquals(12, box.count(FEATHER))
            assertEquals(0, player.inv.count(FEATHER))
            assertEquals(0, box.count(BAIT))
            assertEquals(100, player.inv.count(BAIT))
        }

    @Test
    fun GameTestState.`fill past a full stack conserves the overflow`() =
        runGameTest(TackleBoxScript::class) {
            openBox(freeSlots = 27)
            box[0] = InvObj(BAIT, Int.MAX_VALUE - 5)
            player.inv[1] = InvObj(BAIT, 10)

            repeat(2) { press(FILL) }

            assertEquals(Int.MAX_VALUE, box.count(BAIT))
            assertEquals(5, player.inv.count(BAIT))
        }

    private fun GameTestScope.seedBarrel(count: Int) {
        var remaining = count
        while (remaining > 0) {
            val round = minOf(remaining, 27)
            player.clearInv()
            player.inv[0] = InvObj(BARREL, 1)
            for (slot in 1..round) player.inv[slot] = InvObj(SHARK, 1)
            player.withProtectedAccess { opHeld1(0) }
            advance()
            remaining -= round
        }
        check(stored() == count) { "Barrel seeded with ${stored()} instead of $count." }
    }

    private fun GameTestScope.completeCatch(obj: String, count: Int) {
        val type = checkNotNull(ServerCacheManager.getItem(obj))
        val product =
            SkillingActionContext.Product(
                skill = "stat.fishing",
                item = obj,
                count = count,
                experienceGranted = 0.0,
                source = SkillingProductSource.Fishing(type),
            )
        eventBus.publish(SkillingActionCompleteEvent(player, product))
    }

    private fun GameTestScope.stored(): Int =
        player.attr.getOrPut(BARREL_ATTR) { mutableMapOf() }[SHARK] ?: 0

    private fun GameTestScope.storedOf(name: String): Int =
        player.attr.getOrPut(BARREL_ATTR) { mutableMapOf() }[name] ?: 0

    private fun GameTestScope.fullBank(): Inventory {
        val bank = player.invMap.getOrPut("inv.bank")
        check(bank.size > BANK_CAPACITY) { "Bank has no physical slots beyond the logical capacity." }
        player.setVarBit("varbit.bank_capacity", BANK_CAPACITY)
        player.setVarBit("varbit.bank_tab_main", BANK_CAPACITY)
        fillerTypes(BANK_CAPACITY).forEachIndexed { i, type -> bank[i] = InvObj(type, 1) }
        return bank
    }

    private fun GameTestScope.smallBank(tabMain: Int): Inventory {
        player.setVarBit("varbit.bank_capacity", BANK_CAPACITY)
        player.setVarBit("varbit.bank_tab_main", tabMain)
        return player.invMap.getOrPut("inv.bank")
    }

    private fun GameTestScope.fillerTypes(count: Int): List<ItemServerType> {
        val types =
            findObjType { it.internalName != SHARK && it.internalName !in SUPPORTED && !it.isCert }
                .take(count)
                .toList()
        check(types.size == count) { "Cache has too few obj types for $count fillers." }
        return types
    }

    private fun GameTestScope.emptyIntoInventory() {
        val barrel = checkNotNull(player.inv[0])
        val type = checkNotNull(ServerCacheManager.getItem(barrel.id))
        // The cache exposes no op4; this tests only the existing consumer.
        player.withProtectedAccess { publish(HeldObjEvents.Op4(0, barrel, type, inv)) }
        advance()
    }

    private fun GameTestScope.emptyIntoBank() {
        val type = checkNotNull(ServerCacheManager.getItem(BARREL))
        eventBus.publish(HeldBanksideEvents.Type(player, 0, type))
    }

    private val GameTestScope.box: Inventory
        get() = player.invMap.getOrPut("inv.tackle_box")

    private fun GameTestScope.openBox(freeSlots: Int) {
        player.clearAllInvs()
        player.inv[0] = InvObj("obj.tackle_box", 1)
        val junk = firstObjType { !it.isStackable && !it.isCert && it.internalName !in SUPPORTED }
        for (slot in 1 until 28 - freeSlots) player.inv[slot] = InvObj(junk, 1)
        player.withProtectedAccess { opHeld1(0) }
        advance()
    }

    private fun GameTestScope.press(component: String) {
        player.ifButton(ServerCacheManager.fromComponent(component))
        advance()
    }

    private fun GameTestScope.combined(name: String): Long =
        player.inv.count(name).toLong() + box.count(name).toLong()

    private companion object {
        const val BARREL = "obj.fish_barrel_open"
        const val SHARK = "obj.raw_shark"
        const val TUNA = "obj.raw_tuna"
        const val EEL = "obj.aerial_fishing_mottled_eel"
        const val BAIT = "obj.fishing_bait"
        const val FEATHER = "obj.feather"
        const val HARPOON = "obj.harpoon"
        const val ROD = "obj.fishing_rod"
        const val POT = "obj.lobster_pot"
        const val DISTINCT_LIMIT = 35
        const val BANK_CAPACITY = 5
        const val FILL = "component.tackle_box_main:fill"
        const val EMPTY = "component.tackle_box_main:empty"
        val SUPPORTED = setOf(BAIT, FEATHER, HARPOON, ROD, POT)
        val BARREL_ATTR = AttributeKey<MutableMap<String, Int>>(persistenceKey = "fish_barrel")
    }
}

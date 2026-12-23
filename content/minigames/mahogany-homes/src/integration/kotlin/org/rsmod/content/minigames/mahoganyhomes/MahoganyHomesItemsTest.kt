package org.rsmod.content.minigames.mahoganyhomes

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.table.MahoganyHomesSuppliesRow
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.other.planksack.PlankSackModule
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.type.cert
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class MahoganyHomesItemsTest {
    @Test
    fun GameTestState.`building takes its planks once and nothing without enough of them`() =
        runGameTest(ContractHouseScript::class) {
            startWork(table = HotspotState.EMPTY)
            val table = placeMapLoc(HOUSE.translateX(1), "loc.con_contract_varrock_north_hotspot1")

            carry(InvObj(HAMMER), InvObj(SAW), *planks(3))
            player.opLoc4(table)
            advance(3)
            assertEquals(HotspotState.EMPTY, player.hotspotState(TABLE))
            assertEquals(3, player.inv.count(PLANK))

            carry(InvObj(HAMMER), InvObj(SAW), *planks(9))
            player.opLoc4(table)
            player.opLoc4(table)
            advance(3)
            player.opLoc4(table)
            advance(3)
            assertEquals(BUILT_WITH_OAK, player.hotspotState(TABLE))
            assertEquals(5, player.inv.count(PLANK))
            assertEquals(11 - 4, player.inv.occupiedSpace())
        }

    @Test
    fun GameTestState.`planks in the sack count towards the furniture`() =
        runInjectedGameTest(
            PlayerItemStorage::class,
            PlankSackModule(),
            ContractHouseScript::class,
        ) { storage ->
            InvVirtualStorageHolder.instance = storage
            startWork(table = HotspotState.EMPTY)
            val table = placeMapLoc(HOUSE.translateX(1), "loc.con_contract_varrock_north_hotspot1")
            carry(InvObj(HAMMER), InvObj(SAW), InvObj("obj.plank_sack"), *planks(1))
            player.setVarBit("varbit.plank_sack_oak", 5)
            player.opLoc4(table)
            advance(3)
            assertEquals(BUILT_WITH_OAK, player.hotspotState(TABLE))
            assertEquals(2, player.vars["varbit.plank_sack_oak"])
        }

    @Test
    fun GameTestState.`a repair takes one plank or one steel bar and needs both tools`() =
        runGameTest(ContractHouseScript::class) {
            startWork(table = HotspotState.UNTOUCHED, clock = HotspotState.BROKEN)
            val clock = placeMapLoc(HOUSE.translateX(1), "loc.con_contract_varrock_north_hotspot2")
            carry(InvObj(HAMMER), *planks(2))
            player.opLoc3(clock)
            advance(3)
            assertEquals(2, player.inv.count(PLANK))

            carry(InvObj(HAMMER), InvObj(SAW), *planks(2))
            player.opLoc3(clock)
            advance(3)
            player.opLoc3(clock)
            advance(3)
            assertEquals(HotspotState.REPAIRED, player.hotspotState(CLOCK))
            assertEquals(1, player.inv.count(PLANK))
        }

    @Test
    fun GameTestState.`finished work is rewarded once`() =
        runInjectedGameTest(ContractVisits::class, null) { visits ->
            startWork(table = HotspotState.EMPTY)
            player.withProtectedAccess { assertFalse(with(visits) { finishContract() }) }
            player.setHotspotState(TABLE, BUILT_WITH_OAK)
            player.withProtectedAccess { assertTrue(with(visits) { finishContract() }) }
            player.withProtectedAccess { assertFalse(with(visits) { finishContract() }) }
            assertEquals(3, player.carpenterPoints)
            assertEquals(1, player.contractsCompleted)
        }

    @Test
    fun GameTestState.`a reward costs its points only when it is handed over`() =
        runGameTest {
            player.carpenterPoints = 49
            player.fillInv()
            player.withProtectedAccess { assertFalse(buyReward(CRATE_SLOT)) }
            assertEquals(49, player.carpenterPoints)

            player.clearInv()
            player.withProtectedAccess { assertTrue(buyReward(CRATE_SLOT)) }
            player.withProtectedAccess { assertFalse(buyReward(CRATE_SLOT)) }
            player.withProtectedAccess { assertFalse(buyReward(slot = 8)) }
            assertEquals(24, player.carpenterPoints)
            assertEquals(1, player.inv.count(CRATE))
            assertEquals(1, player.inv.occupiedSpace())
        }

    @Test
    fun GameTestState.`a crate is swapped for its supplies or stays shut`() =
        runGameTest {
            val first = MahoganyHomesSuppliesRow.all().first()
            val noted = cert(first.objGameval).gameval
            val amount = first.rolls.first()

            player.fillInv()
            player.inv[3] = InvObj(CRATE)
            random.next = 0
            player.withProtectedAccess { openAllSupplyCrates() }
            assertEquals(0, player.inv.count(CRATE))
            assertEquals(amount, player.inv.count(noted))
            assertEquals(27, player.inv.count("obj.beer"))

            carry(InvObj(CRATE), InvObj(noted, Int.MAX_VALUE - amount + 1))
            random.next = 0
            player.withProtectedAccess { openAllSupplyCrates() }
            assertEquals(1, player.inv.count(CRATE))
            assertEquals(Int.MAX_VALUE - amount + 1, player.inv.count(noted))
        }

    private fun GameTestScope.startWork(table: Int, clock: Int = HotspotState.UNTOUCHED) {
        player.placeAt(HOUSE)
        player.startContract(tierId = 2, clientId = BOB, layout = 0)
        player.setHotspotState(TABLE, table)
        player.setHotspotState(CLOCK, clock)
        player.enterHouse(BOB)
    }

    private fun GameTestScope.carry(vararg objs: InvObj) {
        player.clearInv()
        objs.forEachIndexed { slot, obj -> player.inv[slot] = obj }
    }

    private fun planks(count: Int): Array<InvObj> = Array(count) { InvObj(PLANK) }

    private companion object {
        val HOUSE = CoordGrid(0, 50, 50, 20, 20)

        const val BOB = 1
        const val TABLE = 0
        const val CLOCK = 1
        const val BUILT_WITH_OAK = 6
        const val CRATE_SLOT = 5

        const val HAMMER = "obj.hammer"
        const val SAW = "obj.poh_saw"
        const val PLANK = "obj.plank_oak"
        const val CRATE = "obj.construction_supply_crate"
    }
}

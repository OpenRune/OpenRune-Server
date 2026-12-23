package org.rsmod.content.areas.misc.fossilisland

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.table.MuseumCampBuildingRow
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class FossilItemsTest {
    @Test
    fun GameTestState.`the tool crate only hands out what is missing`() =
        runInjectedGameTest(FossilCleaning::class, null, FossilCleaning::class) { cleaning ->
            carry(InvObj("obj.trowel"))
            player.worn[HANDS] = InvObj("obj.leather_gloves")
            repeat(2) { run { with(cleaning) { takeKit() } } }
            assertEquals(4, player.inv.occupiedSpace())
            for (obj in listOf("obj.trowel", "obj.rockpick", "obj.specimen_brush", "obj.leather_boots")) {
                assertEquals(1, player.inv.count(obj), obj)
            }
        }

    @Test
    fun GameTestState.`every unidentified fossil becomes one fossil of its size`() =
        runInjectedGameTest(FossilCleaning::class, null, FossilCleaning::class) { cleaning ->
            carry(*TOOLS, InvObj(SMALL), InvObj(LARGE), InvObj("obj.fossil_small_2"), InvObj(RARE))
            run { with(cleaning) { startCleaning(slot = 4) } }
            advance(ticks = 2)
            assertEquals(1, player.inv.count(LARGE), "cleaned without gloves and boots")

            player.worn[HANDS] = InvObj("obj.leather_gloves")
            player.worn[FEET] = InvObj("obj.leather_boots")
            run { with(cleaning) { startCleaning(slot = 4) } }
            advance(ticks = 30)
            val sizes = (3..6).map { Fossils.of(player.inv[it]) }
            assertTrue(sizes.all { it != null && it.identified })
            assertEquals(0, sizes[0]?.size)
            assertTrue(sizes[1]?.size in listOf(Fossils.LARGE, Fossils.PLANT))
            assertEquals("obj.fossil_small_2", sizes[2]?.fossilGameval)
            assertEquals(3, sizes[3]?.size)
            assertEquals(7, player.inv.occupiedSpace())
        }

    @Test
    fun GameTestState.`fossils move between the storage and the inventory without loss`() =
        runInjectedGameTest(FossilStorage::class, null, FossilStorage::class) { storage ->
            val fossil = checkNotNull(Fossils.of(InvObj(SMALL)))
            carry(*Array(10) { InvObj(SMALL) }, InvObj(LARGE), InvObj("obj.logs"))
            run { with(storage) { deposit(fossil, 4) } }
            assertEquals(6 to 4, player.inv.count(SMALL) to player.vars[SMALL_STORAGE])

            run { with(storage) { depositAll() } }
            assertEquals(0 to 10, player.inv.count(SMALL) to player.vars[SMALL_STORAGE])
            assertEquals(1, player.inv.occupiedSpace())

            carry(*Array(25) { InvObj("obj.logs") })
            run { with(storage) { withdraw(fossil, Int.MAX_VALUE) } }
            assertEquals(3 to 7, player.inv.count(SMALL) to player.vars[SMALL_STORAGE])
            run { with(storage) { withdrawAll() } }
            assertEquals(3 to 7, player.inv.count(SMALL) to player.vars[SMALL_STORAGE])

            player.setVarBit(SMALL_STORAGE, 1022)
            run { with(storage) { deposit(fossil, Int.MAX_VALUE) } }
            assertEquals(2 to 1023, player.inv.count(SMALL) to player.vars[SMALL_STORAGE])
        }

    @Test
    fun GameTestState.`the collector pays for the fossils it takes and no others`() =
        runInjectedGameTest(FossilCollector::class, null, FossilCollector::class) { collector ->
            fun trade(group: FossilCollector.TradeGroup, amount: Int): Int {
                var traded = -1
                run { with(collector) { traded = exchange(group, amount) } }
                return traded
            }

            carry(InvObj(SMALL), InvObj("obj.fossil_small_3"), InvObj("obj.fossil_plant_1"), InvObj(RARE))
            assertEquals(0, trade(FossilCollector.TradeGroup.Large, 10))
            assertEquals(1, trade(FossilCollector.TradeGroup.Small, 1))
            assertEquals(1, trade(FossilCollector.TradeGroup.Small, 50))
            assertEquals(0, trade(FossilCollector.TradeGroup.Small, 50))
            assertEquals(1, trade(FossilCollector.TradeGroup.Medium, 50))
            assertEquals(400, player.inv.count(NUMULITE))
            assertEquals(1, player.inv.count(RARE))

            carry(InvObj(NUMULITE, Int.MAX_VALUE), InvObj(RARE))
            assertEquals(0, trade(FossilCollector.TradeGroup.Rare, 1))
            assertEquals(1, player.inv.count(RARE))
        }

    @Test
    fun GameTestState.`Peter rewards a finished section once and only with room for it`() =
        runInjectedGameTest(FossilPeter::class, null, FossilPeter::class) { peter ->
            var given = false
            carry(*Array(24) { InvObj("obj.logs") })
            run { with(peter) { given = giveReward(IslandTaskSection.MuseumCamp) } }
            assertFalse(given)
            assertEquals(0, player.inv.count(SMALL))

            carry()
            run { with(peter) { given = giveReward(IslandTaskSection.MuseumCamp) } }
            assertTrue(given)
            run { with(peter) { given = giveReward(IslandTaskSection.MuseumCamp) } }
            assertFalse(given)
            assertEquals(5, player.inv.count(SMALL))
        }

    @Test
    fun GameTestState.`a camp building takes its materials once`() =
        runInjectedGameTest(CampBuilding::class, null, CampBuilding::class) { camp ->
            val well = MuseumCampBuildingRow.all().single { it.builtVarbit == "varbit.fossil_well" }
            player.setBaseLevel("stat.construction", 22)
            player.setCurrentLevel("stat.construction", 22)
            val materials =
                arrayOf(
                    InvObj("obj.hammer"),
                    InvObj("obj.nails_iron", 12),
                    InvObj("obj.rope"),
                    InvObj("obj.bucket_empty"),
                    InvObj("obj.plank_oak"),
                )
            carry(*materials)
            run { with(camp) { build(well) } }
            advance(ticks = 4)
            assertEquals(0, player.vars["varbit.fossil_well"])
            assertEquals(5, player.inv.occupiedSpace())

            carry(*materials, InvObj("obj.plank_oak"), InvObj("obj.plank_oak"))
            repeat(2) {
                run { with(camp) { build(well) } }
                advance(ticks = 4)
            }
            assertEquals(1, player.vars["varbit.fossil_well"])
            assertEquals(7, player.inv.count("obj.nails_iron"))
            assertEquals(1, player.inv.count("obj.plank_oak"))
            assertEquals(3, player.inv.occupiedSpace())
        }

    @Test
    fun GameTestState.`the machine takes one bone at a time`() =
        runInjectedGameTest(BoneGrinder::class, null, BoneGrinder::class) { grinder ->
            val loc = placeMapLoc(CoordGrid(3769, 3868, 1), "loc.fossil_lab_bone_grinder")
            carry(InvObj("obj.fossil_enriched_bone_small"), InvObj("obj.fossil_enriched_bone_medium"))
            val before = player.statMap.getXP("stat.prayer")
            run { with(grinder) { feed(loc) } }
            advance(ticks = 8)
            assertEquals(0, player.inv.occupiedSpace())
            assertEquals(1500, player.statMap.getXP("stat.prayer") - before)
        }

    private fun GameTestScope.carry(vararg objs: InvObj) {
        player.clearInv()
        for ((slot, obj) in objs.withIndex()) player.inv[slot] = obj
    }

    private fun GameTestScope.run(block: suspend ProtectedAccess.() -> Unit) {
        player.ifClose()
        advance(ticks = 1)
        player.withProtectedAccess(block)
        advance(ticks = 1)
    }

    private companion object {
        const val HANDS = 9
        const val FEET = 10

        const val SMALL = "obj.fossil_small_unid"
        const val LARGE = "obj.fossil_large_unid"
        const val RARE = "obj.fossil_rare_unid"
        const val NUMULITE = "obj.fossil_numulite"
        const val SMALL_STORAGE = "varbit.fossil_storage_small_unid"
        val TOOLS =
            arrayOf(
                InvObj("obj.trowel"),
                InvObj("obj.rockpick"),
                InvObj("obj.specimen_brush"),
            )
    }
}

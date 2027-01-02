package org.rsmod.content.minigames.stealingvaluables

import com.google.inject.AbstractModule
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.droptable.toml.DropTableTomlResolver
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.table.StealingValuablesHouseRow
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.drops.toml.ContentDropTableTomlResolver
import org.rsmod.game.area.AreaIndex
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class StealingValuablesTest {
    @Test
    fun GameTestState.`owners lock up, send visitors out and return before the next one leaves`() =
        runHouseTest { deps ->
            val victor = deps.houses.all.first { it.number == 2 }
            player.placeAt(victor.home)
            deps.cycle.start(victor)

            advanceTo(deps, HousePhase.Vacant)
            assertTrue(deps.locs.findLoc(victor.door, HouseCycle.LOCKED_DOOR))
            advance(ticks = 2)
            assertEquals(victor.outside, player.coords)

            val vacantTicks = advanceTo(deps, HousePhase.Occupied)
            assertTrue(vacantTicks in 285..325) { "Vacant for $vacantTicks ticks" }
            assertTrue(deps.locs.findLoc(victor.door, HouseCycle.OPEN_DOOR))
            assertNotEquals(victor.number, deps.cycle.house.number)

            advanceTo(deps, HousePhase.Vacant)
            val owner = owners.first { it.type.gameval == victor.ownerGameval }
            assertTrue(deps.houses.isInside(victor, owner.coords))
        }

    @Test
    fun GameTestState.`one key opens the door once and thieves who are caught keep a tenth`() =
        runHouseTest { deps ->
            val house = breakIn(deps, keys = 3, valuables = 100)
            assertEquals(2, player.inv.count(HOUSE_KEY))
            assertEquals(house.door, player.coords)

            player.opLoc1(placeMapLoc(house.spots.first(), CHEST))
            advanceTo(deps, HousePhase.OwnerReturning)
            val stolen = player.haul
            assertTrue(stolen in 28..32) { "Stole $stolen" }
            assertEquals(100 + stolen, player.inv.count(VALUABLE))

            advanceTo(deps, HousePhase.Occupied)
            advance(ticks = 10)
            assertFalse(player.brokeIn)
            assertEquals(house.outside, player.coords)
            assertEquals(100 + stolen - stolen * 9 / 10, player.inv.count(VALUABLE))
        }

    @Test
    fun GameTestState.`leaving through the window keeps everything`() =
        runHouseTest { deps ->
            val house = breakIn(deps, keys = 1, valuables = 0)
            assertEquals(0, player.inv.count(HOUSE_KEY))
            for (slot in 0 until player.inv.size) player.inv.set(slot, InvObj("obj.beer_glass"))
            val chest = placeMapLoc(house.spots.first(), CHEST)
            player.opLoc1(chest)
            advance(ticks = 12)
            assertEquals(0, player.haul)

            player.inv.set(5, null)
            player.inv.set(6, null)
            player.shiningSpot = 1
            player.opLoc1(chest)
            advance(ticks = 2)
            assertEquals(14, player.haul)
            assertEquals(0, player.shiningSpot)
            advance(ticks = 28)
            val stolen = player.haul
            assertTrue(stolen > 14)
            assertEquals(stolen, player.inv.count(VALUABLE))

            player.opLoc1(placeMapLoc(house.window, WINDOW, LocShape.WallStraight))
            advance(ticks = 20)
            assertEquals(house.escape, player.coords)
            assertFalse(player.brokeIn)
            assertEquals(stolen, player.inv.count(VALUABLE))
        }

    @Test
    fun GameTestState.`valuables and coins always change hands together`() =
        runHouseTest {
            player.inv.set(0, InvObj(VALUABLE, 100))
            assertEquals(40, player.sellValuables(requested = 40, price = 55))
            assertEquals(60, player.inv.count(VALUABLE))
            assertEquals(2_200, player.inv.count(OrianaScript.COINS))

            assertEquals(60, player.sellValuables(requested = 1_000, price = 55))
            assertEquals(0, player.inv.count(VALUABLE))
            assertEquals(5_500, player.inv.count(OrianaScript.COINS))

            player.inv.set(0, InvObj(VALUABLE, 100))
            player.inv.set(1, InvObj(OrianaScript.COINS, Int.MAX_VALUE - 150))
            assertEquals(2, player.sellValuables(requested = 100, price = 55))
            assertEquals(98, player.inv.count(VALUABLE))
            assertEquals(Int.MAX_VALUE - 40, player.inv.count(OrianaScript.COINS))

            for (slot in 1 until player.inv.size) player.inv.set(slot, InvObj("obj.beer_glass"))
            assertNull(player.sellValuables(requested = 10, price = 55))
            assertEquals(98, player.inv.count(VALUABLE))
            assertEquals(98, player.sellValuables(requested = 98, price = 55))
            assertEquals(5_390, player.inv.count(OrianaScript.COINS))
        }

    class Deps
    @Inject
    constructor(
        val cycle: HouseCycle,
        val houses: Houses,
        val locs: LocRepository,
        private val areas: AreaIndex,
    ) {
        /** Only the rooms between the front door and the window. */
        fun registerAreas() {
            for (house in houses.all) {
                val area = listOf(house.area.id.toShort())
                for (x in house.home.x - 6..house.home.x + 3) {
                    for (z in minOf(house.door.z - 9, house.window.z)..house.door.z) {
                        areas.registerAll(CoordGrid(x, z), area.iterator())
                    }
                }
            }
        }
    }

    private lateinit var owners: List<Npc>

    private fun GameTestScope.breakIn(
        deps: Deps,
        keys: Int,
        valuables: Int,
    ): StealingValuablesHouseRow {
        val house = deps.houses.all.first { it.number == 2 }
        deps.cycle.start(house)
        advanceTo(deps, HousePhase.Vacant)
        advanceUntil({ !deps.cycle.isOwnerNear() })

        player.setBaseLevel(THIEVING, 99)
        player.setCurrentLevel(THIEVING, 99)
        player.inv.set(0, InvObj(HOUSE_KEY, keys))
        if (valuables > 0) player.inv.set(1, InvObj(VALUABLE, valuables))
        player.placeAt(house.outside)
        val door = locAt(house.door, HouseCycle.LOCKED_DOOR)
        player.opLoc1(door)
        player.opLoc1(door)
        advance()
        player.opLoc1(door)
        advance(ticks = 4)
        return house
    }

    private fun GameTestScope.advanceTo(deps: Deps, phase: HousePhase): Int {
        var ticks = 0
        advanceUntil({ deps.cycle.phase == phase || ticks++ < 0 })
        return ticks
    }

    private fun GameTestScope.locAt(coords: CoordGrid, loc: String): BoundLocInfo {
        val type = checkNotNull(ServerCacheManager.getObject(loc.asRSCM(RSCMType.LOC)))
        return BoundLocInfo(checkNotNull(findLoc(coords, type)), type)
    }

    private fun GameTestState.runHouseTest(body: GameTestScope.(Deps) -> Unit) =
        runInjectedGameTest(Deps::class, LootModule, BurglaryScript::class) { deps ->
            player.clearAllInvs()
            deps.registerAreas()
            owners = deps.houses.all.map { spawnNpc(it.home, it.owner) }
            body(deps)
            // All tests share one map.
            owners.forEach { npcRepo.del(it, Int.MAX_VALUE) }
        }

    private object LootModule : AbstractModule() {
        override fun configure() {
            bind(DropTableTomlResolver::class.java).to(ContentDropTableTomlResolver::class.java)
        }
    }

    private companion object {
        const val CHEST = "loc.varlamore_thieving_house_chest04"
        const val WINDOW = "loc.varlamore_thieving_house_window_multi"
    }
}

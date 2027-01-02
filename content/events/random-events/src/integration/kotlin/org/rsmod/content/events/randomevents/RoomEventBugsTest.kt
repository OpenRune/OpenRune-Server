package org.rsmod.content.events.randomevents

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.interact.LocUInteractions
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Npc
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocInfo
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class RoomEventBugsTest {
    @Test
    fun GameTestState.`the drill demon holds the player on the mat and takes the next order`() =
        runBugTest { deps ->
            start(deps.drill)
            val room = checkNotNull(deps.visits.roomOf(player))
            val mats =
                DrillDemonRandomEvent.MATS.mapIndexed { index, mat ->
                    placeRoomLoc(room, MAT_TILES[index], mat)
                }

            repeat(2) { turn ->
                val mat = mats[turn]
                player.placeAt(mat.coords.translate(0, 1))
                advance(ticks = 1)
                player.opLoc1(mat)
                advance(ticks = 3)
                advanceUntil({ player.isDelayed })
                advance(ticks = 3)
                assertEquals(mat.coords, player.coords)
                assertTrue(player.isDelayed)
                advanceUntil({ player.ui.containsModal("interface.chat_left") })
                finishDialogue()
                assertFalse(player.isDelayed)
            }
        }

    @Test
    fun GameTestState.`four right exercises in a row pay one camo piece on a full inventory`() =
        runBugTest { deps ->
            start(deps.drill)
            val room = checkNotNull(deps.visits.roomOf(player))
            val mats =
                DrillDemonRandomEvent.MATS.mapIndexed { index, mat ->
                    placeRoomLoc(room, MAT_TILES[index], mat)
                }
            player.fillInv()
            val filled = player.inv.objs.toList()

            repeat(4) {
                val mat = mats[deps.drill.wantedMat(player)]
                player.placeAt(mat.coords)
                advance(ticks = 1)
                player.opLoc1(mat)
                advanceUntil({ player.isDelayed })
                advanceUntil({ player.ui.containsModal("interface.chat_left") })
                finishDialogue()
            }

            assertFalse(deps.visits.inRoom(player))
            assertEquals(START, player.coords)
            assertEquals(filled, player.inv.objs.toList())
            assertEquals(1, deps.ground(START, listOf("obj.drill_top")))
            assertEquals(0, player.vars["varbit.macro_drilldemon_post_1"])
        }

    @Test
    fun GameTestState.`five right coffins pay once on a full inventory and leave no coffin`() =
        runBugTest { deps ->
            start(deps.gravedigger)
            val room = checkNotNull(deps.visits.roomOf(player))
            val graves =
                GravediggerRandomEvent.GRAVES.mapIndexed { index, grave ->
                    placeRoomLoc(room, GRAVE_TILES[index], grave)
                }
            val leo = room.npcs.first { it.isType(GravediggerRandomEvent.LEO) }
            graves.forEach { take(it) }
            player.ifClose()
            val homes = deps.gravedigger.homes(player)
            for ((coffin, grave) in homes.withIndex()) {
                val empty = emptied(graves[grave], GravediggerRandomEvent.EMPTY_GRAVES[grave])
                bury(deps.locU, empty, GravediggerRandomEvent.COFFINS[coffin])
            }
            assertEquals(0, coffins())
            player.fillInv()
            val filled = player.inv.objs.toList()

            player.withProtectedAccess { with(deps.gravedigger) { talk(leo) } }
            finishDialogue()
            advance(ticks = 2)

            assertFalse(deps.visits.inRoom(player))
            assertEquals(START, player.coords)
            assertEquals(filled, player.inv.objs.toList())
            val pieces = deps.ground(START, ZOMBIE_OUTFIT)
            val emotes = EventOutfits.ZOMBIE_EMOTES.count { player.vars[it.varbit] == 1 }
            assertTrue((pieces == 2 && emotes == 0) || (pieces == 0 && emotes == 1))
        }

    @Test
    fun GameTestState.`coffins move one at a time and none leaves the graveyard`() =
        runBugTest { deps ->
            start(deps.gravedigger)
            val room = checkNotNull(deps.visits.roomOf(player))
            val graves =
                GravediggerRandomEvent.GRAVES.mapIndexed { index, grave ->
                    placeRoomLoc(room, GRAVE_TILES[index], grave)
                }

            take(graves[0])
            take(graves[0])
            assertEquals(1, coffins())

            take(graves[1])
            assertEquals(2, coffins())

            val empty = emptied(graves[0])
            bury(deps.locU, empty, GravediggerRandomEvent.COFFINS[1])
            assertEquals(1, coffins())

            deps.visits.leave(player)
            assertEquals(0, coffins())
        }

    @Test
    fun GameTestState.`a full inventory leaves the coffin in its grave`() = runBugTest { deps ->
        start(deps.gravedigger)
        val room = checkNotNull(deps.visits.roomOf(player))
        val grave = placeRoomLoc(room, GRAVE_TILES[0], GravediggerRandomEvent.GRAVES[0])
        player.fillInv()

        take(grave)
        assertEquals(0, coffins())

        player.inv[0] = null
        take(grave)
        assertEquals(1, coffins())
    }

    @Test
    fun GameTestState.`headstones can be read before and after all coffins are taken`() =
        runBugTest { deps ->
            start(deps.gravedigger)
            val room = checkNotNull(deps.visits.roomOf(player))
            val graves =
                GravediggerRandomEvent.GRAVES.mapIndexed { index, grave ->
                    placeRoomLoc(room, GRAVE_TILES[index], grave)
                }
            val stones =
                GravediggerRandomEvent.GRAVESTONES.mapIndexed { index, stone ->
                    placeRoomLoc(room, STONE_TILES[index], stone)
                }

            stones.forEach { read(it) }
            graves.forEach { take(it) }
            assertEquals(graves.size, coffins())
            stones.forEach { read(it) }
        }

    private fun GameTestScope.start(event: RandomEvent) {
        val npc = spawnNpc(player.coords.translate(1, 0), npcType(event.npc))
        player.withProtectedAccess { with(event) { interact(npc) } }
        finishDialogue()
        advance(ticks = 2)
    }

    /** A room reads the map locs of the square it copies, which the test world leaves empty. */
    private fun GameTestScope.placeRoomLoc(
        room: EventVisits.Room,
        tile: CoordGrid,
        type: String,
    ): BoundLocInfo {
        val static = placeMapLoc(tile, type)
        val info = LocInfo(static.layer, room.region.normal[tile], static.entity)
        return BoundLocInfo(info, checkNotNull(ServerCacheManager.getObject(static.id)))
    }

    private fun npcType(symbol: String) =
        checkNotNull(ServerCacheManager.getNpc(symbol.asRSCM(RSCMType.NPC)))

    private fun GameTestScope.coffins(): Int =
        GravediggerRandomEvent.COFFINS.sumOf { player.inv.count(it) }

    private fun GameTestScope.take(grave: BoundLocInfo) {
        player.placeAt(grave.coords.translate(0, -1))
        advance(ticks = 1)
        player.opLoc1(grave)
        advance(ticks = 6)
    }

    private fun GameTestScope.read(stone: BoundLocInfo) {
        player.placeAt(stone.coords.translate(0, -1))
        advance(ticks = 1)
        player.opLoc1(stone)
        advance(ticks = 6)
        assertModalOpen("interface.gravedigger_gravestone")
        player.ifClose()
    }

    private fun GameTestScope.emptied(
        grave: BoundLocInfo,
        into: String = GravediggerRandomEvent.EMPTY_GRAVES[0],
    ): BoundLocInfo {
        val empty = into.asRSCM(RSCMType.LOC)
        val type = checkNotNull(ServerCacheManager.getObject(empty))
        val spawned = findLocs(grave.coords).single { it.id == empty && it.coords == grave.coords }
        return BoundLocInfo(spawned, type)
    }

    private fun GameTestScope.bury(uses: LocUInteractions, grave: BoundLocInfo, coffin: String) {
        val locType = checkNotNull(ServerCacheManager.getObject(grave.id))
        val objType = checkNotNull(ServerCacheManager.getItem(coffin.asRSCM(RSCMType.OBJ)))
        val slot = player.inv.indexOfFirst { it?.id == objType.id }
        player.withProtectedAccess {
            uses.interactOp(this, grave, grave, locType, objType, inv, slot)
        }
        advance(ticks = 2)
    }

    private fun GameTestState.runBugTest(body: GameTestScope.(Deps) -> Unit) =
        runInjectedGameTest(
            Deps::class,
            null,
            RandomEvents::class,
            EventVisits::class,
            DrillDemonRandomEvent::class,
            GravediggerRandomEvent::class,
        ) { deps ->
            player.placeAt(START)
            for (x in -1..1) {
                for (z in -1..1) {
                    allocZoneCollision(START.translate(x * 8, z * 8))
                }
            }
            player.clearAllInvs()
            player.observerUUID = 1L
            body(deps)
        }

    class Deps
    @Inject
    constructor(
        val visits: EventVisits,
        val drill: DrillDemonRandomEvent,
        val gravedigger: GravediggerRandomEvent,
        val locU: LocUInteractions,
        val objs: ObjRepository,
    ) {
        fun ground(tile: CoordGrid, symbols: List<String>): Int {
            val ids = symbols.map { it.asRSCM(RSCMType.OBJ) }
            return objs.findAll(tile).count { it.type in ids }
        }
    }

    private companion object {
        val START = CoordGrid(0, 50, 50, 20, 20)
        val ZOMBIE_OUTFIT =
            listOf(
                "obj.macro_digger_shirt",
                "obj.macro_digger_legs",
                "obj.macro_digger_mask",
                "obj.macro_digger_gloves",
                "obj.macro_digger_boots",
            )
        val MAT_TILES =
            listOf(
                CoordGrid(3160, 4820, 0),
                CoordGrid(3162, 4820, 0),
                CoordGrid(3164, 4820, 0),
                CoordGrid(3166, 4820, 0),
            )
        val STONE_TILES =
            listOf(
                CoordGrid(1924, 5003, 0),
                CoordGrid(1926, 5003, 0),
                CoordGrid(1928, 5003, 0),
                CoordGrid(1930, 5003, 0),
                CoordGrid(1932, 5003, 0),
            )
        val GRAVE_TILES =
            listOf(
                CoordGrid(1924, 4996, 0),
                CoordGrid(1926, 4999, 0),
                CoordGrid(1928, 4996, 0),
                CoordGrid(1930, 4999, 0),
                CoordGrid(1932, 4996, 0),
            )
    }
}

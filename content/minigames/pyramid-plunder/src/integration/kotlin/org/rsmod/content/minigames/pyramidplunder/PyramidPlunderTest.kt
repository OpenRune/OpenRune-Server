package org.rsmod.content.minigames.pyramidplunder

import jakarta.inject.Inject
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.fail
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.registry.obj.ObjRegistry
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.NpcList
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class PyramidPlunderTest {
    @Test
    fun GameTestState.`starting takes the player to the first room and shuffles the doors`() =
        runPlunderTest { deps ->
            startRun(deps, doors = listOf(3, 0, 0, 0, 0, 0, 0, 0))

            assertEquals(PlunderRooms.first.entry, player.coords)
            assertEquals(1, player.plunderRoomNumber)
            assertEquals(2, player.vars["varbit.ntk_current_room_level"])
            assertEquals(21, player.vars["varbit.ntk_thieving_required"])
            assertEquals(3, deps.doors.tombDoor(room = 1))
            assertTrue(player.speartrapArmed)
        }

    @Test
    fun GameTestState.`the timer starts counting two ticks into the run`() =
        runPlunderTest { deps ->
            startRun(deps)
            assertEquals(0, player.plunderTicks)

            advance(ticks = 3)
            assertEquals(3, player.plunderTicks)
        }

    @Test
    fun GameTestState.`leaving resets the room but not which one it was`() =
        runPlunderTest { deps ->
            startRun(deps)
            player.withProtectedAccess {
                with(deps.runs) { enterRoom(PlunderRooms.byNumber(2)!!) }
            }
            player.setPyramidDoor(0, PYRAMID_DOOR_OPEN)
            player.speartrapArmed = false
            player.sarcophagusState = SARCOPHAGUS_OPEN

            player.withProtectedAccess { with(deps.runs) { leave() } }

            assertFalse(player.isPlundering)
            assertNull(player.plunderRoom)
            assertEquals(2, player.plunderRoomNumber)
            assertEquals(2, player.vars["varbit.ntk_current_room_level"])
            assertEquals(21, player.vars["varbit.ntk_thieving_required"])
            assertTrue(player.speartrapArmed)
            assertEquals(SARCOPHAGUS_CLOSED, player.sarcophagusState)
            assertEquals(PYRAMID_DOOR_CLOSED, player.vars["varbit.ntk_outside_door1_state"])
        }

    @Test
    fun GameTestState.`five minutes end the run in front of the northern door`() =
        runPlunderTest { deps ->
            startRun(deps)

            advance(PlunderRuns.RUN_TICKS - 5)
            assertTrue(player.isPlundering)

            advance(ticks = 10)
            assertFalse(player.isPlundering)
            assertEquals(0, player.plunderTicks)
            assertEquals(PlunderRooms.OUTSIDE, player.coords)
        }

    @Test
    fun GameTestState.`the right door leads to the next room and resets the containers`() =
        runPlunderTest { deps ->
            startRun(deps, doors = List(8) { 0 })
            player.setUrnState(0, URN_OPEN)
            player.chestLooted = true

            openDoor(0, SUCCESS)

            assertEquals(2, player.plunderRoomNumber)
            assertEquals(PlunderRooms.byNumber(2)!!.entry, player.coords)
            assertEquals(URN_CLOSED, player.urnState(0))
            assertFalse(player.chestLooted)
            assertFalse(player.isDoorOpened(0))
        }

    @Test
    fun GameTestState.`the fourth door always leads onwards after three dead ends`() =
        runPlunderTest { deps ->
            startRun(deps, doors = List(8) { 3 })
            openDoor(0, SUCCESS)
            openDoor(1, SUCCESS)
            openDoor(3 - 1, SUCCESS)
            assertEquals(1, player.plunderRoomNumber)

            setTombDoors(deps, door = 0)
            openDoor(3, SUCCESS)

            assertEquals(2, player.plunderRoomNumber)
        }

    @Test
    fun GameTestState.`an opened dead end leads onwards once the doors have moved`() =
        runPlunderTest { deps ->
            startRun(deps, doors = List(8) { 3 })
            openDoor(0, SUCCESS)
            assertEquals(1, player.plunderRoomNumber)
            val xp = player.statMap.getFineXP(THIEVING)

            setTombDoors(deps, door = 0)
            openDoor(0)

            assertEquals(2, player.plunderRoomNumber)
            assertEquals(xp, player.statMap.getFineXP(THIEVING))
        }

    @Test
    fun GameTestState.`the next room needs an unboosted thieving level`() =
        runPlunderTest { deps ->
            player.setBaseLevel(THIEVING, 30)
            player.setCurrentLevel(THIEVING, 40)
            startRun(deps, doors = List(8) { 0 })

            openDoor(0, SUCCESS)

            assertFalse(player.isDoorOpened(0))
            assertEquals(1, player.plunderRoomNumber)
        }

    @Test
    fun GameTestState.`an urn pays one artefact and cannot be looted twice`() =
        runPlunderTest { deps ->
            startRun(deps)
            val urn = place("loc.ntk_urn_type1_multi_1")

            random.next = SUCCESS
            player.opLoc1(urn)
            advance(ticks = 6)
            assertEquals(URN_OPEN, player.urnState(0))
            assertEquals(1, artefacts())

            player.opLoc1(urn)
            advanceUntilMessage("You have already looted this.")
            assertEquals(1, player.inv.objs.count { it != null })
        }

    @Test
    fun GameTestState.`the snake in an urn bites and poisons`() = runPlunderTest { deps ->
        startRun(deps)
        player.setBaseLevel(HITPOINTS, 99)
        player.setCurrentLevel(HITPOINTS, 99)

        random.next = FAILURE
        player.opLoc1(place("loc.ntk_urn_type1_multi_1"))
        advance(ticks = 6)

        assertEquals(98, player.statMap.getCurrentLevel(HITPOINTS).toInt())
        assertEquals(6, player.vars["varp.poison_severity"])
        assertEquals(URN_CLOSED, player.urnState(0))
        assertEquals(0, artefacts())
    }

    @Test
    fun GameTestState.`checking an urn first pays the same experience in total`() =
        runPlunderTest { deps ->
            startRun(deps)
            player.inv.set(0, InvObj("obj.snake_flute", 1))
            val urn = place("loc.ntk_urn_type1_multi_1")
            val before = player.statMap.getFineXP(THIEVING)

            random.next = SUCCESS
            player.opLoc2(urn)
            advance(ticks = 6)
            assertEquals(URN_SNAKE, player.urnState(0))
            val checkXp = player.statMap.getFineXP(THIEVING) - before

            player.opLoc3(urn)
            advance(ticks = 6)
            assertEquals(URN_SNAKE_CHARMED, player.urnState(0))

            random.next = SUCCESS
            player.opLoc1(urn)
            advance(ticks = 6)
            val totalXp = player.statMap.getFineXP(THIEVING) - before

            assertEquals(URN_OPEN, player.urnState(0))
            assertEquals(checkXp * 3, totalXp)
        }

    @Test
    fun GameTestState.`an artefact that does not fit falls to the floor`() =
        runPlunderTest { deps ->
            startRun(deps)
            fillPack()
            val chest = place("loc.ntk_golden_chest_multi")

            random.next = SUCCESS
            random.then = NO_ROLL
            player.opLoc1(chest)
            advance(ticks = 4)

            assertTrue(player.chestLooted)
            assertEquals(28, player.inv.count("obj.bones"))
            assertEquals(1, deps.objs.findAll(player.coords).count())
        }

    @Test
    fun GameTestState.`scarabs take hitpoints and experience but not the artefact`() =
        runPlunderTest { deps ->
            startRun(deps)
            player.setBaseLevel(HITPOINTS, 99)
            player.setCurrentLevel(HITPOINTS, 79)
            val chest = place("loc.ntk_golden_chest_multi")
            val xp = player.statMap.getFineXP(THIEVING)

            random.next = FAILURE
            random.then = NO_ROLL
            player.opLoc1(chest)
            advance(ticks = 2)

            assertEquals(76, player.statMap.getCurrentLevel(HITPOINTS).toInt())
            assertEquals(xp, player.statMap.getFineXP(THIEVING))
            assertEquals(1, artefacts())
            assertTrue(deps.npcs.any { it.type.isType(PlunderMonsters.SCARAB_SWARM) })

            player.withProtectedAccess { with(deps.runs) { leave() } }
            assertFalse(deps.npcs.any { it.type.isType(PlunderMonsters.SCARAB_SWARM) })
        }

    @Test
    fun GameTestState.`finding the sceptre ends the run and pays exactly one`() =
        runPlunderTest { deps ->
            startRun(deps)
            val chest = place("loc.ntk_golden_chest_multi")

            player.rollSceptre(found = true)
            random.next = SUCCESS
            random.then = NO_ROLL
            player.opLoc1(chest)
            advance(ticks = 4)

            assertFalse(player.isPlundering)
            assertEquals(PlunderRooms.OUTSIDE, player.coords)
            assertEquals(1, player.inv.count("obj.pharaohs_sceptre"))
            assertEquals(1, player.inv.objs.count { it != null })
        }

    @Test
    fun GameTestState.`a sceptre found with a full pack waits outside`() =
        runPlunderTest { deps ->
            startRun(deps)
            fillPack()
            val chest = place("loc.ntk_golden_chest_multi")

            player.rollSceptre(found = true)
            random.next = SUCCESS
            random.then = NO_ROLL
            player.opLoc1(chest)
            advance(ticks = 4)

            assertEquals(0, player.inv.count("obj.pharaohs_sceptre"))
            assertEquals(1, deps.objs.findAll(PlunderRooms.OUTSIDE).count())
        }

    @Test
    fun GameTestState.`one click pushes a sarcophagus open and hands over its artefact`() =
        runPlunderTest { deps ->
            startRun(deps)
            player.setBaseLevel(STRENGTH, 60)
            player.setCurrentLevel(STRENGTH, 60)
            val xp = player.statMap.getXP(STRENGTH)

            random.next = FAILURE
            random.then = SUCCESS
            random.then = NO_MUMMY
            player.opLoc1(place("loc.ntk_sarcophagus_multi"))
            advance()
            assertFalse(player.sarcophagusPushed)
            advance(ticks = 8)
            assertTrue(player.sarcophagusPushed)
            assertEquals(SARCOPHAGUS_CLOSED, player.sarcophagusState)

            advance()
            assertEquals(SARCOPHAGUS_OPENING, player.sarcophagusState)
            assertEquals(xp + 20, player.statMap.getXP(STRENGTH))
            advance(ticks = 4)
            assertEquals(0, artefacts())

            advance()
            assertEquals(SARCOPHAGUS_OPEN, player.sarcophagusState)
            assertFalse(player.sarcophagusPushed)
            assertEquals(1, artefacts())
            assertFalse(deps.npcs.any { npc -> PlunderMonsters.MUMMIES.any(npc.type::isType) })
        }

    private fun GameTestState.runPlunderTest(body: GameTestScope.(Deps) -> Unit) =
        runInjectedGameTest(
            Deps::class,
            LootModule,
            PlunderRunScript::class,
            TombDoorScript::class,
            UrnScript::class,
            GoldenChestScript::class,
            SarcophagusScript::class,
        ) { deps ->
            player.clearAllInvs()
            player.observerUUID = 1
            player.rollSceptre(found = false)
            player.setBaseLevel(THIEVING, 99)
            player.setCurrentLevel(THIEVING, 99)
            for (room in listOf(1, 2)) allocZoneCollision(PlunderRooms.byNumber(room)!!.entry)
            allocZoneCollision(PlunderRooms.OUTSIDE)
            body(deps)
        }

    private fun GameTestScope.startRun(deps: Deps, doors: List<Int> = List(8) { 0 }) {
        doors.forEach { random.next = it }
        player.withProtectedAccess { with(deps.runs) { start() } }
        advance()
    }

    private fun GameTestScope.setTombDoors(deps: Deps, door: Int) {
        repeat(PlunderRooms.count) { random.next = door }
        deps.doors.shuffleTombDoors()
    }

    private fun GameTestScope.openDoor(door: Int, vararg rolls: Int) {
        rolls.forEach { random.next = it }
        player.opLoc1(place(DOORS[door]))
        advance(ticks = 6)
    }

    private fun GameTestScope.advanceUntilMessage(message: String) {
        repeat(MESSAGE_TICKS) {
            advance()
            if (client.anyOf<MessageGame> { it.message == message }) return
        }
        fail<Unit>("Message was not sent: $message")
    }

    private fun GameTestScope.place(loc: String): BoundLocInfo =
        placeMapLoc(PlunderRooms.first.entry.translate(-1, 0), loc)

    private fun GameTestScope.artefacts(): Int =
        PlunderArtefacts.objs.sumOf { player.inv.count(it) }

    private fun GameTestScope.fillPack() {
        for (slot in player.inv.indices) player.inv.set(slot, InvObj("obj.bones", 1))
    }

    class Deps
    @Inject
    constructor(
        val runs: PlunderRuns,
        val doors: PlunderDoors,
        val npcs: NpcList,
        val objs: ObjRegistry,
    )

    private companion object {
        const val STRENGTH = "stat.strength"
        const val HITPOINTS = "stat.hitpoints"
        const val SUCCESS = 0
        const val FAILURE = 100
        const val NO_ROLL = 1
        const val NO_MUMMY = 8
        const val MESSAGE_TICKS = 8

        val DOORS =
            listOf(
                "loc.ntk_tomb_door1",
                "loc.ntk_tomb_door2",
                "loc.ntk_tomb_door3",
                "loc.ntk_tomb_door4",
            )
    }
}

package org.rsmod.content.minigames.pyramidplunder

import jakarta.inject.Inject
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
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

@Execution(ExecutionMode.SAME_THREAD)
class PyramidPlunderTest {
    @Test
    fun GameTestState.`starting takes the player to the first room and shuffles the doors`() =
        runPlunderTest { deps ->
            startRun(deps, doors = listOf(3, 0, 0, 0, 0, 0, 0, 0))

            assertEquals(PlunderRooms.first.entry, player.coords)
            assertEquals(1, player.plunderRoomNumber)
            assertEquals(3, deps.doors.tombDoor(room = 1))
            assertTrue(player.speartrapArmed)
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

            random.next = SUCCESS
            player.opLoc1(place(DOORS[0]))

            advanceUntilMessage("You need a Thieving level of 31 to enter the next room.")
            assertEquals(1, player.plunderRoomNumber)
        }

    @Test
    fun GameTestState.`an urn pays one artefact and cannot be looted twice`() =
        runPlunderTest { deps ->
            startRun(deps)
            val urn = place("loc.ntk_urn_type1_multi_1")

            random.next = SUCCESS
            random.then = 1
            player.opLoc1(urn)
            advance(ticks = 6)
            assertEquals(URN_OPEN, player.urnState(0))
            assertEquals(1, player.inv.count("obj.ntk_seal_stone"))

            player.opLoc1(urn)
            advanceUntilMessage("You have already looted this urn.")
            assertEquals(1, player.inv.objs.count { it != null })
        }

    @Test
    fun GameTestState.`checking an urn first pays the same experience in total`() =
        runPlunderTest { deps ->
            startRun(deps)
            player.inv[0] = InvObj("obj.snake_flute", 1)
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
            random.then = 0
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
            random.then = NO_ROLL
            random.then = 0
            player.opLoc1(chest)
            advance(ticks = 4)

            assertTrue(player.chestLooted)
            assertEquals(28, player.inv.count("obj.bones"))
            assertEquals(1, deps.objs.findAll(player.coords).count())
        }

    @Test
    fun GameTestState.`scarabs spoil the experience but not the artefact`() =
        runPlunderTest { deps ->
            startRun(deps)
            val chest = place("loc.ntk_golden_chest_multi")
            val xp = player.statMap.getFineXP(THIEVING)

            random.next = FAILURE
            random.then = NO_ROLL
            random.then = NO_ROLL
            random.then = 0
            player.opLoc1(chest)
            advance(ticks = 2)

            assertEquals(xp, player.statMap.getFineXP(THIEVING))
            assertEquals(1, player.inv.count("obj.ntk_seal_stone"))
            assertTrue(deps.npcs.any { it.type.isType(PlunderMonsters.SCARAB_SWARM) })

            player.withProtectedAccess { with(deps.runs) { leave() } }
            assertFalse(deps.npcs.any { it.type.isType(PlunderMonsters.SCARAB_SWARM) })
        }

    @Test
    fun GameTestState.`finding the sceptre ends the run and pays exactly one`() =
        runPlunderTest { deps ->
            startRun(deps)
            val chest = place("loc.ntk_golden_chest_multi")

            random.next = SUCCESS
            random.then = NO_ROLL
            random.then = 0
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

            random.next = SUCCESS
            random.then = NO_ROLL
            random.then = 0
            player.opLoc1(chest)
            advance(ticks = 4)

            assertEquals(0, player.inv.count("obj.pharaohs_sceptre"))
            assertEquals(1, deps.objs.findAll(PlunderRooms.OUTSIDE).count())
        }

    @Test
    fun GameTestState.`a sarcophagus is pushed until it opens and holds one artefact`() =
        runPlunderTest { deps ->
            startRun(deps)
            player.setBaseLevel("stat.strength", 60)
            player.setCurrentLevel("stat.strength", 60)
            val sarcophagus = place("loc.ntk_sarcophagus_multi")

            random.next = FAILURE
            random.then = SUCCESS
            random.then = 8
            player.opLoc1(sarcophagus)
            advanceUntil({ player.sarcophagusState == SARCOPHAGUS_OPEN }, timeoutTicks = 30)
            assertFalse(deps.npcs.any { npc -> PlunderMonsters.MUMMIES.any(npc.type::isType) })

            random.next = NO_ROLL
            random.then = 0
            player.opLoc1(sarcophagus)
            advance(ticks = 5)
            player.opLoc1(sarcophagus)
            advanceUntilMessage("You have already looted this sarcophagus.")
            assertEquals(1, player.inv.count("obj.ntk_scarab_pottery"))
        }

    private fun GameTestState.runPlunderTest(body: GameTestScope.(Deps) -> Unit) =
        runInjectedGameTest(
            Deps::class,
            null,
            PlunderRunScript::class,
            TombDoorScript::class,
            UrnScript::class,
            GoldenChestScript::class,
            SarcophagusScript::class,
        ) { deps ->
            player.clearAllInvs()
            player.observerUUID = 1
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

    private fun GameTestScope.fillPack() {
        for (slot in player.inv.indices) player.inv[slot] = InvObj("obj.bones", 1)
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
        const val SUCCESS = 0
        const val FAILURE = 100
        const val NO_ROLL = 1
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

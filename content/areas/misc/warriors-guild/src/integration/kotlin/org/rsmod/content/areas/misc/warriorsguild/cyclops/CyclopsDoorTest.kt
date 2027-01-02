package org.rsmod.content.areas.misc.warriorsguild.cyclops

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import net.rsprot.protocol.game.outgoing.sound.SynthSound
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.events.PlayerMovementEvent
import org.rsmod.api.player.events.PlayerTimerEvent
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.queueDeath
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.routefinder.flag.CollisionFlag
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class CyclopsDoorTest {
    @Test
    fun GameTestState.`the left top-floor leaf swings both doors outward for two cycles`() =
        topFloorExit(clickRight = false)

    @Test
    fun GameTestState.`the right top-floor leaf swings both doors outward for two cycles`() =
        topFloorExit(clickRight = true)

    private fun GameTestState.topFloorExit(clickRight: Boolean) =
        runGameTest(CyclopsRoomScript::class) {
            player.inv.set(0, InvObj(TOKENS, 100))
            val left = placeMapLoc(TOP_LEFT, "loc.warguild_door_armour_l", LocShape.WallStraight)
            val right =
                placeMapLoc(TOP_LEFT.translateZ(1), "loc.warguild_door_armour_r", LocShape.WallStraight)
            val clicked = if (clickRight) right else left
            player.placeAt(clicked.coords)
            player.opLoc1(clicked)
            val landing = clicked.coords.translateX(-1)
            advanceUntil({ player.coords == landing }, timeoutTicks = 5) { describeEntry() }

            val openLeft = left.coords.translateX(-1)
            val openRight = right.coords.translateX(-1)
            val mask = "loc.inviswall".asRSCM(RSCMType.LOC)
            val leftOpen = "loc.warguild_door_inactive_armour_l".asRSCM(RSCMType.LOC)
            val rightOpen = "loc.warguild_door_inactive_armour_r".asRSCM(RSCMType.LOC)
            repeat(2) {
                val leaves = findLocs(left.coords).associateBy { it.coords }
                assertEquals(mask, leaves[left.coords]?.id)
                assertEquals(mask, leaves[right.coords]?.id)
                assertEquals(leftOpen, leaves[openLeft]?.id)
                assertEquals(LocAngle[3], leaves[openLeft]?.angle)
                assertEquals(rightOpen, leaves[openRight]?.id)
                assertEquals(LocAngle[1], leaves[openRight]?.angle)
                advance()
            }

            val leaves = findLocs(left.coords).associateBy { it.coords }
            assertEquals(left.entity, leaves[left.coords]?.entity)
            assertEquals(right.entity, leaves[right.coords]?.entity)
            assertEquals(null, leaves[openLeft])
            assertEquals(null, leaves[openRight])
            assertEquals(100, player.inv.count(TOKENS))
        }

    @Test
    fun GameTestState.`an unavailable top-floor partner prevents a partial swing`() =
        runGameTest(CyclopsRoomScript::class) {
            val left = placeMapLoc(TOP_LEFT, "loc.warguild_door_armour_l", LocShape.WallStraight)
            player.placeAt(left.coords)
            player.opLoc1(left)
            advance(3)
            assertEquals(left.coords, player.coords)
            assertTrue(locExists(left))
        }

    @Test
    fun GameTestState.`stopping the basement approach keeps tokens and room state`() =
        runGameTest(CyclopsRoomScript::class) {
            val outside = DOOR.translateZ(1)
            val door = prepareBasementDoor(outside)
            player.opLoc1(door)
            advanceUntil({ player.isDelayed }, timeoutTicks = 5) { describeEntry() }
            player.abortRoute()
            repeat(3) {
                advance()
                assertUnpaidEntry(outside)
            }

            player.opLoc1(door)
            advanceUntil({ player.coords == DOOR }, timeoutTicks = 5) { describeEntry() }
            advanceUntil(
                {
                    val crossed = player.coords == DOOR.translateX(1)
                    if (!crossed) assertUnpaidEntry(DOOR)
                    crossed
                },
                timeoutTicks = 3,
            ) {
                describeEntry()
            }
            assertPaidEntry()
        }

    @Test
    fun GameTestState.`a disconnect from the approach tile does not charge tokens`() =
        runGameTest(CyclopsRoomScript::class) {
            val door = prepareBasementDoor(DOOR)
            player.opLoc1(door)
            advanceUntil({ player.isDelayed }, timeoutTicks = 5) { describeEntry() }
            player.clientDisconnected.set(true)
            advance()

            assertUnpaidEntry(DOOR)
        }

    @Test
    fun GameTestState.`a queued logout from the approach tile does not charge tokens`() =
        runGameTest(CyclopsRoomScript::class) {
            val door = prepareBasementDoor(DOOR)
            player.opLoc1(door)
            advanceUntil({ player.isDelayed }, timeoutTicks = 5) { describeEntry() }
            player.pendingLogout = true
            advance()

            assertUnpaidEntry(DOOR)
        }

    @Test
    fun GameTestState.`a walk click cannot replace a paid step from the approach tile`() =
        runGameTest(CyclopsRoomScript::class) {
            val door = prepareBasementDoor(DOOR)
            player.opLoc1(door)
            advance()
            assertUnpaidEntry(DOOR)
            player.moveGameClick(DOOR.translateZ(1))

            advance()
            assertPaidEntry()
        }

    @Test
    fun GameTestState.`a disconnect after admission cannot cancel the paid crossing`() =
        runGameTest(CyclopsRoomScript::class) {
            val door = prepareBasementDoor(DOOR)
            player.opLoc1(door)
            advanceUntil({ player.isDelayed }, timeoutTicks = 5) { describeEntry() }

            onCrossing { clientDisconnected.set(true) }
            advance()

            assertTrue(player.clientDisconnected.get())
            assertPaidEntry()
        }

    @Test
    fun GameTestState.`a removed door or blocked step leaves the player outside without charging`() =
        runGameTest(CyclopsRoomScript::class) {
            val door = prepareBasementDoor(DOOR)
            player.opLoc1(door)
            advanceUntil({ player.isDelayed }, timeoutTicks = 5) { describeEntry() }
            player.bound = true
            advance()
            assertUnpaidEntry(DOOR)

            player.bound = false
            player.opLoc1(door)
            advanceUntil({ player.isDelayed }, timeoutTicks = 5) { describeEntry() }
            locDel(door)
            advance()
            assertUnpaidEntry(DOOR)
        }

    @Test
    fun GameTestState.`blocked landing keeps the door closed without charging`() =
        runInjectedGameTest(CollisionFlagMap::class, scripts = arrayOf(CyclopsRoomScript::class)) { flags ->
            val door = prepareBasementDoor(DOOR)
            val landing = DOOR.translateX(1)
            val original = flags[landing.x, landing.z, landing.level]
            for (flag in listOf(CollisionFlag.LOC, CollisionFlag.BLOCK_PLAYERS)) {
                flags.add(landing.x, landing.z, landing.level, flag)
                try {
                    player.opLoc1(door)
                    advanceUntil({ player.isDelayed }, timeoutTicks = 5) { describeEntry() }
                    advance()

                    assertUnpaidEntry(DOOR)
                    assertTrue(locExists(door))
                    assertTrue(client.filterIsInstance<SynthSound>().isEmpty())
                } finally {
                    flags[landing.x, landing.z, landing.level] = original
                }
            }
            player.opLoc1(door)
            advanceUntil({ player.coords == landing }, timeoutTicks = 5) { describeEntry() }
            assertPaidEntry()
        }

    @Test
    fun GameTestState.`a new route waits for the tick after the crossing`() =
        runGameTest(CyclopsRoomScript::class) {
            val door = prepareBasementDoor(DOOR)
            player.opLoc1(door)
            advanceUntil({ player.isDelayed }, timeoutTicks = 5) { describeEntry() }

            val next = DOOR.translateX(2)
            onCrossing { walk(next) }
            advance()
            assertEquals(DOOR.translateX(1), player.coords)
            assertEquals(90, player.inv.count(TOKENS))
            advance()
            assertEquals(next, player.coords)
            assertEquals(90, player.inv.count(TOKENS))
        }

    @Test
    fun GameTestState.`a lethal timer before movement stops the crossing without charging`() =
        lethalTimerStopsEntry(regen = false)

    @Test
    fun GameTestState.`queued death stops the crossing even after hitpoints regenerate`() =
        lethalTimerStopsEntry(regen = true)

    private fun GameTestState.lethalTimerStopsEntry(regen: Boolean) =
        runGameTest(CyclopsRoomScript::class) {
            val door = prepareBasementDoor(DOOR)
            player.opLoc1(door)
            advanceUntil({ player.isDelayed }, timeoutTicks = 5) { describeEntry() }
            val timer = "timer.player_disease"
            val timerId = timer.asRSCM(RSCMType.TIMER).toLong()
            eventBus.subscribeSuspend(PlayerTimerEvent.Normal::class.java, timerId) {
                player.setCurrentLevel("stat.hitpoints", 0)
                player.queueDeath()
            }
            player.timer(timer, 1)
            if (regen) {
                eventBus.subscribeKeyed(PlayerTimerEvent.Soft::class.java, timerId) {
                    player.setCurrentLevel("stat.hitpoints", 1)
                }
                player.softTimer(timer, 1)
            }

            advance()

            assertEquals(if (regen) 1 else 0, player.hitpoints)
            assertTrue("queue.death" in player.queueList)
            assertUnpaidEntry(DOOR)
        }

    @Test
    fun GameTestState.`entry still needs 100 tokens after the approach wait`() =
        runGameTest(CyclopsRoomScript::class) {
            val door = prepareBasementDoor(DOOR)
            player.opLoc1(door)
            advanceUntil({ player.isDelayed }, timeoutTicks = 5) { describeEntry() }
            player.inv.set(0, InvObj(TOKENS, 99))
            advance()
            assertUnpaidEntry(DOOR, tokens = 99)
        }

    private fun GameTestScope.onCrossing(action: Player.() -> Unit) {
        val trigger = "walktrigger.emote_cancelanim"
        val triggerId = trigger.asRSCM(RSCMType.WALKTRIGGER).toLong()
        eventBus.subscribeKeyed(PlayerMovementEvent.WalkTrigger::class.java, triggerId) {
            player.action()
        }
        check(player.walkTrigger(trigger))
    }

    private fun GameTestScope.prepareBasementDoor(from: CoordGrid): BoundLocInfo {
        player.placeAt(from)
        player.setCurrentLevel("stat.hitpoints", 10)
        player.setVarBit("varbit.warguild_basement_unlocked", 1)
        player.inv.set(0, InvObj(TOKENS, 100))
        return placeMapLoc(DOOR, "loc.warguild_basement_door", LocShape.WallStraight, LocAngle.East)
    }

    private fun GameTestScope.assertUnpaidEntry(outside: CoordGrid, tokens: Int = 100) {
        assertEquals(outside, player.coords)
        assertEquals(tokens, player.inv.count(TOKENS))
        assertEquals(0, player.vars[ROOM])
        assertEquals(0, player.vars["varbit.warguild_cyclops_tier"])
        assertEquals(0, player.timerMap.remainingCycles(TIMER, player.currentMapClock))
        assertEquals(emptyList<Int>(), entryMessageTypes())
    }

    private fun GameTestScope.assertPaidEntry() {
        assertEquals(DOOR.translateX(1), player.coords)
        assertEquals(90, player.inv.count(TOKENS))
        assertEquals(2, player.vars[ROOM])
        assertEquals(100, player.timerMap.remainingCycles(TIMER, player.currentMapClock))
        assertEquals(listOf(ChatType.Spam.id), entryMessageTypes())
        repeat(3) {
            advance()
            assertEquals(DOOR.translateX(1), player.coords)
            assertEquals(90, player.inv.count(TOKENS))
            assertEquals(emptyList<Int>(), entryMessageTypes())
        }
    }

    private fun GameTestScope.entryMessageTypes(): List<Int> =
        client.filterIsInstance<MessageGame>()
            .filter { it.message == "10 of your tokens crumble away." }
            .map { it.type }

    private fun GameTestScope.describeEntry(): String =
        "At ${player.coords} with ${player.inv.count(TOKENS)} tokens, room ${player.vars[ROOM]}, " +
            "and messages ${client.mapOf(MessageGame::message)}"

    private companion object {
        const val TOKENS = "obj.warguild_tokens"
        const val ROOM = "varbit.warguild_cyclops_room"
        const val TIMER = "timer.warguild_cyclops"
        val DOOR = CoordGrid(2911, 9968)
        val TOP_LEFT = CoordGrid(2847, 3540, 2)
    }
}

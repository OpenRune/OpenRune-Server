package org.rsmod.content.events.randomevents

import com.google.inject.AbstractModule
import com.google.inject.Provides
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.hook.PlayerTeleportValidator
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.routefinder.flag.CollisionFlag

@Execution(ExecutionMode.SAME_THREAD)
class RoomStageTest {
    @Test
    fun GameTestState.`the mime keeps the player on the stage until the room ends`() =
        runStageTest { deps ->
            start(deps.mime)
            val room = checkNotNull(deps.visits.roomOf(player))
            val stage = deps.visits.tile(room, MimeRandomEvent.STAGE)
            assertEquals(stage, player.coords)
            assertEquals(deps.visits.tile(room, EventVisits.HOST), room.npcs.single().coords)
            assertModalOpen("interface.chat_left")

            player.moveGameClick(stage.translate(0, -3))
            advance(ticks = 3)
            assertEquals(stage, player.coords)
            advanceUntil({ player.ui.containsModal("interface.chat_left") }, timeoutTicks = 10)
            finishDialogue()

            advanceUntil({ deps.mime.askedEmote(player) != 0 }, timeoutTicks = 50)
            advance(ticks = 40)
            assertModalOpen(MimeRandomEvent.EMOTES)
            player.moveGameClick(stage.translate(3, 0))
            advance(ticks = 3)
            assertEquals(stage, player.coords)
            assertEquals(0, deps.mime.askedEmote(player))
            advanceUntil({ deps.mime.askedEmote(player) != 0 }, timeoutTicks = 50)

            player.ifClose()
            player.withProtectedAccess { telejump(START) }
            assertEquals(stage, player.coords)
            assertMessageSent(MimeTeleportHook.DENIAL)

            deps.visits.leave(player)
            assertEquals(START, player.coords)
            player.withProtectedAccess { telejump(START.translate(1, 0)) }
            assertEquals(START.translate(1, 0), player.coords)
            player.moveGameClick(START.translate(1, 2))
            advance(ticks = 4)
            assertEquals(START.translate(1, 2), player.coords)
        }

    @Test
    fun GameTestState.`prison balloons wander and a popped one comes back`() =
        runStageTest { deps ->
            placePrisonDoors()
            start(deps.pete)
            finishDialogue()
            val room = checkNotNull(deps.rooms.room(player))
            val balloons = room.npcs.drop(1)
            assertEquals(12, balloons.size)
            assertEquals(12, balloons.map { it.coords }.distinct().size)
            assertTrue(balloons.all { it.mode == NpcMode.Wander && it.wanderRange > 0 })

            val balloon = balloons.first()
            val lever = deps.rooms.local(room, LEVER_TILE)
            val info =
                deps.locs.add(
                    lever,
                    PrisonPeteRandomEvent.LEVER,
                    1000,
                    LocAngle.West,
                    LocShape.CentrepieceStraight,
                )
            player.opLoc1(BoundLocInfo(info, checkNotNull(ServerCacheManager.getObject(info.id))))
            advanceUntil({ deps.pete.wantedAnimal(player) != 0 }, timeoutTicks = 30)
            finishDialogue()
            player.ifClose()
            player.withProtectedAccess { with(deps.pete) { pop(balloon) } }
            val pop = PrisonPeteRandomEvent.POP_ANIM.asRSCM(RSCMType.SEQ)
            assertEquals(pop, balloon.pendingSequence.id)
            assertFalse(balloon.hidden)
            advance(ticks = 2)
            assertTrue(balloon.hidden)
            advance(ticks = PrisonPeteRandomEvent.RESPAWN_TICKS)
            assertFalse(balloon.hidden)
            assertEquals(NpcMode.Wander, balloon.mode)
            assertTrue(balloon.wanderRange > 0)
        }

    @Test
    fun GameTestState.`the class sits at its desks on the blocked tiles of the map`() =
        runStageTest { deps ->
            start(deps.exam)
            val room = checkNotNull(deps.rooms.room(player))
            val seats = room.npcs.associate { it.type.gameval to deps.rooms.static(room, it.coords) }
            assertEquals(
                mapOf(
                    "npc.pattern_teacher" to CoordGrid(1884, 5020),
                    "npc.pattern_goblin1_desk" to CoordGrid(1883, 5029),
                    "npc.pattern_goblin2_desk" to CoordGrid(1883, 5026),
                    "npc.pattern_giant_desk" to CoordGrid(1885, 5029),
                    "npc.pattern_zombie_desk" to CoordGrid(1885, 5026),
                    "npc.pattern_mummy_desk" to CoordGrid(1887, 5026),
                    "npc.pattern_imp_dunce" to CoordGrid(1890, 5018),
                ),
                seats,
            )
            assertTrue(room.npcs.all { it.wanderRange == 0 && it.isFacingLocked })
        }

    private fun GameTestScope.start(event: RandomEvent) {
        val type = checkNotNull(ServerCacheManager.getNpc(event.npc.asRSCM(RSCMType.NPC)))
        val npc = spawnNpc(player.coords.translate(1, 0), type)
        player.withProtectedAccess { with(event) { interact(npc) } }
        repeat(3) { answerDialogue() }
        advance(ticks = 3)
    }

    private fun GameTestState.runStageTest(body: GameTestScope.(Deps) -> Unit) =
        runInjectedGameTest(
            Deps::class,
            MimeHookModule,
            RandomEvents::class,
            EventRoomsScript::class,
            EventVisits::class,
            MimeRandomEvent::class,
            PrisonPeteRandomEvent::class,
            SurpriseExamRandomEvent::class,
        ) { deps ->
            player.placeAt(START)
            val squares = listOf(START.translate(-32, -32), MIME_SQUARE, PRISON_SQUARE, EXAM_SQUARE)
            for (square in squares) {
                for (x in 0 until 64 step 8) {
                    for (z in 0 until 64 step 8) {
                        allocZoneCollision(square.translate(x, z))
                    }
                }
            }
            for (tile in BLOCKED_TILES) {
                deps.collision[tile.x, tile.z, tile.level] = CollisionFlag.BLOCK_WALK
            }
            player.clearAllInvs()
            player.observerUUID = 1L
            body(deps)
        }

    class Deps
    @Inject
    constructor(
        val rooms: EventRooms,
        val visits: EventVisits,
        val mime: MimeRandomEvent,
        val pete: PrisonPeteRandomEvent,
        val exam: SurpriseExamRandomEvent,
        val locs: LocRepository,
        val collision: CollisionFlagMap,
    )

    private object MimeHookModule : AbstractModule() {
        @Provides
        fun teleports(hook: MimeTeleportHook): PlayerTeleportValidator =
            PlayerTeleportValidator(setOf(hook))
    }

    private companion object {
        val START = CoordGrid(0, 50, 50, 20, 20)
        val MIME_SQUARE = CoordGrid(1984, 4736)
        val PRISON_SQUARE = CoordGrid(2048, 4416)
        val EXAM_SQUARE = CoordGrid(1856, 4992)
        val LEVER_TILE = CoordGrid(2094, 4464)

        /** The stage and the desks, which the real map blocks and the test map leaves open. */
        val BLOCKED_TILES =
            box(2003..2016, 4761..4766) +
                box(1884..1888, 5020..5024) +
                box(1883..1888, 5026..5027) +
                box(1883..1888, 5029..5030) +
                CoordGrid(1890, 5018)

        fun box(xs: IntRange, zs: IntRange): List<CoordGrid> =
            xs.flatMap { x -> zs.map { z -> CoordGrid(x, z) } }
    }
}

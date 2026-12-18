package org.rsmod.content.quest.area.corsaircove

import com.google.inject.AbstractModule
import com.google.inject.Scopes
import com.google.inject.multibindings.Multibinder
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import net.rsprot.protocol.game.incoming.resumed.ResumePauseButton
import net.rsprot.protocol.game.outgoing.sound.SynthSound
import net.rsprot.protocol.message.codec.incoming.MessageConsumer
import net.rsprot.protocol.util.CombinedId
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.combat.weapon.scripts.WeaponAttackStylesScript
import org.rsmod.api.combat.weapon.styles.AttackStyles
import org.rsmod.api.death.NpcDeathDropHook
import org.rsmod.api.death.NpcDeathKillHook
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.SessionStateEvent
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey

@Execution(ExecutionMode.SAME_THREAD)
class CorsairCurseFightTest {
    @Test
    fun GameTestState.`stairs enter the fight and his death returns to the hut two ticks later`() =
        runFightTest { fight ->
            startFight(fight)
            val ithoi = requireNotNull(findIthoi())
            assertTrue(player.coords.level == 1)
            assertTrue(ithoi.hitpoints > 0)

            val sounds = mutableListOf<SynthSound>()
            ithoi.queue("queue.death", 1)
            advance()
            sounds += client.filterIsInstance<SynthSound>()
            assertEquals(KillOrdered, progress())
            assertNotNull(findIthoi())

            advance()
            sounds += client.filterIsInstance<SynthSound>()
            assertEquals(KillOrdered, progress())
            assertNotNull(findIthoi())

            advance()
            sounds += client.filterIsInstance<SynthSound>()
            assertEquals(IthoiSlain, progress())
            assertEquals(CoordGrid(2529, 2837, 1), player.coords)
            assertNull(findIthoi())
            assertTrue(
                sounds.any { it.id == 512 },
                "Human death sound 512 should play when Ithoi dies.",
            )
        }

    @Test
    fun GameTestState.`logging out of the fight cleans up the copy and its npc`() = runFightTest { fight ->
        startFight(fight)
        assertNotNull(findIthoi())

        eventBus.publish(SessionStateEvent.Logout(player))
        assertNull(findIthoi())
    }

    @Test
    fun GameTestState.`leaving by the stairs returns to the foot of the ramp`() = runFightTest { fight ->
        startFight(fight)
        advance(2)
        assertNotNull(findIthoi())

        player.withProtectedAccess { assertTrue(fight.handleStairsRamp(this, stairsLoc())) }
        assertEquals(CoordGrid(2532, 2833, 0), player.coords)
        assertNull(findIthoi())
    }

    @Test
    fun GameTestState.`ithoi casts every five ticks from spawn until the player breaks line of sight`() =
        runFightTest { fight ->
            startFight(fight)
            val ithoiSpawn = requireNotNull(findIthoi()).coords
            placeFightWalls(ithoiSpawn)
            val playerSpawn = player.coords
            val lineOfSightBlocked = playerSpawn.translate(-1, 1)
            val castTicks = mutableListOf<Int>()
            repeat(13) { tick ->
                advance()
                if (client.filterIsInstance<SynthSound>().isNotEmpty()) {
                    castTicks += tick
                }
            }
            assertEquals(listOf(2, 7, 12), castTicks)
            val ithoi = requireNotNull(findIthoi())
            assertEquals(ithoiSpawn, ithoi.coords)

            player.enableRun()
            player.moveGameClick(lineOfSightBlocked)
            advance()
            assertEquals(lineOfSightBlocked, player.coords)
            assertEquals(ithoiSpawn, ithoi.coords)

            advance()
            assertEquals(ithoiSpawn.translate(0, -1), ithoi.coords)
            advance()
            assertEquals(ithoiSpawn.translate(0, -2), ithoi.coords)
            advance()
            assertEquals(ithoiSpawn.translate(-1, -2), ithoi.coords)

            repeat(3) {
                advance()
                assertEquals(ithoiSpawn.translate(-1, -2), ithoi.coords)
                assertTrue(client.filterIsInstance<SynthSound>().isEmpty())
            }

            val sideOfIthoi = playerSpawn.translate(0, 2)
            player.moveGameClick(sideOfIthoi)
            advance()
            assertEquals(sideOfIthoi, player.coords)
            assertTrue(client.filterIsInstance<SynthSound>().isEmpty())

            val postChaseCasts = mutableListOf<Int>()
            repeat(11) { tick ->
                advance()
                if (client.filterIsInstance<SynthSound>().isNotEmpty()) {
                    postChaseCasts += tick
                }
            }
            assertEquals(listOf(0, 5, 10), postChaseCasts)
        }

    private fun GameTestScope.placeFightWalls(origin: CoordGrid) {
        val table = requireNotNull(ServerCacheManager.getObject(15684))
        placeMapLoc(
            origin.translate(-1, -1),
            table,
            LocShape.CentrepieceStraight,
            LocAngle.West,
        )
        placeWall(origin, -1, -2, 4804, LocShape.WallL, LocAngle.South)
        placeWall(origin, -1, -1, 4804, LocShape.WallStraight, LocAngle.West)
        placeWall(origin, -1, 1, 4804, LocShape.WallL, LocAngle.West)
        placeWall(origin, 1, -2, 4804, LocShape.WallStraight, LocAngle.South)
        placeWall(origin, 1, 1, 4804, LocShape.WallStraight, LocAngle.North)
        placeWall(origin, -1, 0, 4806, LocShape.WallStraight, LocAngle.West)
        placeWall(origin, 0, 1, 4806, LocShape.WallStraight, LocAngle.North)
        placeWall(origin, 0, -2, 4808, LocShape.WallStraight, LocAngle.South)
        placeWall(origin, -1, -4, 31729, LocShape.WallStraight, LocAngle.South)
        placeWall(origin, 1, -4, 31729, LocShape.WallStraight, LocAngle.South)
    }

    private fun GameTestScope.placeWall(
        origin: CoordGrid,
        dx: Int,
        dz: Int,
        id: Int,
        shape: LocShape,
        angle: LocAngle,
    ) {
        val type = requireNotNull(ServerCacheManager.getObject(id))
        placeMapLoc(origin.translate(dx, dz), type, shape, angle)
    }

    private fun GameTestState.runFightTest(body: GameTestScope.(CorsairCurseFight) -> Unit) =
        runInjectedGameTest(
            CorsairCurseFight::class,
            FightTestModule(),
            CorsairCurse::class,
            WeaponAttackStylesScript::class,
        ) { fight -> body(fight) }

    private fun GameTestScope.startFight(fight: CorsairCurseFight) {
        val start = CoordGrid(2532, 2833, 0)
        allocZoneCollision(start)
        player.placeAt(start)
        player.setVarBit(ProgressVarbit, KillOrdered)
        val loc = stairsLoc()
        client.queue(
            object : MessageConsumer<Player, ResumePauseButton> {
                override fun consume(receiver: Player, message: ResumePauseButton) {
                    receiver.withProtectedAccess {
                        assertTrue(fight.handleStairsRamp(this, loc))
                    }
                }
            },
            ResumePauseButton(CombinedId(0, 0), -1),
        )
        advance()
    }

    private fun GameTestScope.progress(): Int = player.vars[ProgressVarbit]

    private fun GameTestScope.findIthoi() =
        npcRepo.findAll(ZoneKey.from(player.coords), zoneRadius = 2).firstOrNull {
            it.visType.id == IthoiId
        }

    private fun stairsLoc(): BoundLocInfo {
        val type =
            checkNotNull(
                ServerCacheManager.getObject(StairsRamp.asRSCM(RSCMType.LOC))
            )
        return BoundLocInfo(
            LocInfo(0, CoordGrid(2531, 2833, 0), LocEntity(type.id, 10, 0)),
            type,
        )
    }

    private class FightTestModule : AbstractModule() {
        override fun configure() {
            Multibinder.newSetBinder(binder(), NpcDeathDropHook::class.java)
            Multibinder.newSetBinder(binder(), NpcDeathKillHook::class.java)
            bind(AttackStyles::class.java).`in`(Scopes.SINGLETON)
        }
    }

    private companion object {
        val IthoiId: Int = "npc.corscurs_navigator_combat".asRSCM(RSCMType.NPC)
        const val StairsRamp = "loc.ds2_corsair_cove_stairs_ramp"
        const val ProgressVarbit = "varbit.corscurs_progress"
        const val KillOrdered = 52
        const val IthoiSlain = 55
    }
}

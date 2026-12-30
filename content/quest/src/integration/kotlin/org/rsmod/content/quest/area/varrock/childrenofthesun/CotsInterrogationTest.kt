package org.rsmod.content.quest.area.varrock.childrenofthesun

import com.google.inject.AbstractModule
import com.google.inject.Scopes
import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.rsmod.api.instances.InstanceAttributes
import org.rsmod.api.music.MusicRepository
import org.rsmod.api.player.events.interact.NpcEvents
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.registry.region.RegionRegistry
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.region.RegionRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.zone.ZoneKey

@Execution(ExecutionMode.SAME_THREAD)
class CotsInterrogationTest {
    @ParameterizedTest(name = "cancel the first scene: {0}")
    @ValueSource(booleans = [false, true])
    fun `roof scenes have separate casts and release their regions`(cancelFirst: Boolean, state: GameTestState) =
        state.runInjectedGameTest(Deps::class, MusicBindings(), ChildrenOfTheSun::class) { deps ->
            deps.music.load()
            val roof = CotsPlaces.RoofArrival
            val second = registerPlayer(roof)
            player.placeAt(roof)
            for (tile in CotsPlaces.CellPlayerSteps) allocZoneCollision(tile)
            val sharedItzla = spawnNpc(CotsPlaces.RoofItzla, checkNotNull(ServerCacheManager.getNpc(CotsNpc.ItzlaBase)))
            placeMapLoc(CotsPlaces.CellGate, "loc.vmq1_prisondoor", LocShape.WallStraight, LocAngle.North)
            val sharedGate = checkNotNull(deps.locs.findExact(CotsPlaces.CellGate, LocShape.WallStraight))
            player.setVarBit("varbit.vmq1", CotsStage.Interrogating)
            second.setVarBit("varbit.vmq1", CotsStage.Interrogating)
            talk(player, sharedItzla)
            talk(second, sharedItzla)

            advanceUntil({ deps.regions[player.coords] != null && deps.regions[second.coords] != null }, 20)
            val firstRegion = checkNotNull(deps.regions[player.coords])
            val secondRegion = checkNotNull(deps.regions[second.coords])
            val firstCast = privateCast(player)
            val secondCast = privateCast(second)
            assertNotEquals(firstRegion.uid, secondRegion.uid)
            assertEquals(CAST_TYPES, firstCast.map { it.type.gameval }.toSet())
            assertEquals(CAST_TYPES, secondCast.map { it.type.gameval }.toSet())
            assertTrue(firstCast.none { it in secondCast })
            assertEquals(roof.packed, player.attr[InstanceAttributes.LOGIN_EXIT_COORD])
            assertEquals(roof.packed, second.attr[InstanceAttributes.LOGIN_EXIT_COORD])
            advanceUntil({
                listOf(firstRegion, secondRegion).all {
                    deps.locs.findLoc(it.normal[CotsPlaces.CellGate], CotsPlaces.CellGateGone.scene)
                }
            }, timeoutTicks = 10)
            assertEquals(sharedGate, deps.locs.findExact(sharedGate.coords, sharedGate.shape))
            assertEquals(CotsPlaces.RoofItzla, sharedItzla.coords)

            if (cancelFirst) {
                player.cancelActiveCoroutine()
                advance()
                assertEquals(CotsStage.Interrogating, player.stage)
            } else {
                finishCell(player)
                assertEquals(CotsStage.Interrogated, player.stage)
            }
            removeInactiveRegions()
            assertEquals(roof, player.coords)
            assertNull(player.attr[InstanceAttributes.LOGIN_EXIT_COORD])
            assertFalse(deps.regionRepo.isValid(firstRegion))
            assertTrue(firstCast.none { it.isSlotAssigned })
            assertTrue(deps.regionRepo.isValid(secondRegion))
            assertTrue(secondCast.all { it.isSlotAssigned })
            assertEquals(CotsStage.Interrogating, second.stage)
            advanceUntil({ second.ui.containsModal("interface.chat_left") }, timeoutTicks = 10)
            assertEquals(secondRegion.normal[CotsPlaces.CellPlayerSteps.last()], second.coords)

            finishCell(second)
            removeInactiveRegions()
            assertEquals(roof, second.coords)
            assertEquals(CotsStage.Interrogated, second.stage)
            assertNull(second.attr[InstanceAttributes.LOGIN_EXIT_COORD])
            assertFalse(deps.regionRepo.isValid(secondRegion))
            assertTrue(secondCast.none { it.isSlotAssigned })
            assertEquals(CotsPlaces.RoofItzla, sharedItzla.coords)
            assertEquals(sharedGate, deps.locs.findExact(sharedGate.coords, sharedGate.shape))
        }

    private fun GameTestScope.talk(target: Player, itzla: Npc) {
        target.withProtectedAccess { check(eventBus.publish(this, NpcEvents.Op1(itzla))) }
    }

    private fun GameTestScope.privateCast(target: Player): List<Npc> =
        npcRepo.findAll(ZoneKey.from(target.coords), zoneRadius = 1).toList()

    private fun GameTestScope.finishCell(target: Player) {
        repeat(80) {
            // The stage is saved as the exit fade starts; the exit coord is cleared after it.
            val sceneOver = target.attr[InstanceAttributes.LOGIN_EXIT_COORD] == null
            if (sceneOver && target.stage == CotsStage.Interrogated) return
            when {
                target.ui.containsModal("interface.chat_left") ->
                    target.resumeActiveCoroutine(ResumePauseButtonInput("component.chat_left:continue", -1))
                target.ui.containsModal("interface.chat_right") ->
                    target.resumeActiveCoroutine(ResumePauseButtonInput("component.chat_right:continue", -1))
            }
            advance()
        }
        error("Interrogation did not finish.")
    }

    class Deps @Inject constructor(
        val music: MusicRepository,
        val regions: RegionRegistry,
        val regionRepo: RegionRepository,
        val locs: LocRepository,
    )

    private class MusicBindings : AbstractModule() {
        override fun configure() {
            bind(MusicRepository::class.java).`in`(Scopes.SINGLETON)
        }
    }

    private companion object {
        val CAST_TYPES = setOf(
            "npc.vmq1_guard_sergeant_cutscene",
            "npc.vmq1_itzla_cutscene",
            "npc.vmq1_bandit_4_cutscene",
        )
        val Player.stage get() = vars["varbit.vmq1"]
    }
}

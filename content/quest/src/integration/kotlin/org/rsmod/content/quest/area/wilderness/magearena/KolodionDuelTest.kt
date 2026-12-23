package org.rsmod.content.quest.area.wilderness.magearena

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.hit.plugin.NpcHitScript
import org.rsmod.api.npc.owner.ownedBy
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.area.AreaIndex
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.hit.HitType
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class KolodionDuelTest {
    @Test
    fun GameTestState.`only magic beats the five shapes and the last one ends the duel`() =
        runDuel { deps ->
            player.mageArenaStage = STAGE_DUEL_ACCEPTED
            player.placeAt(ARENA)
            for ((beaten, shape) in SHAPES.withIndex()) {
                advanceUntil({ kolodion(deps)?.isType(shape) == true }, timeoutTicks = 20)
                val npc = checkNotNull(kolodion(deps))
                npc.queueHit(player, 1, HitType.Melee, 500)
                advance(3)
                assertEquals(STAGE_DUEL_ACCEPTED + beaten, player.mageArenaStage)

                npc.queueHit(player, 1, HitType.Magic, 500)
                advance(3)
                assertEquals(STAGE_DUEL_ACCEPTED + beaten + 1, player.mageArenaStage)
            }
            advance(10)
            assertEquals(STAGE_DUEL_WON, player.mageArenaStage)
            assertEquals(CAVE, player.coords)
            assertNull(kolodion(deps))
        }

    @Test
    fun GameTestState.`whoever leaves halfway meets the same shape again`() = runDuel { deps ->
        player.mageArenaStage = STAGE_DUEL_ACCEPTED + 2
        player.placeAt(ARENA)
        advanceUntil({ kolodion(deps) != null }, timeoutTicks = 20)
        player.placeAt(CAVE)
        advanceUntil({ kolodion(deps) == null }, timeoutTicks = 20)

        player.placeAt(ARENA)
        advanceUntil({ kolodion(deps) != null }, timeoutTicks = 20)
        assertTrue(checkNotNull(kolodion(deps)).isType(SHAPES[2]))
        assertEquals(STAGE_DUEL_ACCEPTED + 2, player.mageArenaStage)
    }

    private fun GameTestState.runDuel(block: GameTestScope.(Deps) -> Unit) =
        runInjectedGameTest(
            Deps::class,
            null,
            KolodionDuel::class,
            ArenaSpellcasters::class,
            NpcHitScript::class,
        ) { deps ->
            val arena = MAGE_ARENA_AREA.asRSCM(RSCMType.AREA).toShort()
            for (x in 3088..3127 step 8) {
                for (z in 3912..3951 step 8) {
                    val zone = CoordGrid(x, z)
                    allocZoneCollision(zone)
                    for (dx in 0..7) {
                        for (dz in 0..7) {
                            deps.areas.registerAll(zone.translate(dx, dz), listOf(arena).iterator())
                        }
                    }
                }
            }
            allocZoneCollision(CAVE)
            player.setBaseLevel("stat.hitpoints", 99)
            player.setCurrentLevel("stat.hitpoints", 99)
            VarPlayerIntMapSetter.set(player, "varbit.prayer_protectfrommagic", 1)
            block(deps)
        }

    private fun GameTestScope.kolodion(deps: Deps): Npc? =
        deps.npcs.ownedBy(player).firstOrNull { it.isSlotAssigned }

    class Deps @Inject constructor(val npcs: NpcList, val areas: AreaIndex)

    private companion object {
        val ARENA = CoordGrid(3105, 3934)
        val CAVE = CoordGrid(2541, 4717)
        val SHAPES =
            listOf(
                "npc.kolhuman",
                "npc.kologre",
                "npc.kolspider",
                "npc.kolethereal",
                "npc.koldemon",
            )
    }
}

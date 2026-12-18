package org.rsmod.content.bosses.sarachnis

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.encounter
import org.rsmod.api.bosses.runtime.spawnOwnedNpc
import org.rsmod.api.hit.plugin.NpcHitScript
import org.rsmod.api.npc.heal
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Npc
import org.rsmod.game.hit.HitType
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class SarachnisDefeatTest {
    @Test
    fun GameTestState.`intervening heal prevents queued lethal hit from defeating boss`() =
        runInjectedGameTest(
            BossDeps::class,
            null,
            Sarachnis::class,
            NpcHitScript::class,
        ) { deps ->
            val boss = spawnBoss()
            val encounter = deps.encounter(boss)
            val minion = spawnMinion(deps, boss)

            boss.hitpoints = 20
            boss.queueHit(player, delay = 2, HitType.Typeless, damage = 20)
            assertFalse(encounter.lethalHandled)

            boss.heal(10)
            advance(ticks = 2)

            assertTrue(boss.hitpoints > 0)
            assertTrue(boss.isSlotAssigned)
            assertFalse(encounter.lethalHandled)
            assertFalse(boss.ignoreCombatInteractions)
            assertTrue(encounter.busyUntil != Int.MAX_VALUE)
            assertTrue(minion.isSlotAssigned)
            assertTrue(minion.hitpoints > 0)
        }

    @Test
    fun GameTestState.`lethal impact handles defeat and kills minions`() =
        runInjectedGameTest(
            BossDeps::class,
            null,
            Sarachnis::class,
            NpcHitScript::class,
        ) { deps ->
            val boss = spawnBoss()
            val encounter = deps.encounter(boss)
            val minion = spawnMinion(deps, boss)

            boss.hitpoints = 20
            boss.queueHit(player, delay = 2, HitType.Typeless, damage = 100)
            assertFalse(encounter.lethalHandled)
            advance(ticks = 2)

            assertEquals(0, boss.hitpoints)
            assertTrue(encounter.lethalHandled)
            assertEquals(Int.MAX_VALUE, encounter.busyUntil)
            assertTrue(boss.ignoreCombatInteractions)

            advanceUntil({ !minion.isSlotAssigned || minion.hitpoints <= 0 }, timeoutTicks = 5)
        }

    private fun GameTestScope.spawnBoss(): Npc {
        val type =
            requireNotNull(ServerCacheManager.getNpc("npc.sarachnis".asRSCM(RSCMType.NPC)))
        return spawnNpc(BOSS_COORDS, type)
    }

    private fun GameTestScope.spawnMinion(deps: BossDeps, boss: Npc): Npc =
        requireNotNull(deps.spawnOwnedNpc(boss, MINION_NPC, MINION_COORDS))

    private companion object {
        private const val MINION_NPC = "npc.sarachnis_melee_spawn"
        private val BOSS_COORDS = CoordGrid(0, 50, 50, 0, 0)
        private val MINION_COORDS = BOSS_COORDS.translate(2, 0)
    }
}

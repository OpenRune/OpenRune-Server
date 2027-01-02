package org.rsmod.api.bosses.runtime

import dev.openrune.ServerCacheManager
import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.rsmod.api.bosses.spec.BossSpec
import org.rsmod.api.bosses.spec.BossStats
import org.rsmod.api.bosses.spec.DamageExpr
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.bosses.spec.HitType as BossHitType
import org.rsmod.api.bosses.spec.PhaseSpec
import org.rsmod.api.bosses.spec.ProjectileConfig
import org.rsmod.api.bosses.spec.Selector
import org.rsmod.api.bosses.spec.TelegraphSpec
import org.rsmod.api.combat.commons.player.queueCombatRetaliate
import org.rsmod.api.config.constants
import org.rsmod.api.hit.plugin.NpcHitScript
import org.rsmod.api.hit.plugin.PlayerHitScript
import org.rsmod.api.npc.queueDeath
import org.rsmod.api.player.hit.modifier.NoopPlayerHitModifier
import org.rsmod.api.player.hit.queueHit
import org.rsmod.api.player.hit.queueImpactHit
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.script.onAiOpPlayer2
import org.rsmod.api.script.onNpcQueue
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.factory.npcTypeFactory
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Npc
import org.rsmod.game.hit.HitType
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

class CombatQueueRegressionTest {
    @Test
    fun GameTestState.`zero delay lands on the first queue pass for NPC and player hits`() =
        runGameTest(NpcHitScript::class, PlayerHitScript::class) {
            player.setBaseLevel("stat.hitpoints", 10)
            player.setCurrentLevel("stat.hitpoints", 10)
            val before = player.hitpoints
            val target = spawnNpc(CoordGrid(0, 50, 50, 0, 0), TEST_TARGET)
            target.queueHit(player, delay = 0, HitType.Typeless, damage = 1)
            for (strong in listOf(false, true)) {
                player.queueHit(0, HitType.Typeless, 1, NoopPlayerHitModifier, strongQueue = strong)
                player.queueImpactHit(
                    0, HitType.Typeless, 1, NoopPlayerHitModifier, strongQueue = strong,
                )
            }
            assertEquals(before, player.hitpoints)
            assertEquals(7, target.hitpoints)
            advance()
            assertEquals(6, target.hitpoints)
            assertEquals(before - 4, player.hitpoints)
        }

    @Test
    fun GameTestState.`a lethal queued hit from the world queue keeps the player connected`() =
        runInjectedGameTest(BossDeps::class, null, PlayerHitScript::class) { deps ->
            val boss = spawnBoss()
            player.setCurrentLevel("stat.hitpoints", 1)
            deps.worldQueues.add(1) {
                player.queueImpactHit(boss, 0, HitType.Typeless, 1, NoopPlayerHitModifier)
            }
            advance()
            assertEquals(0, player.hitpoints)
            assertTrue(player.isSlotAssigned)
        }

    @Test
    fun GameTestState.`a boss removed by its death queue cannot attack or close dialogue`() =
        runInjectedGameTest(TestBoss::class, null, PlayerHitScript::class) {
            val boss = spawnBoss()
            val before = player.hitpoints
            boss.opPlayer2(player)
            boss.queueDeath()
            player.ifOpenMain(DIALOGUE)

            advance()

            assertFalse(boss.isSlotAssigned)
            assertMessageNotSent(ATTACK_MESSAGE)
            assertEquals(before, player.hitpoints)
            assertModalOpen(DIALOGUE)

            val liveBoss = spawnBoss()
            liveBoss.opPlayer2(player)
            advance()
            assertMessageSent(ATTACK_MESSAGE)
            assertEquals(before - 1, player.hitpoints)
        }

    @Test
    fun GameTestState.`only one placed monster attacks a player in a single-way area`() =
        runInjectedGameTest(TestBoss::class, null, PlayerHitScript::class) {
            player.setBaseLevel("stat.hitpoints", 50)
            player.setCurrentLevel("stat.hitpoints", 50)
            val monsters = List(2) { spawnBoss() }
            advance(ticks = constants.combat_activecombat_delay + 1)
            fun damagePerTick(placed: Boolean): Int {
                for (monster in monsters) {
                    monster.respawns = placed
                    monster.opPlayer2(player)
                }
                advance(3)
                val before = player.hitpoints
                advance()
                return before - player.hitpoints
            }

            assertEquals(2, damagePerTick(placed = false))
            assertEquals(1, damagePerTick(placed = true))
        }

    @Test
    fun GameTestState.`a deleted NPC skips the rest of its main cycle`() =
        runInjectedGameTest(TestBoss::class) {
            val coords = player.coords.translateX(1)
            allocZoneCollision(coords)
            val npc = spawnNpc(coords, TEST_TARGET)
            npc.opPlayer2(player)
            advance()
            assertMessageSent(NPC_ATTACK_MESSAGE)

            npc.opPlayer2(player)
            npc.queueDeath()
            advance()
            assertFalse(npc.isSlotAssigned)
            assertMessageNotSent(NPC_ATTACK_MESSAGE)
        }

    @Test
    fun GameTestState.`only a live NPC can queue retaliation`() =
        runInjectedGameTest(BossDeps::class) { deps ->
            val boss = spawnBoss()
            player.ifOpenMain(DIALOGUE)
            player.queueCombatRetaliate(boss)
            advance()
            assertModalNotOpen(DIALOGUE)

            player.ifOpenMain(DIALOGUE)
            val hitpoints = boss.hitpoints
            boss.hitpoints = 0
            player.queueCombatRetaliate(boss)
            advance()
            assertModalOpen(DIALOGUE)

            boss.hitpoints = hitpoints
            boss.queueDeath()
            player.queueCombatRetaliate(boss)
            advance()
            assertModalOpen(DIALOGUE)

            deps.npcRepo.del(boss, Int.MAX_VALUE)
            player.queueCombatRetaliate(boss)
            advance()
            assertModalOpen(DIALOGUE)
        }

    @ParameterizedTest
    @ValueSource(booleans = [false, true])
    fun `boss windups cannot strike after death or respawn but cleanup still runs`(
        respawn: Boolean,
        state: GameTestState,
    ) = state.runInjectedGameTest(
        TestBoss::class,
        null,
        NpcHitScript::class,
        PlayerHitScript::class,
    ) { fixture ->
            val deps = fixture.deps
            val boss = spawnBoss()
            player.setBaseLevel("stat.hitpoints", 10)
            player.setCurrentLevel("stat.hitpoints", 10)
            val before = player.hitpoints
            val attack = Effect.Sequence(
                listOf(
                    Effect.Debris(TELEGRAPH, DamageExpr.Fixed(1), windup = WINDUP),
                    Effect.TileAoE(
                        { _, target -> listOf(target.coords) },
                        TelegraphSpec(TELEGRAPH, WINDUP),
                        DamageExpr.Fixed(1),
                        BossHitType.Typeless,
                    ),
                    Effect.After(WINDUP, Effect.Message(CLEANUP_MESSAGE), requireAlive = false),
                    Effect.Projectile(
                        "spotanim.vfx_rat_boss_proj_magic_01",
                        config = ProjectileConfig.fixed(43, 31, 0, 120, 10),
                        onImpact = Effect.Message(PROJECTILE_MESSAGE),
                    ),
                ),
            )

            fun startWindup() {
                val encounter = deps.encounter(boss)
                EffectInterpreter(boss, player, SPEC, encounter, deps).run(null, attack)
            }

            startWindup()
            advance(ticks = WINDUP)
            assertEquals(before - 2, player.hitpoints)

            startWindup()
            boss.respawns = respawn
            boss.queueHit(player, delay = 2, HitType.Typeless, damage = boss.hitpoints)
            advance(ticks = WINDUP - 1)
            assertEquals(if (respawn) boss.baseHitpointsLvl else 0, boss.hitpoints)
            player.ifOpenMain(DIALOGUE)
            advance()
            assertEquals(before - 2, player.hitpoints)
            assertMessageSent(CLEANUP_MESSAGE)
            if (respawn) assertMessageNotSent(PROJECTILE_MESSAGE) else assertMessageSent(PROJECTILE_MESSAGE)
            assertModalOpen(DIALOGUE)
        }

    private fun GameTestScope.spawnBoss(): Npc {
        val coords = player.coords.translateX(1)
        allocZoneCollision(coords)
        return spawnNpc(coords, checkNotNull(ServerCacheManager.getNpc(BOSS))) { mode = NpcMode.None }
    }

    private class TestBoss @Inject constructor(val deps: BossDeps, context: ScriptContext) {
        init {
            BossCombat.register(context, SPEC, deps)
            context.onAiOpPlayer2(TEST_TARGET) { it.target.mes(NPC_ATTACK_MESSAGE) }
            context.onNpcQueue("queue.death") {
                when {
                    npc.respawns -> deps.npcRepo.despawn(npc, duration = 1)
                    npc.hitpoints == 0 -> deps.npcRepo.despawn(npc, duration = Int.MAX_VALUE)
                    else -> deps.npcRepo.del(npc, Int.MAX_VALUE)
                }
            }
        }
    }

    private companion object {
        const val BOSS = "npc.rat_boss_instance"
        const val DIALOGUE = "interface.chat_left"
        const val TELEGRAPH = "spotanim.vfx_rat_boss_falling_debris_01"
        const val WINDUP = 5
        const val ATTACK_MESSAGE = "Boss attack started."
        const val NPC_ATTACK_MESSAGE = "NPC attacks."
        const val CLEANUP_MESSAGE = "Boss attack finished."
        const val PROJECTILE_MESSAGE = "Projectile lands."
        val TEST_TARGET = npcTypeFactory.create {
            hitpoints = 7
            size = 1
        }
        val SPEC = BossSpec(
            npcTypes = listOf(BOSS),
            stats = BossStats(attackRate = 1),
            abilities = mapOf(
                "attack" to Effect.Sequence(
                    listOf(Effect.Message(ATTACK_MESSAGE), Effect.Hit(damage = DamageExpr.Fixed(1), type = BossHitType.Typeless)),
                ),
            ),
            phases = mapOf("fight" to PhaseSpec("fight", selector = Selector.Rotation(listOf("attack")))),
            triggers = emptyList(),
        )
    }
}

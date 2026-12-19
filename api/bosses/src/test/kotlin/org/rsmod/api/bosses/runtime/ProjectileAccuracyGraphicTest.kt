package org.rsmod.api.bosses.runtime

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.spec.BossSpec
import org.rsmod.api.bosses.spec.BossStats
import org.rsmod.api.bosses.spec.PhaseSpec
import org.rsmod.api.bosses.spec.ProjectileConfig
import org.rsmod.api.combat.formulas.AccuracyFormulae
import org.rsmod.api.player.hit.modifier.NoopPlayerHitModifier
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.testing.random.SequenceRandom
import org.rsmod.game.MapClock
import org.rsmod.game.client.NoopClient
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory
import org.rsmod.game.spot.EntitySpotanim
import org.rsmod.map.CoordGrid

@ResourceLock("ServerCacheManager")
class ProjectileAccuracyGraphicTest {
    @Test
    fun `an accurate zero shows the impact graphic and sound`() {
        val fixture = Fixture(accurate = true)

        fixture.fire()

        assertEquals(listOf(IMPACT to FLIGHT), fixture.spotanims())
        fixture.verifyImpactSounds(1)
        assertEquals(FLIGHT, fixture.player.pendingSequence.delay)
    }

    @Test
    fun `a failed accuracy roll shows only the miss graphic`() {
        val fixture = Fixture(accurate = false)

        fixture.fire()

        assertEquals(listOf(MISS to FLIGHT), fixture.spotanims())
        fixture.verifyImpactSounds(0)
        assertEquals(FLIGHT, fixture.player.pendingSequence.delay)
    }

    @OptIn(InternalApi::class)
    private class Fixture(accurate: Boolean) {
        private val worldRepo = mockk<WorldRepository>(relaxed = true)
        private val random = SequenceRandom()
        private val clock = MapClock()
        private val npc =
            Npc(ServerCacheManager.getNpc("npc.bob".asRSCM(RSCMType.NPC))!!, CoordGrid(3200, 3200, 0))
                .apply {
                    slotId = 1
                    assignUid()
                }
        val player =
            Player().apply {
                client = NoopClient
                uuid = 603L
                observerUUID = 603L
                slotId = 1
                assignUid()
                coords = CoordGrid(3203, 3200, 0)
                statMap.setCurrentLevel("stat.hitpoints", 99)
                worn =
                    Inventory(
                        checkNotNull(ServerCacheManager.getInventory("inv.worn".asRSCM())),
                        arrayOfNulls(14),
                    )
            }
        private val spec =
            BossSpec(
                npcTypes = listOf("npc.bob"),
                stats = BossStats(),
                abilities = mapOf("a" to resetAnim()),
                phases = mapOf("main" to PhaseSpec("main")),
                triggers = emptyList(),
            )
        private val accuracy =
            mockk<AccuracyFormulae> {
                every { rollMagicAccuracy(npc, player, random) } returns accurate
            }
        private val deps =
            BossDeps(
                random = random,
                worldRepo = worldRepo,
                npcRepo = mockk(),
                locRepo = mockk(),
                playerList = mockk(),
                mapClock = clock,
                worldQueues = mockk(relaxed = true),
                collision = mockk(),
                encounterRegistry = mockk(),
                extensionRegistry = mockk(),
                accuracy = accuracy,
                maxHit = mockk(),
                playerHitModifier = NoopPlayerHitModifier,
            )

        fun fire() {
            val effect =
                projectile(
                    ORB,
                    config =
                        ProjectileConfig.fixed(
                            startHeight = 50,
                            endHeight = 30,
                            delay = 41,
                            travel = FLIGHT - 41,
                            angle = 15,
                        ),
                    hit =
                        hit {
                            damage(Accuracy(Roll(0..10)))
                            type(Magic)
                            spotanim(IMPACT, onAccuracy = true)
                            spotanimSound(IMPACT_SOUND)
                            missSpotanim(MISS)
                        },
                )
            val encounter = BossEncounter(npc, spec, clock)
            EffectInterpreter(npc, player, spec, encounter, deps).run(null, effect)
        }

        fun spotanims(): List<Pair<String, Int>> =
            player.pendingSpotanims.map {
                val spot = EntitySpotanim(it)
                val name = listOf(IMPACT, MISS).single { s -> s.asRSCM(RSCMType.SPOTANIM) == spot.id }
                name to spot.delay
            }

        fun verifyImpactSounds(count: Int) {
            verify(exactly = count) {
                worldRepo.soundArea(player.coords, IMPACT_SOUND, FLIGHT, any(), any(), any())
            }
        }
    }

    private companion object {
        private const val FLIGHT = 71
        private const val ORB = "spotanim.chaoselemental_spotanim_confusion_travel"
        private const val IMPACT = "spotanim.castlewars_catapult_splash"
        private const val MISS = "spotanim.firewave_impact"
        private const val IMPACT_SOUND = "synth.chinchompa_explode"

        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(242).close()
        }
    }
}

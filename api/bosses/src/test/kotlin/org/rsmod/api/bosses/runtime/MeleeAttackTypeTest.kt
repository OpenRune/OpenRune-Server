package org.rsmod.api.bosses.runtime

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.spec.BossSpec
import org.rsmod.api.bosses.spec.BossStats
import org.rsmod.api.bosses.spec.DamageExpr
import org.rsmod.api.bosses.spec.HitType
import org.rsmod.api.bosses.spec.PhaseSpec
import org.rsmod.api.combat.commons.types.MeleeAttackType
import org.rsmod.api.combat.formulas.AccuracyFormulae
import org.rsmod.api.combat.formulas.MaxHitFormulae
import org.rsmod.api.player.hit.modifier.NoopPlayerHitModifier
import org.rsmod.api.testing.random.SequenceRandom
import org.rsmod.game.MapClock
import org.rsmod.game.client.NoopClient
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory
import org.rsmod.map.CoordGrid

@ResourceLock("ServerCacheManager")
class MeleeAttackTypeTest {
    @Test
    fun `an untyped melee hit uses the attack type of the npc`() {
        Fixture("npc.green_dragon").attack(Accuracy(npcMaxHit())).verifyRolled(MeleeAttackType.Slash)
        Fixture("npc.king_dragon").attack(Accuracy(npcMaxHit())).verifyRolled(MeleeAttackType.Stab)
    }

    @Test
    fun `an npc without an attack type crushes`() {
        Fixture("npc.chaos_druid").attack(Accuracy(npcMaxHit())).verifyRolled(MeleeAttackType.Crush)
    }

    @Test
    fun `a declared attack type wins over the one of the npc`() {
        Fixture("npc.green_dragon")
            .attack(
                Accuracy(npcMaxHit(MeleeAttackType.Stab), meleeAttackType = MeleeAttackType.Stab)
            )
            .verifyRolled(MeleeAttackType.Stab)
    }

    @Test
    fun `a typeless hit ignores armour`() {
        val fixture = Fixture("npc.green_dragon").attack(npcMaxHit(), Typeless)

        verify(exactly = 1) { fixture.maxHit.getMeleeMaxHit(any(), any(), null) }
    }

    @OptIn(InternalApi::class)
    private class Fixture(private val npcType: String) {
        private val npc =
            Npc(ServerCacheManager.getNpc(npcType.asRSCM(RSCMType.NPC))!!, CoordGrid(3200, 3200, 0))
                .apply {
                    slotId = 1
                    assignUid()
                }
        private val player =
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
        private val accuracy =
            mockk<AccuracyFormulae> { every { rollMeleeAccuracy(npc, player, any(), any()) } returns true }
        val maxHit =
            mockk<MaxHitFormulae> { every { getMeleeMaxHit(npc, player, any()) } returns 0 }

        fun attack(damage: DamageExpr, type: HitType = Melee): Fixture = apply {
            val spec =
                BossSpec(
                    npcTypes = listOf(npcType),
                    stats = BossStats(),
                    abilities = mapOf("a" to resetAnim()),
                    phases = mapOf("main" to PhaseSpec("main")),
                    triggers = emptyList(),
                )
            val clock = MapClock()
            val deps =
                BossDeps(
                    random = SequenceRandom(),
                    worldRepo = mockk(relaxed = true),
                    npcRepo = mockk(),
                    locRepo = mockk(),
                    playerList = mockk(),
                    mapClock = clock,
                    worldQueues = mockk(relaxed = true),
                    collision = mockk(),
                    encounterRegistry = mockk { every { isActive(any()) } returns true },
                    extensionRegistry = mockk(),
                    accuracy = accuracy,
                    maxHit = maxHit,
                    playerHitModifier = NoopPlayerHitModifier,
                )
            val effect =
                hit {
                    damage(damage)
                    type(type)
                }
            EffectInterpreter(npc, player, spec, BossEncounter(npc, spec, clock), deps).run(null, effect)
        }

        fun verifyRolled(type: MeleeAttackType) {
            verify(exactly = 1) { accuracy.rollMeleeAccuracy(npc, player, type, any()) }
            verify(exactly = 1) { maxHit.getMeleeMaxHit(npc, player, type) }
        }
    }

    private companion object {
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(242).close()
        }
    }
}

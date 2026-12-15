@file:OptIn(UncheckedType::class)

package org.rsmod.api.combat.manager

import dev.openrune.ServerCacheManager
import dev.openrune.types.NpcServerType
import dev.openrune.types.util.UncheckedType
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.combat.commons.CombatAttack
import org.rsmod.api.combat.commons.NpcRangedAccuracyHook
import org.rsmod.api.combat.formulas.AccuracyFormulae
import org.rsmod.api.combat.formulas.MaxHitFormulae
import org.rsmod.api.random.GameRandom
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

@ResourceLock("ServerCacheManager")
class PlayerAttackManagerRangedAccuracyHookTest {
    @Test
    fun `hook multiplier scales npc ranged accuracy with the attack multiplier`() {
        val accuracy = mockk<AccuracyFormulae>(relaxed = true)
        every {
            accuracy.rollRangedAccuracy(any<Player>(), any<Npc>(), any(), any(), any(), any(), any())
        } returns true
        val manager = manager(accuracy, setOf(NpcRangedAccuracyHook { _, _ -> 2.0 }))

        assertTrue(manager.rollRangedAccuracy(player, npc, null, null, null, 1.25))

        verify(exactly = 1) {
            accuracy.rollRangedAccuracy(player, npc, null, null, null, 2.5, any())
        }
    }

    @Test
    fun `the highest registered hook multiplier wins`() {
        val accuracy = mockk<AccuracyFormulae>(relaxed = true)
        every {
            accuracy.rollRangedAccuracy(any<Player>(), any<Npc>(), any(), any(), any(), any(), any())
        } returns true
        val hooks =
            setOf(
                NpcRangedAccuracyHook { _, _ -> 1.5 },
                NpcRangedAccuracyHook { _, _ -> 3.0 },
            )
        val manager = manager(accuracy, hooks)

        assertTrue(manager.rollRangedAccuracy(player, npc, null, null, null, 1.0))

        verify(exactly = 1) {
            accuracy.rollRangedAccuracy(player, npc, null, null, null, 3.0, any())
        }
    }

    @Test
    fun `hooks do not affect player targets`() {
        val accuracy = mockk<AccuracyFormulae>(relaxed = true)
        every {
            accuracy.rollRangedAccuracy(any<Player>(), any<Player>(), any(), any(), any(), any())
        } returns true
        var called = false
        val manager =
            manager(
                accuracy,
                setOf(
                    NpcRangedAccuracyHook { _, _ ->
                        called = true
                        6.0
                    },
                ),
            )
        val target = Player()

        assertTrue(manager.rollRangedAccuracy(player, target, null, null, null, 1.5))
        assertFalse(called)
        verify(exactly = 1) {
            accuracy.rollRangedAccuracy(player, target, null, null, 1.5, any())
        }
    }

    @Test
    fun `rollRangedDamage uses the hook for npc targets`() {
        val accuracy = mockk<AccuracyFormulae>(relaxed = true)
        every {
            accuracy.rollRangedAccuracy(any<Player>(), any<Npc>(), any(), any(), any(), any(), any())
        } returns false
        val manager = manager(accuracy, setOf(NpcRangedAccuracyHook { _, _ -> 2.0 }))
        val attack = CombatAttack.Ranged(InvObj(1, 1), null, null)

        assertEquals(0, manager.rollRangedDamage(player, npc, attack, accuracyMultiplier = 1.5))

        verify(exactly = 1) {
            accuracy.rollRangedAccuracy(player, npc, null, null, null, 3.0, any())
        }
    }

    private fun manager(
        accuracy: AccuracyFormulae,
        hooks: Set<NpcRangedAccuracyHook>,
    ): PlayerAttackManager =
        PlayerAttackManager(
            random = mockk<GameRandom>(relaxed = true),
            eventBus = EventBus(),
            worldRepo = mockk(relaxed = true),
            accuracy = accuracy,
            maxHits = mockk<MaxHitFormulae>(relaxed = true),
            npcHitModifier = mockk(relaxed = true),
            playerHitModifier = mockk(relaxed = true),
            npcInteractions = mockk(relaxed = true),
            npcTInteractions = mockk(relaxed = true),
            playerInteractions = mockk(relaxed = true),
            playerTInteractions = mockk(relaxed = true),
            pvpPlayerHitHooks = emptySet(),
            npcRangedAccuracyHooks = hooks,
        )

    private val player = Player()
    private val npc =
        Npc(
            NpcServerType(id = 1, name = "Royal Titan", size = 1, hitpoints = 50),
            CoordGrid.ZERO,
        )

    companion object {
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(240).close()
        }
    }
}

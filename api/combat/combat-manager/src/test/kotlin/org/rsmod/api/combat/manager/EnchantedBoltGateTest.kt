package org.rsmod.api.combat.manager

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.InventoryServerType
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.combat.commons.CombatAttack
import org.rsmod.api.combat.formulas.AccuracyFormulae
import org.rsmod.api.combat.formulas.MaxHitFormulae
import org.rsmod.api.combat.manager.bolts.EnchantedBolts
import org.rsmod.api.npc.hit.modifier.NpcHitModifier
import org.rsmod.api.player.quiver
import org.rsmod.api.random.GameRandom
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitBuilder
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class EnchantedBoltGateTest {
    @Test
    fun `a crossbow with enchanted bolts resolves through the bolt effects`() {
        val f = Fixture()

        assertEquals(BOLT_DAMAGE, f.shoot("obj.xbows_crossbow_runite"))

        verify(exactly = 1) { f.bolts.resolve(any(), any(), any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun `a thrown weapon with enchanted bolts in the quiver ignores them`() {
        val f = Fixture()

        assertEquals(ROLLED, f.shoot("obj.rune_dart"))

        verify(exactly = 0) { f.bolts.resolve(any(), any(), any(), any(), any(), any(), any(), any()) }
    }

    @OptIn(InternalApi::class)
    private class Fixture {
        val player =
            Player().apply { worn = Inventory(InventoryServerType(size = 14), arrayOfNulls(14)) }
        val npc =
            Npc(ServerCacheManager.getNpc("npc.bob".asRSCM(RSCMType.NPC))!!, CoordGrid.ZERO).apply {
                slotId = 1
                assignUid()
            }
        val bolts =
            mockk<EnchantedBolts> {
                every { isEnchanted(any()) } returns true
                every { resolve(any(), any(), any(), any(), any(), any(), any(), any()) } returns
                    BOLT_DAMAGE
            }
        private val manager =
            PlayerAttackManager(
                random = mockk<GameRandom> { every { of(any<IntRange>()) } returns ROLLED },
                eventBus = EventBus(),
                worldRepo = mockk(relaxed = true),
                accuracy =
                    mockk<AccuracyFormulae> {
                        every {
                            rollRangedAccuracy(any<Player>(), any<Npc>(), any(), any(), any(), any(), any())
                        } returns true
                    },
                maxHits = mockk<MaxHitFormulae>(relaxed = true),
                npcHitModifier =
                    object : NpcHitModifier {
                        override fun HitBuilder.modify(target: Npc) = Unit
                    },
                playerHitModifier = mockk(relaxed = true),
                npcInteractions = mockk(relaxed = true),
                npcTInteractions = mockk(relaxed = true),
                playerInteractions = mockk(relaxed = true),
                playerTInteractions = mockk(relaxed = true),
                pvpPlayerHitHooks = emptySet(),
                xpMods = mockk(relaxed = true),
                enchantedBolts = bolts,
            )

        fun shoot(weapon: String): Int {
            player.quiver = obj("obj.xbows_crossbow_bolts_adamantite_tipped_ruby_enchanted", 100)
            val attack = CombatAttack.Ranged(obj(weapon, 1), null, null)
            return manager.rollRangedDamage(player, npc, attack)
        }

        private fun obj(symbol: String, count: Int): InvObj = InvObj(symbol, count)
    }

    private companion object {
        const val ROLLED = 9
        const val BOLT_DAMAGE = 77

        @OptIn(InternalApi::class)
        @JvmStatic
        @BeforeAll
        fun cache() {
            val root =
                generateSequence(Path.of("").toAbsolutePath()) { it.parent }
                    .first { Files.isRegularFile(it.resolve("game.yml")) }
            val revision =
                Files.readAllLines(root.resolve("game.yml"))
                    .first { it.startsWith("revision:") }
                    .substringAfter(':')
                    .trim()
                    .substringBefore('.')
                    .toInt()
            ServerCacheManager.init(revision).close()
        }
    }
}

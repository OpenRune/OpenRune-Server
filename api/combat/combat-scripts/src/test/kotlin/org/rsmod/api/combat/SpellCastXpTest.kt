package org.rsmod.api.combat

import dev.openrune.ServerCacheManager
import io.mockk.every
import io.mockk.mockk
import java.nio.file.Files
import java.nio.file.Path
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.rsmod.annotations.InternalApi
import org.rsmod.api.combat.commons.CombatAttack
import org.rsmod.api.combat.commons.magic.MagicSpell
import org.rsmod.api.combat.commons.magic.MagicSpellType
import org.rsmod.api.combat.manager.PlayerAttackManager
import org.rsmod.api.player.interact.NpcInteractions
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.spells.attack.SpellAttack
import org.rsmod.api.spells.attack.SpellAttackRegistry
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

@OptIn(InternalApi::class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class SpellCastXpTest {
    @ParameterizedTest
    @CsvSource("0, 0.0", "1000, 5.5")
    fun `a spell on an npc without combat xp gives no cast xp`(multiplier: Int, expected: Double) {
        val player = Player().apply {
            uuid = 1
            slotId = 1
            assignUid()
            coords = CoordGrid.ZERO
        }
        val npc = Npc("npc.man", CoordGrid.ZERO).apply {
            slotId = 1
            assignUid()
            hitpoints = 10
            combatXpMultiplier = multiplier
        }
        val cast = mutableListOf<Double>()
        val spellAttack = object : SpellAttack {
            override suspend fun ProtectedAccess.attack(target: Npc, attack: CombatAttack.Spell) {
                cast += attack.spell.castXp
            }

            override suspend fun ProtectedAccess.attack(
                target: Player,
                attack: CombatAttack.Spell,
                onCastAccepted: () -> Unit,
            ) = Unit
        }
        val manager = mockk<PlayerAttackManager>(relaxed = true) {
            every { isAttackDelayed(any(), any()) } returns false
        }
        val spells = mockk<SpellAttackRegistry>()
        every { spells[any()] } returns spellAttack
        val combat = PvNCombat(
            mockk(), mockk(), mockk(), mockk(), manager, mockk(), spells,
            mockk(relaxed = true), emptySet(),
        )
        val spell = MagicSpell(
            obj = checkNotNull(ServerCacheManager.getItem("obj.airrune")),
            name = "Test",
            component = mockk(),
            spellbook = null,
            type = MagicSpellType.Combat,
            maxHit = 2,
            levelReq = 1,
            castXp = 5.5,
            objReqs = emptyList(),
        )
        val events = EventBus()
        val context = ProtectedAccessContextFactory.empty().copy(
            getEventBus = { events },
            getNpcInteractions = { NpcInteractions(events) },
        )
        val access = ProtectedAccess(player, GameCoroutine("cast-xp"), context)
        val action: suspend () -> Unit = {
            combat.attack(access, npc, CombatAttack.Spell(null, spell, defensive = false))
        }
        action.startCoroutine(object : Continuation<Unit> {
            override val context = EmptyCoroutineContext
            override fun resumeWith(result: Result<Unit>) = result.getOrThrow()
        })

        assertEquals(listOf(expected), cast)
    }

    companion object {
        @JvmStatic
        @BeforeAll
        fun cache() {
            val root = generateSequence(Path.of("").toAbsolutePath()) { it.parent }
                .first { Files.isRegularFile(it.resolve("game.yml")) }
            val revision = Files.readAllLines(root.resolve("game.yml"))
                .first { it.startsWith("revision:") }.substringAfter(':').trim().substringBefore('.').toInt()
            ServerCacheManager.init(revision).close()
        }
    }
}

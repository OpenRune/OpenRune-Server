package org.rsmod.content.skills.magic.spell.attacks.standard

import com.google.inject.AbstractModule
import com.google.inject.Scopes
import com.google.inject.multibindings.Multibinder
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.rsmod.api.combat.commons.CombatAttack
import org.rsmod.api.combat.manager.CombatManagerModule
import org.rsmod.api.death.PvPPlayerHitHook
import org.rsmod.api.spells.MagicSpellModule
import org.rsmod.api.spells.MagicSpellRegistry
import org.rsmod.api.spells.attack.SpellAttackManager
import org.rsmod.api.spells.attack.SpellAttackRegistry
import org.rsmod.api.spells.attack.SpellAttackRepository
import org.rsmod.api.spells.attack.SpellCastHook
import org.rsmod.api.spells.attack.attack
import org.rsmod.api.spells.runes.combo.ComboRuneRepository
import org.rsmod.api.spells.runes.combo.ComboRuneScript
import org.rsmod.api.spells.runes.compact.CompactRuneRepository
import org.rsmod.api.spells.runes.compact.CompactRuneScript
import org.rsmod.api.spells.runes.subs.RuneSubstituteRepository
import org.rsmod.api.spells.runes.subs.RuneSubstituteScript
import org.rsmod.api.spells.runes.unlimited.UnlimitedRuneRepository
import org.rsmod.api.spells.runes.unlimited.UnlimitedRuneScript
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

class FireStrikeRuneCostTest {
    @Test
    fun GameTestState.`one smoke rune pays part of both elemental costs`() = cast(fireCount = 2) { xp ->
        assertEquals(emptyList<InvObj>(), player.inv.filterNotNull())
        assertTrue(player.statMap.getFineXP(MAGIC) > xp)
    }

    @Test
    fun GameTestState.`one pouch smoke rune pays part of both elemental costs`() =
        cast(fireCount = 2, smokeInPouch = true) { xp ->
            assertEquals(listOf(InvObj(POUCH)), player.inv.filterNotNull())
            assertEquals(0, player.vars[POUCH_COUNT])
            assertTrue(player.statMap.getFineXP(MAGIC) > xp)
        }

    @Test
    fun GameTestState.`one missing fire rune prevents the cast without spending any runes`() =
        cast(fireCount = 1) { xp ->
            assertEquals(listOf(InvObj(SMOKE), InvObj(AIR), InvObj(FIRE), InvObj(MIND)), player.inv.filterNotNull())
            assertEquals(xp, player.statMap.getFineXP(MAGIC))
            assertMessageSent("You do not have enough Fire Runes to cast this spell.")
        }

    private fun GameTestState.cast(
        fireCount: Int,
        smokeInPouch: Boolean = false,
        verify: GameTestScope.(beforeXp: Int) -> Unit,
    ) = runInjectedGameTest(
        CastDependencies::class,
        TestModule(),
        ComboRuneScript::class,
        CompactRuneScript::class,
        UnlimitedRuneScript::class,
        RuneSubstituteScript::class,
    ) { deps ->
        player.setBaseLevel(MAGIC, 13)
        player.setCurrentLevel(MAGIC, 13)
        player.clearInv()
        player.inv.set(0, InvObj(if (smokeInPouch) POUCH else SMOKE))
        player.inv.set(1, InvObj(AIR))
        player.inv.set(2, InvObj(FIRE, fireCount))
        player.inv.set(3, InvObj(MIND))
        if (smokeInPouch) {
            player.setVarBit("varbit.rune_pouch_type_1", checkNotNull(deps.compact[item(SMOKE)]))
            player.setVarBit(POUCH_COUNT, 1)
        }

        val registry = SpellAttackRegistry()
        with(ElementalSpells()) { SpellAttackRepository(registry).register(deps.manager) }
        val attack = checkNotNull(registry[FIRE_STRIKE])
        val spell = checkNotNull(deps.spells.getObjSpell(item(FIRE_STRIKE)))
        val coords = player.coords.translate(1, 0)
        allocZoneCollision(coords)
        val target = spawnNpc(coords, checkNotNull(ServerCacheManager.getNpc("npc.man".asRSCM(RSCMType.NPC))))
        val beforeXp = player.statMap.getFineXP(MAGIC)

        player.withProtectedAccess {
            attack.attack(this, target, CombatAttack.Spell(weapon = null, spell, defensive = false))
        }

        verify(beforeXp)
    }

    private class CastDependencies @Inject constructor(
        val spells: MagicSpellRegistry,
        val manager: SpellAttackManager,
        val compact: CompactRuneRepository,
    )

    private class TestModule : AbstractModule() {
        override fun configure() {
            install(MagicSpellModule())
            install(CombatManagerModule())
            bind(ComboRuneRepository::class.java).`in`(Scopes.SINGLETON)
            bind(CompactRuneRepository::class.java).`in`(Scopes.SINGLETON)
            bind(UnlimitedRuneRepository::class.java).`in`(Scopes.SINGLETON)
            bind(RuneSubstituteRepository::class.java).`in`(Scopes.SINGLETON)
            Multibinder.newSetBinder(binder(), SpellCastHook::class.java)
            Multibinder.newSetBinder(binder(), PvPPlayerHitHook::class.java)
        }
    }

    private companion object {
        const val FIRE_STRIKE = "obj.13_fire_strike"
        const val MAGIC = "stat.magic"
        const val AIR = "obj.airrune"
        const val FIRE = "obj.firerune"
        const val MIND = "obj.mindrune"
        const val SMOKE = "obj.smokerune"
        const val POUCH = "obj.bh_rune_pouch"
        const val POUCH_COUNT = "varbit.rune_pouch_quantity_1"

        fun item(symbol: String) = checkNotNull(ServerCacheManager.getItem(symbol.asRSCM(RSCMType.OBJ)))
    }
}

package org.rsmod.content.skills.magic.utility

import com.google.inject.AbstractModule
import com.google.inject.Scopes
import com.google.inject.multibindings.Multibinder
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.combat.commons.magic.SpellQuestRequirement
import org.rsmod.api.enums.JewelleryEnchantEnums
import org.rsmod.api.player.ui.IfOverlayButtonT
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.spells.MagicSpellModule
import org.rsmod.api.spells.runes.combo.ComboRuneRepository
import org.rsmod.api.spells.runes.combo.ComboRuneScript
import org.rsmod.api.spells.runes.compact.CompactRuneRepository
import org.rsmod.api.spells.runes.compact.CompactRuneScript
import org.rsmod.api.spells.runes.fake.FakeRuneRepository
import org.rsmod.api.spells.runes.fake.FakeRuneScript
import org.rsmod.api.spells.runes.staves.StaffSubstituteRepository
import org.rsmod.api.spells.runes.staves.StaffSubstituteScript
import org.rsmod.api.spells.runes.subs.RuneSubstituteRepository
import org.rsmod.api.spells.runes.subs.RuneSubstituteScript
import org.rsmod.api.spells.runes.unlimited.UnlimitedRuneRepository
import org.rsmod.api.spells.runes.unlimited.UnlimitedRuneScript
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj
import org.rsmod.game.ui.Component

@Execution(ExecutionMode.SAME_THREAD)
class UtilitySpellsTest {
    @Test
    fun GameTestState.`enchanting turns one item into one item and keeps it without runes`() =
        runSpellTest {
            player.inv[0] = InvObj("obj.strung_diamond_amulet", 1)
            castOn("obj.57_enchant_amulet_lvl4", slot = 0)
            assertEquals(1, player.inv.count("obj.strung_diamond_amulet"))

            player.inv[1] = InvObj("obj.cosmicrune", 2)
            player.inv[2] = InvObj("obj.earthrune", 20)
            castOn("obj.57_enchant_amulet_lvl4", slot = 0)
            assertEquals(1, player.inv.count("obj.amulet_of_power"))
            assertEquals(0, player.inv.count("obj.strung_diamond_amulet"))
            assertEquals(1, player.inv.count("obj.cosmicrune"))
            assertEquals(10, player.inv.count("obj.earthrune"))

            advance(ticks = 5)
            castOn("obj.57_enchant_amulet_lvl4", slot = 0)
            assertEquals(1, player.inv.count("obj.amulet_of_power"))
            assertEquals(1, player.inv.count("obj.cosmicrune"))
        }

    @Test
    fun GameTestState.`plank make charges the fee and runes for each plank it makes`() =
        runSpellTest {
            VarPlayerIntMapSetter.set(player, "varbit.spellbook", LUNAR)
            player.inv[0] = InvObj("obj.mahogany_logs", 1)
            player.inv[1] = InvObj("obj.mahogany_logs", 1)
            player.inv[2] = InvObj("obj.mahogany_logs", 1)
            player.inv[3] = InvObj("obj.astralrune", 10)
            player.inv[4] = InvObj("obj.naturerune", 10)
            player.inv[5] = InvObj("obj.earthrune", 100)
            player.inv[6] = InvObj("obj.coins", 2_500)
            castOn("obj.86_plank_make", slot = 0)
            advance(ticks = 30)

            assertEquals(2, player.inv.count("obj.plank_mahogany"))
            assertEquals(1, player.inv.count("obj.mahogany_logs"))
            assertEquals(400, player.inv.count("obj.coins"))
            assertEquals(6, player.inv.count("obj.astralrune"))
            assertEquals(8, player.inv.count("obj.naturerune"))
        }

    @Test
    fun GameTestState.`every enchantable item has a result and a spell`() = runSpellTest {
        val spells = JewelleryEnchantEnums.jewellery_enchant_spell
        val results = JewelleryEnchantEnums.jewellery_enchant_result
        assertEquals(40, results.keys.size)
        assertEquals(results.keys, spells.keys)
    }

    private fun GameTestScope.castOn(spellObj: String, slot: Int) {
        val spell = deps.casts.find(spellObj)
        val target = player.inv[slot]?.let { ServerCacheManager.getItem(it.id) }
        eventBus.publish(
            IfOverlayButtonT(
                player = player,
                selectedSlot = -1,
                selectedObj = null,
                targetSlot = slot,
                targetObj = target,
                selectedComponent = Component(spell.component.packed),
                targetComponent =
                    Component("component.inventory:items".asRSCM(RSCMType.COMPONENT)),
            )
        )
        advance()
    }

    private lateinit var deps: Deps

    private fun GameTestState.runSpellTest(body: GameTestScope.() -> Unit) =
        runInjectedGameTest(
            Deps::class,
            UtilitySpellsTestModule(),
            EnchantJewelleryScript::class,
            PlankMakeScript::class,
            UnlimitedRuneScript::class,
            RuneSubstituteScript::class,
            StaffSubstituteScript::class,
            FakeRuneScript::class,
            CompactRuneScript::class,
            ComboRuneScript::class,
        ) {
            deps = it
            player.clearAllInvs()
            player.setCurrentLevel("stat.magic", 99)
            player.setBaseLevel("stat.magic", 99)
            body()
        }

    private class UtilitySpellsTestModule : AbstractModule() {
        override fun configure() {
            install(MagicSpellModule())
            bind(ComboRuneRepository::class.java).`in`(Scopes.SINGLETON)
            bind(CompactRuneRepository::class.java).`in`(Scopes.SINGLETON)
            bind(FakeRuneRepository::class.java).`in`(Scopes.SINGLETON)
            bind(StaffSubstituteRepository::class.java).`in`(Scopes.SINGLETON)
            bind(RuneSubstituteRepository::class.java).`in`(Scopes.SINGLETON)
            bind(UnlimitedRuneRepository::class.java).`in`(Scopes.SINGLETON)
            Multibinder.newSetBinder(binder(), SpellQuestRequirement::class.java)
        }
    }

    class Deps @Inject constructor(val casts: SpellCasts)

    private companion object {
        const val LUNAR = 2
    }
}

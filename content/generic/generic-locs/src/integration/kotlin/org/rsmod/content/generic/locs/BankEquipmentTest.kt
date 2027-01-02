package org.rsmod.content.generic.locs

import com.google.inject.AbstractModule
import com.google.inject.Scopes
import com.google.inject.multibindings.Multibinder
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.interf.IfButtonOp
import dev.openrune.types.util.UncheckedType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.combat.weapon.WeaponSpeeds
import org.rsmod.api.combat.weapon.scripts.WeaponAttackStylesScript
import org.rsmod.api.combat.weapon.styles.AttackStyles
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.interfaces.bank.BankHook
import org.rsmod.content.interfaces.bank.openBank
import org.rsmod.content.interfaces.bank.scripts.BankInvScript
import org.rsmod.content.interfaces.bank.scripts.BankOpenScript
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@OptIn(UncheckedType::class)
@Execution(ExecutionMode.SAME_THREAD)
class BankEquipmentTest {
    @Test
    fun GameTestState.`items layout extra op wields op4 knife with full inventory`() =
        knifeIntoOffhand(Layout.Items)

    @Test
    fun GameTestState.`worn layout extra op wields op4 knife with full inventory`() =
        knifeIntoOffhand(Layout.Worn)

    @Test
    fun GameTestState.`items layout extra op displaces offhand shield into clicked slot`() =
        shieldDisplaced(Layout.Items)

    @Test
    fun GameTestState.`worn layout extra op displaces offhand shield into clicked slot`() =
        shieldDisplaced(Layout.Worn)

    @Test
    fun GameTestState.`items layout extra op wields shield swapping worn knife`() =
        shieldSwapsKnife(Layout.Items)

    @Test
    fun GameTestState.`worn layout extra op wields shield swapping worn knife`() =
        shieldSwapsKnife(Layout.Worn)

    private fun GameTestState.knifeIntoOffhand(layout: Layout) = bankTest {
        player.inv.set(2, InvObj(id(KNIFE), 1))
        extraOp(layout, 2)
        advance()

        assertNull(player.inv[2])
        assertEquals(id(KNIFE), player.worn[offhand]?.id)
        assertEquals(27, player.inv.count(SPADE))
    }

    private fun GameTestState.shieldDisplaced(layout: Layout) = bankTest {
        player.inv.set(7, InvObj(id(KNIFE), 1))
        player.worn.set(offhand, InvObj(id(SHIELD), 1))
        extraOp(layout, 7)
        advance()

        assertEquals(id(SHIELD), player.inv[7]?.id)
        assertEquals(id(KNIFE), player.worn[offhand]?.id)
        assertEquals(27, player.inv.count(SPADE))
    }

    private fun GameTestState.shieldSwapsKnife(layout: Layout) = bankTest {
        player.inv.set(4, InvObj(id(SHIELD), 1))
        player.worn.set(offhand, InvObj(id(KNIFE), 1))
        extraOp(layout, 4)
        advance()

        assertEquals(id(KNIFE), player.inv[4]?.id)
        assertEquals(id(SHIELD), player.worn[offhand]?.id)
        assertEquals(27, player.inv.count(SPADE))
    }

    /** Fresh injected scope per call, so each layout starts from identical state. */
    private fun GameTestState.bankTest(body: GameTestScope.() -> Unit) =
        runInjectedGameTest(
            WeaponSpeeds::class, CombatModule(),
            BankInvScript::class, BankOpenScript::class, WeaponAttackStylesScript::class,
        ) {
            player.clearAllInvs()
            fillWithSpades()
            body()
        }

    private fun GameTestScope.fillWithSpades() {
        for (slot in 0 until player.inv.size) {
            player.inv.set(slot, InvObj(id(SPADE), 1))
        }
    }

    private fun GameTestScope.extraOp(layout: Layout, slot: Int) {
        // BankOpenScript sets events for both bankside components on open; no layout toggle exists.
        player.openBank(eventBus)
        val component = ServerCacheManager.fromComponent(layout.component)
        player.ifButton(component, comsub = slot, op = layout.extraOp)
    }

    /** Native extra-op button per layout: inventory view uses Op9, worn-equipment view Op1. */
    private enum class Layout(val component: String, val extraOp: IfButtonOp) {
        Items("component.bankside:items", IfButtonOp.Op9),
        Worn("component.bankside:wornops", IfButtonOp.Op1),
    }

    private val GameTestScope.offhand: Int
        get() = checkNotNull(ServerCacheManager.getItem(id(KNIFE))).wearpos1

    private fun id(item: String): Int = item.asRSCM(RSCMType.OBJ)

    private class CombatModule : AbstractModule() {
        override fun configure() {
            bind(AttackStyles::class.java).`in`(Scopes.SINGLETON)
            bind(WeaponSpeeds::class.java).`in`(Scopes.SINGLETON)
            Multibinder.newSetBinder(binder(), BankHook::class.java)
        }
    }

    private companion object {
        const val KNIFE = "obj.fletching_knife"
        const val SHIELD = "obj.iron_kiteshield"
        const val SPADE = "obj.spade"
    }
}

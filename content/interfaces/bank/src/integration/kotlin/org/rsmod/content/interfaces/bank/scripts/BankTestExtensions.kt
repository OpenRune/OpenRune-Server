package org.rsmod.content.interfaces.bank.scripts

import com.google.inject.AbstractModule
import com.google.inject.Scopes
import com.google.inject.multibindings.Multibinder
import dev.openrune.types.aconverted.interf.IfButtonOp
import org.rsmod.api.combat.weapon.scripts.WeaponAttackStylesScript
import org.rsmod.api.combat.weapon.styles.AttackStyles
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.enumVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.interfaces.bank.BankHook
import org.rsmod.content.interfaces.bank.BankTab
import org.rsmod.content.interfaces.bank.bankCapacity
import org.rsmod.content.interfaces.bank.configs.BankConstants
import org.rsmod.content.interfaces.bank.configs.BankSubComponents
import org.rsmod.content.interfaces.bank.openBank
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.Inventory

typealias bank_comsubs = BankSubComponents

val SIDE_INV_DEPOSIT_1 = IfButtonOp.Op3
val SIDE_INV_DEPOSIT_5 = IfButtonOp.Op4
val SIDE_INV_DEPOSIT_X = IfButtonOp.Op7
val SIDE_INV_DEPOSIT_ALL = IfButtonOp.Op8

val MAIN_INV_WITHDRAW_1 = IfButtonOp.Op2
val MAIN_INV_WITHDRAW_5 = IfButtonOp.Op3
val MAIN_INV_WITHDRAW_X = IfButtonOp.Op6
val MAIN_INV_WITHDRAW_ALL = IfButtonOp.Op7
val MAIN_INV_CONFIGURE_CHARGES = IfButtonOp.Op9
val MAIN_INV_PLACEHOLDER = IfButtonOp.Op10
val MAIN_INV_EXAMINE = IfButtonOp.Op11

var Player.bankTabSizeMain by intVarBit(BankTab.Main.sizeVarBit)
var Player.bankTabSize1 by intVarBit(BankTab.Tab1.sizeVarBit)
var Player.bankTabSize2 by intVarBit(BankTab.Tab2.sizeVarBit)
var Player.bankTabSize3 by intVarBit(BankTab.Tab3.sizeVarBit)
var Player.insertMode by boolVarBit("varbit.bank_insertmode")
var Player.withdrawCert by boolVarBit("varbit.bank_withdrawnotes")
var Player.selectedTab by enumVarBit<BankTab>("varbit.bank_currenttab")

fun GameTestState.runBankTest(testBody: GameTestScope.() -> Unit) {
    runInjectedGameTest(
        AttackStyles::class,
        object : AbstractModule() {
            override fun configure() {
                bind(AttackStyles::class.java).`in`(Scopes.SINGLETON)
                Multibinder.newSetBinder(binder(), BankHook::class.java)
            }
        },
        BankInvScript::class,
        BankOpenScript::class,
        BankSettingsScript::class,
        WeaponAttackStylesScript::class,
    ) { testBody() }
}

fun GameTestScope.bank(player: Player): Inventory = player.invMap.getOrPut("inv.bank")

fun GameTestScope.openBank(player: Player): Inventory {
    val bank = bank(player)
    player.bankCapacity = BankConstants.default_capacity
    player.openBank(eventBus)
    return bank
}

fun BankTab.occupiedSpace(player: Player): Int {
    return player.vars[sizeVarBit]
}

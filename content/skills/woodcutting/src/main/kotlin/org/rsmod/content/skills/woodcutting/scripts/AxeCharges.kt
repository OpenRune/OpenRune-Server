package org.rsmod.content.skills.woodcutting.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import org.rsmod.api.enums.WoodcuttingEnums.woodcutting_axe_depleted
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.events.interact.HeldUEvents
import org.rsmod.api.player.events.skilling.SkillingProductPrepareEvent
import org.rsmod.api.player.events.skilling.SkillingProductSource
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onOpHeld2
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpHeldSubOp
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onOpWorn2
import org.rsmod.api.script.onOpWorn4
import org.rsmod.game.interact.HeldOp
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.isType
import org.rsmod.game.type.getInvObj
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.utils.bits.getBits
import org.rsmod.utils.bits.withBits

internal const val BURN_DISABLED = "varp.infernal_axe_burn_disabled"

private val CHARGE_BITS by lazy {
    checkNotNull(ServerCacheManager.getVarObj("varobj.charges_65535".asRSCM(RSCMType.VAROBJ))).bits
}

internal val ItemServerType.isCrystalAxe: Boolean
    get() = internalName == "obj.crystal_axe" || internalName == "obj.crystal_axe_2h"

internal val InvObj.axeCharges: Int
    get() = vars.getBits(CHARGE_BITS)

internal fun InvObj.withAxeCharges(type: ItemServerType, charges: Int): InvObj =
    InvObj(type, vars = vars.withBits(CHARGE_BITS, charges))

class AxeCharges @Inject constructor() : PluginScript() {
    override fun ScriptContext.startup() {
        onEvent<SkillingProductPrepareEvent> {
            val singing = product.source as? SkillingProductSource.CrystalSinging ?: return@onEvent
            val output = singing.item.output
            if (output.isCrystalAxe && product.item == output.internalName) {
                product.vars = product.vars.withBits(CHARGE_BITS, CRYSTAL_INITIAL)
            }
        }
        onOpHeldU(DRAGON_AXE, STONE) {
            val axe = inv[it.firstSlot] ?: return@onOpHeldU
            if (!canCreateInfernal()) return@onOpHeldU
            if (choice2("Yes", true, "No", false, "Make an infernal axe?")) {
                val charged = checkNotNull(ServerCacheManager.getItem("obj.infernal_axe".asRSCM()))
                recharge(it, axe, charged, 1)
            }
        }
        for ((charged, empty) in woodcutting_axe_depleted.filterValuesNotNull().backing) {
            val name = charged.internalName
            if (charged.interfaceOptions[1] == "Check") {
                onOpHeld2(name) { checkCharges(it.obj) }
            } else {
                onOpHeld3(name) { checkCharges(it.obj) }
            }
            onOpWorn2(name) { checkCharges(it.obj) }
            if (charged.isCrystalAxe) {
                onOpHeldU(charged, SHARD) { chargeCrystal(it, charged) }
                onOpHeldU(empty, SHARD) { chargeCrystal(it, charged) }
            } else {
                for (variant in listOf(charged, empty)) {
                    if (variant.interfaceOptions[3] == "Options") {
                        onOpHeldSubOp(variant.internalName) {
                            if (it.op == HeldOp.Op4 && it.subop == 1 && inv[it.slot] == it.obj) {
                                toggleBurn()
                            }
                        }
                    }
                }
                onOpWorn4(name) { toggleBurn() }
                onOpWorn4(empty.internalName) { toggleBurn() }
                onOpHeldU(empty, STONE) { chargeInfernal(it, charged) }
                onOpHeldU(empty, DRAGON_AXE) { chargeInfernal(it, charged) }
            }
        }
        onOpHeld4("obj.infernal_axe") { toggleBurn() }
        onOpHeld3("obj.infernal_axe_empty") { toggleBurn() }
    }

    private fun ProtectedAccess.canCreateInfernal(): Boolean {
        if (statBase("stat.woodcutting") < 61 || statBase("stat.firemaking") < 85) {
            mes("You need 61 Woodcutting and 85 Firemaking to make an infernal axe.")
            return false
        }
        return true
    }

    private fun ProtectedAccess.checkCharges(axe: InvObj) {
        val type = getInvObj(axe)
        val remaining = axe.axeCharges
        if (type.isCrystalAxe) {
            mes("Your ${type.lowercaseName} has $remaining charges remaining.")
        } else {
            mes("Your ${type.lowercaseName} has ${remaining * 100.0 / INFERNAL_CHARGES}% charge remaining.")
        }
    }

    private fun ProtectedAccess.toggleBurn() {
        val enable = vars[BURN_DISABLED] != 0
        vars[BURN_DISABLED] = if (enable) 0 else 1
        mes("Your infernal axe will ${if (enable) "now" else "no longer"} burn logs.")
    }

    private suspend fun ProtectedAccess.chargeCrystal(event: HeldUEvents.Type, charged: ItemServerType) {
        val axe = inv[event.firstSlot] ?: return
        val capacity = (CRYSTAL_MAX - axe.axeCharges) / CHARGES_PER_SHARD
        if (capacity <= 0) {
            mes("Your axe cannot hold another crystal shard.")
            return
        }
        val available = minOf(capacity, inv[event.secondSlot]?.count ?: return)
        val requested = countDialog("How many crystal shards would you like to add? (1-$available)")
        if (requested <= 0) return
        recharge(event, axe, charged, minOf(requested, available))
    }

    private suspend fun ProtectedAccess.chargeInfernal(event: HeldUEvents.Type, charged: ItemServerType) {
        val axe = inv[event.firstSlot] ?: return
        val title = "Use your ${event.second.lowercaseName} to recharge your infernal axe?"
        if (choice2("Yes", true, "No", false, title)) {
            recharge(event, axe, charged, 1)
        }
    }

    internal fun ProtectedAccess.recharge(
        event: HeldUEvents.Type,
        axe: InvObj,
        charged: ItemServerType,
        amount: Int,
    ) {
        val material = inv[event.secondSlot]
        if (axe.isType(DRAGON_AXE) && !canCreateInfernal()) return
        if (
            inv[event.firstSlot] != axe || !axe.isType(event.first) || axe.count != 1 ||
                !material.isType(event.second) || amount !in 1..material.count
        ) {
            mes("You no longer have the items to recharge your axe.")
            return
        }

        val total = if (charged.isCrystalAxe) {
            if (amount > (CRYSTAL_MAX - axe.axeCharges) / CHARGES_PER_SHARD) {
                mes("Your axe cannot hold that many crystal shards.")
                return
            }
            axe.axeCharges + amount * CHARGES_PER_SHARD
        } else {
            if (axe.axeCharges != 0 || amount != 1) {
                mes("You can't recharge your axe that way.")
                return
            }
            INFERNAL_CHARGES
        }
        val updated = axe.withAxeCharges(charged, total)
        val result =
            player.invTransaction(inv) {
                val target = select(inv)
                delete(target, material.id, amount, slot = event.secondSlot)
                delete(target, axe.id, 1, slot = event.firstSlot)
                add(target, updated.id, 1, updated.vars, slot = event.firstSlot)
            }
        if (!result.success) {
            mes("You couldn't recharge your axe.")
            return
        }
        if (!charged.isCrystalAxe) {
            statAdvance("stat.firemaking", 350.0)
            statAdvance("stat.woodcutting", 200.0)
        }
        checkCharges(updated)
    }

    private companion object {
        const val STONE = "obj.smouldering_stone"
        const val DRAGON_AXE = "obj.dragon_axe"
        const val SHARD = "obj.prif_crystal_shard"
        const val INFERNAL_CHARGES = 5_000
        const val CRYSTAL_INITIAL = 10_000
        const val CHARGES_PER_SHARD = 100
        const val CRYSTAL_MAX = 20_000
    }
}

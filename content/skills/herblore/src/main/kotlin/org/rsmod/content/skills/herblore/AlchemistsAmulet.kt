package org.rsmod.content.skills.herblore

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.obj.charges.ObjChargeManager
import org.rsmod.api.obj.charges.ObjChargeManager.Companion.isFailure
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpHeld5
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onOpWorn2
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.isType
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

object AlchemistsAmulet {
    const val CHARGED = "obj.amulet_of_chemistry_imbued_charged"
    const val UNCHARGED = "obj.amulet_of_chemistry_imbued_uncharged"
    const val CHARGES = "varobj.charges_16383"
    const val MAX_CHARGES = 5_000
    const val FREE_CHARGES = 50
    const val CHARGES_PER_AMULET = 10
    const val PROC_CHANCE_PERCENT = 15
    const val CHEMISTRY = "obj.amulet_of_chemistry"
    const val CHEMISTRY_NOTED = "obj.cert_amulet_of_chemistry"

    private val charges = ObjChargeManager()

    fun wornCharges(player: Player): Int {
        val worn = player.worn[Wearpos.Front.slot] ?: return 0
        if (!worn.isType(CHARGED)) return 0
        return charges.getCharges(worn, CHARGES)
    }

    fun spendWornCharge(player: Player) {
        charges.reduceWornCharges(player, Wearpos.Front, CHARGES, 1)
    }
}

class AlchemistsAmuletScript @Inject constructor(private val charges: ObjChargeManager) :
    PluginScript() {
    override fun ScriptContext.startup() {
        onOpHeld3(AlchemistsAmulet.CHARGED) { check(inv[it.slot]) }
        onOpWorn2(AlchemistsAmulet.CHARGED) { check(player.worn[Wearpos.Front.slot]) }
        onOpHeld4(AlchemistsAmulet.CHARGED) { chargeMenu(it.slot) }
        onOpHeld4(AlchemistsAmulet.UNCHARGED) { chargeMenu(it.slot) }
        onOpHeld5(AlchemistsAmulet.CHARGED) { uncharge(it.slot) }
        for (target in listOf(AlchemistsAmulet.CHARGED, AlchemistsAmulet.UNCHARGED)) {
            for (source in listOf(AlchemistsAmulet.CHEMISTRY, AlchemistsAmulet.CHEMISTRY_NOTED)) {
                onOpHeldU(target, source) { chargeMenu(it.firstSlot) }
            }
        }
    }

    private fun ProtectedAccess.check(amulet: InvObj?) {
        val count = charges.getCharges(amulet, AlchemistsAmulet.CHARGES)
        mes("Your Alchemist's amulet has $count charges left.")
    }

    private suspend fun ProtectedAccess.chargeMenu(slot: Int) {
        val held = chemistryHeld()
        if (held == 0) {
            mes(
                "You don't appear to have any Amulets of Chemistry which you can use to charge " +
                    "your Alchemist's amulet."
            )
            return
        }
        val room = AlchemistsAmulet.MAX_CHARGES - charges.getCharges(inv[slot], AlchemistsAmulet.CHARGES)
        if (room <= 0) {
            mes("Your Alchemist's amulet is already fully charged.")
            return
        }
        val cap = minOf(held, ceilDiv(room, AlchemistsAmulet.CHARGES_PER_AMULET))
        val amount = countDialog("How many amulets do you want to apply? (Up to $cap)")
        if (amount > 0) charge(slot, minOf(amount, cap))
    }

    private fun ProtectedAccess.chemistryHeld(): Int =
        inv.count(AlchemistsAmulet.CHEMISTRY) + inv.count(AlchemistsAmulet.CHEMISTRY_NOTED)

    private fun ProtectedAccess.charge(slot: Int, requested: Int) {
        val amulet = inv[slot] ?: return
        if (!amulet.isType(AlchemistsAmulet.CHARGED) && !amulet.isType(AlchemistsAmulet.UNCHARGED)) {
            return
        }
        val before = charges.getCharges(amulet, AlchemistsAmulet.CHARGES)
        val room = AlchemistsAmulet.MAX_CHARGES - before
        val usable = minOf(requested, chemistryHeld(), ceilDiv(room, AlchemistsAmulet.CHARGES_PER_AMULET))
        if (usable <= 0) return
        val unnoted = minOf(usable, inv.count(AlchemistsAmulet.CHEMISTRY))
        val noted = usable - unnoted
        val taken =
            player.invTransaction(inv) {
                val from = select(inv)
                if (unnoted > 0) delete(from, AlchemistsAmulet.CHEMISTRY.asRSCM(RSCMType.OBJ), unnoted)
                if (noted > 0) delete(from, AlchemistsAmulet.CHEMISTRY_NOTED.asRSCM(RSCMType.OBJ), noted)
            }
        if (taken.failure) return
        val add = usable * AlchemistsAmulet.CHARGES_PER_AMULET
        val result = charges.addCharges(inv, slot, add, AlchemistsAmulet.CHARGES, AlchemistsAmulet.MAX_CHARGES)
        if (result.isFailure()) {
            player.invTransaction(inv) {
                val into = select(inv)
                if (unnoted > 0) add(into, AlchemistsAmulet.CHEMISTRY.asRSCM(RSCMType.OBJ), unnoted)
                if (noted > 0) add(into, AlchemistsAmulet.CHEMISTRY_NOTED.asRSCM(RSCMType.OBJ), noted)
            }
            return
        }
        val applied = result.total - before
        if (before == 0) {
            mes("You apply $applied charges to your Alchemist's amulet.")
        } else {
            mes(
                "You apply an additional $applied charges to your Alchemist's amulet. " +
                    "It now has ${result.total} charges in total."
            )
        }
    }

    private suspend fun ProtectedAccess.uncharge(slot: Int) {
        val returned =
            charges.getCharges(inv[slot], AlchemistsAmulet.CHARGES) /
                AlchemistsAmulet.CHARGES_PER_AMULET
        val proceed =
            choice2(
                "Proceed.",
                true,
                "Cancel.",
                false,
                title = "Uncharge your amulet for all its charges? (regaining $returned amulets)",
            )
        if (!proceed) return
        val amulet = inv[slot]
        if (amulet == null || !amulet.isType(AlchemistsAmulet.CHARGED)) return
        val regained =
            charges.getCharges(amulet, AlchemistsAmulet.CHARGES) /
                AlchemistsAmulet.CHARGES_PER_AMULET
        if (regained > 0 && invAdd(inv, AlchemistsAmulet.CHEMISTRY_NOTED, regained).failure) {
            mes("You don't have enough inventory space.")
            return
        }
        charges.removeAllCharges(inv, slot, AlchemistsAmulet.CHARGES)
        mes(
            "You uncharge your Alchemist's amulet, regaining $regained amulets of chemistry in " +
                "the process."
        )
    }

    private fun ceilDiv(value: Int, divisor: Int): Int = (value + divisor - 1) / divisor
}

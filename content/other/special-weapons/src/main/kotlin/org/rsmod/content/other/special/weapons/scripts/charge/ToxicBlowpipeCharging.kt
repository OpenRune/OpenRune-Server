package org.rsmod.content.other.special.weapons.scripts.charge

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import kotlin.math.min
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.righthand
import org.rsmod.api.player.worn.ToxicBlowpipe
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpHeld5
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onOpWorn2
import org.rsmod.api.utils.format.formatAmount
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.type.getInvObj
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class ToxicBlowpipeCharging @Inject constructor(private val objRepo: ObjRepository) : PluginScript() {
    override fun ScriptContext.startup() {
        for (pipe in ToxicBlowpipe.LOADED_PIPES) {
            onOpHeld3(pipe) { check(it.inventory[it.slot]) }
            onOpHeld4(pipe) { unload(it.inventory, it.slot) }
            onOpHeld5(pipe) { uncharge(it.inventory, it.slot) }
            onOpWorn2(pipe) { check(player.righthand) }
        }
        for (pipe in ToxicBlowpipe.EMPTY_PIPES) {
            onOpHeld4(pipe) { dismantle(it.inventory, it.slot) }
        }
        for (pipe in ToxicBlowpipe.PIPES) {
            onOpHeldU(pipe, ToxicBlowpipe.SCALES) { addScales(inv, it.firstSlot) }
            for (dart in ToxicBlowpipe.DARTS) {
                onOpHeldU(pipe, dart.obj) { addDarts(inv, it.firstSlot, dart) }
            }
            for (poisoned in ToxicBlowpipe.POISONED_DARTS) {
                onOpHeldU(pipe, poisoned) {
                    mes("You can only load unpoisoned darts into a toxic blowpipe.")
                }
            }
        }
    }

    private fun ProtectedAccess.check(obj: InvObj?) {
        if (obj == null || !ToxicBlowpipe.isPipe(obj)) {
            return
        }
        val darts = ToxicBlowpipe.dartCount(obj)
        val scales = ToxicBlowpipe.scales(obj)
        val dart = ToxicBlowpipe.dart(ToxicBlowpipe.dartType(obj))
        val percent = scales * 1000 / ToxicBlowpipe.MAX_CHARGES / 10.0
        val dartLine =
            if (darts > 0 && dart != null) {
                val name = getInvObj(InvObj(dart.obj)).name
                "Darts: <col=$CHARGE_COLOUR>$name x ${darts.formatAmount}</col>."
            } else {
                "Darts: <col=$CHARGE_COLOUR>None</col>."
            }
        mes("$dartLine Scales: <col=$CHARGE_COLOUR>${scales.formatAmount} ($percent%)</col>.")
    }

    private suspend fun ProtectedAccess.addScales(inventory: Inventory, slot: Int) {
        val pipe = inventory[slot] ?: return
        if (!ToxicBlowpipe.isPipe(pipe)) {
            return
        }
        val current = ToxicBlowpipe.scales(pipe)
        val room = ToxicBlowpipe.MAX_CHARGES - current
        if (room <= 0) {
            mes("The blowpipe is already fully charged with scales.")
            return
        }
        val available = invTotal(inv, ToxicBlowpipe.SCALES)
        if (available <= 0) {
            return
        }
        val max = min(room, available)
        val requested =
            if (scaleUsersInInv() <= 1) {
                max
            } else {
                min(
                    countDialog("How many scales would you like to use? (0 - ${max.formatAmount})"),
                    max,
                )
            }
        if (requested <= 0) {
            return
        }
        applyScales(inventory, slot, requested)
    }

    fun ProtectedAccess.applyScales(inventory: Inventory, slot: Int, requested: Int) {
        val pipe = inventory[slot] ?: return
        if (!ToxicBlowpipe.isPipe(pipe) || requested <= 0) {
            return
        }
        val current = ToxicBlowpipe.scales(pipe)
        val add =
            min(
                requested,
                min(ToxicBlowpipe.MAX_CHARGES - current, invTotal(inv, ToxicBlowpipe.SCALES)),
            )
        if (add <= 0) {
            return
        }
        if (invDel(inv, ToxicBlowpipe.SCALES, add).failure) {
            return
        }
        inventory[slot] =
            ToxicBlowpipe.withCharges(
                pipe,
                ToxicBlowpipe.dartType(pipe),
                ToxicBlowpipe.dartCount(pipe),
                current + add,
            )
        check(inventory[slot])
    }

    private fun ProtectedAccess.addDarts(
        inventory: Inventory,
        slot: Int,
        dart: ToxicBlowpipe.Dart,
    ) {
        val pipe = inventory[slot] ?: return
        if (!ToxicBlowpipe.isPipe(pipe)) {
            return
        }
        val currentType = ToxicBlowpipe.dartType(pipe)
        val currentCount = ToxicBlowpipe.dartCount(pipe)
        if (currentCount > 0 && currentType != dart.type) {
            if (!unloadIntoInv(inventory, slot)) {
                return
            }
        }
        val updated = inventory[slot] ?: return
        val room = ToxicBlowpipe.MAX_CHARGES - ToxicBlowpipe.dartCount(updated)
        if (room <= 0) {
            mes("The blowpipe is already full of darts.")
            return
        }
        val available = invTotal(inv, dart.obj)
        if (available <= 0) {
            return
        }
        applyDarts(inventory, slot, dart, min(room, available))
    }

    fun ProtectedAccess.applyDarts(
        inventory: Inventory,
        slot: Int,
        dart: ToxicBlowpipe.Dart,
        requested: Int,
    ) {
        val pipe = inventory[slot] ?: return
        if (!ToxicBlowpipe.isPipe(pipe) || requested <= 0) {
            return
        }
        val currentType = ToxicBlowpipe.dartType(pipe)
        val currentCount = ToxicBlowpipe.dartCount(pipe)
        if (currentCount > 0 && currentType != dart.type) {
            return
        }
        val add =
            min(
                requested,
                min(ToxicBlowpipe.MAX_CHARGES - currentCount, invTotal(inv, dart.obj)),
            )
        if (add <= 0) {
            return
        }
        if (invDel(inv, dart.obj, add).failure) {
            return
        }
        inventory[slot] =
            ToxicBlowpipe.withCharges(pipe, dart.type, currentCount + add, ToxicBlowpipe.scales(pipe))
        check(inventory[slot])
    }

    private fun ProtectedAccess.unload(inventory: Inventory, slot: Int) {
        unloadIntoInv(inventory, slot)
    }

    fun ProtectedAccess.unloadIntoInv(inventory: Inventory, slot: Int): Boolean {
        val pipe = inventory[slot] ?: return false
        if (!ToxicBlowpipe.isPipe(pipe)) {
            return false
        }
        val count = ToxicBlowpipe.dartCount(pipe)
        val dart = ToxicBlowpipe.dart(ToxicBlowpipe.dartType(pipe))
        if (count <= 0 || dart == null) {
            mes("The blowpipe has no darts to unload.")
            return false
        }
        if (dart.obj !in inv && inv.freeSpace() < 1) {
            mes("You don't have enough inventory space to unload the blowpipe.")
            return false
        }
        inventory[slot] = ToxicBlowpipe.withCharges(pipe, 0, 0, ToxicBlowpipe.scales(pipe))
        invAddOrDrop(objRepo, dart.obj, count)
        mes("You unload the darts from the blowpipe.")
        return true
    }

    private suspend fun ProtectedAccess.uncharge(inventory: Inventory, slot: Int) {
        val pipe = inventory[slot] ?: return
        if (!ToxicBlowpipe.isLoaded(pipe)) {
            return
        }
        val confirmed =
            choice2("Proceed.", true, "Cancel.", false, title = "Uncharge the blowpipe?")
        if (!confirmed) {
            return
        }
        applyUncharge(inventory, slot)
    }

    fun ProtectedAccess.applyUncharge(inventory: Inventory, slot: Int) {
        val pipe = inventory[slot] ?: return
        if (!ToxicBlowpipe.isPipe(pipe)) {
            return
        }
        val dartCount = ToxicBlowpipe.dartCount(pipe)
        val scales = ToxicBlowpipe.scales(pipe)
        val dart = ToxicBlowpipe.dart(ToxicBlowpipe.dartType(pipe))
        val needed =
            (if (dartCount > 0 && dart != null && dart.obj !in inv) 1 else 0) +
                (if (scales > 0 && ToxicBlowpipe.SCALES !in inv) 1 else 0)
        if (inv.freeSpace() < needed) {
            mes("You don't have enough inventory space to uncharge the blowpipe.")
            return
        }
        inventory[slot] = InvObj(ToxicBlowpipe.emptyVariant(pipe))
        if (dartCount > 0 && dart != null) {
            invAddOrDrop(objRepo, dart.obj, dartCount)
        }
        if (scales > 0) {
            invAddOrDrop(objRepo, ToxicBlowpipe.SCALES, scales)
        }
        mes("You uncharge the blowpipe.")
    }

    private suspend fun ProtectedAccess.dismantle(inventory: Inventory, slot: Int) {
        val pipe = inventory[slot] ?: return
        if (!ToxicBlowpipe.isEmpty(pipe)) {
            return
        }
        val confirmed =
            choice2("Proceed.", true, "Cancel.", false, title = "Dismantle the blowpipe?")
        if (!confirmed) {
            return
        }
        applyDismantle(inventory, slot)
    }

    fun ProtectedAccess.applyDismantle(inventory: Inventory, slot: Int) {
        val pipe = inventory[slot] ?: return
        if (!ToxicBlowpipe.isEmpty(pipe)) {
            return
        }
        if (invDel(inventory, ToxicBlowpipe.emptyVariant(pipe), 1, slot = slot).failure) {
            return
        }
        invAddOrDrop(objRepo, ToxicBlowpipe.SCALES, ToxicBlowpipe.DISMANTLE_SCALES)
        mes("You dismantle the blowpipe and receive 20,000 Zulrah scales.")
    }

    private fun ProtectedAccess.scaleUsersInInv(): Int =
        inv.count { it != null && it.id in SCALE_USER_IDS }

    private companion object {
        const val CHARGE_COLOUR = "007f00"
        val SCALE_USERS =
            arrayOf(
                "obj.toxic_blowpipe",
                "obj.toxic_blowpipe_loaded",
                "obj.toxic_blowpipe_ornament",
                "obj.toxic_blowpipe_loaded_ornament",
                "obj.serpentine_helm",
                "obj.serpentine_helm_charged",
                "obj.serpentine_helm_cyan",
                "obj.serpentine_helm_charged_cyan",
                "obj.serpentine_helm_red",
                "obj.serpentine_helm_charged_red",
                "obj.toxic_tots_charged",
                "obj.toxic_tots_uncharged",
                "obj.toxic_tots_charged_orn",
                "obj.toxic_tots_uncharged_orn",
                "obj.toxic_tots_i_charged",
                "obj.toxic_tots_i_uncharged",
                "obj.toxic_tots_i_charged_orn",
                "obj.toxic_tots_i_uncharged_orn",
                "obj.toxic_sotd",
                "obj.toxic_sotd_charged",
            )
        val SCALE_USER_IDS = SCALE_USERS.map { it.asRSCM(RSCMType.OBJ) }.toSet()
    }
}

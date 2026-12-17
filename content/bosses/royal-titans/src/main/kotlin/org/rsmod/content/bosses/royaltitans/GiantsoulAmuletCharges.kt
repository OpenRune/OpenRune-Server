package org.rsmod.content.bosses.royaltitans

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.utils.bits.getBits
import org.rsmod.utils.bits.withBits

internal object GiantsoulAmuletRefs {
    const val CHARGED = "obj.giantsoul_amulet_charged"
    const val UNCHARGED = "obj.giantsoul_amulet_uncharged"
    const val BIG_BONES = "obj.big_bones"
    const val NOTED_BIG_BONES = "obj.cert_big_bones"
    const val LAW_RUNE = "obj.lawrune"
    const val MAX_CHARGES = 16_000
    const val CHARGE_VAROBJ = "varobj.charges_16383"
}

internal class GiantsoulAmuletCharges(
    private val chargedName: String,
    private val unchargedName: String,
    private val bits: IntRange,
    private val max: Int,
) {
    private val charged = chargedName.asRSCM(RSCMType.OBJ)
    private val uncharged = unchargedName.asRSCM(RSCMType.OBJ)
    private val boneIds =
        listOf(GiantsoulAmuletRefs.BIG_BONES, GiantsoulAmuletRefs.NOTED_BIG_BONES).map {
            it.asRSCM(RSCMType.OBJ)
        }
    private val lawRune = GiantsoulAmuletRefs.LAW_RUNE.asRSCM(RSCMType.OBJ)

    fun isAmulet(obj: InvObj?): Boolean = obj != null && (obj.id == charged || obj.id == uncharged)

    fun charges(obj: InvObj?): Int =
        if (obj == null || obj.id != charged) 0 else obj.vars.getBits(bits)

    fun room(obj: InvObj?): Int {
        if (!isAmulet(obj)) {
            return 0
        }
        return (max - charges(obj)).coerceAtLeast(0)
    }

    fun boneCount(inv: Inventory): Int = count(inv, boneIds)

    fun lawRuneCount(inv: Inventory): Int = count(inv, listOf(lawRune))

    fun maxAdd(inv: Inventory, slot: Int): Int {
        val obj = inv[slot] ?: return 0
        if (!isAmulet(obj)) {
            return 0
        }
        return minOf(room(obj), boneCount(inv), lawRuneCount(inv))
    }

    fun add(inv: Inventory, slot: Int, requested: Int): ChargeResult {
        val obj = inv[slot] ?: return ChargeResult.Missing
        if (!isAmulet(obj)) {
            return ChargeResult.Missing
        }
        val current = charges(obj)
        val room = max - current
        if (room <= 0) {
            return ChargeResult.Full
        }
        val available = minOf(room, boneCount(inv), lawRuneCount(inv))
        if (available <= 0) {
            return ChargeResult.NoMaterials
        }
        val amount = requested.coerceIn(0, available)
        if (amount <= 0) {
            return ChargeResult.Invalid
        }
        consume(inv, boneIds, amount)
        consume(inv, listOf(lawRune), amount)
        val total = current + amount
        val vars = obj.vars.withBits(bits, total)
        inv[slot] = InvObj(chargedName, 1, vars)
        return ChargeResult.Charged(added = amount, total = total)
    }

    fun spend(inv: Inventory, slot: Int): Int? {
        val obj = inv[slot] ?: return null
        if (obj.id != charged) {
            return null
        }
        val current = charges(obj)
        if (current <= 0) {
            return null
        }
        val left = current - 1
        val vars = obj.vars.withBits(bits, left)
        inv[slot] =
            if (left == 0) {
                InvObj(unchargedName, 1, vars)
            } else {
                obj.copy(vars = vars)
            }
        return left
    }

    private fun count(inv: Inventory, ids: List<Int>): Int {
        val wanted = ids.toSet()
        var total = 0L
        for (obj in inv) {
            if (obj != null && obj.id in wanted) {
                total += obj.count.coerceAtLeast(0).toLong()
            }
        }
        return total.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }

    private fun consume(inv: Inventory, ids: List<Int>, amount: Int) {
        val wanted = ids.toSet()
        var remaining = amount
        for (slot in 0 until inv.size) {
            if (remaining <= 0) {
                return
            }
            val obj = inv[slot] ?: continue
            if (obj.id !in wanted) {
                continue
            }
            val take = minOf(remaining, obj.count)
            if (take <= 0) {
                continue
            }
            inv[slot] =
                if (take == obj.count) {
                    null
                } else {
                    obj.copy(count = obj.count - take)
                }
            remaining -= take
        }
        check(remaining == 0) { "Giantsoul amulet consumed more materials than were held." }
    }
}

internal sealed interface ChargeResult {
    data object Missing : ChargeResult

    data object Full : ChargeResult

    data object NoMaterials : ChargeResult

    data object Invalid : ChargeResult

    data class Charged(val added: Int, val total: Int) : ChargeResult
}

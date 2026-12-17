package org.rsmod.content.bosses.royaltitans

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory

internal class GiantsoulAmuletExchange(
    private val unchargedName: String,
    private val chargedName: String,
    private val notedBonesName: String,
) {
    private val amulets =
        setOf(unchargedName.asRSCM(RSCMType.OBJ), chargedName.asRSCM(RSCMType.OBJ))
    private val notedBones = notedBonesName.asRSCM(RSCMType.OBJ)

    fun count(inv: Inventory): Int {
        var total = 0L
        for (obj in inv) {
            if (obj != null && obj.id in amulets) {
                total += obj.count.coerceAtLeast(0).toLong()
            }
        }
        return total.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }

    fun exchange(inv: Inventory, requested: Int): Boolean {
        if (requested <= 0) {
            return false
        }
        val owned = count(inv).toLong()
        val amount = minOf(requested.toLong(), owned)
        if (amount <= 0) {
            return false
        }
        val boneCount = amount * BONES_PER_AMULET
        if (boneCount > Int.MAX_VALUE) {
            return false
        }

        val existingBonesSlot = inv.indexOfFirst { it?.id == notedBones }
        if (existingBonesSlot >= 0) {
            val held = inv[existingBonesSlot]?.count ?: 0
            if (held.toLong() + boneCount > Int.MAX_VALUE) {
                return false
            }
        }

        val removals = amuletRemovals(inv, amount.toInt())
        if (existingBonesSlot < 0) {
            val freesSlot =
                removals.any { (slot, take) -> take >= (inv[slot]?.count ?: 0) }
            if (!freesSlot && inv.none { it == null }) {
                return false
            }
        }

        for ((slot, take) in removals) {
            val obj = inv[slot] ?: continue
            inv[slot] =
                if (take >= obj.count) {
                    null
                } else {
                    obj.copy(count = obj.count - take)
                }
        }
        val totalBones = boneCount.toInt()
        if (existingBonesSlot >= 0) {
            val held = inv[existingBonesSlot]?.count ?: 0
            inv[existingBonesSlot] = InvObj(notedBonesName, held + totalBones)
        } else {
            val freeSlot = inv.indexOfFirst { it == null }
            if (freeSlot < 0) {
                return false
            }
            inv[freeSlot] = InvObj(notedBonesName, totalBones)
        }
        return true
    }

    private fun amuletRemovals(inv: Inventory, amount: Int): List<Pair<Int, Int>> {
        val removals = mutableListOf<Pair<Int, Int>>()
        var remaining = amount
        for (slot in 0 until inv.size) {
            if (remaining <= 0) {
                break
            }
            val obj = inv[slot] ?: continue
            if (obj.id !in amulets) {
                continue
            }
            val take = minOf(remaining, obj.count)
            if (take > 0) {
                removals += slot to take
                remaining -= take
            }
        }
        return removals
    }

    private companion object {
        private const val BONES_PER_AMULET = 30L
    }
}

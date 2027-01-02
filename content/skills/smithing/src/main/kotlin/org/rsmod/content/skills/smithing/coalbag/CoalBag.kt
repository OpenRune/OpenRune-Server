package org.rsmod.content.skills.smithing.coalbag

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.inv.storage.VirtualStorage
import org.rsmod.api.inv.storage.mutate
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.game.entity.Player

object CoalBag : VirtualStorage {
    private var Player.storedCoal by intVarBit("varbit.coal_bag_storage_count")

    fun isCoal(itemInternal: String): Boolean = itemInternal == "obj.coal"

    fun isInInventory(player: Player): Boolean =
        player.inv.physicalCount("obj.coal_bag") > 0 || shouldInterceptIncoming(player)

    fun shouldInterceptIncoming(player: Player): Boolean =
        player.inv.physicalCount("obj.coal_bag_open") > 0

    fun capacity(player: Player): Int =
        if ("obj.skillcape_smithing" in player.worn || "obj.skillcape_smithing_trimmed" in player.worn || "obj.skillcape_max" in player.worn) {
            36
        } else {
            27
        }

    fun storedAmount(player: Player): Int = player.storedCoal

    override fun snapshot(player: Player): Map<Int, Int> {
        val amount = storedAmount(player)
        return if (amount > 0) mapOf(COAL_ID to amount) else emptyMap()
    }

    fun freeSpace(player: Player): Int =
        (capacity(player) - storedAmount(player)).coerceAtLeast(0)

    fun addStored(player: Player, amount: Int) {
        mutate(player) { player.storedCoal += amount }
    }

    fun removeStored(player: Player, amount: Int): Int =
        mutate(player) {
            val removed = minOf(player.storedCoal, amount)
            player.storedCoal -= removed
            removed
        }

    fun depositUpTo(player: Player, amount: Int): Int {
        val toAdd = minOf(amount, freeSpace(player))
        if (toAdd <= 0) {
            return 0
        }
        addStored(player, toAdd)
        return toAdd
    }

    private val COAL_ID = "obj.coal".asRSCM(RSCMType.OBJ)
}

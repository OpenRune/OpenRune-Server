package org.rsmod.content.skills.smithing.coalbag

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.analytics.VirtualStorageTracker
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.game.entity.Player

object CoalBag {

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

    fun freeSpace(player: Player): Int =
        (capacity(player) - storedAmount(player)).coerceAtLeast(0)

    fun addStored(player: Player, amount: Int) {
        player.storedCoal += amount
        VirtualStorageTracker.moved(player, STORE, COAL_ID, amount)
    }

    fun removeStored(player: Player, amount: Int): Int {
        val removed = minOf(player.storedCoal, amount)
        player.storedCoal -= removed
        VirtualStorageTracker.moved(player, STORE, COAL_ID, -removed)
        return removed
    }

    fun depositUpTo(player: Player, amount: Int): Int {
        val toAdd = minOf(amount, freeSpace(player))
        if (toAdd <= 0) {
            return 0
        }
        addStored(player, toAdd)
        return toAdd
    }

    private const val STORE = "coal_bag"
    private val COAL_ID = "obj.coal".asRSCM(RSCMType.OBJ)
}

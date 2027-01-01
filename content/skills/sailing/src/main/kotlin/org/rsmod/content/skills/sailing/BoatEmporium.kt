package org.rsmod.content.skills.sailing

import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.table.sailing.SailingBoatRow
import org.rsmod.content.interfaces.omnishop.OmnishopStockHandler
import org.rsmod.content.interfaces.omnishop.OmnishopStockHandlers
import org.rsmod.content.interfaces.omnishop.openOmnishop
import org.rsmod.game.entity.Player

/**
 * A shipwright's Buy-boat: the Boat Emporium omnishop (`sailing_boat_shop`). The cache has the
 * stock, a deed per boat type at its price in coins, each naming its `sailing_boat` row; a boat
 * bought here is moored at the shipwright's port. The info text, the delivery and its sound and
 */
public object BoatEmporium : OmnishopStockHandler {
    public const val SHOP: String = "dbrow.sailing_boat_shop"
    private const val SAILING = "stat.sailing"
    private const val STOCK_OBJ = "dbcol.omnishop_stock_data:omnishop_stock_obj"
    private const val STOCK_BOAT = "dbcol.omnishop_stock_data:omnishop_stock_description_dynamic"
    private const val DELIVERED_SOUND = "synth.coins_jingle_1"

    /** The port of the shipwright each player is buying from. */
    private val buyingAt = HashMap<Player, SailingPort>()

    public fun register() {
        OmnishopStockHandlers.register(SHOP, this)
    }

    /** Opens the Boat Emporium for a boat moored at [port]. */
    public fun ProtectedAccess.openEmporium(port: SailingPort) {
        buyingAt[player] = port
        openOmnishop(SHOP)
    }

    public fun forget(player: Player) {
        buyingAt.remove(player)
    }

    override fun describe(access: ProtectedAccess, stockRow: Int): String? {
        val boat = boatRow(stockRow) ?: return null
        val type = BoatType.fromTypeId(boat.typeId)
        val lines =
            mutableListOf(
                "Sailing level: ${boat.levelRequired}",
                "Size: ${boat.sizeDesc}",
                "Player capacity: ${boat.playerCapacity}",
                "Crew capacity: ${boat.crewCapacity ?: 0}",
                "Facility slots: ${boat.facilityAmount ?: 0}",
            )
        // Live notes the skiff's and sloop's hold, not the raft's.
        if (type == BoatType.Skiff || type == BoatType.Sloop) {
            lines += ""
            lines += "Comes with a pre-built basic cargo hold."
        }
        return lines.joinToString("<br>")
    }

    override fun canBuy(access: ProtectedAccess, stockRow: Int): Boolean {
        val player = access.player
        val boat = boatRow(stockRow) ?: return false
        if (player !in buyingAt || BoatType.fromTypeId(boat.typeId) == null) {
            return false
        }
        if (access.statBase(SAILING) < boat.levelRequired) {
            access.mes("You need a Sailing level of ${boat.levelRequired} to buy ${boat.inlineName}.")
            return false
        }
        val owned = PlayerBoats.all(player).size
        if (PlayerBoats.freeSlot(player) == null || owned >= PlayerBoats.allowed(access.statBase(SAILING))) {
            access.mes("You don't have a free boat slot.")
            return false
        }
        return true
    }

    override fun cannotAfford(stockRow: Int): String = "You don't have enough coins to buy this boat."

    /** Paid for: the boat is moored at the shipwright's port, and a message box shows its deed. */
    override suspend fun deliver(access: ProtectedAccess, stockRow: Int) {
        val player = access.player
        val port = buyingAt[player] ?: return
        val boat = boatRow(stockRow) ?: return
        val type = BoatType.fromTypeId(boat.typeId) ?: return
        val slot = PlayerBoats.freeSlot(player) ?: return
        PlayerBoats.add(player, slot, type, port)
        player.soundSynth(DELIVERED_SOUND)
        access.ifClose()
        val deed = OmnishopStockHandlers.stockInts(stockRow, STOCK_OBJ).firstOrNull()
        access.startDialogue {
            val text = "Your brand new boat has been delivered to ${port.theName}."
            if (deed != null) objbox(RSCM.getReverseMapping(RSCMType.OBJ, deed), text) else mesbox(text)
        }
    }

    private fun boatRow(stockRow: Int): SailingBoatRow? {
        val row = OmnishopStockHandlers.stockInts(stockRow, STOCK_BOAT).firstOrNull() ?: return null
        return runCatching { SailingBoatRow.getRow(row) }.getOrNull()
    }
}

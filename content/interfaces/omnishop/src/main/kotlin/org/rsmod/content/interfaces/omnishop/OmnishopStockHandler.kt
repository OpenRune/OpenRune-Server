package org.rsmod.content.interfaces.omnishop

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.player.protect.ProtectedAccess

/**
 * A shop whose stock isn't an item handed over, such as the Boat Emporium, where the deed stands
 * for a boat moored at the shipwright's port. The shop still shows the stock and takes its costs;
 * the handler describes each entry, says whether it can be bought, and delivers it.
 */
public interface OmnishopStockHandler {
    /** The entry's info text, or null for the item's own. [stockRow] is its `omnishop_stock_data` row. */
    public fun describe(access: ProtectedAccess, stockRow: Int): String? = null

    /** Whether the player may buy the entry now; on false the handler has said why. */
    public fun canBuy(access: ProtectedAccess, stockRow: Int): Boolean = true

    /** What the shop says when the player can't pay, or null for its usual line. */
    public fun cannotAfford(stockRow: Int): String? = null

    /** Hands the entry over once it is paid for. */
    public suspend fun deliver(access: ProtectedAccess, stockRow: Int)
}

/** The shops whose stock a [OmnishopStockHandler] delivers, by `omnishop_shop_data` row. */
public object OmnishopStockHandlers {
    private val handlers = HashMap<Int, OmnishopStockHandler>()

    public fun register(shopRow: String, handler: OmnishopStockHandler) {
        handlers[shopRow.asRSCM(RSCMType.DBROW)] = handler
    }

    internal operator fun get(shopRow: Int): OmnishopStockHandler? = handlers[shopRow]

    /** A column's ints of a stock row, such as `omnishop_stock_description_dynamic`. */
    public fun stockInts(stockRow: Int, column: String): List<Int> = RawDbRow(stockRow).ints(column)
}

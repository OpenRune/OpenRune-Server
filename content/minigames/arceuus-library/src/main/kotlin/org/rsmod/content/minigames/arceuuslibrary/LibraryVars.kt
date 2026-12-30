package org.rsmod.content.minigames.arceuuslibrary

import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.table.ArceuusLibraryCustomersRow
import org.rsmod.game.entity.Player

const val REWARD = "obj.arceuus_library_reward"
internal const val OBJBOX_ZOOM = 400

private const val DELIVERED = 63

private var Player.requestedBook by intVarBit("varbit.zeah_library_fetchbook")
private var Player.lastCustomer by intVarBit("varbit.zeah_library_bookhunter")

/** The id of the book the player has promised to bring to someone. */
val Player.openRequest: Int?
    get() = requestedBook.takeIf { lastCustomer != 0 && it != DELIVERED }

internal fun Player.isLastCustomer(customer: ArceuusLibraryCustomersRow): Boolean =
    lastCustomer == customer.id

internal fun Player.acceptRequest(customer: ArceuusLibraryCustomersRow, book: Int) {
    requestedBook = book
    lastCustomer = customer.id
}

internal fun Player.completeRequest() {
    requestedBook = DELIVERED
}

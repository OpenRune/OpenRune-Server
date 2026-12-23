package org.rsmod.content.minigames.mahoganyhomes

import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.game.entity.Player

internal var Player.joinedCompany by boolVarBit("varbit.con_contract_discussed")
internal var Player.contractActive by boolVarBit("varbit.mahogany_homes_active")

/** The tier and client of the last contract stay set after it has been handed in. */
internal var Player.contractTierId by intVarBit("varbit.mahogany_homes_tier")
internal var Player.contractClientId by intVarBit("varbit.mahogany_homes_client")

internal var Player.carpenterPoints by intVarp("varp.mahogany_homes_points")
internal var Player.contractsCompleted by intVarp("varp.mahogany_homes_completed")

private var Player.hotspots by intVarp("varp.mahogany_homes_hotspots")
private var Player.visitedClientId by intVarBit("varbit.mahogany_homes_house")
private var Player.displayedHotspots by intVarp("varp.construction_contract_building_display")

/** Values of `varbit.con_contract_hotspot_1_display` and its siblings. */
internal object HotspotState {
    const val UNTOUCHED = 0
    const val BROKEN = 1
    const val REPAIRED = 2
    const val UNWANTED = 3
    const val EMPTY = 4

    /** The tier of the planks that were used is added to this. */
    const val BUILT = 4
}

private const val BITS_PER_HOTSPOT = 4
private const val HOTSPOT_MASK = 0xF

internal fun Player.hotspotState(index: Int): Int =
    (hotspots ushr (index * BITS_PER_HOTSPOT)) and HOTSPOT_MASK

internal fun Player.setHotspotState(index: Int, state: Int) {
    val shift = index * BITS_PER_HOTSPOT
    hotspots = (hotspots and (HOTSPOT_MASK shl shift).inv()) or (state shl shift)
    showHotspots()
}

internal fun Player.startContract(tierId: Int, clientId: Int, layout: Int) {
    contractActive = true
    contractTierId = tierId
    contractClientId = clientId
    hotspots = layout
    showHotspots()
}

internal fun Player.isInHouseOf(clientId: Int): Boolean = visitedClientId == clientId

internal fun Player.enterHouse(clientId: Int) {
    visitedClientId = clientId
    showHotspots()
}

internal fun Player.leaveHouse(clientId: Int) {
    if (visitedClientId == clientId) {
        visitedClientId = 0
        showHotspots()
    }
}

/** Only the house of the last contract differs from the default, and only from the inside. */
private fun Player.showHotspots() {
    displayedHotspots = if (contractClientId != 0 && isInHouseOf(contractClientId)) hotspots else 0
}

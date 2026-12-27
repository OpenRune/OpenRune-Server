package org.rsmod.content.travel.teleports

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.map.CoordGrid

private const val MINIMAP_TICKS = 1
private const val FLIGHT_TICKS = 3
private const val LANDED_TICKS = 2

internal const val QUETZAL_FLIGHT_TICKS: Int = MINIMAP_TICKS + FLIGHT_TICKS + LANDED_TICKS

internal const val QUETZAL_FADE_CYCLES: Int = 50

internal const val QUETZAL_WING_FLAP: String = "synth.varl_quetzal_wing_flap02"

/**
 * The take-off and landing every quetzal flight plays, following a live capture: the screen fades as
 * the menu or dialogue closes, the minimap goes a tick later, the player lands on the fourth tick
 * after that and the fade lifts on the fifth.
 */
internal suspend fun ProtectedAccess.quetzalFlight(destination: CoordGrid) {
    fadeOverlay(0, 255, 0, 0, QUETZAL_FADE_CYCLES)
    delay(MINIMAP_TICKS)
    minimapHideMap()
    delay(FLIGHT_TICKS)
    telejump(destination)
    delay(1)
    minimapReset()
    fadeOverlay(0, 0, 0, 255, QUETZAL_FADE_CYCLES)
    closeFadeOverlay(cycles = LANDED_TICKS)
}

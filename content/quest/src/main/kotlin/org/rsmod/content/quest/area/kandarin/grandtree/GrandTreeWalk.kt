package org.rsmod.content.quest.area.kandarin.grandtree

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.game.movement.MoveSpeed
import org.rsmod.map.CoordGrid

/** Sets the player walking without waiting for them to arrive. */
internal fun ProtectedAccess.stroll(dest: CoordGrid) {
    walk(dest)
    player.moveSpeed = MoveSpeed.Walk
}

/** Walks the player onto [dest], ending a tick after they get there. False if they fell short. */
internal suspend fun ProtectedAccess.lineUp(dest: CoordGrid): Boolean {
    val steps = coords.chebyshevDistance(dest)
    if (steps > 0) {
        stroll(dest)
        delay(steps + 1)
    }
    return coords == dest
}

package org.rsmod.content.quest.area.kandarin.grandtree

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.game.movement.MoveSpeed
import org.rsmod.map.CoordGrid

/** Sets the player walking without waiting for them to arrive. */
internal fun ProtectedAccess.stroll(dest: CoordGrid) {
    walk(dest)
    player.moveSpeed = MoveSpeed.Walk
}

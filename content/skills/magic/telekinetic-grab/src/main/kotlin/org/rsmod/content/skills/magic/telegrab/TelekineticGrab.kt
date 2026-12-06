package org.rsmod.content.skills.magic.telegrab

import org.rsmod.api.invtx.invAdd
import org.rsmod.game.entity.Player

internal enum class GrabResult {
    Grabbed,
    NoRoom,
    Gone,
}

/**
 * Moves a grabbed ground obj into the inventory. Room is reserved first and only committed once
 * [removeFromGround] confirms the obj was still there, so the obj ends up in exactly one place.
 */
internal fun Player.grabInto(objType: Int, count: Int, removeFromGround: () -> Boolean): GrabResult {
    val add = invAdd(inv, objType, count, autoCommit = false)
    if (add.failure) {
        return GrabResult.NoRoom
    }
    if (!removeFromGround()) {
        return GrabResult.Gone
    }
    add.commitAll()
    return GrabResult.Grabbed
}

internal fun Player.hasRoomFor(objType: Int, count: Int): Boolean =
    invAdd(inv, objType, count, autoCommit = false).success

package org.rsmod.content.skills.magic.telegrab

import dev.openrune.types.ItemServerType
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.player.events.interact.ObjDefaultEvents
import org.rsmod.api.player.interact.ObjInteractions
import org.rsmod.game.entity.Player
import org.rsmod.game.interact.InteractionOp
import org.rsmod.game.obj.Obj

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

/**
 * True when a script handles [obj]'s Take op itself, e.g. a shared supply that hands out copies
 * and stays on the ground. Grabbing would skip that script and delete the source.
 */
internal fun ObjInteractions.hasScriptedTake(obj: Obj, type: ItemServerType): Boolean {
    val trigger = opTrigger(obj, InteractionOp.Op3, type) ?: return false
    return trigger !is ObjDefaultEvents.Op
}

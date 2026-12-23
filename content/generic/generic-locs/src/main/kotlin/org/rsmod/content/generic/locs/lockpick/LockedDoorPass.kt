package org.rsmod.content.generic.locs.lockpick

import dev.openrune.types.ObjectServerType
import org.rsmod.game.entity.Player

/** Lets a player walk through a door others have to pick, such as a client expecting them. */
fun interface LockedDoorPass {
    fun opens(player: Player, door: ObjectServerType): Boolean
}

package org.rsmod.content.minigames.mahoganyhomes

import dev.openrune.types.ObjectServerType
import org.rsmod.content.generic.locs.lockpick.LockedDoorPass
import org.rsmod.game.entity.Player

/** Ross keeps his front door locked for everyone but the carpenter he is waiting for. */
class RossDoorPass : LockedDoorPass {
    override fun opens(player: Player, door: ObjectServerType): Boolean =
        door.gameval == "loc.con_contract_ardy_west_door_locked" &&
            player.contractActive &&
            player.contractClient.areaGameval == "area.mahogany_homes_ross"
}

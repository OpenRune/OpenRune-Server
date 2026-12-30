package org.rsmod.content.minigames.pyramidplunder

import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.game.entity.Player

private val CHESTS_OPENED =
    listOf(
        "varp.pyramid_plunder_chests_room_1",
        "varp.pyramid_plunder_chests_room_2",
        "varp.pyramid_plunder_chests_room_3",
        "varp.pyramid_plunder_chests_room_4",
        "varp.pyramid_plunder_chests_room_5",
        "varp.pyramid_plunder_chests_room_6",
        "varp.pyramid_plunder_chests_room_7",
        "varp.pyramid_plunder_chests_room_8",
    )

fun Player.chestsOpened(room: Int): Int = vars[CHESTS_OPENED[room - 1]]

fun Player.recordChestOpened(room: Int) {
    VarPlayerIntMapSetter.set(this, CHESTS_OPENED[room - 1], chestsOpened(room) + 1)
}

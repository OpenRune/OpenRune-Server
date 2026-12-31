package org.rsmod.api.player.hook

import org.rsmod.game.entity.Player

public fun interface LevelUpFlashSideHook {
    public fun suppressFlashSide(player: Player): Boolean
}

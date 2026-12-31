package org.rsmod.content.areas.misc.tutorialisland

import jakarta.inject.Inject
import org.rsmod.api.player.hook.LevelUpFlashSideHook
import org.rsmod.game.entity.Player

internal class TutorialLevelUpFlashHook @Inject constructor() : LevelUpFlashSideHook {
    override fun suppressFlashSide(player: Player): Boolean = player.inTutorial
}

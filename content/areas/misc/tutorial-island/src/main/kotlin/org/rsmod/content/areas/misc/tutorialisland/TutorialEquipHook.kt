package org.rsmod.content.areas.misc.tutorialisland

import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import org.rsmod.api.player.hook.HeldEquipRefusal
import org.rsmod.api.player.hook.HeldEquipValidateHook
import org.rsmod.game.entity.Player

internal class TutorialEquipHook @Inject constructor() : HeldEquipValidateHook {
    override fun validate(player: Player, type: ItemServerType): String? =
        refusal(player)?.message

    override fun validateRefusal(player: Player, type: ItemServerType): HeldEquipRefusal? =
        refusal(player)

    private fun refusal(player: Player): HeldEquipRefusal? {
        if (!player.inTutorial || player.tutorialStage >= TutorialStage.WORN_OPENED) {
            return null
        }
        return HeldEquipRefusal("You'll be told how to equip items later.", modal = true)
    }
}

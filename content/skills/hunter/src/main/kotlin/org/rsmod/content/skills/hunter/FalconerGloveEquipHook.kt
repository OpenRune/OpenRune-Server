package org.rsmod.content.skills.hunter

import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import org.rsmod.api.player.hook.HeldEquipValidateHook
import org.rsmod.game.entity.Player

class FalconerGloveEquipHook @Inject constructor() : HeldEquipValidateHook {
    override fun validate(player: Player, type: ItemServerType): String? {
        if (!FalconryScript.wearsGlove(player)) return null
        val slots = setOf(type.wearpos1, type.wearpos2, type.wearpos3)
        // UNVERIFIED: the words when something is put on over the glove (guess; the wiki quotes them for taking it off)
        return if (FalconryScript.HAND_SLOTS.any { it in slots }) FalconryScript.REMOVE_MESSAGE else null
    }
}

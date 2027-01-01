package org.rsmod.api.player.hook

import dev.openrune.types.ItemServerType
import org.rsmod.game.entity.Player

public data class HeldEquipRefusal(
    public val message: String,
    public val modal: Boolean = false,
)

public fun interface HeldEquipValidateHook {
    /** @return a refusal message, or `null` to allow the equip. */
    public fun validate(player: Player, type: ItemServerType): String?

    public fun validateRefusal(player: Player, type: ItemServerType): HeldEquipRefusal? =
        validate(player, type)?.let(::HeldEquipRefusal)
}

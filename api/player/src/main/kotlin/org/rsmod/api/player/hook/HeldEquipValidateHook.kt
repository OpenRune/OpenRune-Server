package org.rsmod.api.player.hook

import dev.openrune.types.ItemServerType
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj

public interface HeldEquipValidateHook {
    /** @return a refusal message, or `null` to allow the equip. */
    public fun validate(player: Player, type: ItemServerType): String? = null

    public fun validate(player: Player, obj: InvObj, type: ItemServerType): String? =
        validate(player, type)
}

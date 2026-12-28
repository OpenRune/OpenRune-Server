package org.rsmod.content.other.special.weapons

import dev.openrune.types.ItemServerType
import org.rsmod.api.death.PlayerDeathLostItemHook
import org.rsmod.api.player.hook.HeldEquipValidateHook
import org.rsmod.api.player.worn.ToxicBlowpipe
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj

class ToxicBlowpipeWearHook : HeldEquipValidateHook {
    override fun validate(player: Player, obj: InvObj, type: ItemServerType): String? {
        if (!ToxicBlowpipe.isPipe(obj) || ToxicBlowpipe.canWield(obj)) {
            return null
        }
        return "The blowpipe needs to be charged with Zulrah's scales and darts before you can wield it."
    }
}

class ToxicBlowpipeDeathHook : PlayerDeathLostItemHook {
    override fun expandLost(player: Player, item: InvObj): List<InvObj>? =
        ToxicBlowpipe.lostDrops(item)
}

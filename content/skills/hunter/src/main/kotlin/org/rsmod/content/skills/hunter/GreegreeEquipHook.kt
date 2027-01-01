package org.rsmod.content.skills.hunter

import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.player.hook.HeldEquipValidateHook
import org.rsmod.game.entity.Player

class GreegreeEquipHook @Inject constructor(private val areas: AreaChecker) : HeldEquipValidateHook {
    override fun validate(player: Player, type: ItemServerType): String? {
        val refused =
            type.isCategoryType(KruksDungeonScript.GREEGREES) &&
                areas.inArea(KruksDungeonScript.TUNNELS, player.coords)
        return if (refused) KruksDungeonScript.WRENCHED else null
    }
}

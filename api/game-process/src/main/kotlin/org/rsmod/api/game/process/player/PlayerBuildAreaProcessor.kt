package org.rsmod.api.game.process.player

import org.rsmod.api.utils.map.BuildAreaUtils
import org.rsmod.game.entity.Player
import org.rsmod.map.zone.ZoneKey

public class PlayerBuildAreaProcessor {
    public fun process(player: Player) {
        player.processBuildAreaChange()
    }

    private fun Player.processBuildAreaChange() {
        if (regionUid == null) {
            sceneBuildArea = null
        }
        val rebuildBuildArea =
            regionRebuildPending ||
                (sceneBuildArea == null && BuildAreaUtils.isOutsideOfBuildArea(rootCoords, buildArea))
        if (rebuildBuildArea) {
            enterBuildArea()
        }
    }

    private fun Player.enterBuildArea() {
        buildArea = sceneBuildArea?.base ?: BuildAreaUtils.calculateBuildArea(ZoneKey.from(rootCoords))
    }
}

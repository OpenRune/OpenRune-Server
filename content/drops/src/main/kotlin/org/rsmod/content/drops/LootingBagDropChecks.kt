package org.rsmod.content.drops

import org.rsmod.api.area.checker.isInWildernessBasic
import org.rsmod.game.entity.Player

private const val LOOTING_BAG = "obj.looting_bag"
private const val OPEN_LOOTING_BAG = "obj.looting_bag_open"

public fun Player.shouldDropLootingBag(): Boolean {
    if (!coords.isInWildernessBasic()) {
        return false
    }
    return !ownsLootingBag()
}

private fun Player.ownsLootingBag(): Boolean =
    LOOTING_BAG in worn ||
        OPEN_LOOTING_BAG in worn ||
        hasObjInInventoryOrBank(LOOTING_BAG) ||
        hasObjInInventoryOrBank(OPEN_LOOTING_BAG)

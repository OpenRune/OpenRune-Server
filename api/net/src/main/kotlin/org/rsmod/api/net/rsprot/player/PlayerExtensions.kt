package org.rsmod.api.net.rsprot.player

import dev.or2.central.account.Rights
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.game.entity.Player
import org.rsmod.game.movement.MoveSpeed
import org.rsmod.game.worldentity.WorldEntityList
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap

internal fun Player.protectedTelejump(collision: CollisionFlagMap, dest: CoordGrid): Boolean {
    if (isAccessProtected) {
        return false
    }
    launch {
        val context = ProtectedAccessContextFactory.empty()
        val access = ProtectedAccess(this@protectedTelejump, this, context)
        access.telejump(dest, collision, TeleportType.Exempt)
    }
    return true
}

internal fun Player.deckAwareTelejump(
    collision: CollisionFlagMap,
    worldEntities: WorldEntityList,
    dest: CoordGrid,
): Boolean {
    if (isAccessProtected) {
        return false
    }
    val target = worldEntities.findByDeck(dest)
    launch {
        val context = ProtectedAccessContextFactory.empty()
        val access = ProtectedAccess(this@deckAwareTelejump, this, context)
        access.telejump(dest, collision, TeleportType.Exempt)
        if (coords != dest) {
            return@launch
        }
        val previous = worldEntity
        if (previous !== target) {
            if (previous != null && previous !in departedWorldEntities) {
                departedWorldEntities += previous
            }
            if (target != null) {
                departedWorldEntities.remove(target)
            }
            worldEntity = target
        }
    }
    return true
}

internal fun Player.modLevelTeleMoveSpeed(developmentMode: Boolean): MoveSpeed? =
    if (modLevel.isAtLeast(Rights.ADMINISTRATOR) || developmentMode) {
        MoveSpeed.Stationary
    } else {
        null
    }

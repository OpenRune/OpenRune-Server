package org.rsmod.api.net.rsprot.handlers

import jakarta.inject.Inject
import net.rsprot.protocol.game.incoming.misc.user.MoveMinimapClick
import org.rsmod.api.net.rsprot.player.modLevelTeleMoveSpeed
import org.rsmod.api.net.rsprot.player.protectedTelejump
import org.rsmod.api.player.output.clearMapFlag
import org.rsmod.api.player.protect.clearPendingAction
import org.rsmod.api.player.vars.autoEnableRunOnMove
import org.rsmod.api.player.vars.ctrlMoveSpeed
import org.rsmod.api.realm.Realm
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.movement.MoveSpeed
import org.rsmod.game.movement.RouteRequestCoord
import org.rsmod.game.worldentity.WorldEntityList
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap

class MoveMinimapClickHandler
@Inject
constructor(
    private val realm: Realm,
    private val eventBus: EventBus,
    private val collision: CollisionFlagMap,
    private val worldEntities: WorldEntityList,
) : MessageHandler<MoveMinimapClick> {
    override fun handle(player: Player, message: MoveMinimapClick) {
        if (player.vars["varbit.cutscene_status"] != 0) {
            player.clearMapFlag()
            return
        }
        if (player.isDelayed) {
            player.clearMapFlag()
            return
        }
        player.autoEnableRunOnMove()
        val dest = CoordGrid(message.x, message.z, player.level)
        val speed =
            when (message.keyCombination) {
                1 -> player.ctrlMoveSpeed()
                2 -> player.modLevelTeleMoveSpeed(developmentMode = realm.config.devMode)
                else -> null
            }
        player.clearPendingAction(eventBus)
        player.resetFaceEntity()
        if (speed == MoveSpeed.Stationary) {
            val targetEntity = worldEntities.findByDeck(dest)
            if (targetEntity !== player.worldEntity) {
                player.worldEntity = targetEntity
            }
            player.protectedTelejump(collision, dest)
        } else {
            val request = RouteRequestCoord(dest, clientRequest = true)
            player.routeRequest = request
            player.tempMoveSpeed = speed
        }
    }
}

package org.rsmod.api.net.rsprot.handlers

import com.github.michaelbull.logging.InlineLogger
import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import net.rsprot.protocol.game.incoming.locs.OpLocV2
import net.rsprot.protocol.game.incoming.locs.OpLocV3
import org.rsmod.api.player.interact.LocInteractions
import org.rsmod.api.player.output.clearMapFlag
import org.rsmod.api.player.protect.clearPendingAction
import org.rsmod.api.player.vars.ctrlMoveSpeed
import org.rsmod.api.registry.loc.LocRegistry
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.interact.InteractionLocOp
import org.rsmod.game.interact.InteractionOp
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.movement.RouteRequestLoc
import org.rsmod.map.CoordGrid

class OpLocHandler
@Inject
constructor(
    private val eventBus: EventBus,
    private val locRegistry: LocRegistry,
    private val locInteractions: LocInteractions,
) : MessageHandler<OpLocV2> {
    private val logger = InlineLogger()

    override fun handle(player: Player, message: OpLocV2) {
        handle(player, message.id, message.x, message.z, message.controlKey, message.op)
    }

    /** Routes revision 242 clicks with three-byte loc ids through the standard loc action checks. */
    val v3: MessageHandler<OpLocV3> = MessageHandler { player, message ->
        handle(player, message.id, message.x, message.z, message.controlKey, message.op)
    }

    private fun handle(player: Player, id: Int, x: Int, z: Int, controlKey: Boolean, op: Int) {
        if (player.isDelayed) {
            return
        }
        val interactionOp =
            when (op) {
                1 -> InteractionOp.Op1
                2 -> InteractionOp.Op2
                3 -> InteractionOp.Op3
                4 -> InteractionOp.Op4
                5 -> InteractionOp.Op5
                else -> return
            }
        val coords = CoordGrid(x, z, player.level)
        val loc = locRegistry.findType(coords, id)
        if (loc == null) {
            player.clearMapFlag()
            return
        }
        val type = ServerCacheManager.getObject(id) ?: return
        val speed = if (controlKey) player.ctrlMoveSpeed() else null
        val boundLoc = BoundLocInfo(loc, type)
        val opTrigger = locInteractions.hasOpTrigger(player, boundLoc, interactionOp, type)
        val apTrigger = locInteractions.hasApTrigger(player, boundLoc, interactionOp, type)
        val interaction =
            InteractionLocOp(
                target = boundLoc,
                op = interactionOp,
                hasOpTrigger = opTrigger,
                hasApTrigger = apTrigger,
            )
        val routeRequest =
            RouteRequestLoc(
                destination = coords,
                width = type.width,
                length = type.length,
                shape = loc.entity.shape,
                angle = loc.entity.angle,
                forceApproachFlags = type.forceApproachFlags,
                clientRequest = true,
            )
        if (!locInteractions.hasOp(boundLoc, type, player.vars, interactionOp)) {
            logger.debug { "OpLoc invalid op blocked: op=$op, loc=$boundLoc type=$type" }
            return
        }
        player.clearPendingAction(eventBus)
        player.resetFaceEntity()
        // A root world loc clicked from a world entity's deck (a gangplank from a boat) can't be
        // walked to: content decides whether the entity is near enough.
        val offDeck = player.worldEntity?.containsDeck(coords) == false
        if (!offDeck) {
            player.faceLoc(loc, type.width, type.length)
        }
        player.interaction = interaction
        player.routeRequest = if (offDeck) null else routeRequest
        player.tempMoveSpeed = speed
        logger.debug { "OpLoc: op=$op, loc=$boundLoc type=$type" }
    }
}

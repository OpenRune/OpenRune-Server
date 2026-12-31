package org.rsmod.api.game.process.npc

import jakarta.inject.Inject
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.util.EntityFaceAngle
import org.rsmod.game.map.Direction
import org.rsmod.map.CoordGrid
import org.rsmod.map.util.Bounds

/**
 * Tracks where npcs look, for players who only come into view later: towards whoever they face, or
 * else the way of the last step. Death does not change it, so an npc respawns facing its killer.
 */
public class NpcDirectionProcessor
@Inject
constructor(private val playerList: PlayerList, private val npcList: NpcList) {
    public fun process(npc: Npc) {
        val direction = npc.facedDirection() ?: npc.stepDirection() ?: return
        npc.facingDirection = direction
        npc.infoProtocol.setDirection(direction.id)
    }

    private fun Npc.facedDirection(): Direction? {
        if (pendingFaceAngle != EntityFaceAngle.NULL) {
            return Direction.closestTo(pendingFaceAngle.intValue)
        }
        val target = facingTarget(playerList) ?: facingTarget(npcList) ?: return null
        if (target.level != level || target.coords == coords) {
            return null
        }
        return Direction.between(bounds(), target.bounds())
    }

    private fun Npc.stepDirection(): Direction? {
        val from = lastProcessedCoord
        if (pendingStepCount == 0 || from == CoordGrid.NULL || from == coords) {
            return null
        }
        return Direction.between(Bounds(from), Bounds(coords))
    }
}

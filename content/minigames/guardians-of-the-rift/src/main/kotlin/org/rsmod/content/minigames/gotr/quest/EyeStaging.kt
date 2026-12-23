package org.rsmod.content.minigames.gotr.quest

import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.content.quest.area.misthalin.SceneCamera
import org.rsmod.content.quest.area.misthalin.SceneRegion
import org.rsmod.content.quest.area.misthalin.SceneSnapRate
import org.rsmod.game.entity.Npc
import org.rsmod.map.CoordGrid

private const val CUT_RATE = 100

/** Everyone who appears in one scene; [clear] sends whoever is left off the stage. */
internal class EyeCast(private val npcRepo: NpcRepository) {
    private val actors = mutableListOf<Npc>()

    fun enter(type: String, tile: CoordGrid, facing: CoordGrid): Npc {
        val npc = Npc(type, tile)
        npcRepo.add(npc, Int.MAX_VALUE)
        npc.noneMode()
        npc.faceSquare(facing)
        actors += npc
        return npc
    }

    fun leave(npc: Npc) {
        if (npc.isSlotAssigned) npcRepo.del(npc, Int.MAX_VALUE)
        actors -= npc
    }

    fun clear() {
        actors.toList().forEach(::leave)
    }
}

internal fun camera(eye: CoordGrid, eyeHeight: Int, lookAt: CoordGrid, lookAtHeight: Int) =
    SceneCamera(eye, eyeHeight, lookAt, lookAtHeight, rate = SceneSnapRate, rate2 = CUT_RATE)

internal fun ProtectedAccess.cutTo(camera: SceneCamera) {
    moveCamera(camera.eye, camera.eyeHeight, camera.rate, camera.rate2)
    turnCamera(camera.lookAt, camera.lookAtHeight, camera.rate, camera.rate2)
}

internal fun ProtectedAccess.moveCamera(to: CoordGrid, height: Int, rate: Int, rate2: Int = 0) =
    camMoveToV3(to, height, rate, rate2)

internal fun ProtectedAccess.turnCamera(to: CoordGrid, height: Int, rate: Int, rate2: Int = 0) =
    camLookAtV3(to, height, rate, rate2)

internal operator fun SceneRegion.get(x: Int, z: Int): CoordGrid = this[CoordGrid(x, z)]

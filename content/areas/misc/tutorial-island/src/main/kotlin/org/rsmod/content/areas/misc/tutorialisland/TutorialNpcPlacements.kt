package org.rsmod.content.areas.misc.tutorialisland

import jakarta.inject.Inject
import org.rsmod.api.script.onEvent
import org.rsmod.api.table.TutorialNpcPlacementsRow
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.npc.NpcStateEvents
import org.rsmod.game.map.Direction
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal class TutorialNpcPlacements
@Inject
constructor() : PluginScript() {
    private val placements = mutableMapOf<Int, MutableMap<CoordGrid, Placement>>()

    override fun ScriptContext.startup() {
        for (row in TutorialNpcPlacementsRow.all()) {
            val facing =
                Direction[row.facing]
                    ?: error("Invalid tutorial npc facing ${row.facing} for ${row.npcGameval}")
            val wander = row.wander.takeIf { it >= 0 }
            placements.getOrPut(row.npc.id) { mutableMapOf() }[row.coords] =
                Placement(facing, wander)
        }
        onEvent<NpcStateEvents.Create> { apply(npc) }
        onEvent<NpcStateEvents.Respawn> { apply(npc) }
    }

    private fun apply(npc: Npc) {
        val placement =
            placements[npc.type.id]?.get(npc.spawnCoords)
                ?: placements[npc.visType.id]?.get(npc.spawnCoords)
                ?: return
        npc.respawnDir = placement.facing
        placement.wander?.let { npc.wanderRange = it }
        npc.faceDirection(placement.facing)
        npc.infoProtocol.setDirection(placement.facing.id)
    }

    private data class Placement(val facing: Direction, val wander: Int?)
}

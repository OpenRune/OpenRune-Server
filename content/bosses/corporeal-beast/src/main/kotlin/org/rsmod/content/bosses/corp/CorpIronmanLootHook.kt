package org.rsmod.content.bosses.corp

import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.death.NpcDeathDropContext
import org.rsmod.api.death.NpcDeathDropHook
import org.rsmod.api.death.NpcDeathKillContext

@Singleton
class CorpIronmanLootHook @Inject constructor(private val room: CorpRoomController) :
    NpcDeathDropHook {
    override fun tryConsume(context: NpcDeathDropContext): Boolean = false

    override fun suppressesDropTable(context: NpcDeathKillContext): Boolean {
        if (!context.npc.isType(Corp.NPC)) return false
        return room.shouldSuppressLoot(context.npc)
    }
}

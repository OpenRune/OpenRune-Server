package org.rsmod.content.skills.construction

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.EnumHelper
import org.rsmod.api.table.construction.ConstructionHouseLocationRow
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.entity.Player

internal object PohHouseLocations {
    val all: List<ConstructionHouseLocationRow> =
        ConstructionHouseLocationRow.all().sortedBy { it.menuOrder }

    private val names: Map<Int, String> =
        buildMap {
            for ((key, value) in EnumHelper.of(NAMES_ENUM.asRSCM(RSCMType.ENUM)).enum.values) {
                val id = (key as? Number)?.toInt() ?: continue
                put(id, value as? String ?: continue)
            }
        }

    fun name(locationId: Int): String = names[locationId] ?: "nowhere"

    fun questDone(player: Player, location: ConstructionHouseLocationRow): Boolean {
        val quest = location.quest ?: return true
        return QuestRequirements.hasCompleted(player, quest)
    }

    fun hasVisited(player: Player, location: ConstructionHouseLocationRow): Boolean {
        val varbit = location.visitedVarbit?.let(ServerCacheManager::getVarbit) ?: return true
        return player.vars[varbit] != 0
    }

    private const val NAMES_ENUM = "enum.poh_house_locations"
}

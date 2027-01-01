package org.rsmod.content.skills.construction

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.enums.enum
import org.rsmod.api.table.construction.ConstructionPortalDestinationRow
import org.rsmod.content.skills.construction.servants.ObjCount

internal class NexusTeleport(
    val id: Int,
    val destination: ConstructionPortalDestinationRow,
    val cost: List<ObjCount>,
)

/** The teleports the client offers for a portal nexus, joined with where they lead. */
internal object PohNexusTeleports {
    // TODO(content): [system:sailing] Teleport 41, "Boat", needs a boat to land on.

    private val COST_PARAMS =
        listOf(
            "param.poh_nexus_cost_obj_1" to "param.poh_nexus_cost_count_1",
            "param.poh_nexus_cost_obj_2" to "param.poh_nexus_cost_count_2",
            "param.poh_nexus_cost_obj_3" to "param.poh_nexus_cost_count_3",
            "param.poh_nexus_cost_obj_4" to "param.poh_nexus_cost_count_4",
        )

    private val order = enum<Int, Int>("enum.poh_nexus_teleport_order".asRSCM(RSCMType.ENUM))
    private val structs = enum<Int, Int>("enum.poh_nexus_teleport_structs".asRSCM(RSCMType.ENUM))

    private val byId: Map<Int, NexusTeleport> =
        ConstructionPortalDestinationRow.all().associate {
            it.nexusId to NexusTeleport(it.nexusId, it, costOf(it.nexusId))
        }

    operator fun get(id: Int): NexusTeleport? = byId[id]

    /** The teleport on [row] of the list the configuration window offers. */
    fun listedAt(row: Int): NexusTeleport? = order[row]?.let(byId::get)

    /** Everything the teleports in [ids] cost together, one entry per kind of item. */
    fun totalCost(ids: List<Int>): List<ObjCount> =
        ids.flatMap { byId.getValue(it).cost }
            .groupBy({ it.obj }, { it.count })
            .map { (obj, counts) -> ObjCount(obj, counts.sum()) }

    private fun costOf(id: Int): List<ObjCount> {
        val params = structs[id]?.let(ServerCacheManager::getStruct)?.params
        val cost =
            COST_PARAMS.mapNotNull { (objParam, countParam) ->
                val obj = params?.get(objParam.asRSCM(RSCMType.PARAM)) as? Int
                val count = params?.get(countParam.asRSCM(RSCMType.PARAM)) as? Int
                if (obj == null || count == null) null else ObjCount(obj, count)
            }
        check(cost.isNotEmpty()) { "Nexus teleport $id has no cost." }
        return cost
    }
}

package org.rsmod.content.skills.construction.servants

import org.rsmod.api.table.construction.ConstructionServantRow

/** The servants in the order their type is saved in. */
enum class ServantType(row: String) {
    Rick("dbrow.construction_servant_rick"),
    Maid("dbrow.construction_servant_maid"),
    Cook("dbrow.construction_servant_cook"),
    Butler("dbrow.construction_servant_butler"),
    DemonButler("dbrow.construction_servant_demon_butler");

    private val data = ConstructionServantRow.getRow(row)

    val displayName: String = data.name
    val npcName: String = data.npcGameval
    val levelReq: Int = data.level
    val hireCost: Int = data.hireCost
    val wagePerTrip: Int = data.wage
    val capacity: Int = data.capacity
    val tripTicks: Int = data.tripTicks
    val canSawmill: Boolean = data.sawmill

    companion object {
        fun fromOrdinal(id: Int): ServantType? = entries.getOrNull(id)
    }
}

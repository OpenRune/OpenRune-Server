package org.rsmod.content.skills.sailing.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.pack.PluginPack

/** Packs Sailing's server configs, the crew's recruitment data, the charting data and the hazardous waters. */
class SailingPluginPack : PluginPack() {
    override fun dbTables(): List<DBTable> =
        listOf(CrewRecruitTable.recruits(), ChartingSpotsTable.spots(), SeaHazardsTable.zones())
}

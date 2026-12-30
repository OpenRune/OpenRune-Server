package org.rsmod.content.skills.sailing.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.pack.PluginPack

/** Packs Sailing's server configs and its crew, charting, hazard, shipwreck, trawling, rapids and Barracuda Trials data. */
class SailingPluginPack : PluginPack() {
    override fun dbTables(): List<DBTable> =
        listOf(
            CrewRecruitTable.recruits(),
            ChartingSpotsTable.spots(),
            SeaHazardsTable.zones(),
            ShipwreckTables.wrecks(),
            ShipwreckTables.sites(),
            TrawlingTables.fish(),
            TrawlingTables.shoals(),
            TrawlingTables.routes(),
            SeaRapidsTable.rapids(),
            TrialTables.courses(),
            TrialTables.portals(),
            TrialTables.pools(),
        )
}

package org.rsmod.content.skills.sailing.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.pack.PluginPack

/** Packs Sailing's server configs and its crew, charting, shipwreck and trawling data. */
class SailingPluginPack : PluginPack() {
    override fun dbTables(): List<DBTable> =
        listOf(
            CrewRecruitTable.recruits(),
            ChartingSpotsTable.spots(),
            ShipwreckTables.wrecks(),
            ShipwreckTables.sites(),
            TrawlingTables.fish(),
            TrawlingTables.shoals(),
            TrawlingTables.routes(),
        )
}

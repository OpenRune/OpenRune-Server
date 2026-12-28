package org.rsmod.content.skills.sailing.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.pack.PluginPack

/**
 * Packs Sailing's server configs, its charting, shipwreck and trawling data, and the client script
 * that locks the cargo hold's tools.
 */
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

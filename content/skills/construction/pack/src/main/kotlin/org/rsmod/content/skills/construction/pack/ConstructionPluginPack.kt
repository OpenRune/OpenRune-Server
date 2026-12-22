package org.rsmod.content.skills.construction.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.pack.PluginPack

class ConstructionPluginPack : PluginPack() {
    override fun dbTables(): List<DBTable> =
        listOf(
            ConstructionCostumeUnit.table(),
            ConstructionFurnitureXp.table(),
            ConstructionHotspotMarker.table(),
            ConstructionHouseLocation.table(),
            ConstructionHouseStyle.table(),
            ConstructionLocOverride.table(),
            ConstructionMultiTile.table(),
            ConstructionPrizeReward.table(),
        )
}

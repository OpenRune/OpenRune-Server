package org.rsmod.content.skills.construction.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.pack.PluginPack

class ConstructionPluginPack : PluginPack() {
    override fun dbTables(): List<DBTable> =
        listOf(
            ConstructionBossDisplay.table(),
            ConstructionChapelTheme.table(),
            ConstructionCostumeUnit.table(),
            ConstructionDungeonDoor.table(),
            ConstructionFurnitureXp.table(),
            ConstructionHotspotMarker.table(),
            ConstructionHouseLocation.table(),
            ConstructionHouseStyle.table(),
            ConstructionLocOverride.table(),
            ConstructionMultiTile.table(),
            ConstructionPortalDestination.table(),
            ConstructionPrizeReward.table(),
            ConstructionStyleFurniture.table(),
        )
}

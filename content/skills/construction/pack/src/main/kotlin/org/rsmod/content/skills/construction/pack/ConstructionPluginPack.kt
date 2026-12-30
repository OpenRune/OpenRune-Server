package org.rsmod.content.skills.construction.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.pack.PluginPack

class ConstructionPluginPack : PluginPack() {
    override fun dbTables(): List<DBTable> =
        listOf(
            ConstructionAttackStone.table(),
            ConstructionBarrel.table(),
            ConstructionBossDisplay.table(),
            ConstructionChapelTheme.table(),
            ConstructionCostumeUnit.table(),
            ConstructionCrystalBall.table(),
            ConstructionDispenser.table(),
            ConstructionDungeonDoor.table(),
            ConstructionElementalOrb.table(),
            ConstructionHouseLocation.table(),
            ConstructionHouseStyle.table(),
            ConstructionJesterEmote.table(),
            ConstructionMultiTile.table(),
            ConstructionPortalDestination.table(),
            ConstructionServant.table(),
            ConstructionStyleFurniture.table(),
            ConstructionTea.table(),
        )
}

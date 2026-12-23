package org.rsmod.content.minigames.gotr.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.pack.PluginPack

class GotrPluginPack : PluginPack() {
    override fun dbTables(): List<DBTable> =
        listOf(
            GotrTempleTables.portals(),
            GotrTempleTables.shortcuts(),
            GotrTempleTables.barrierSites(),
            GotrBattleTables.cells(),
            GotrBattleTables.waves(),
            GotrRewardTables.rewards(),
            GotrRewardTables.talismans(),
        )
}

package org.rsmod.content.other.diaries.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.pack.PluginPack

class AchievementDiariesPluginPack : PluginPack() {
    override fun dbTables(): List<DBTable> = listOf(DiaryDailyClaimsTable.claims())
}

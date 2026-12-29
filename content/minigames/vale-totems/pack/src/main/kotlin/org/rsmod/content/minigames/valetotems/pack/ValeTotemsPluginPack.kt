package org.rsmod.content.minigames.valetotems.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.pack.PluginPack

class ValeTotemsPluginPack : PluginPack() {
    override fun dbTables(): List<DBTable> =
        listOf(
            ValeTotemsTables.sites(),
            ValeTotemsTables.woods(),
            ValeTotemsTables.spirits(),
            ValeTotemsTables.tradeIns(),
        )
}

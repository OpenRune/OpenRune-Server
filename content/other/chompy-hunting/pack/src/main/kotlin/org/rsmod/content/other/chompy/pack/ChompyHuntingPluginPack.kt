package org.rsmod.content.other.chompy.pack

import dev.openrune.pack.PluginPack

class ChompyHuntingPluginPack : PluginPack() {
    override fun dbTables() = listOf(ChompyHatsTable.hats(), ChompyGroundsTable.grounds())
}

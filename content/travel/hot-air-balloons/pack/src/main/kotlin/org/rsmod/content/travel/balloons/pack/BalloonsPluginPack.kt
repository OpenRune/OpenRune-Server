package org.rsmod.content.travel.balloons.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.pack.PluginPack

class BalloonsPluginPack : PluginPack() {
    override fun dbTables(): List<DBTable> =
        listOf(BalloonTables.stops(), BalloonTables.journeys(), BalloonTables.logs())
}

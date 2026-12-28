package org.rsmod.content.minigames.pyramidplunder.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.pack.PluginPack

class PyramidPlunderPluginPack : PluginPack() {
    override fun dbTables(): List<DBTable> =
        listOf(PyramidPlunderRoomTable.rooms(), PyramidPlunderArtefactTable.artefacts())
}

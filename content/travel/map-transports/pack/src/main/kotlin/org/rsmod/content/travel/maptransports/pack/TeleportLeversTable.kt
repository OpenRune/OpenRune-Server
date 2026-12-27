package org.rsmod.content.travel.maptransports.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

/**
 * Levers that teleport the player. [DOWN_LOC] replaces the lever while it is pulled; levers
 * without one animate in place.
 */
object TeleportLeversTable {
    const val LEVER = 0
    const val ARRIVAL_MESSAGE = 1
    const val DOWN_LOC = 2

    fun levers() =
        dbTable("dbtable.teleport_lever", serverOnly = true) {
            column("lever", LEVER, VarType.LOC)
            column("arrival_message", ARRIVAL_MESSAGE, VarType.STRING)
            column("down_loc", DOWN_LOC, VarType.LOC)

            fun lever(row: String, loc: String, arrivalMessage: String, downLoc: String?) {
                row(row) {
                    columnRSCM(LEVER, loc)
                    column(ARRIVAL_MESSAGE, arrivalMessage)
                    if (downLoc != null) {
                        columnRSCM(DOWN_LOC, downLoc)
                    }
                }
            }

            lever(
                "dbrow.teleport_lever_ardougne",
                "loc.wildinlever",
                "... and teleport into the Wilderness.",
                "loc.ikov_leverdown",
            )
            lever(
                "dbrow.teleport_lever_edgeville",
                "loc.edgeville_wildy_lever",
                "... and teleport into the Wilderness.",
                "loc.ikov_leverdown",
            )
            lever(
                "dbrow.teleport_lever_deserted_keep",
                "loc.wildoutlever",
                "... and teleport out of the Wilderness.",
                "loc.ikov_leverdown",
            )
            lever(
                "dbrow.teleport_lever_dragon_lair_in",
                "loc.dragonkinginlever",
                "... and teleport into the Dragon's lair.",
                "loc.ikov_leverdown",
            )
            lever(
                "dbrow.teleport_lever_dragon_lair_out",
                "loc.dragonkingoutlever",
                "... and teleport out of the Dragon's lair.",
                "loc.ikov_leverdown",
            )
            lever(
                "dbrow.teleport_lever_mage_cave_in",
                "loc.magearena_lever_to_cellar",
                "... and teleport into the mage's cave.",
                "loc.magearena_lever_down",
            )
            lever(
                "dbrow.teleport_lever_mage_cave_out",
                "loc.magearena_lever_from_cellar",
                "... and teleport out of the mage's cave.",
                "loc.magearena_lever_down",
            )
            lever(
                "dbrow.teleport_lever_mage_arena_in",
                "loc.magearena_lever_in",
                "... and get teleported into the arena!",
                downLoc = null,
            )
            lever(
                "dbrow.teleport_lever_mage_arena_out",
                "loc.magearena_lever_out",
                "... and get teleported out of the arena!",
                downLoc = null,
            )
        }
}

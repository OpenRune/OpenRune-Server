package org.rsmod.content.skills.hunter.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object BirdHouseTypesTable {
    const val BARE_STATE = 0
    const val ITEM = 1
    const val HUNTER_LEVEL = 2
    const val HUNTER_XP = 3
    const val NEST_CHANCE = 4
    const val LOGS = 5
    const val CRAFTING_LEVEL = 6
    const val CRAFTING_XP = 7

    private data class Row(
        val row: String,
        val bareState: Int,
        val item: String,
        val hunterLevel: Int,
        val hunterXp: Int,
        val nestChance: Int,
        val logs: String,
        val craftingLevel: Int,
        val craftingXp: Int,
    )

    private val ROWS =
        listOf(
            Row("dbrow.birdhouse_type_normal", 1, "obj.birdhouse_normal", 5, 112, 300, "obj.logs", 5, 15),
            Row("dbrow.birdhouse_type_oak", 4, "obj.birdhouse_oak", 14, 168, 375, "obj.oak_logs", 15, 20),
            Row("dbrow.birdhouse_type_willow", 7, "obj.birdhouse_willow", 24, 224, 384, "obj.willow_logs", 25, 25),
            Row("dbrow.birdhouse_type_teak", 10, "obj.birdhouse_teak", 34, 280, 390, "obj.teak_logs", 35, 30),
            Row("dbrow.birdhouse_type_maple", 13, "obj.birdhouse_maple", 44, 369, 420, "obj.maple_logs", 45, 35),
            Row("dbrow.birdhouse_type_mahogany", 16, "obj.birdhouse_mahogany", 49, 480, 450, "obj.mahogany_logs", 50, 40),
            Row("dbrow.birdhouse_type_yew", 19, "obj.birdhouse_yew", 59, 612, 480, "obj.yew_logs", 60, 45),
            Row("dbrow.birdhouse_type_magic", 22, "obj.birdhouse_magic", 74, 969, 510, "obj.magic_logs", 75, 50),
            Row("dbrow.birdhouse_type_redwood", 25, "obj.birdhouse_redwood", 89, 1200, 525, "obj.redwood_logs", 90, 55),
        )

    fun birdHouseTypes() =
        dbTable("dbtable.birdhouse_types", serverOnly = true) {
            column("bare_state", BARE_STATE, VarType.INT)
            column("item", ITEM, VarType.OBJ)
            column("hunter_level", HUNTER_LEVEL, VarType.INT)
            column("hunter_xp", HUNTER_XP, VarType.INT)
            column("nest_chance", NEST_CHANCE, VarType.INT)
            column("logs", LOGS, VarType.OBJ)
            column("crafting_level", CRAFTING_LEVEL, VarType.INT)
            column("crafting_xp", CRAFTING_XP, VarType.INT)

            for (r in ROWS) {
                row(r.row) {
                    column(BARE_STATE, r.bareState)
                    columnRSCM(ITEM, r.item)
                    column(HUNTER_LEVEL, r.hunterLevel)
                    column(HUNTER_XP, r.hunterXp)
                    column(NEST_CHANCE, r.nestChance)
                    columnRSCM(LOGS, r.logs)
                    column(CRAFTING_LEVEL, r.craftingLevel)
                    column(CRAFTING_XP, r.craftingXp)
                }
            }
        }
}

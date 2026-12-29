package org.rsmod.content.skills.hunter.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object BirdHouseTypesTable {
    const val BARE_STATE = 0
    const val RECIPE = 1
    const val HUNTER_LEVEL = 2
    const val HUNTER_XP = 3
    const val NEST_CHANCE = 4

    private data class Row(
        val row: String,
        val bareState: Int,
        val recipe: String,
        val hunterLevel: Int,
        val hunterXp: Int,
        val nestChance: Int,
    )

    private val ROWS =
        listOf(
            Row("dbrow.birdhouse_type_normal", 1, "dbrow.crafting_birdhouse_normal", 5, 112, 300),
            Row("dbrow.birdhouse_type_oak", 4, "dbrow.crafting_birdhouse_oak", 14, 168, 375),
            Row("dbrow.birdhouse_type_willow", 7, "dbrow.crafting_birdhouse_willow", 24, 224, 384),
            Row("dbrow.birdhouse_type_teak", 10, "dbrow.crafting_birdhouse_teak", 34, 280, 390),
            Row("dbrow.birdhouse_type_maple", 13, "dbrow.crafting_birdhouse_maple", 44, 369, 420),
            Row("dbrow.birdhouse_type_mahogany", 16, "dbrow.crafting_birdhouse_mahogany", 49, 480, 450),
            Row("dbrow.birdhouse_type_yew", 19, "dbrow.crafting_birdhouse_yew", 59, 612, 480),
            Row("dbrow.birdhouse_type_magic", 22, "dbrow.crafting_birdhouse_magic", 74, 969, 510),
            Row("dbrow.birdhouse_type_redwood", 25, "dbrow.crafting_birdhouse_redwood", 89, 1200, 525),
        )

    fun birdHouseTypes() =
        dbTable("dbtable.birdhouse_types", serverOnly = true) {
            column("bare_state", BARE_STATE, VarType.INT)
            column("recipe", RECIPE, VarType.DBROW)
            column("hunter_level", HUNTER_LEVEL, VarType.INT)
            column("hunter_xp", HUNTER_XP, VarType.INT)
            column("nest_chance", NEST_CHANCE, VarType.INT)

            for (r in ROWS) {
                row(r.row) {
                    column(BARE_STATE, r.bareState)
                    columnRSCM(RECIPE, r.recipe)
                    column(HUNTER_LEVEL, r.hunterLevel)
                    column(HUNTER_XP, r.hunterXp)
                    column(NEST_CHANCE, r.nestChance)
                }
            }
        }
}

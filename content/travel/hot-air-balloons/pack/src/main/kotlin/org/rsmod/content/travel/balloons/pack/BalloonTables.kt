package org.rsmod.content.travel.balloons.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType
import dev.openrune.pack.columnCoord
import org.rsmod.map.CoordGrid

/**
 * The balloon transport system.
 *
 * `balloon_stop` is one row per landing site, in the order the map lists them. `unlock_logs` is
 * what the first trip there costs (0 for the two stops the quest opens), and the stop is open once
 * `unlock_varbit` reaches `unlock_value`. `balloon_journey` holds the map animation for every
 * pair of stops, and `balloon_log` the crate storage varbit for each kind of log.
 */
object BalloonTables {
    const val STOP_KEY = 0
    const val STOP_NAME = 1
    const val STOP_LANDING = 2
    const val STOP_LOG = 3
    const val STOP_UNLOCK_LOGS = 4
    const val STOP_FIREMAKING = 5
    const val STOP_UNLOCK_VARBIT = 6
    const val STOP_UNLOCK_VALUE = 7
    const val STOP_BUTTON = 8
    const val STOP_MARKER = 9

    const val JOURNEY_FROM = 0
    const val JOURNEY_TO = 1
    const val JOURNEY_SEQ = 2

    const val LOG_OBJ = 0
    const val LOG_NOTED = 1
    const val LOG_STORAGE_VARBIT = 2

    private class Stop(
        val row: String,
        val key: String,
        val name: String,
        val landing: CoordGrid,
        val log: String,
        val unlockLogs: Int,
        val firemaking: Int,
        val unlockVarbit: String,
        val unlockValue: Int,
        val button: String,
        val marker: String,
    )

    private class Journey(val row: String, val from: String, val to: String, val seq: String)

    private val STOPS =
        listOf(
            Stop(
                "dbrow.balloon_stop_entrana",
                "entrana",
                "Entrana",
                CoordGrid(2810, 3352, 0),
                "obj.logs",
                0,
                20,
                "varbit.zep_multi_basket",
                2,
                "component.zep_balloon_map:btn_ent",
                "component.zep_balloon_map:mod_ent",
            ),
            Stop(
                "dbrow.balloon_stop_taverley",
                "taverley",
                "Taverley",
                CoordGrid(2943, 3424, 0),
                "obj.logs",
                0,
                20,
                "varbit.zep_multi_piccard",
                2,
                "component.zep_balloon_map:btn_tav",
                "component.zep_balloon_map:mod_tav",
            ),
            Stop(
                "dbrow.balloon_stop_crafting",
                "crafting",
                "Crafting Guild",
                CoordGrid(2928, 3303, 0),
                "obj.oak_logs",
                10,
                30,
                "varbit.zep_multi_craft",
                1,
                "component.zep_balloon_map:btn_craft",
                "component.zep_balloon_map:mod_craft",
            ),
            Stop(
                "dbrow.balloon_stop_varrock",
                "varrock",
                "Varrock",
                CoordGrid(3300, 3482, 0),
                "obj.willow_logs",
                10,
                40,
                "varbit.zep_multi_varr",
                1,
                "component.zep_balloon_map:btn_varr",
                "component.zep_balloon_map:mod_varr",
            ),
            Stop(
                "dbrow.balloon_stop_castlewars",
                "castlewars",
                "Castle Wars",
                CoordGrid(2464, 3112, 0),
                "obj.yew_logs",
                10,
                50,
                "varbit.zep_multi_cast",
                1,
                "component.zep_balloon_map:btn_cast",
                "component.zep_balloon_map:mod_cast",
            ),
            Stop(
                "dbrow.balloon_stop_grandtree",
                "grandtree",
                "Grand Tree",
                CoordGrid(2485, 3460, 0),
                "obj.magic_logs",
                3,
                60,
                "varbit.zep_multi_gno",
                1,
                "component.zep_balloon_map:btn_gno",
                "component.zep_balloon_map:mod_gno",
            ),
        )

    private val JOURNEYS =
        listOf(
            Journey(
                "dbrow.balloon_journey_entrana_taverley",
                "entrana",
                "taverley",
                "seq.zep_balloon_journey_entrana_taverley",
            ),
            Journey(
                "dbrow.balloon_journey_taverley_entrana",
                "taverley",
                "entrana",
                "seq.zep_balloon_journey_taverley_entrana",
            ),
            Journey(
                "dbrow.balloon_journey_entrana_crafting",
                "entrana",
                "crafting",
                "seq.zep_balloon_journey_entrana_crafting",
            ),
            Journey(
                "dbrow.balloon_journey_crafting_entrana",
                "crafting",
                "entrana",
                "seq.zep_balloon_journey_crafting_entrana",
            ),
            Journey(
                "dbrow.balloon_journey_entrana_varrock",
                "entrana",
                "varrock",
                "seq.zep_balloon_journey_entrana_varrock",
            ),
            Journey(
                "dbrow.balloon_journey_varrock_entrana",
                "varrock",
                "entrana",
                "seq.zep_balloon_journey_varrock_entrana",
            ),
            Journey(
                "dbrow.balloon_journey_entrana_grandtree",
                "entrana",
                "grandtree",
                "seq.zep_balloon_journey_entrana_grandtree",
            ),
            Journey(
                "dbrow.balloon_journey_grandtree_entrana",
                "grandtree",
                "entrana",
                "seq.zep_balloon_journey_grandtree_entrana",
            ),
            Journey(
                "dbrow.balloon_journey_entrana_castlewars",
                "entrana",
                "castlewars",
                "seq.zep_balloon_journey_entrana_castlewars",
            ),
            Journey(
                "dbrow.balloon_journey_castlewars_entrana",
                "castlewars",
                "entrana",
                "seq.zep_balloon_journey_castlewars_entrana",
            ),
            Journey(
                "dbrow.balloon_journey_varrock_crafting",
                "varrock",
                "crafting",
                "seq.zep_balloon_journey_varrock_crafting",
            ),
            Journey(
                "dbrow.balloon_journey_crafting_varrock",
                "crafting",
                "varrock",
                "seq.zep_balloon_journey_crafting_varrock",
            ),
            Journey(
                "dbrow.balloon_journey_varrock_taverley",
                "varrock",
                "taverley",
                "seq.zep_balloon_journey_varrock_taverley",
            ),
            Journey(
                "dbrow.balloon_journey_taverley_varrock",
                "taverley",
                "varrock",
                "seq.zep_balloon_journey_taverley_varrock",
            ),
            Journey(
                "dbrow.balloon_journey_taverley_crafting",
                "taverley",
                "crafting",
                "seq.zep_balloon_journey_taverley_crafting",
            ),
            Journey(
                "dbrow.balloon_journey_crafting_taverley",
                "crafting",
                "taverley",
                "seq.zep_balloon_journey_crafting_taverley",
            ),
            Journey(
                "dbrow.balloon_journey_taverley_castlewars",
                "taverley",
                "castlewars",
                "seq.zep_balloon_journey_taverley_castlewars",
            ),
            Journey(
                "dbrow.balloon_journey_castlewars_taverley",
                "castlewars",
                "taverley",
                "seq.zep_balloon_journey_castlewars_taverley",
            ),
            Journey(
                "dbrow.balloon_journey_crafting_castlewars",
                "crafting",
                "castlewars",
                "seq.zep_balloon_journey_crafting_castlewars",
            ),
            Journey(
                "dbrow.balloon_journey_castlewars_crafting",
                "castlewars",
                "crafting",
                "seq.zep_balloon_journey_castlewars_crafting",
            ),
            Journey(
                "dbrow.balloon_journey_varrock_castlewars",
                "varrock",
                "castlewars",
                "seq.zep_balloon_journey_varrock_castlewars",
            ),
            Journey(
                "dbrow.balloon_journey_castlewars_varrock",
                "castlewars",
                "varrock",
                "seq.zep_balloon_journey_castlewars_varrock",
            ),
            Journey(
                "dbrow.balloon_journey_grandtree_castlewars",
                "grandtree",
                "castlewars",
                "seq.zep_balloon_journey_grandtree_castlewars",
            ),
            Journey(
                "dbrow.balloon_journey_castlewars_grandtree",
                "castlewars",
                "grandtree",
                "seq.zep_balloon_journey_castlewars_grandtree",
            ),
            Journey(
                "dbrow.balloon_journey_grandtree_crafting",
                "grandtree",
                "crafting",
                "seq.zep_balloon_journey_grandtree_crafting",
            ),
            Journey(
                "dbrow.balloon_journey_crafting_grandtree",
                "crafting",
                "grandtree",
                "seq.zep_balloon_journey_crafting_grandtree",
            ),
            Journey(
                "dbrow.balloon_journey_taverley_grandtree",
                "taverley",
                "grandtree",
                "seq.zep_balloon_journey_taverley_grandtree",
            ),
            Journey(
                "dbrow.balloon_journey_grandtree_taverley",
                "grandtree",
                "taverley",
                "seq.zep_balloon_journey_grandtree_taverley",
            ),
            Journey(
                "dbrow.balloon_journey_varrock_grandtree",
                "varrock",
                "grandtree",
                "seq.zep_balloon_journey_varrock_grandtree",
            ),
            Journey(
                "dbrow.balloon_journey_grandtree_varrock",
                "grandtree",
                "varrock",
                "seq.zep_balloon_journey_grandtree_varrock",
            ),
        )

    private val LOGS =
        listOf(
            Triple(
                "obj.logs",
                "obj.cert_logs",
                "varbit.balloon_stored_logs",
            ),
            Triple(
                "obj.oak_logs",
                "obj.cert_oak_logs",
                "varbit.balloon_stored_oak_logs",
            ),
            Triple(
                "obj.willow_logs",
                "obj.cert_willow_logs",
                "varbit.balloon_stored_willow_logs",
            ),
            Triple(
                "obj.yew_logs",
                "obj.cert_yew_logs",
                "varbit.balloon_stored_yew_logs",
            ),
            Triple(
                "obj.magic_logs",
                "obj.cert_magic_logs",
                "varbit.balloon_stored_magic_logs",
            ),
        )

    private val LOG_ROWS =
        listOf(
            "dbrow.balloon_log_logs",
            "dbrow.balloon_log_oak",
            "dbrow.balloon_log_willow",
            "dbrow.balloon_log_yew",
            "dbrow.balloon_log_magic",
        )

    fun stops() =
        dbTable("dbtable.balloon_stop", serverOnly = true) {
            column("key", STOP_KEY, VarType.STRING)
            column("name", STOP_NAME, VarType.STRING)
            column("landing", STOP_LANDING, VarType.COORDGRID)
            column("log", STOP_LOG, VarType.OBJ)
            column("unlock_logs", STOP_UNLOCK_LOGS, VarType.INT)
            column("firemaking", STOP_FIREMAKING, VarType.INT)
            column("unlock_varbit", STOP_UNLOCK_VARBIT, VarType.STRING)
            column("unlock_value", STOP_UNLOCK_VALUE, VarType.INT)
            column("button", STOP_BUTTON, VarType.STRING)
            column("marker", STOP_MARKER, VarType.STRING)

            for (stop in STOPS) {
                row(stop.row) {
                    column(STOP_KEY, stop.key)
                    column(STOP_NAME, stop.name)
                    columnCoord(STOP_LANDING, stop.landing)
                    columnRSCM(STOP_LOG, stop.log)
                    column(STOP_UNLOCK_LOGS, stop.unlockLogs)
                    column(STOP_FIREMAKING, stop.firemaking)
                    column(STOP_UNLOCK_VARBIT, stop.unlockVarbit)
                    column(STOP_UNLOCK_VALUE, stop.unlockValue)
                    column(STOP_BUTTON, stop.button)
                    column(STOP_MARKER, stop.marker)
                }
            }
        }

    fun journeys() =
        dbTable("dbtable.balloon_journey", serverOnly = true) {
            column("from", JOURNEY_FROM, VarType.STRING)
            column("to", JOURNEY_TO, VarType.STRING)
            column("seq", JOURNEY_SEQ, VarType.SEQ)

            for (journey in JOURNEYS) {
                row(journey.row) {
                    column(JOURNEY_FROM, journey.from)
                    column(JOURNEY_TO, journey.to)
                    columnRSCM(JOURNEY_SEQ, journey.seq)
                }
            }
        }

    fun logs() =
        dbTable("dbtable.balloon_log", serverOnly = true) {
            column("obj", LOG_OBJ, VarType.OBJ)
            column("noted", LOG_NOTED, VarType.OBJ)
            column("storage_varbit", LOG_STORAGE_VARBIT, VarType.STRING)

            LOGS.forEachIndexed { index, (obj, noted, varbit) ->
                row(LOG_ROWS[index]) {
                    columnRSCM(LOG_OBJ, obj)
                    columnRSCM(LOG_NOTED, noted)
                    column(LOG_STORAGE_VARBIT, varbit)
                }
            }
        }
}

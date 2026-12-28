package org.rsmod.content.skills.sailing.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.definition.dbtables.DBTableBuilder
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType
import dev.openrune.pack.columnCoord
import org.rsmod.map.CoordGrid

/**
 * What the cache's charting tasks leave out, one row for each `sailing_charting_core` row: where
 * the task is, its lines, the spyglass views' camera shots, the current ducks' routes, the weather
 * trolls' calm spots, the mermaid guides' riddles and the drink crates' drinks.
 */
object ChartingSpotsTable {
    const val TASK = 0
    const val LOCATION = 1
    const val LOCATION_2 = 2
    const val MARKER = 3
    const val FLAVOUR = 4
    const val ROUTE = 5
    const val CLOCKWISE = 6
    const val VIEW = 7
    const val FADE_OUT = 8
    const val GUIDE = 9
    const val GUIDE_AT = 10
    const val RIDDLE = 11
    const val ANSWER = 12
    const val ANSWER_QUESTION = 13
    const val COUNTS = 14
    const val DRINK = 15
    const val DRINK_LINES = 16
    const val REPEATABLE = 17

    private const val FIRST_ROW = 57400

    fun spots(): DBTable =
        dbTable("dbtable.sailing_charting_spot", serverOnly = true) {
            column("task", TASK, VarType.DBROW)
            column("location", LOCATION, VarType.COORDGRID)
            column("location_2", LOCATION_2, VarType.COORDGRID)
            column("marker", MARKER, VarType.BOOLEAN)
            column("flavour", FLAVOUR, VarType.STRING)
            column("route", ROUTE, VarType.COORDGRID)
            column("clockwise", CLOCKWISE, VarType.BOOLEAN)
            column("view", VIEW, VarType.INT)
            column("fade_out", FADE_OUT, VarType.INT)
            column("guide", GUIDE, VarType.INT)
            column("guide_at", GUIDE_AT, VarType.COORDGRID)
            column("riddle", RIDDLE, VarType.STRING)
            column("answer", ANSWER, VarType.OBJ)
            column("answer_question", ANSWER_QUESTION, VarType.INT)
            column("counts", COUNTS, VarType.INT)
            column("drink", DRINK, VarType.STRING)
            column("drink_lines", DRINK_LINES, VarType.STRING)
            column("repeatable", REPEATABLE, VarType.BOOLEAN)

            with(ChartingSpotRows(this, FIRST_ROW)) {
                spots1()
                spots2()
                spots3()
                spots4()
                spots5()
                spots6()
                spots7()
                spots8()
                spots9()
                spots10()
                spots11()
                spots12()
            }
        }
}

internal class ChartingSpotRows(private val table: DBTableBuilder, private var nextRow: Int) {
    fun spot(
        task: String,
        location: CoordGrid,
        location2: CoordGrid? = null,
        marker: Boolean = false,
        flavour: List<String> = emptyList(),
        route: List<CoordGrid> = emptyList(),
        clockwise: Boolean? = null,
        view: List<List<Int>> = emptyList(),
        fadeOut: Int? = null,
        guide: Int? = null,
        guideAt: CoordGrid? = null,
        riddle: List<String> = emptyList(),
        answers: List<List<String>> = emptyList(),
        counts: List<Int> = emptyList(),
        drink: String? = null,
        drinkLines: List<String> = emptyList(),
        repeatable: Boolean = false,
    ) {
        table.row(nextRow++) {
            columnRSCM(ChartingSpotsTable.TASK, task)
            columnCoord(ChartingSpotsTable.LOCATION, location)
            if (location2 != null) columnCoord(ChartingSpotsTable.LOCATION_2, location2)
            column(ChartingSpotsTable.MARKER, marker)
            if (flavour.isNotEmpty()) column(ChartingSpotsTable.FLAVOUR, *flavour.toTypedArray())
            if (route.isNotEmpty()) column(ChartingSpotsTable.ROUTE, *route.map { it.packed }.toTypedArray())
            if (clockwise != null) column(ChartingSpotsTable.CLOCKWISE, clockwise)
            if (view.isNotEmpty()) column(ChartingSpotsTable.VIEW, *view.flatten().toTypedArray())
            if (fadeOut != null) column(ChartingSpotsTable.FADE_OUT, fadeOut)
            if (guide != null) column(ChartingSpotsTable.GUIDE, guide)
            if (guideAt != null) columnCoord(ChartingSpotsTable.GUIDE_AT, guideAt)
            if (riddle.isNotEmpty()) column(ChartingSpotsTable.RIDDLE, *riddle.toTypedArray())
            if (answers.isNotEmpty()) {
                columnRSCM(ChartingSpotsTable.ANSWER, *answers.flatten().toTypedArray())
                val questions = answers.flatMapIndexed { index, accepted -> accepted.map { index } }
                column(ChartingSpotsTable.ANSWER_QUESTION, *questions.toTypedArray())
            }
            if (counts.isNotEmpty()) column(ChartingSpotsTable.COUNTS, *counts.toTypedArray())
            if (drink != null) column(ChartingSpotsTable.DRINK, drink)
            if (drinkLines.isNotEmpty()) column(ChartingSpotsTable.DRINK_LINES, *drinkLines.toTypedArray())
            column(ChartingSpotsTable.REPEATABLE, repeatable)
        }
    }

    /** A camera shot [tick] ticks into a view: move the camera to, or look at, a tile and height. */
    fun shot(tick: Int, moveTo: Boolean, x: Int, z: Int, height: Int, rate: Int, rate2: Int): List<Int> =
        listOf(tick, if (moveTo) 1 else 0, x, z, height, rate, rate2)
}

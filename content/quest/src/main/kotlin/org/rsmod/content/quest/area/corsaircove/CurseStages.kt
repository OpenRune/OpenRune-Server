package org.rsmod.content.quest.area.corsaircove

import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.game.entity.Player

object CurseStage {
    const val NOT_STARTED = 0
    const val STARTED = 5
    const val TOCK_SAILED_AHEAD = 10
    const val AT_THE_COVE = 15
    const val THEORIES_RULED_OUT = 20
    const val HEARD_OF_DINNER = 25
    const val ONE_CREWMATE_REPORTED = 30
    const val BOTH_CREWMATES_REPORTED = 35
    const val ITHOI_CONFESSED = 40
    const val ITHOI_CHALLENGED = 45
    const val DRIFTWOOD_BURNING = 49
    const val ITHOI_EXPOSED = 50
    const val KILL_ORDERED = 52
    const val ITHOI_SLAIN = 55
    const val COMPLETE = 60
}

object CurseColin {
    const val INTERVIEWED = 1
    const val TELESCOPE_USED = 2
    const val REASSURED = 3
}

object CurseGnocci {
    const val INTERVIEWED = 1
    const val DOLL_DUG = 2
    const val REASSURED = 3
}

object CurseArsen {
    const val TELLING_STORY = 1
    const val INTERVIEWED = 2
    const val RELIC_TAKEN = 3
    const val RELIC_RETURNED = 4
    const val TOLD_OF_TESS = 5
    const val REASSURED = 6
}

/** Which crewmate gave Ithoi away first; the other one's report moves the quest on. */
object CurseFirstReport {
    const val NONE = 0
    const val GNOCCI = 1
    const val ARSEN = 2
}

const val CORSAIR_CURSE = "quest_corsaircurse"

var Player.curseStage: Int by intVarBit("varbit.corscurs_progress")
var Player.curseColin: Int by intVarBit("varbit.corscurs_cabinboy")
var Player.curseGnocci: Int by intVarBit("varbit.corscurs_cook")
var Player.curseArsen: Int by intVarBit("varbit.corscurs_thief")
var Player.curseIthoi: Int by intVarBit("varbit.corscurs_navigator")
var Player.curseFirstReport: Int by intVarp("varp.corsair_curse_first_report")
var Player.curseReturnTile: Int by intVarp("varp.corsair_curse_return_tile")

internal val Player.gnocciReported: Boolean
    get() = reported(CurseFirstReport.GNOCCI)

internal val Player.arsenReported: Boolean
    get() = reported(CurseFirstReport.ARSEN)

private fun Player.reported(crewmate: Int): Boolean =
    curseStage >= CurseStage.BOTH_CREWMATES_REPORTED ||
        curseStage == CurseStage.ONE_CREWMATE_REPORTED && curseFirstReport == crewmate

internal fun Player.reportIthoi(crewmate: Int) {
    if (curseStage == CurseStage.HEARD_OF_DINNER) {
        curseFirstReport = crewmate
        curseStage = CurseStage.ONE_CREWMATE_REPORTED
    } else if (curseStage == CurseStage.ONE_CREWMATE_REPORTED && curseFirstReport != crewmate) {
        curseStage = CurseStage.BOTH_CREWMATES_REPORTED
    }
}

internal fun Player.ruleOutTheories() {
    val solved =
        curseColin == CurseColin.REASSURED &&
            curseGnocci == CurseGnocci.REASSURED &&
            curseArsen == CurseArsen.REASSURED
    if (solved && curseStage == CurseStage.AT_THE_COVE) {
        curseStage = CurseStage.THEORIES_RULED_OUT
    }
}

internal const val OGRE_RELIC = "obj.corscurs_relic"

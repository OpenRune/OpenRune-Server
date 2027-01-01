package org.rsmod.content.minigames.stealingvaluables

import org.rsmod.api.enums.ColosseumGloryEnums
import org.rsmod.api.player.output.MiscOutput
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

const val THIEVING = "stat.thieving"
const val REQUIRED_LEVEL = 50
const val LEVEL_MESSAGE =
    "You need <col=990000>50 Thieving</col> to take part in House Robbery."

const val HOUSE_KEY = "obj.varlamore_thieving_house_key"
const val VALUABLE = "obj.varlamore_thieving_house_valuable"

const val SHINE_TIMER = "timer.stealing_valuables_shine"
const val DIRECTIONS_TIMER = "timer.stealing_valuables_directions"

private const val TILE_ARROW = 6
private const val MAX_BEST_HAUL = 2047

var Player.brokeIn by boolVarBit("varbit.varlamore_thieving_house_broke_in")
var Player.lootProgress by intVarBit("varbit.varlamore_thieving_house_loot_progress")
var Player.lastCheckedHouse by intVarBit("varbit.varlamore_thieving_house_last_checked")
var Player.tookShinyLoot by boolVarBit("varbit.varlamore_thieving_special_loc_tracker")
var Player.metOriana by boolVarBit("varbit.varlamore_thieving_house_stranger_met")

var Player.metLookouts by boolVarBit("varbit.stealing_valuables_lookouts_met")
var Player.usedFreeTip by boolVarBit("varbit.stealing_valuables_free_tip_used")
var Player.alwaysPaysForTips by boolVarBit("varbit.stealing_valuables_always_pay")
var Player.agreedOnPrice by boolVarBit("varbit.stealing_valuables_price_agreed")

/** Spots are numbered from 1 in the order of the house table. */
var Player.searchedSpot by intVarBit("varbit.stealing_valuables_searched_spot")
var Player.shiningSpot by intVarBit("varbit.stealing_valuables_shining_spot")
var Player.haul by intVarBit("varbit.stealing_valuables_haul")

private var Player.hintArrow by intVarBit("varbit.current_hint_arrow")
private var Player.lifetimeValuables by intVarp("varp.varlamore_thieving_house_valuables_lifetime")
private var Player.mostValuables by intVarBit("varbit.varlamore_thieving_house_most_valuables")

fun Player.pointAt(coords: CoordGrid, height: Int) {
    hintArrow = TILE_ARROW
    MiscOutput.hintArrowReset(this)
    MiscOutput.hintArrowTile(this, coords, height)
}

fun Player.stopPointing() {
    hintArrow = 0
    MiscOutput.hintArrowReset(this)
}

fun Player.recordValuables(stolen: Int) {
    haul += stolen
    lifetimeValuables += stolen
    val carried = inv.count(VALUABLE).coerceAtMost(MAX_BEST_HAUL)
    if (carried > mostValuables) mostValuables = carried
}

fun Player.endBurglary() {
    brokeIn = false
    lootProgress = 0
    searchedSpot = 0
    shiningSpot = 0
    haul = 0
    clearSoftTimer(SHINE_TIMER)
    clearSoftTimer(DIRECTIONS_TIMER)
    stopPointing()
}

/** The title that citizens address the player by, once it is worth something to thieves. */
val Player.gloryTitle: String?
    get() {
        val glory = vars["varp.colosseum_glory"]
        val ranks = ColosseumGloryEnums.colosseum_glory_ranks
        val earned = ranks.keys.filter { it <= glory }.maxOrNull() ?: return null
        return ColosseumGloryEnums.colosseum_glory_titles[ranks.getValue(earned)]
    }

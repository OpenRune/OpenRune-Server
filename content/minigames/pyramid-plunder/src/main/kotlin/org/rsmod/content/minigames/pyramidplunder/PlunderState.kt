package org.rsmod.content.minigames.pyramidplunder

import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.table.PyramidPlunderRoomRow
import org.rsmod.game.entity.Player

const val THIEVING = "stat.thieving"

var Player.plunderRoomNumber by intVarBit("varbit.ntk_room_number")
var Player.plunderTicks by intVarBit("varbit.ntk_player_timer_count")
var Player.plunderedBefore by boolVarBit("varbit.ntk_played_before")
var Player.speartrapArmed by boolVarBit("varbit.ntk_trap_active")
var Player.chestLooted by boolVarBit("varbit.ntk_golden_chest_state")
var Player.sarcophagusState by intVarBit("varbit.ntk_sarcophagus_state")
var Player.sarcophagusLooted by boolVarBit("varbit.pyramid_plunder_sarcophagus_looted")
private var Player.requiredThieving by intVarBit("varbit.ntk_thieving_required")
private var Player.urnStates by intVarp("varp.ntk_urn")

const val SARCOPHAGUS_CLOSED = 0
const val SARCOPHAGUS_OPEN = 1
const val SARCOPHAGUS_OPENING = 2

const val URN_CLOSED = 0
const val URN_OPEN = 1
const val URN_SNAKE = 2
const val URN_SNAKE_CHARMED = 3

private val URN_VARBITS =
    listOf(
        "varbit.ntk_urn1_state",
        "varbit.ntk_urn2_state",
        "varbit.ntk_urn3_state",
        "varbit.ntk_urn4_state",
        "varbit.ntk_urn5_state",
        "varbit.ntk_urn6_state",
        "varbit.ntk_urn7_state",
        "varbit.ntk_urn8_state",
        "varbit.ntk_urn9_state",
        "varbit.ntk_urn10_state",
        "varbit.ntk_urn11_state",
        "varbit.ntk_urn12_state",
        "varbit.ntk_urn13_state",
        "varbit.ntk_urn14_state",
        "varbit.ntk_urn15_state",
    )

private val DOOR_VARBITS =
    listOf(
        "varbit.ntk_door1_state",
        "varbit.ntk_door2_state",
        "varbit.ntk_door3_state",
        "varbit.ntk_door4_state",
    )

val Player.isPlundering: Boolean
    get() = plunderRoomNumber != 0

val Player.plunderRoom: PyramidPlunderRoomRow?
    get() = PlunderRooms.byNumber(plunderRoomNumber)

fun Player.urnState(urn: Int): Int = vars[URN_VARBITS[urn]]

fun Player.setUrnState(urn: Int, state: Int) {
    VarPlayerIntMapSetter.set(this, URN_VARBITS[urn], state)
}

fun Player.isDoorOpened(door: Int): Boolean = vars[DOOR_VARBITS[door]] == 1

fun Player.setDoorOpened(door: Int, opened: Boolean) {
    VarPlayerIntMapSetter.set(this, DOOR_VARBITS[door], if (opened) 1 else 0)
}

/** Every room starts with untouched containers, locked doors and an armed speartrap. */
fun Player.prepareRoom(room: PyramidPlunderRoomRow) {
    resetRoom()
    plunderRoomNumber = room.number
    requiredThieving = room.level
    speartrapArmed = true
}

fun Player.clearPlunder() {
    resetRoom()
    plunderRoomNumber = 0
    requiredThieving = 0
    speartrapArmed = false
    plunderTicks = 0
}

fun Player.refillUrns() {
    urnStates = 0
}

private fun Player.resetRoom() {
    refillUrns()
    chestLooted = false
    sarcophagusState = SARCOPHAGUS_CLOSED
    sarcophagusLooted = false
    DOOR_VARBITS.indices.forEach { setDoorOpened(it, false) }
}

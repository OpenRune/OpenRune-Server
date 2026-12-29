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
var Player.sarcophagusPushed by boolVarBit("varbit.ntk_sarcophagus_push")
private var Player.plundering by boolVarBit("varbit.pyramid_plunder_active")
private var Player.currentRoomLevel by intVarBit("varbit.ntk_current_room_level")
private var Player.requiredThieving by intVarBit("varbit.ntk_thieving_required")
private var Player.urnStates by intVarp("varp.ntk_urn")

const val SARCOPHAGUS_CLOSED = 0
const val SARCOPHAGUS_OPEN = 1
const val SARCOPHAGUS_OPENING = 2

const val PYRAMID_DOOR_CLOSED = 0
const val PYRAMID_DOOR_PUNCHING = 1
const val PYRAMID_DOOR_OPEN = 2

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

private val PYRAMID_DOOR_VARBITS =
    listOf(
        "varbit.ntk_outside_door1_state",
        "varbit.ntk_outside_door2_state",
        "varbit.ntk_outside_door3_state",
        "varbit.ntk_outside_door4_state",
    )

val Player.isPlundering: Boolean
    get() = plundering

/** The room the player is plundering. Its number stays behind when they leave the pyramid. */
val Player.plunderRoom: PyramidPlunderRoomRow?
    get() = if (isPlundering) PlunderRooms.byNumber(plunderRoomNumber) else null

fun Player.urnState(urn: Int): Int = vars[URN_VARBITS[urn]]

fun Player.setUrnState(urn: Int, state: Int) {
    VarPlayerIntMapSetter.set(this, URN_VARBITS[urn], state)
}

fun Player.isDoorOpened(door: Int): Boolean = vars[DOOR_VARBITS[door]] == 1

fun Player.setDoorOpened(door: Int, opened: Boolean) {
    VarPlayerIntMapSetter.set(this, DOOR_VARBITS[door], if (opened) 1 else 0)
}

fun Player.setPyramidDoor(door: Int, state: Int) {
    VarPlayerIntMapSetter.set(this, PYRAMID_DOOR_VARBITS[door], state)
}

fun Player.closePyramidDoors() {
    PYRAMID_DOOR_VARBITS.indices.forEach { setPyramidDoor(it, PYRAMID_DOOR_CLOSED) }
}

fun Player.prepareRoom(room: PyramidPlunderRoomRow) {
    resetRoom()
    plundering = true
    plunderRoomNumber = room.number
    showLevels(room)
}

fun Player.clearPlunder() {
    resetRoom()
    showLevels(PlunderRooms.first)
    closePyramidDoors()
    plundering = false
    plunderTicks = 0
}

private fun Player.showLevels(room: PyramidPlunderRoomRow) {
    currentRoomLevel = room.number + 1
    requiredThieving = room.level
}

fun Player.refillUrns() {
    urnStates = 0
}

/** Every room starts with untouched containers, locked doors and an armed speartrap. */
private fun Player.resetRoom() {
    refillUrns()
    chestLooted = false
    sarcophagusState = SARCOPHAGUS_CLOSED
    sarcophagusPushed = false
    speartrapArmed = true
    DOOR_VARBITS.indices.forEach { setDoorOpened(it, false) }
}

package org.rsmod.content.generic.locs.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

/**
 * Trapdoors and manhole covers that open and close, with their recorded texts and sounds. The ones
 * lifted `by_hand` play an animation first and turn over a tick later.
 */
object TrapdoorsTable {
    const val CLOSED = 0
    const val OPENED = 1
    const val OPEN_MESSAGE = 2
    const val OPEN_MESSAGE_FILTERED = 3
    const val CLOSE_MESSAGE = 4
    const val OPEN_SOUND = 5
    const val CLOSE_SOUND = 6
    const val BY_HAND = 7

    private const val COVER_OFF = "You pull back the cover from over the manhole."
    private const val COVER_ON = "You place the cover back over the manhole."

    fun trapdoors() =
        dbTable("dbtable.trapdoors", serverOnly = true) {
            column("closed", CLOSED, VarType.LOC)
            column("opened", OPENED, VarType.LOC)
            column("open_message", OPEN_MESSAGE, VarType.STRING)
            column("open_message_filtered", OPEN_MESSAGE_FILTERED, VarType.BOOLEAN)
            column("close_message", CLOSE_MESSAGE, VarType.STRING)
            column("open_sound", OPEN_SOUND, VarType.SYNTH)
            column("close_sound", CLOSE_SOUND, VarType.SYNTH)
            column("by_hand", BY_HAND, VarType.BOOLEAN)

            fun trapdoor(
                row: String,
                closed: String,
                opened: String,
                openSound: String,
                closeSound: String?,
                openMessage: String? = "The trapdoor opens...",
                closeMessage: String? = "You close the trapdoor.",
                openMessageFiltered: Boolean = false,
                byHand: Boolean = false,
            ) {
                row(row) {
                    columnRSCM(CLOSED, closed)
                    columnRSCM(OPENED, opened)
                    openMessage?.let { column(OPEN_MESSAGE, it) }
                    column(OPEN_MESSAGE_FILTERED, openMessageFiltered)
                    closeMessage?.let { column(CLOSE_MESSAGE, it) }
                    columnRSCM(OPEN_SOUND, openSound)
                    closeSound?.let { columnRSCM(CLOSE_SOUND, it) }
                    column(BY_HAND, byHand)
                }
            }

            trapdoor(
                "dbrow.trapdoor_cellar",
                closed = "loc.trapdoor",
                opened = "loc.trapdoor_open",
                openSound = "synth.door_open",
                closeSound = "synth.door_close",
                openMessageFiltered = true,
            )
            trapdoor(
                "dbrow.trapdoor_manhole",
                closed = "loc.manholeclosed",
                opened = "loc.manholeopen",
                openSound = "synth.coffin_open",
                closeSound = null,
                openMessage = COVER_OFF,
                closeMessage = COVER_ON,
                openMessageFiltered = true,
            )
            trapdoor(
                "dbrow.trapdoor_piscarilius_manhole",
                closed = "loc.piscquest_manhole_closed",
                opened = "loc.piscquest_manhole_open",
                openSound = "synth.coffin_open",
                closeSound = null,
                openMessage = COVER_OFF,
                closeMessage = COVER_ON,
                openMessageFiltered = true,
            )
            trapdoor(
                "dbrow.trapdoor_myreque_hideout",
                closed = "loc.myq4_hideout_trapdoor",
                opened = "loc.myq4_hideout_trapdoor_open",
                openSound = "synth.door_open",
                closeSound = "synth.door_close",
                openMessage = "You open the trapdoor.",
                openMessageFiltered = true,
            )
            trapdoor(
                "dbrow.trapdoor_werewolf_agility",
                closed = "loc.waa_trapdoor",
                opened = "loc.waa_trapdoor_open",
                openSound = "synth.trapdoor_open",
                closeSound = "synth.trapdoor_close",
            )
            trapdoor(
                "dbrow.trapdoor_champions_guild",
                closed = "loc.champions_trap_door_closed",
                opened = "loc.champions_trap_door_open",
                openSound = "synth.trapdoor_open",
                closeSound = "synth.trapdoor_close",
                openMessage = null,
                closeMessage = null,
            )
            trapdoor(
                "dbrow.trapdoor_paterdomus_east",
                closed = "loc.pipeastsidetrapdoor",
                opened = "loc.pipeastsidetrapdoor_open",
                openSound = "synth.trapdoor_open",
                closeSound = "synth.trapdoor_close",
                openMessage = null,
                closeMessage = null,
            )
            trapdoor(
                "dbrow.trapdoor_draynor_sewer",
                closed = "loc.vampire_trap1",
                opened = "loc.vampire_trap2",
                openSound = "synth.trapdoor_open",
                closeSound = null,
                openMessage = "You open the trapdoor.",
                closeMessage = null,
                byHand = true,
            )
            trapdoor(
                "dbrow.trapdoor_ectofuntus",
                closed = "loc.ahoy_trapdoor",
                opened = "loc.ahoy_trapdoor_open",
                openSound = "synth.trapdoor_open",
                closeSound = "synth.trapdoor_close",
                byHand = true,
            )
            trapdoor(
                "dbrow.trapdoor_port_phasmatys_brewery",
                closed = "loc.phasmatys_brewery_trapdoor",
                opened = "loc.phasmatys_brewery_trapdoor_open",
                openSound = "synth.door_open",
                closeSound = "synth.door_close",
                byHand = true,
            )
        }
}

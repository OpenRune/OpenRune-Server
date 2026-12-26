package org.rsmod.content.skills.sailing

import dev.openrune.definition.type.widget.IfEvent
import org.rsmod.api.player.output.ClientScripts
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.ui.ifCloseOverlay
import org.rsmod.api.player.ui.ifOpenOverlay
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player

/**
 * The boarded state the client's sailing interfaces read: the boarded varbits and the sidepanel in
 * place of the combat tab while aboard, and both reset on leaving. The same at a dock as in the
 * shipyard.
 */
public object BoatSidepanel {
    public fun sendBoarded(access: ProtectedAccess, boat: Boat, eventBus: EventBus) {
        val player = access.player
        for ((varbit, value) in boardedVarbits(boat)) {
            player.setVarbit(varbit, value)
        }
        sendHotspots(player, boat.slot, boat.type)
        openSidepanel(access, boat, eventBus)
        player.inv.modifiedSlots.set(0)
    }

    /**
     * The sidepanel for someone aboard [boat] who doesn't own it: the boat's facilities, parts and
     * hitpoints as its owner has them, and none of the captain's controls.
     */
    public fun sendGuest(access: ProtectedAccess, boat: Boat, eventBus: EventBus) {
        val player = access.player
        for ((varbit, value) in boardedVarbits(boat)) {
            if (varbit !in OWNER_VARBITS) {
                player.setVarbit(varbit, value)
            }
        }
        player.setVarbit(PLAYER_ROLE, GUEST_ROLE)
        sendHotspots(player, boat.slot, boat.type, from = boat.owner)
        openSidepanel(access, boat, eventBus)
        player.inv.modifiedSlots.set(0)
    }

    /**
     * The sidepanel in the shipyard, describing the boat shown there from the yard: its
     * facilities, the shipyard mode and how the boat lies.
     */
    public fun sendShipyard(access: ProtectedAccess, boat: Boat, eventBus: EventBus) {
        val player = access.player
        sendHotspots(player, boat.slot, boat.type)
        player.setVarbit(SHIPYARD_MODE, 1)
        player.setVarbit(SHIPYARD_BOAT_ANGLE, boat.motion.angle)
        player.setVarbit(SHIPYARD_BOAT_OFFSET_FINEX, 1)
        player.setVarbit(VISIBLE, 1)
        openSidepanel(access, boat, eventBus)
    }

    /** Leaving the shipyard: its varbits reset and the combat tab back. */
    public fun sendLeftShipyard(player: Player, eventBus: EventBus) {
        for (varbit in listOf(SHIPYARD_MODE, SHIPYARD_BOAT_ANGLE, SHIPYARD_BOAT_OFFSET_FINEX)) {
            player.setVarbit(varbit, 0)
        }
        clearHotspots(player)
        sendLeft(player, eventBus)
    }

    /** The sidepanel's facility list: what each hotspot of the boat in [slot] holds. */
    public fun sendHotspots(player: Player, slot: Int, type: BoatType, from: Player = player) {
        val count = BoatFacilities.hotspots(type).size
        for ((index, varbit) in HOTSPOT_VARBITS.withIndex()) {
            val value = if (index < count) from.varbit(VARBIT_BOAT_HOTSPOT.getValue("$slot|$index")) else 0
            player.setVarbit(varbit, value)
        }
        sendParts(player, slot, type, from)
    }

    /**
     * The sidepanel's parts and stats: each part's varbit value (the trim's place in its list, the
     */
    private fun sendParts(player: Player, slot: Int, type: BoatType, from: Player) {
        for ((part, varbit) in PART_VARBITS) {
            val value =
                if (part == BoatPart.Trim) {
                    BoatParts.built(from, slot, type, part)?.index ?: 0
                } else {
                    BoatParts.value(from, slot, part)
                }
            player.setVarbit(varbit, value)
        }
        val stats = BoatParts.look(from, slot, type).stats
        for ((varbit, value) in statVarbits(stats)) {
            player.setVarbit(varbit, value)
        }
        // What's left of the boat's hitpoints, full for one never damaged.
        val stored = from.varbit(BoatHitpoints.storedVarbit(slot))
        player.setVarbit(BoatHitpoints.SIDEPANEL_HP, if (stored in 1..stats.hitpoints) stored else stats.hitpoints)
    }

    private fun statVarbits(stats: BoatStats): List<Pair<String, Int>> =
        listOf(
            "varbit.sailing_sidepanel_boat_hp_max" to stats.hitpoints,
            "varbit.sailing_sidepanel_boat_hp" to stats.hitpoints,
            "varbit.sailing_sidepanel_boat_basespeed" to stats.baseSpeed,
            "varbit.sailing_sidepanel_boat_speedcap" to stats.speedCap,
            "varbit.sailing_sidepanel_boat_speedboost_duration" to stats.speedBoostDuration,
            "varbit.sailing_sidepanel_boat_acceleration" to stats.acceleration,
            "varbit.sailing_sidepanel_boat_stormresistance" to stats.stormResistance,
            "varbit.sailing_sidepanel_boat_rapidresistance" to stats.rapidResistance,
            "varbit.sailing_sidepanel_boat_crystalflecked_resistant" to stats.crystalFleckedResistance,
            "varbit.sailing_sidepanel_boat_icyseas_resistant" to stats.icySeasResistance,
            "varbit.sailing_sidepanel_boat_tangledkelp_resistant" to stats.tangledKelpResistance,
            "varbit.sailing_sidepanel_boat_fetidwater_resistant" to stats.fetidWaterResistance,
        )

    private fun clearHotspots(player: Player) {
        for (varbit in HOTSPOT_VARBITS + PART_VARBITS.values + STAT_VARBITS) {
            player.setVarbit(varbit, 0)
        }
    }

    /** The sidepanel back on the combat tab after a cutscene closed the side tabs. */
    public fun reopen(access: ProtectedAccess, boat: Boat, eventBus: EventBus) {
        openSidepanel(access, boat, eventBus)
    }

    public fun closeForCutscene(player: Player, eventBus: EventBus) {
        player.ifCloseOverlay(SIDEPANEL, eventBus)
    }

    private fun openSidepanel(access: ProtectedAccess, boat: Boat, eventBus: EventBus) {
        val player = access.player
        // The facilities list and the stats read the boat's `sailing_boat` row from here.
        VarPlayerIntMapSetter.set(player, BOAT_TYPE, boat.type.boatRow)
        access.runClientScript(SIDEPANEL_INIT_SCRIPT, player.displayName, 1, "", 1)
        player.ifOpenOverlay(SIDEPANEL, COMBAT_TAB, eventBus)
        access.ifSetEvents(
            SAIL_BUTTONS,
            0 until boat.type.facilitySlots,
            IfEvent.Op1,
            IfEvent.Op2,
            IfEvent.Op3,
            IfEvent.Op4,
        )
        ClientScripts.toplevelSidebuttonSwitch(player, COMBAT_SIDE)
    }

    public fun sendLeft(player: Player, eventBus: EventBus) {
        clearAboard(player)
        player.ifOpenOverlay(COMBAT_INTERFACE, COMBAT_TAB, eventBus)
        ClientScripts.toplevelSidebuttonSwitch(player, COMBAT_SIDE)
        player.inv.modifiedSlots.set(0)
    }

    /**
     * Forgets that [player] is aboard: the varbits that say so (some are saved with the account,
     * and the gangplanks offer only "Disembark" while they're set), the facilities and the stats.
     */
    public fun clearAboard(player: Player) {
        for (varbit in LEFT_VARBITS) {
            player.setVarbit(varbit, 0)
        }
        clearHotspots(player)
        VarPlayerIntMapSetter.set(player, BOAT_TYPE, -1)
    }

    private fun boardedVarbits(boat: Boat): List<Pair<String, Int>> =
        listOf(
            "varbit.sailing_boarded_boat" to 1,
            "varbit.sailing_boarded_boat_world" to 1,
            "varbit.sailing_boarded_boat_type" to boat.type.typeId,
            ON_PLAYER_BOAT to 1,
            "varbit.sailing_boat_spawned" to boat.slot,
            "varbit.sailing_last_personal_boat_boarded" to boat.slot,
            "varbit.sailing_previous_boat_data_slot" to boat.slot,
            "varbit.sailing_previous_boat_type_id" to boat.type.typeId,
            "varbit.sailing_preloaded_anims" to 1,
            PLAYER_ROLE to CAPTAIN_ROLE,
            "varbit.sailing_sidepanel_players_on_board_total" to 1,
            HELM_STATUS to HELM_FREE,
            "varbit.sailing_sidepanel_visible" to 1,
            "varbit.sailing_sidepanel_visible_from_combat_tab" to 1,
            MOVE_MODE to if (boat.dockedAt == null) boat.motion.moveMode.varValue else MOVE_MODE_MOORED,
        )

    /** How many buttons the sidepanel's facilities list has for each boat. */
    private val BoatType.facilitySlots: Int
        get() =
            when (this) {
                BoatType.Raft -> 16
                BoatType.Skiff -> 40
                BoatType.Sloop -> 64
            }

    private const val SIDEPANEL = "interface.sailing_sidepanel"
    private const val COMBAT_INTERFACE = "interface.combat_interface"
    private const val COMBAT_TAB = "component.toplevel_osrs_stretch:side0"
    private const val SAIL_BUTTONS = "component.sailing_sidepanel:facilities_content_clicklayer"
    private const val COMBAT_SIDE = 0
    private const val SIDEPANEL_INIT_SCRIPT = 8776
    private const val BOAT_TYPE = "varp.sailing_sidepanel_boat_type"
    private const val CAPTAIN_ROLE = 10
    private const val PLAYER_ROLE = "varbit.sailing_sidepanel_player_role"

    /** UNVERIFIED: no capture of a guest aboard, so a guest holds no role. */
    private const val GUEST_ROLE = 0

    /** What only the boat's owner tracks: which of their boats is out and was last boarded. */
    private val OWNER_VARBITS =
        setOf(
            "varbit.sailing_boat_spawned",
            "varbit.sailing_last_personal_boat_boarded",
            "varbit.sailing_previous_boat_data_slot",
            "varbit.sailing_previous_boat_type_id",
        )
    private const val VISIBLE = "varbit.sailing_sidepanel_visible"
    private const val SHIPYARD_MODE = "varbit.sailing_sidepanel_shipyard_mode"
    private const val SHIPYARD_BOAT_ANGLE = "varbit.sailing_shipyard_boat_angle"
    private const val SHIPYARD_BOAT_OFFSET_FINEX = "varbit.sailing_shipyard_boat_offset_finex"

    /** The sidepanel's part rows (`sailing_sidepanel_facility_*`). */
    private val PART_VARBITS: Map<BoatPart, String> =
        mapOf(
            BoatPart.Sails to "varbit.sailing_sidepanel_facility_sail",
            BoatPart.Helm to "varbit.sailing_sidepanel_facility_helm",
            BoatPart.Keel to "varbit.sailing_sidepanel_facility_keel",
            BoatPart.Hull to "varbit.sailing_sidepanel_facility_hull",
            BoatPart.Trim to "varbit.sailing_sidepanel_facility_trim",
            BoatPart.Flag to "varbit.sailing_sidepanel_facility_flag",
            BoatPart.Brazier to "varbit.sailing_sidepanel_facility_brazier",
        )

    private val STAT_VARBITS: List<String> by lazy { statVarbits(BoatParts.baseLook(BoatType.Raft).stats).map { it.first } }

    /** The sidepanel's facility rows, one per hotspot (0 to 12). */
    private val HOTSPOT_VARBITS = (0..12).map { VARBIT_SIDEPANEL_FACILITY_HOTSPOT.getValue("$it") }

    /** Also the varbit the shipyard gangplank's multiloc reads: Board, or Disembark when set. */
    private const val ON_PLAYER_BOAT = "varbit.sailing_player_is_on_player_boat"
    private const val LOCKED_IN = "varbit.sailing_boat_facility_lockedin"
    private const val MOVE_MODE = "varbit.sailing_sidepanel_boat_move_mode"
    private const val MOVE_MODE_MOORED = 4
    private const val HELM_STATUS = "varbit.sailing_sidepanel_helm_status"
    private const val HELM_FREE = 1
    private const val PLAYER_AT_HELM = "varbit.sailing_sidepanel_player_at_helm"

    private val LEFT_VARBITS =
        listOf(
            "varbit.sailing_boarded_boat",
            "varbit.sailing_boarded_boat_world",
            "varbit.sailing_boarded_boat_type",
            ON_PLAYER_BOAT,
            "varbit.sailing_boat_spawned",
            LOCKED_IN,
            "varbit.sailing_sidepanel_visible",
            "varbit.sailing_sidepanel_visible_from_combat_tab",
            MOVE_MODE,
            "varbit.sailing_sidepanel_sail_button_toggled",
            PLAYER_AT_HELM,
            "varbit.sailing_preloaded_anims",
            "varbit.sailing_sidepanel_player_role",
            "varbit.sailing_sidepanel_players_on_board_total",
            HELM_STATUS,
        )
}

private val VARBIT_BOAT_HOTSPOT: Map<String, String> =
    mapOf(
        "1|0" to "varbit.sailing_boat_1_hotspot_0",
        "1|1" to "varbit.sailing_boat_1_hotspot_1",
        "1|2" to "varbit.sailing_boat_1_hotspot_2",
        "1|3" to "varbit.sailing_boat_1_hotspot_3",
        "1|4" to "varbit.sailing_boat_1_hotspot_4",
        "1|5" to "varbit.sailing_boat_1_hotspot_5",
        "1|6" to "varbit.sailing_boat_1_hotspot_6",
        "1|7" to "varbit.sailing_boat_1_hotspot_7",
        "1|8" to "varbit.sailing_boat_1_hotspot_8",
        "1|9" to "varbit.sailing_boat_1_hotspot_9",
        "2|0" to "varbit.sailing_boat_2_hotspot_0",
        "2|1" to "varbit.sailing_boat_2_hotspot_1",
        "2|2" to "varbit.sailing_boat_2_hotspot_2",
        "2|3" to "varbit.sailing_boat_2_hotspot_3",
        "2|4" to "varbit.sailing_boat_2_hotspot_4",
        "2|5" to "varbit.sailing_boat_2_hotspot_5",
        "2|6" to "varbit.sailing_boat_2_hotspot_6",
        "2|7" to "varbit.sailing_boat_2_hotspot_7",
        "2|8" to "varbit.sailing_boat_2_hotspot_8",
        "2|9" to "varbit.sailing_boat_2_hotspot_9",
        "3|0" to "varbit.sailing_boat_3_hotspot_0",
        "3|1" to "varbit.sailing_boat_3_hotspot_1",
        "3|2" to "varbit.sailing_boat_3_hotspot_2",
        "3|3" to "varbit.sailing_boat_3_hotspot_3",
        "3|4" to "varbit.sailing_boat_3_hotspot_4",
        "3|5" to "varbit.sailing_boat_3_hotspot_5",
        "3|6" to "varbit.sailing_boat_3_hotspot_6",
        "3|7" to "varbit.sailing_boat_3_hotspot_7",
        "3|8" to "varbit.sailing_boat_3_hotspot_8",
        "3|9" to "varbit.sailing_boat_3_hotspot_9",
        "4|0" to "varbit.sailing_boat_4_hotspot_0",
        "4|1" to "varbit.sailing_boat_4_hotspot_1",
        "4|2" to "varbit.sailing_boat_4_hotspot_2",
        "4|3" to "varbit.sailing_boat_4_hotspot_3",
        "4|4" to "varbit.sailing_boat_4_hotspot_4",
        "4|5" to "varbit.sailing_boat_4_hotspot_5",
        "4|6" to "varbit.sailing_boat_4_hotspot_6",
        "4|7" to "varbit.sailing_boat_4_hotspot_7",
        "4|8" to "varbit.sailing_boat_4_hotspot_8",
        "4|9" to "varbit.sailing_boat_4_hotspot_9",
        "5|0" to "varbit.sailing_boat_5_hotspot_0",
        "5|1" to "varbit.sailing_boat_5_hotspot_1",
        "5|2" to "varbit.sailing_boat_5_hotspot_2",
        "5|3" to "varbit.sailing_boat_5_hotspot_3",
        "5|4" to "varbit.sailing_boat_5_hotspot_4",
        "5|5" to "varbit.sailing_boat_5_hotspot_5",
        "5|6" to "varbit.sailing_boat_5_hotspot_6",
        "5|7" to "varbit.sailing_boat_5_hotspot_7",
        "5|8" to "varbit.sailing_boat_5_hotspot_8",
        "5|9" to "varbit.sailing_boat_5_hotspot_9",
        "1|10" to "varbit.sailing_boat_1_hotspot_10",
        "1|11" to "varbit.sailing_boat_1_hotspot_11",
        "1|12" to "varbit.sailing_boat_1_hotspot_12",
        "2|10" to "varbit.sailing_boat_2_hotspot_10",
        "2|11" to "varbit.sailing_boat_2_hotspot_11",
        "2|12" to "varbit.sailing_boat_2_hotspot_12",
        "3|10" to "varbit.sailing_boat_3_hotspot_10",
        "3|11" to "varbit.sailing_boat_3_hotspot_11",
        "3|12" to "varbit.sailing_boat_3_hotspot_12",
        "4|10" to "varbit.sailing_boat_4_hotspot_10",
        "4|11" to "varbit.sailing_boat_4_hotspot_11",
        "4|12" to "varbit.sailing_boat_4_hotspot_12",
        "5|10" to "varbit.sailing_boat_5_hotspot_10",
        "5|11" to "varbit.sailing_boat_5_hotspot_11",
        "5|12" to "varbit.sailing_boat_5_hotspot_12",
    )

private val VARBIT_SIDEPANEL_FACILITY_HOTSPOT: Map<String, String> =
    mapOf(
        "0" to "varbit.sailing_sidepanel_facility_hotspot0",
        "1" to "varbit.sailing_sidepanel_facility_hotspot1",
        "2" to "varbit.sailing_sidepanel_facility_hotspot2",
        "3" to "varbit.sailing_sidepanel_facility_hotspot3",
        "4" to "varbit.sailing_sidepanel_facility_hotspot4",
        "5" to "varbit.sailing_sidepanel_facility_hotspot5",
        "6" to "varbit.sailing_sidepanel_facility_hotspot6",
        "7" to "varbit.sailing_sidepanel_facility_hotspot7",
        "8" to "varbit.sailing_sidepanel_facility_hotspot8",
        "9" to "varbit.sailing_sidepanel_facility_hotspot9",
        "10" to "varbit.sailing_sidepanel_facility_hotspot10",
        "11" to "varbit.sailing_sidepanel_facility_hotspot11",
        "12" to "varbit.sailing_sidepanel_facility_hotspot12",
    )

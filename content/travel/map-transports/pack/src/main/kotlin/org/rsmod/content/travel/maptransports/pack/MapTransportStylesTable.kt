package org.rsmod.content.travel.maptransports.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

/**
 * How recorded transports look and sound around the moment the player is moved, for the locs that
 * differ from the plain ladder climb and from the instant move of stairs and gangplanks. Those with
 * `on_arrival` start on the tick the player reaches them, the others a tick later.
 */
object MapTransportStylesTable {
    const val LOCS = 0
    const val TICKS = 1
    const val START_SEQ = 2
    const val RESET_SEQ = 3
    const val START_SOUND = 4
    const val SOUND_LOOPS = 5
    const val SOUND_DELAY = 6
    const val LATER_SOUND = 7
    const val LATER_SOUND_DELAY = 8
    const val START_MESSAGES = 9
    const val ARRIVE_MESSAGES = 10
    const val MESSAGE_TYPE = 11
    const val ARRIVE_SEQ = 12
    const val ARRIVE_SOUND = 13
    const val FADE_IN_TICK = 14
    const val FADE_OUT_CYCLES = 15
    const val FADE_IN_CYCLES = 16
    const val START_DELAY = 17
    const val ON_ARRIVAL = 18

    /** Client chat types; a [BOX] message fills the chatbox instead. */
    private const val GAME = 0
    private const val FILTERED = 105
    private const val BOX = 115

    private const val DEFAULT_FADE_CYCLES = 50

    fun styles() =
        dbTable("dbtable.map_transport_style", serverOnly = true) {
            column("locs", LOCS, VarType.LOC)
            column("ticks", TICKS, VarType.INT)
            column("start_seq", START_SEQ, VarType.SEQ)
            column("reset_seq", RESET_SEQ, VarType.BOOLEAN)
            column("start_sound", START_SOUND, VarType.SYNTH)
            column("sound_loops", SOUND_LOOPS, VarType.INT)
            column("sound_delay", SOUND_DELAY, VarType.INT)
            column("later_sound", LATER_SOUND, VarType.SYNTH)
            column("later_sound_delay", LATER_SOUND_DELAY, VarType.INT)
            column("start_messages", START_MESSAGES, VarType.STRING)
            column("arrive_messages", ARRIVE_MESSAGES, VarType.STRING)
            column("message_type", MESSAGE_TYPE, VarType.INT)
            column("arrive_seq", ARRIVE_SEQ, VarType.SEQ)
            column("arrive_sound", ARRIVE_SOUND, VarType.SYNTH)
            column("fade_in_tick", FADE_IN_TICK, VarType.INT)
            column("fade_out_cycles", FADE_OUT_CYCLES, VarType.INT)
            column("fade_in_cycles", FADE_IN_CYCLES, VarType.INT)
            column("start_delay", START_DELAY, VarType.INT)
            column("on_arrival", ON_ARRIVAL, VarType.BOOLEAN)

            fun style(
                row: String,
                locs: List<String>,
                ticks: Int = 0,
                startSeq: String? = null,
                resetSeq: Boolean = false,
                startSound: String? = null,
                soundLoops: Int = 1,
                soundDelay: Int = 0,
                laterSound: String? = null,
                laterSoundDelay: Int = 0,
                startMessages: List<String> = emptyList(),
                arriveMessages: List<String> = emptyList(),
                messageType: Int = GAME,
                arriveSeq: String? = null,
                arriveSound: String? = null,
                fadeInTick: Int? = null,
                fadeOutCycles: Int = DEFAULT_FADE_CYCLES,
                fadeInCycles: Int = DEFAULT_FADE_CYCLES,
                startDelay: Int = 0,
                onArrival: Boolean = false,
            ) {
                row(row) {
                    columnRSCM(LOCS, *locs.toTypedArray())
                    column(TICKS, ticks)
                    startSeq?.let { columnRSCM(START_SEQ, it) }
                    column(RESET_SEQ, resetSeq)
                    startSound?.let { columnRSCM(START_SOUND, it) }
                    column(SOUND_LOOPS, soundLoops)
                    column(SOUND_DELAY, soundDelay)
                    laterSound?.let { columnRSCM(LATER_SOUND, it) }
                    column(LATER_SOUND_DELAY, laterSoundDelay)
                    if (startMessages.isNotEmpty()) {
                        column(START_MESSAGES, *startMessages.toTypedArray())
                    }
                    if (arriveMessages.isNotEmpty()) {
                        column(ARRIVE_MESSAGES, *arriveMessages.toTypedArray())
                    }
                    column(MESSAGE_TYPE, messageType)
                    arriveSeq?.let { columnRSCM(ARRIVE_SEQ, it) }
                    arriveSound?.let { columnRSCM(ARRIVE_SOUND, it) }
                    fadeInTick?.let { column(FADE_IN_TICK, it) }
                    column(FADE_OUT_CYCLES, fadeOutCycles)
                    column(FADE_IN_CYCLES, fadeInCycles)
                    column(START_DELAY, startDelay)
                    column(ON_ARRIVAL, onArrival)
                }
            }

            style(
                "dbrow.map_transport_style_climb_up",
                locs =
                    listOf(
                        "loc.zeah_cata_exit_giants_den",
                        "loc.ladder_outside_to_underground",
                        "loc.slayer_tower_dungeon_laddertop",
                        "loc.seaslug_ladder_top",
                        "loc.watchladderdown",
                        "loc.hauntedmine_laddertop",
                        "loc.hauntedmine_laddertop_1sw",
                        "loc.qip_watchtower_ladder_top",
                        "loc.grandtree_climbtree",
                        "loc.viking_warrior_ladder_down",
                        "loc.darkm_outer_wall_3h_meyerditch_wall_shortcut_bottom",
                        "loc.horror_ladder_top",
                        "loc.enakh_temple_pillar_ladder_top",
                        "loc.ahoy_ghostship_ladder",
                        "loc.enakh_temple_ladderdown",
                        "loc.enakh_temple_sand_pile",
                        "loc.fossil_slayer_cave_task",
                        "loc.quest_lunar_galleon_pier_stairs_base_lower",
                        "loc.wcguild_cave_exit",
                        "loc.ds2_ogre_corsair_vine_ladder",
                        "loc.mcanmudpile",
                        "loc.quest_lunar_galleon_pier_stairs_base",
                        "loc.frisd_izso_ladder_top",
                        "loc.brain_underwater_ladder_statue",
                        "loc.brain_mill_ladder_top",
                        "loc.dt2_digsite_rope",
                        "loc.dt2_war_room_exit",
                        "loc.elid_laddertop",
                        "loc.enakh_temple_pillar_ladder",
                        "loc.quest_lunar_galleon_stairs_base",
                        "loc.quest_lunar_galleon_stairs_base_level1",
                        "loc.vmq4_crypt_shortcut_2_bottom",
                        "loc.hunterguild_rope_up01",
                    ),
                ticks = 1,
                startSeq = "seq.human_reachforladder",
            )
            style(
                "dbrow.map_transport_style_climb_down",
                locs =
                    listOf(
                        "loc.ds2_ogre_corsair_vine_ladder_entrance",
                        "loc.thrt_tavern_trap_door",
                        "loc.darkm_outer_wall_3h_meyerditch_wall_shortcut_top",
                        "loc.quest_lunar_galleon_pier_stairs_top_lower",
                        "loc.quest_lunar_galleon_pier_stairs_top",
                        "loc.quest_lunar_galleon_stairs_top",
                        "loc.ds2_lithkren_surface_trapdoor_1",
                        "loc.dt2_digsite_winch",
                        "loc.fossil_dkl_trapdoor_open",
                        "loc.fossil_mushroom_trapdoor",
                        "loc.pipeastsidetrapdoor_open",
                        "loc.quest_lunar_galleon_stairs_top_level1",
                    ),
                ticks = 1,
                startSeq = "seq.human_pickupfloor",
            )
            style(
                "dbrow.map_transport_style_fade",
                locs =
                    listOf(
                        "loc.hunterguild_stairs_up01",
                        "loc.hunterguild_stairs_down01_combined",
                        "loc.dt2_desert_vault_door",
                        "loc.dt2_vault_exit_staircase",
                        "loc.mm_lab_stairs_entry",
                        "loc.myq6_castle_drakan_exit_to_lab",
                        "loc.bcs_tomb_exit",
                        "loc.myq6_castle_drakan_dungeon_stairs_north",
                        "loc.myq6_castle_drakan_dungeon_stairs_north_top",
                        "loc.myq6_vampyrification_lab_exit",
                    ),
                ticks = 2,
                fadeInTick = 1,
            )
            style(
                "dbrow.map_transport_style_crawl_cart_tunnel",
                locs =
                    listOf(
                        "loc.hauntedmine_back_entrance2",
                        "loc.hauntedmine_back_entrance1",
                        "loc.lotr_back_entrance1_inside",
                        "loc.hauntedmine_secondary_entrance",
                        "loc.hauntedmine_back_entrance1_inside",
                        "loc.hauntedmine_crystalshortcut_entrance",
                        "loc.hauntedmine_crystalshortcut_exit",
                        "loc.hauntedmine_secondary_entrance_inside",
                    ),
                ticks = 1,
                startSeq = "seq.human_crawling",
            )
            style(
                "dbrow.map_transport_style_crawl_slayer_cave",
                locs =
                    listOf(
                        "loc.slayer_cave_entrance",
                        "loc.slayer_kaphite_cave_entrance",
                        "loc.slayer_cave_exit_right",
                        "loc.slayer_cave_exit_left",
                        "loc.slayer_cave_kraken_maincave_entrance",
                        "loc.slayer_cave_kraken_maincave_exit",
                        "loc.slayer_cave_passage_dark",
                        "loc.ds2_ogre_cave_entrance_2",
                        "loc.brimhaven_slayer_dragon_tunnel",
                    ),
                ticks = 1,
                startSeq = "seq.human_longcrawl",
                resetSeq = true,
                startSound = "synth.tightrope",
            )
            style(
                "dbrow.map_transport_style_slayer_cave_tunnel",
                locs = listOf("loc.slayer_cave_tunnel_left", "loc.slayer_cave_tunnel_right"),
                ticks = 2,
                startSeq = "seq.human_longcrawl",
                resetSeq = true,
                startSound = "synth.tightrope",
            )
            style(
                "dbrow.map_transport_style_isle_of_souls_dungeon",
                locs = listOf("loc.sw_dungeon_entrance", "loc.sw_dungeon_exit"),
                ticks = 2,
                startSeq = "seq.human_longcrawl",
                resetSeq = true,
                startSound = "synth.climbing_loop",
                soundLoops = 3,
                soundDelay = 4,
                fadeInTick = 1,
            )
            style(
                "dbrow.map_transport_style_quetzacalli_gate",
                locs = listOf("loc.quetzacalli_gate_in", "loc.quetzacalli_gate_out"),
                ticks = 2,
                fadeInTick = 1,
                startDelay = 1,
            )
            style(
                "dbrow.map_transport_style_coa_mastaba_exit",
                locs =
                    listOf(
                        "loc.coa_mastaba_exit",
                        "loc.coa_mastaba_inner_stairs_up",
                        "loc.dt2_stranglewood_temple_entry",
                        "loc.coa_mastaba_entry",
                        "loc.coa_mastaba_inner_stairs_down",
                        "loc.ics_wall_crack",
                    ),
                ticks = 3,
                fadeInTick = 1,
            )
            style(
                "dbrow.map_transport_style_slow_climb_up",
                locs =
                    listOf(
                        "loc.frisb_watchtower_ladder_twofloors",
                        "loc.frisb_watchtower_ladder_top_twofloors",
                        "loc.atjun_mine_ladder",
                        "loc.kr_ladder",
                    ),
                ticks = 2,
                startSeq = "seq.human_reachforladder",
            )
            style(
                "dbrow.map_transport_style_skavid_cave",
                locs =
                    listOf(
                        "loc.skavid_cave1",
                        "loc.skavid_cave2",
                        "loc.skavid_cave3",
                        "loc.skavid_cave4",
                        "loc.skavid_cave5",
                    ),
                arriveMessages = listOf("You enter the cave..."),
            )
            style(
                "dbrow.map_transport_style_crawl_cave_tunnel",
                locs =
                    listOf(
                        "loc.route_cavewalltunnel",
                        "loc.burgh_ivandis_tomb_entrance",
                        "loc.fairy2_route_cavewalltunnel",
                    ),
                ticks = 2,
                startSeq = "seq.human_longcrawl",
                resetSeq = true,
                startSound = "synth.climbing_loop",
                soundLoops = 3,
                soundDelay = 4,
                fadeInTick = 1,
            )
            style(
                "dbrow.map_transport_style_crawl_araxyte_cave",
                locs =
                    listOf(
                        "loc.araxyte_cave_entry",
                        "loc.giants_den_entrance_ladder_hole",
                        "loc.araxyte_cave_exit",
                    ),
                ticks = 2,
                startSeq = "seq.human_longcrawl",
                resetSeq = true,
                startSound = "synth.climbing_loop",
                soundLoops = 4,
                soundDelay = 4,
                fadeInTick = 1,
            )
            style(
                "dbrow.map_transport_style_climb_down_shelves",
                locs =
                    listOf(
                        "loc.myq3_agil_26_shelf_climb_down",
                        "loc.myq3_agil_18_shelf_climb_down",
                        "loc.myq3_agil_25_shelf_climb_down",
                    ),
                ticks = 1,
                startSeq = "seq.human_pickupfloor",
                startSound = "synth.m3_climb_down_shelves",
                arriveMessages = listOf("You climb down the shelves."),
                startDelay = 1,
            )
            style(
                "dbrow.map_transport_style_pandemonium_cave_entrance",
                locs =
                    listOf(
                        "loc.pandemonium_cave_entrance",
                        "loc.soc_cave_entrance",
                        "loc.tlati_dragon_nest_cave_exit",
                    ),
                ticks = 2,
                startSeq = "seq.human_longcrawl_priority",
                resetSeq = true,
                startSound = "synth.climbing_loop",
                soundLoops = 3,
                soundDelay = 4,
                fadeInTick = 2,
            )
            style(
                "dbrow.map_transport_style_teleport_portal",
                locs = listOf("loc.soul_wars_edgeville_portal", "loc.soul_wars_enclave_portal"),
                arriveSound = "synth.teleport_all",
            )
            style(
                "dbrow.map_transport_style_crawl_short",
                locs = listOf("loc.hazeelcultcave"),
                ticks = 1,
                startSeq = "seq.human_longcrawl",
                resetSeq = true,
                startSound = "synth.climbing_loop",
                soundLoops = 2,
                soundDelay = 4,
            )
            style(
                "dbrow.map_transport_style_slow_fade",
                locs = listOf("loc.colosseum_exit_lobby"),
                ticks = 2,
                fadeInTick = 2,
            )
            style(
                "dbrow.map_transport_style_my2arm_throneroom_stairsdown",
                locs = listOf("loc.my2arm_throneroom_stairsdown", "loc.my2arm_mine_steps"),
                ticks = 1,
                fadeInTick = 1,
                fadeOutCycles = 15,
            )
            style(
                "dbrow.map_transport_style_climb_on_arrival",
                locs = listOf("loc.winchladder2", "loc.winchladder1"),
                arriveSeq = "seq.human_reachforladder",
            )
            style(
                "dbrow.map_transport_style_bamboo_ladder_down",
                locs = listOf("loc.mm_bamboo_ladder_top", "loc.mm_bamboo_ladder_dungeon_entrance"),
                arriveMessages = listOf("You climb down the ladder."),
            )
            style(
                "dbrow.map_transport_style_myq3_agil_18_shelf_climb_up",
                locs = listOf("loc.myq3_agil_18_shelf_climb_up", "loc.myq3_agil_25_shelf_climb_up"),
                arriveMessages = listOf("You climb up the shelves."),
            )
            style(
                "dbrow.map_transport_style_climb_rope",
                locs = listOf("loc.elid_climbing_rope", "loc.sword_haunted_well_go_up"),
                ticks = 1,
                startSeq = "seq.human_reachforladder",
                arriveMessages = listOf("You climb up the rope."),
            )
            style(
                "dbrow.map_transport_style_crawl_pandemonium_cave",
                locs = listOf("loc.pandemonium_cave_exit", "loc.tlati_dragon_nest_cave_entry"),
                ticks = 2,
                startSeq = "seq.human_longcrawl_priority",
                resetSeq = true,
                startSound = "synth.climbing_loop",
                soundLoops = 3,
                soundDelay = 4,
                fadeInTick = 1,
            )
            style(
                "dbrow.map_transport_style_ahoy_gangplank_shipwreck_on",
                locs =
                    listOf(
                        "loc.ahoy_gangplank_shipwreck_on",
                        "loc.ahoy_gangplank_shipwreck_off",
                    ),
                arriveMessages = listOf("You cross the gangplank."),
                messageType = FILTERED,
            )
            style(
                "dbrow.map_transport_style_board_adventurous",
                locs = listOf("loc.fever_gangplank_harmless", "loc.fever_gangplank"),
                arriveMessages = listOf("You board the Adventurous."),
            )
            style(
                "dbrow.map_transport_style_crawl_goblin_cave",
                locs = listOf("loc.xmas20_goblin_cave_entrance", "loc.xmas20_goblin_cave_exit"),
                ticks = 2,
                startSeq = "seq.human_longcrawl",
                startSound = "synth.climbing_loop",
                soundLoops = 3,
                soundDelay = 4,
                fadeInTick = 1,
            )
            style(
                "dbrow.map_transport_style_karuulm_elevator",
                locs = listOf("loc.brimstone_elevator_central_tile"),
                ticks = 2,
                startSeq = "seq.human_boxlever",
                startSound = "synth.lever",
                laterSound = "synth.squeaky_valve",
                laterSoundDelay = 50,
                fadeInTick = 2,
                startDelay = 1,
            )
            style(
                "dbrow.map_transport_style_wint_door",
                locs = listOf("loc.wint_door"),
                ticks = 2,
                fadeInTick = 0,
                onArrival = true,
            )
            style(
                "dbrow.map_transport_style_volcano_entrance",
                locs = listOf("loc.volcano_entrance"),
                arriveMessages = listOf("You climb down through the pot hole."),
                messageType = FILTERED,
                onArrival = true,
            )
            style(
                "dbrow.map_transport_style_wildy_hub_grotto_exit",
                locs = listOf("loc.wildy_hub_grotto_exit"),
                ticks = 1,
                startMessages = listOf("You make your way up the steps..."),
                messageType = BOX,
                fadeInTick = 2,
                fadeOutCycles = 15,
            )
            style(
                "dbrow.map_transport_style_cof_gibbet_lift_down",
                locs = listOf("loc.cof_gibbet_lift_down"),
                ticks = 1,
                startSound = "synth.squeaky_valve",
                soundDelay = 11,
                startMessages =
                    listOf(
                        "You step inside the gibbet. The chain creaks as you descend " +
                            "further into the Chasm.",
                    ),
                messageType = BOX,
                fadeInTick = 1,
                fadeOutCycles = 15,
                fadeInCycles = 15,
            )
            style(
                "dbrow.map_transport_style_wildy_hub_stairs_cave",
                locs = listOf("loc.wildy_hub_stairs_cave"),
                ticks = 1,
                startMessages = listOf("You make your way down the steps..."),
                messageType = BOX,
                fadeInTick = 1,
                fadeOutCycles = 15,
            )
            style(
                "dbrow.map_transport_style_sword_haunted_well",
                locs = listOf("loc.sword_haunted_well"),
                arriveMessages = listOf("You climb down the well."),
            )
            style(
                "dbrow.map_transport_style_troll_stronghold_entrance",
                locs = listOf("loc.troll_stronghold_entrance"),
                arriveMessages = listOf("You open the secret door."),
                onArrival = true,
            )
            style(
                "dbrow.map_transport_style_dwarf_cavewall_tunnel",
                locs = listOf("loc.dwarf_cavewall_tunnel"),
                arriveMessages = listOf("You're just about able to squeeze through."),
                messageType = FILTERED,
            )
            style(
                "dbrow.map_transport_style_piscquest_manhole_open",
                locs = listOf("loc.piscquest_manhole_open"),
                ticks = 1,
                startSeq = "seq.human_pickupfloor",
                startMessages = listOf("You climb down through the manhole."),
                messageType = FILTERED,
            )
            style(
                "dbrow.map_transport_style_manholeopen",
                locs = listOf("loc.manholeopen"),
                arriveMessages = listOf("You climb down through the manhole."),
                messageType = FILTERED,
                onArrival = true,
            )
            style(
                "dbrow.map_transport_style_brewery_trapdoor",
                locs = listOf("loc.phasmatys_brewery_trapdoor_open"),
                arriveMessages = listOf("You climb down through the trapdoor..."),
                messageType = FILTERED,
                onArrival = true,
            )
            style(
                "dbrow.map_transport_style_myreque_hideout_trapdoor",
                locs = listOf("loc.myq4_hideout_trapdoor_open"),
                ticks = 2,
                startSeq = "seq.human_pickupfloor",
                laterSound = "synth.down_stone_stairs",
                laterSoundDelay = 45,
                startMessages = listOf("You climb down through the trapdoor."),
                messageType = FILTERED,
                onArrival = true,
            )
            style(
                "dbrow.map_transport_style_plague_manhole",
                locs = listOf("loc.plaguemanholeopen"),
                ticks = 3,
                startSeq = "seq.human_pickupfloor",
                startMessages = listOf("You climb down through the manhole."),
                messageType = BOX,
                fadeInTick = 1,
                onArrival = true,
            )
            style(
                "dbrow.map_transport_style_plague_mud_pile",
                locs = listOf("loc.plaguemudpile"),
                ticks = 1,
                startSeq = "seq.human_reachforladder",
                arriveMessages = listOf("You climb up the mud pile."),
                messageType = FILTERED,
            )
            style(
                "dbrow.map_transport_style_eyeglo_brimstails_cave_entrance",
                locs = listOf("loc.eyeglo_brimstails_cave_entrance"),
                arriveMessages = listOf("You duck down as you enter this small door."),
            )
            style(
                "dbrow.map_transport_style_mm_bamboo_ladder",
                locs = listOf("loc.mm_bamboo_ladder"),
                arriveMessages = listOf("You climb up the ladder."),
            )
            style(
                "dbrow.map_transport_style_piscquest_manhole_ladder",
                locs = listOf("loc.piscquest_manhole_ladder"),
                ticks = 1,
                startSeq = "seq.human_reachforladder",
                startMessages = listOf("You climb up the ladder."),
                messageType = FILTERED,
            )
            style(
                "dbrow.map_transport_style_climbing_rope2",
                locs = listOf("loc.climbing_rope2"),
                ticks = 1,
                startSeq = "seq.human_reachforladder",
                arriveMessages =
                    listOf(
                        "You climb up the hanging rope and appear on the volcano rim.",
                    ),
                messageType = FILTERED,
            )
            style(
                "dbrow.map_transport_style_cave_goblin_city_doorr",
                locs = listOf("loc.cave_goblin_city_doorr"),
                arriveMessages = listOf("You enter Dorgesh-Kaan."),
                messageType = FILTERED,
            )
            style(
                "dbrow.map_transport_style_eyeglo_dungeon_exit_left",
                locs = listOf("loc.eyeglo_dungeon_exit_left"),
                arriveMessages = listOf("You crouch your way through a cramped tunnel."),
            )
            style(
                "dbrow.map_transport_style_instant",
                locs = listOf("loc.hosdun_entrance_ladder"),
            )
            style(
                "dbrow.map_transport_style_upass_caveentrance2",
                locs = listOf("loc.upass_caveentrance2"),
                ticks = 2,
                startSeq = "seq.human_longcrawl",
                resetSeq = true,
                startSound = "synth.climbing_loop",
                soundLoops = 4,
                soundDelay = 4,
                startMessages = listOf("You cautiously enter the Underground Pass..."),
                messageType = BOX,
                fadeInTick = 2,
            )
            style(
                "dbrow.map_transport_style_cavewalltunnel_upass_up",
                locs = listOf("loc.cavewalltunnel_upass_up"),
                ticks = 2,
                startMessages = listOf("You climb up through the tunnel."),
                messageType = BOX,
                fadeInTick = 1,
            )
            style(
                "dbrow.map_transport_style_underground_rootwall_door_green",
                locs = listOf("loc.underground_rootwall_door_green"),
                ticks = 1,
                startMessages = listOf("You prepare to exit the Druid's grotto."),
                arriveMessages = listOf("You crawl back out of the grotto."),
            )
            style(
                "dbrow.map_transport_style_cave_well",
                locs = listOf("loc.cave_well"),
                ticks = 1,
                startSeq = "seq.human_reachforladder",
                startMessages = listOf("You climb into the well..."),
                arriveMessages =
                    listOf(
                        "...you feel the grip of icy hands slowly dragging you further " +
                            "into the caverns.",
                    ),
            )
            style(
                "dbrow.map_transport_style_upass_unicorn_doorl",
                locs = listOf("loc.upass_unicorn_doorl"),
                ticks = 2,
                startSeq = "seq.human_longcrawl",
                resetSeq = true,
                startSound = "synth.climbing_loop",
                soundLoops = 3,
                soundDelay = 4,
                startMessages = listOf("You pass through the tunnel."),
                messageType = BOX,
                fadeInTick = 1,
            )
            style(
                "dbrow.map_transport_style_porcine_cave_exit_rope",
                locs = listOf("loc.porcine_cave_exit_rope"),
                ticks = 2,
                startSeq = "seq.human_reachforladder",
                startMessages = listOf("You climb up the rope."),
                messageType = FILTERED,
                fadeInTick = 0,
            )
            style(
                "dbrow.map_transport_style_digwinch1",
                locs = listOf("loc.digwinch1"),
                ticks = 3,
                startSeq = "seq.human_pickuptable",
                startMessages =
                    listOf(
                        "You try to climb down the rope.",
                        "You lower yourself into the shaft.",
                    ),
                arriveMessages = listOf("You find yourself in a cavern..."),
            )
            style(
                "dbrow.map_transport_style_karuulm_wall_stairs",
                locs = listOf("loc.karuulm_wall_stairs"),
                arriveMessages = listOf("You climb the stairs..."),
                messageType = FILTERED,
            )
            style(
                "dbrow.map_transport_style_rehnisonstairs",
                locs = listOf("loc.rehnisonstairs"),
                arriveMessages = listOf("You walk up the stairs."),
                onArrival = true,
            )
            style(
                "dbrow.map_transport_style_rehnisonstairstop",
                locs = listOf("loc.rehnisonstairstop"),
                arriveMessages = listOf("You walk down the stairs."),
                onArrival = true,
            )
            style(
                "dbrow.map_transport_style_plaguehousestairsdown",
                locs = listOf("loc.plaguehousestairsdown"),
                arriveMessages = listOf("You walk down the stairs..."),
                onArrival = true,
            )
            style(
                "dbrow.map_transport_style_plaguehousestairsup",
                locs = listOf("loc.plaguehousestairsup"),
                arriveMessages = listOf("You walk up the stairs..."),
                onArrival = true,
            )
            style(
                "dbrow.map_transport_style_digwinch2",
                locs = listOf("loc.digwinch2"),
                ticks = 3,
                startSeq = "seq.human_pickuptable",
                startMessages =
                    listOf(
                        "You try to climb down the rope...",
                        "You lower yourself into the shaft...",
                    ),
                arriveMessages = listOf("You find yourself in a cavern."),
            )
            style(
                "dbrow.map_transport_style_pest_ship_sarim_off",
                locs = listOf("loc.pest_ship_sarim_off"),
                ticks = 2,
                startMessages = listOf("You disembark the ship."),
                messageType = FILTERED,
                onArrival = true,
            )
            style(
                "dbrow.map_transport_style_brimstone_dungeon_exit",
                locs = listOf("loc.brimstone_dungeon_exit"),
                ticks = 2,
                startSeq = "seq.human_longcrawl",
                startSound = "synth.climbing_loop",
                soundLoops = 2,
                soundDelay = 4,
                laterSound = "synth.squeaky_valve",
                laterSoundDelay = 50,
                fadeInTick = 3,
            )
            style(
                "dbrow.map_transport_style_dragon_slayer_qip_ruin_entrance",
                locs = listOf("loc.dragon_slayer_qip_ruin_entrance"),
                ticks = 3,
                fadeInTick = 2,
            )
            style(
                "dbrow.map_transport_style_cof_gibbet_lift_up",
                locs = listOf("loc.cof_gibbet_lift_up"),
                ticks = 1,
                startSound = "synth.squeaky_valve",
                soundDelay = 11,
                startMessages =
                    listOf(
                        "You step inside the gibbet. The chain creaks as you ascend " +
                            "towards the surface.",
                    ),
                messageType = BOX,
                fadeInTick = 1,
                fadeOutCycles = 15,
                fadeInCycles = 15,
            )
            style(
                "dbrow.map_transport_style_golem_demon_portal",
                locs = listOf("loc.golem_demon_portal"),
                arriveMessages = listOf("You step into the portal."),
                messageType = FILTERED,
            )
            style(
                "dbrow.map_transport_style_dorgesh_bonedoor_entrance",
                locs = listOf("loc.dorgesh_bonedoor_entrance"),
                arriveMessages = listOf("You leave Dorgesh-Kaan."),
                messageType = FILTERED,
            )
            style(
                "dbrow.map_transport_style_deal_laddertop",
                locs = listOf("loc.deal_laddertop"),
                ticks = 1,
                startSeq = "seq.human_reachforladder",
                arriveMessages = listOf("You climb down the ladder."),
            )
            style(
                "dbrow.map_transport_style_soulbane_rope_up",
                locs = listOf("loc.soulbane_rope_up"),
                arriveMessages = listOf("You've returned to the entrance."),
            )
            style(
                "dbrow.map_transport_style_tobancave",
                locs = listOf("loc.tobancave"),
                arriveMessages = listOf("You enter the cave."),
            )
            style(
                "dbrow.map_transport_style_fever_gangplank_exit_harmless",
                locs = listOf("loc.fever_gangplank_exit_harmless"),
                arriveMessages = listOf("You cross the plank onto the dock."),
            )
            style(
                "dbrow.map_transport_style_deal_stairs_top",
                locs = listOf("loc.deal_stairs_top"),
                arriveMessages = listOf("You climb down the stairs."),
            )
            style(
                "dbrow.map_transport_style_thormacportal",
                locs = listOf("loc.thormacportal"),
                arriveMessages =
                    listOf(
                        "You enter the magic portal...",
                        "You teleport to the Sorcerer's Tower.",
                    ),
                messageType = FILTERED,
            )
            style(
                "dbrow.map_transport_style_grim_manhole",
                locs = listOf("loc.grim_manhole"),
                arriveMessages = listOf("You climb down the manhole into the sewers below."),
                onArrival = true,
            )
            style(
                "dbrow.map_transport_style_hosidiusquest_cave_entrance",
                locs = listOf("loc.hosidiusquest_cave_entrance"),
                ticks = 1,
                startSeq = "seq.human_pickupfloor",
                startMessages = listOf("You climb down into the cave."),
            )
            style(
                "dbrow.map_transport_style_hosidiusquest_rope_top",
                locs = listOf("loc.hosidiusquest_rope_top"),
                ticks = 1,
                startSeq = "seq.human_pickupfloor",
                startMessages = listOf("You climb down the rope."),
            )
            style(
                "dbrow.map_transport_style_karuulm_wall_stairs_top",
                locs = listOf("loc.karuulm_wall_stairs_top"),
                arriveMessages = listOf("You climb down the stairs..."),
                messageType = FILTERED,
            )
            style(
                "dbrow.map_transport_style_troll_stronghold_exit",
                locs = listOf("loc.troll_stronghold_exit"),
                arriveMessages = listOf("You open the door."),
            )
            style(
                "dbrow.map_transport_style_pest_ship_sarim_on",
                locs = listOf("loc.pest_ship_sarim_on"),
                ticks = 2,
                startMessages = listOf("You board the ship."),
                messageType = FILTERED,
                onArrival = true,
            )
            style(
                "dbrow.map_transport_style_wild_cave_exit_low",
                locs = listOf("loc.wild_cave_exit_low"),
                arriveMessages = listOf("You climb the stairs and exit the cave."),
                messageType = FILTERED,
            )
            style(
                "dbrow.map_transport_style_myarm_ladder",
                locs = listOf("loc.myarm_ladder"),
                ticks = 1,
                startSeq = "seq.human_reachforladder",
                arriveMessages =
                    listOf(
                        "You clamber onto the windswept roof of the Troll Stronghold.",
                    ),
                messageType = FILTERED,
            )
            style(
                "dbrow.map_transport_style_myarm_exit",
                locs = listOf("loc.myarm_exit"),
                ticks = 1,
                startSeq = "seq.human_pickupfloor",
                arriveMessages = listOf("You clamber back inside the Troll Stronghold."),
            )
            style(
                "dbrow.map_transport_style_hellhound_cave_entrance_a_01",
                locs = listOf("loc.hellhound_cave_entrance_a_01"),
                ticks = 2,
                startSeq = "seq.human_longcrawl",
                startMessages = listOf("You squeeze carefully through the narrow passage."),
                messageType = FILTERED,
                fadeInTick = 1,
            )
            style(
                "dbrow.map_transport_style_wild_slayer_cave_south_entrance",
                locs = listOf("loc.wild_slayer_cave_south_entrance"),
                arriveMessages = listOf("You enter the cave."),
                messageType = FILTERED,
            )
            style(
                "dbrow.map_transport_style_on_arrival",
                locs =
                    listOf(
                        "loc.roguesden_trapdoor_entrance",
                        "loc.ship_from_entrana_off",
                        "loc.ship_to_entrana_off",
                        "loc.ship_to_entrana_on",
                        "loc.ardougneshipplank_off",
                        "loc.ds2_corsair_cove_shipplank",
                        "loc.hauntedmine_dark_stairs_top",
                        "loc.spiralstairs_wooden",
                        "loc.spiralstairstop_wooden",
                        "loc.tunnelstairstop",
                        "loc.tunnelstairs2",
                        "loc.yanillestairsdown",
                        "loc.grim_witch_house_spookystairs",
                        "loc.grim_witch_house_spookystairstop",
                        "loc.frisd_izso_mine_entrance",
                        "loc.frisd_izso_spiral_stairs",
                        "loc.slayer_dungeon_entrance",
                        "loc.tog_cave_up",
                        "loc.trollromance_caveentrance",
                        "loc.trollromance_snow_cavewall_crevis",
                        "loc.troll_stronghold_top_exit_right",
                        "loc.wildymirrorladder1",
                        "loc.wildymirrorladder2",
                        "loc.wildymirrorladdertop2",
                    ),
                onArrival = true,
            )
            style(
                "dbrow.map_transport_style_climb_down_on_arrival",
                locs = listOf("loc.cof_over_falloff2_rope"),
                ticks = 1,
                startSeq = "seq.human_pickupfloor",
                onArrival = true,
            )
            style(
                "dbrow.map_transport_style_climb_up_late",
                locs =
                    listOf(
                        "loc.area_sanguine_ghetto_ladder_up",
                        "loc.myq3_ladder_up",
                        "loc.myq3_ladder_up_2",
                    ),
                ticks = 1,
                startSeq = "seq.human_reachforladder",
                startDelay = 1,
            )
            style(
                "dbrow.map_transport_style_climb_down_late",
                locs =
                    listOf(
                        "loc.area_sanguine_ghetto_ladder_down",
                        "loc.myq3_ladder_down",
                        "loc.myq3_ladder_down_2",
                    ),
                ticks = 1,
                startSeq = "seq.human_pickupfloor",
                startDelay = 1,
            )
            style(
                "dbrow.map_transport_style_slow_climb_on_arrival",
                locs =
                    listOf(
                        "loc.grim_witch_ladder_up",
                        "loc.grim_witch_ladder_down",
                    ),
                ticks = 2,
                startSeq = "seq.human_reachforladder",
                onArrival = true,
            )
            style(
                "dbrow.map_transport_style_crawl_on_arrival",
                locs = listOf("loc.desert_trasure_back_door_skew"),
                ticks = 1,
                startSeq = "seq.human_crawling",
                onArrival = true,
            )
            style(
                "dbrow.map_transport_style_colosseum_entrance",
                locs = listOf("loc.colosseum_entrance_outside"),
                ticks = 2,
                fadeInTick = 2,
                startDelay = 1,
            )
            style(
                "dbrow.map_transport_style_dwarf_cannon_cave",
                locs = listOf("loc.mcannoncave"),
                ticks = 1,
                startSeq = "seq.human_longcrawl",
                resetSeq = true,
                startSound = "synth.climbing_loop",
                soundLoops = 2,
                soundDelay = 4,
                startDelay = 2,
            )
            style(
                "dbrow.map_transport_style_ham_hideout_ladder",
                locs = listOf("loc.osf_ham_ladder"),
                arriveMessages = listOf("You climb up the ladder."),
                messageType = FILTERED,
                onArrival = true,
            )
            style(
                "dbrow.map_transport_style_myreque_hideout_exit",
                locs = listOf("loc.myq4_hideout_exit"),
                ticks = 2,
                startSeq = "seq.human_reachforladder",
                laterSound = "synth.up_stone_stairs",
                laterSoundDelay = 45,
                startMessages = listOf("You climb up the ladder."),
                messageType = FILTERED,
                onArrival = true,
            )
            style(
                "dbrow.map_transport_style_sanguinesti_tunnel_doors",
                locs =
                    listOf(
                        "loc.freedomfighterentrancel",
                        "loc.freedomfighterentrancer",
                        "loc.freedomfighterundergroundentrancel",
                        "loc.freedomfighterundergroundentrancer",
                    ),
                ticks = 3,
                startSeq = "seq.human_pickuptable",
                startSound = "synth.locked",
                laterSound = "synth.iron_door_open",
                laterSoundDelay = 30,
            )
            style(
                "dbrow.map_transport_style_yanille_rubble_up",
                locs = listOf("loc.climbingcaverocks1"),
                ticks = 1,
                startSeq = "seq.human_reachforladder",
                arriveMessages = listOf("You climb up the pile of rubble..."),
                messageType = FILTERED,
                onArrival = true,
            )
            style(
                "dbrow.map_transport_style_yanille_rubble_down",
                locs = listOf("loc.climbingcaverocks2"),
                arriveMessages = listOf("You climb down the pile of rubble..."),
                messageType = FILTERED,
                onArrival = true,
            )
            style(
                "dbrow.map_transport_style_asgarnian_ice_cave_exit",
                locs = listOf("loc.wyvern_snow_cave_exit"),
                arriveMessages = listOf("You leave the icy cavern."),
                messageType = FILTERED,
                onArrival = true,
            )
            style(
                "dbrow.map_transport_style_castle_drakan_stairs",
                locs = listOf("loc.castle_drakan_stairs_down_invisible_1x3"),
                ticks = 1,
                resetSeq = true,
                startSound = "synth.stone_stairs_quick",
                soundDelay = 15,
                fadeInTick = 1,
                fadeOutCycles = 15,
                fadeInCycles = 15,
            )
        }
}

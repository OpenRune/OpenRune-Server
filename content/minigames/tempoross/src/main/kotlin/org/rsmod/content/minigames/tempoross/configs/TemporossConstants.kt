package org.rsmod.content.minigames.tempoross.configs

import org.rsmod.api.instances.InstanceArea
import org.rsmod.api.instances.RegionLocal
import org.rsmod.api.repo.region.RegionTemplate
import org.rsmod.game.map.Direction
import org.rsmod.map.CoordGrid

object TemporossConstants {
    const val INSTANCE_KEY: String = "tempoross"

    const val MAX_PLAYERS: Int = 40

    const val REQUIRED_FISHING_LEVEL: Int = 35

    const val LOBBY_DURATION_TICKS: Int = 50
    const val LOBBY_MAX_X: Int = 3164
    const val RECENT_WIN_TICKS: Int = 100

    const val DEPART_FADE_TICKS: Int = 7

    val PIER_COORD: CoordGrid = CoordGrid(3137, 2840, 0)
    val DECK_COORD: CoordGrid = CoordGrid(3134, 2840, 0)
    val RETURN_COORD: CoordGrid = CoordGrid(3153, 2839, 0)

    fun isInLobbyArea(coords: CoordGrid): Boolean =
        coords.level == 0 && coords.x in 3128..LOBBY_MAX_X && coords.z in 2822..2856

    const val LADDER: String = "loc.tempoross_lobby_ladder"

    const val LOBBY_HUD: String = "interface.tempoross_lobby_hud"
    const val LOBBY_HUD_PLAYERS: String = "component.tempoross_lobby_hud:players_waiting"
    const val LOBBY_HUD_NEXT: String = "component.tempoross_lobby_hud:next_encounter"
    const val LOBBY_HUD_TARGET: String = "component.toplevel_osrs_stretch:overlay_hud"

    const val HUD: String = "interface.tempoross_hud"
    const val HUD_TARGET: String = "component.toplevel_osrs_stretch:overlay_atmosphere"

    const val HUD_UPDATE_SCRIPT: String = "clientscript.[clientscript,tempoross_hud_update]"

    private const val ARENA_MAP_X: Int = 47
    private const val ARENA_MAP_Z: Int = 44

    val ARENA_ENTER: CoordGrid = CoordGrid(3036, 2850, 0)

    fun arenaArea(): InstanceArea {
        val template =
            RegionTemplate.create {
                copyAllLevels(ARENA_MAP_X shl 3, ARENA_MAP_Z shl 3) {
                    zoneWidth = 8
                    zoneLength = 8
                }
            }
        return InstanceArea.template(
            template = template,
            enterCoord =
                RegionLocal(
                    level = ARENA_ENTER.level,
                    regionZoneX = ARENA_ENTER.mx,
                    regionZoneZ = ARENA_ENTER.mz,
                    localX = ARENA_ENTER.lx,
                    localZ = ARENA_ENTER.lz,
                ),
            exitCoord = RETURN_COORD,
        )
    }

    const val INTRO_TICKS: Int = 60

    const val STORM_MAX: Int = 350
    const val STORM_PER_TICK: Int = 1
    const val ENRAGE_STORM_PER_TICK: Int = 20

    const val ENERGY_REGEN_DIVISOR: Int = 77
    const val VULNERABLE_START_DELAY: Int = 12

    const val CANNON_INTERVAL_TICKS: Int = 2
    const val PROJECTILE_TICKS: Int = 4
    const val PROJECTILE_END_CYCLES: Int = 100
    const val PROJECTILE_START_HEIGHT: Int = 57
    const val PROJECTILE_END_HEIGHT: Int = 90
    const val PROJECTILE_IMPACT_HEIGHT: Int = 24
    const val HOST_CHATTER_MIN_TICKS: Int = 18
    const val HOST_CHATTER_MAX_TICKS: Int = 42

    const val MAX_CYCLES: Int = 3

    const val WIN_RETURN_TICKS: Int = 31
    const val LOSS_RETURN_TICKS: Int = 10
    const val ENRAGE_RETREAT_TICKS: Int = 11
    const val ENRAGE_HOST_LINE_TICKS: Int = 3
    const val ENRAGE_TRANSFORM_TICKS: Int = 5
    const val ENRAGE_POINTS_RESET_TICKS: Int = 5
    const val ENRAGE_RETREAT_MIDI: Int = 147
    const val ENCOUNTER_MIDI: Int = 688
    const val SAIL_MIDI: Int = 147
    const val WIN_MIDI: Int = 35
    const val LOBBY_MIDI: Int = 58
    const val WIN_JINGLE: String = "jingle.tempoross_win_jingle"
    const val LOSE_JINGLE: String = "jingle.tempoross_lose_jingle"
    const val SAIL_JINGLE: String = "jingle.sailing_journey_short"
    const val SAIL_WAVE_SOUND: String = "synth.ocean_wave3"
    const val SEA_BELL_SOUND: String = "synth.sea_bell_1"
    const val DUDI_BOARDING_LINE: String = "To the boats! We'll set sail soon!"
    const val DUDI_DEPART_LINE: String = "Let's get underway!"
    const val DUDI_CANCEL_LINE: String = "Belay that! We'll try again later."
    val PUDI_LOBBY_LINES: List<String> =
        listOf(
            "Join the Spirit Anglers!",
            "Plenty of room for more adventurers!",
            "Come and help us fight Tempoross!",
            "It'll be worth your while...",
        )
    const val ENRAGE_RETREAT_MESSAGE: String =
        "The force of Tempoross' storm forces the Spirit Anglers to sail back to safety..."
    const val LOSS_CANNONS_MESSAGE: String = "The cannons aren't needed anymore."
    const val WIN_RETURN_MESSAGE: String =
        "Victorious, you sail back to the Ruins of Unkah to prepare for the next encounter..."
    const val HOST_SUBMERGE_LINE: String =
        "Tempoross has submerged, fish from the whirlpools!"
    const val HOST_VICTORY_LINE: String = "Tempoross has retreated to the depths!"
    const val HOST_ENRAGE_LINE: String = "Tempoross has gathered too much energy!"
    const val HOST_RETREAT_LINE: String = "The storm has grown too strong, we must retreat!"
    const val HOST_WAVE_LINE: String = "Tempoross is drawing in water, prepare yourselves!"
    const val HOST_LIGHTNING_LINE: String =
        "Storm clouds are rolling in, get your buckets ready!"
    const val HOST_TORRENT_LINE: String =
        "Tempoross has disabled a cannon! Switch to another!"
    const val HOST_DAMAGED_MAST_LINE: String = "The mast has been damaged!"
    val HOST_AMBIENT_LINES: List<String> =
        listOf(
            "More fish!",
            "Load those cannons!",
            "Keep an eye on the waves!",
        )
    const val ENRAGE_RETURN_LINE: String =
        "Argh, we let that storm grow too fierce... As soon as it's safe we'll " +
            "'ead straight back out!"

    const val HUD_CADENCE_TICKS: Int = 2
    const val HUD_INTRO_ENERGY: Int = 130
    const val HUD_INTRO_ESSENCE: Int = 100
    const val HUD_INTRO_ENERGY_MAX: Int = 240
    const val HUD_INTRO_ESSENCE_MAX: Int = 100

    const val FISH_INTERVAL_TICKS: Int = 4
    const val FISHING_SPOT_MOVE_TICKS: Int = 64
    const val FISHING_SPOT_MOVE_STAGGER: Int = 8
    const val SPECIAL_FISHING_SPOT_FIRST_DELAY: Int = 74
    const val SPECIAL_FISHING_SPOT_INTERVAL: Int = 75
    const val SPECIAL_FISHING_SPOT_LIFETIME: Int = 44
    const val FISH_SWIM_SOUND: String = "synth.fish_swim"
    const val COOK_INTERVAL_TICKS: Int = 3
    const val LOAD_INTERVAL_TICKS: Int = 2
    const val POOL_INTERVAL_TICKS: Int = 4
    const val REPAIR_INTERVAL_TICKS: Int = 3

    const val ATTACK_FIRST_INTERVAL_MIN_TICKS: Int = 52
    const val ATTACK_FIRST_INTERVAL_MAX_TICKS: Int = 58
    const val ATTACK_INTERVAL_MIN_TICKS: Int = 43
    const val ATTACK_INTERVAL_MAX_TICKS: Int = 55
    const val TORRENT_WARNING_TICKS: Int = 6
    const val TORRENT_DISABLE_TICKS: Int = 24
    const val TORRENT_STUN_TICKS: Int = 8
    const val TORRENT_CANNONEER_STARS_DELAY: Int = 1
    const val WAVE_WARNING_TICKS: Int = 13
    const val WAVE_VISUAL_DELAY_TICKS: Int = 2
    const val WAVE_HOST_DELAY_TICKS: Int = 3
    const val WAVE_PUSH_TILES: Int = 5
    const val TETHER_RELEASE_TICKS: Int = 3
    const val ANCHOR_BREAK_MIN_PERCENT: Int = 15
    const val ANCHOR_BREAK_MAX_PERCENT: Int = 25

    const val LIGHTNING_WARNING_TICKS: Int = 16
    const val LIGHTNING_STRIKE_OFFSET: Int = 15
    const val LIGHTNING_MIN_STRIKES: Int = 4
    const val LIGHTNING_MAX_STRIKES: Int = 8
    const val LIGHTNING_WANDER_RANGE: Int = 4
    const val FIRE_SPREAD_TICKS: Int = 12
    const val MAX_FIRE_SPREADS: Int = 10
    const val MAX_FIRE_TILES: Int = 84
    const val FIRE_DAMAGE_INTERVAL_TICKS: Int = 2
    const val FIRE_STRIKE_SPOTANIM: String = "spotanim.tempoross_fire_spawn"
    const val FIRE_SPREAD_SPOTANIM: String = "spotanim.tempoross_fire_spread"
    const val LIGHTNING_GROW_SEQ: String = "seq.tempoross_lightning_cloud_growing"
    const val LIGHTNING_CHARGE_SEQ: String = "seq.tempoross_lightning_cloud_charging_idle"
    const val LIGHTNING_ATTACK_SEQ: String = "seq.tempoross_lightning_cloud_attack"
    const val LIGHTNING_SHRINK_SEQ: String = "seq.tempoross_lightning_cloud_shrinking"
    const val THROW_WATER_ANIM: String = "seq.skip_throw_bucketofwater"
    const val TORRENT_CAST_ANIM: String = "seq.fsb_torrent_cast"
    const val TORRENT_CAST_SPOTANIM: String = "spotanim.tempoross_torrent_cast"
    const val TORRENT_PROJECTILE: String = "spotanim.tempoross_torrent_projectile"
    const val STUN_ANIM: String = "seq.human_stunned"
    const val STUN_SPOTANIM: String = "spotanim.stunned_thieving"
    const val BOSS_DIVE_ANIM: String = "seq.fsb_tidal_wave"
    const val BOSS_RESURFACE_ANIM: String = "seq.fsb_spawn"
    const val BOSS_SUBMERGE_ANIM: String = "seq.fsb_ready_to_whirl"
    const val BOSS_REEMERGE_ANIM: String = "seq.fsb_whirl_to_ready"
    const val BOSS_LIGHTNING_CAST_ANIM: String = "seq.fsb_lightening_cast"
    const val BOSS_DEATH_ANIM: String = "seq.fsb_death"
    const val BOSS_ENRAGE_ANIM: String = "seq.fsb_enraged_transition"
    const val BOSS_ENRAGED_SPAWN_ANIM: String = "seq.fsb_enraged_spawn"
    const val LOAD_ANIM: String = "seq.human_cooking"
    const val LOAD_SOUND: String = "synth.fishboss_load_fish"
    const val CANNON_FIRE_SOUND: String = "synth.fishboss_fire_fish"
    const val CANNON_HIT_SOUND: String = "synth.fishboss_boss_hit"
    const val CANNON_BOSS_HIT_SOUND: String = "synth.fishboss_boss_hit_2"
    const val KNOCKDOWN_ANIM: String = "seq.human_knockdown_loop"
    const val TORRENT_APPEAR_SOUND: String = "synth.fishboss_torrent_appear"
    const val WATER_SPLASH_MAP_ANIM: String = "spotanim.tempoross_watersplash"
    const val HEADBAR_ENERGY: String = "headbar.shield_100"
    const val HEADBAR_ESSENCE: String = "headbar.health_100"

    const val WAVE_ADVANCE_SCRIPT: String = "clientscript.[clientscript,script4068]"
    const val WAVE_RECEDE_SCRIPT: String = "clientscript.[clientscript,script4069]"
    const val WAVE_ADVANCE_CLIENT_CYCLES: Int = 300
    const val WAVE_RECEDE_CLIENT_CYCLES: Int = 60

    const val TETHER_ANIM: String = "seq.tempoross_tether_loop"
    const val TETHER_SPOTANIM: String = "spotanim.tempoross_tether_loop"
    const val UNTETHER_SPOTANIM: String = "spotanim.tempoross_untether"
    const val WATERSPLASH_SPOTANIM: String = "spotanim.tempoross_watersplash"
    const val REPAIR_ANIM: String = "seq.pisc_repair_hammer"
    const val REPAIR_IMCANDO_ANIM: String = "seq.pisc_repair_imcando_hammer"

    const val POINTS_CATCH: Int = 5
    const val POINTS_COOK: Int = 10
    const val POINTS_DEPOSIT_RAW: Int = 20
    const val POINTS_DEPOSIT_COOKED: Int = 65
    const val POINTS_SCATTER: Int = 55
    const val POINTS_SURVIVE_WAVE: Int = 10
    const val POINTS_REPAIR: Int = 40
    const val MAX_POINTS: Int = 32_000

    const val PERMIT_BASE_POINTS: Int = 2_000
    const val PERMIT_STEP_POINTS: Int = 700
    const val MAX_PERMITS: Int = 8_000

    const val ENERGY_DAMAGE_RAW: Int = 100
    const val ENERGY_DAMAGE_COOKED: Int = 150
    const val ENERGY_DAMAGE_CRYSTAL: Int = 100
    const val ESSENCE_DAMAGE_MIN: Int = 80
    const val ESSENCE_DAMAGE_MAX: Int = 120
    const val CRYSTAL_DEPOSIT_XP_MULTIPLIER: Double = 1.2

    const val VARBIT_POINTS: String = "varbit.tempoross_current_points"
    const val VARBIT_PERMITS: String = "varbit.tempoross_rewardpermits"
    const val VARBIT_TETHERED: String = "varbit.tempoross_tethered"
    const val VARP_KILLS: String = "varp.total_tempoross_kills"

    const val VARP_BEST_POINTS: String = "varp.tempoross_best_points"
    const val VARP_BEST_TICKS: String = "varp.tempoross_best_ticks"
    const val VARP_REWARD_SEARCHES: String = "varp.tempoross_reward_searches"
    const val VARP_OUTFIT_UNLOCKS: String = "varp.tempoross_outfit_unlocks"
    const val VARP_INTRO: String = "varp.tempoross_intro"
    const val VARP_CA_TASKS: String = "varp.tempoross_ca_tasks"

    const val VARBIT_SPIRIT_ANGLER_HAT: String = "varbit.tempoross_spirit_angler_hat"
    const val VARBIT_SPIRIT_ANGLER_TOP: String = "varbit.tempoross_spirit_angler_top"
    const val VARBIT_SPIRIT_ANGLER_LEGS: String = "varbit.tempoross_spirit_angler_legs"
    const val VARBIT_SPIRIT_ANGLER_BOOTS: String = "varbit.tempoross_spirit_angler_boots"

    const val VARBIT_PET_INSURANCE: String = "varbit.pet_insurance_tempoross"

    const val REWARD_POOL: String = "loc.tempoross_rewardpool"
    const val REWARD_POOL_ANIM: String = "seq.human_smallnet"
    const val REWARD_SEARCH_TICKS: Int = 3
    const val REWARD_BIG_SEARCH: Int = 5
    const val REWARD_XP: Double = 10.0
    const val REWARD_CASKET_SOUND: String = "synth.chest_open"
    const val UNIQUE_REWARD_SOUND: String = "synth.found_gem"

    const val LOBBY_HOST: String = "npc.tempoross_lobby_host"
    const val LOBBY_ANNOUNCER: String = "npc.tempoross_lobby_announcer"
    const val LOBBY_SAILOR: String = "npc.tempoross_lobby_character"
    const val SPIRIT_ANGLER_NPC: String = "npc.tempoross_lobby_pool_watcher"
    const val GITA: String = "npc.tempoross_lobby_outfit_vendor"
    const val TAIMAN: String = "npc.tempoross_taiman"
    const val TIMALLUS: String = "npc.tempoross_timallus"
    const val KOANEE: String = "npc.tempoross_koanee"
    const val LAURETTA: String = "npc.tempoross_lauretta"
    const val ISHMAEL: String = "npc.tempoross_ishmael"
    const val RETIRED_SAILOR: String = "npc.tempoross_hut_character"
    const val FERRY_TO_LOBBY: String = "npc.tempoross_ferry_to_lobby_npc"
    const val FERRY_FROM_LOBBY: String = "npc.tempoross_ferry_from_lobby_npc"
    const val SHANTAY_GUARD: String = "npc.tempoross_pass_guard"
    const val STATS_BOARD: String = "loc.tempoross_lobby_stats_board"
    const val BOOK_TABLE: String = "loc.tempoross_lobby_booktable"
    const val EGG_CRATE: String = "loc.tempoross_lobby_egg_crate"
    const val STATS_INTERFACE: String = "interface.tempoross_stats"
    const val SHOP: String = "dbrow.tempoross_shop_data"
    const val ISHMAEL_SHOP: String = "inv.tempoross_ishmael"
    const val SHANTAY_SHOP: String = "inv.shantayshop"
    const val SHANTAY_PASS: String = "obj.shantay_pass"
    const val SHANTAY_GATE: String = "loc.tempoross_lobby_pass"
    const val MINING_STONE_PICK: String = "loc.tempoross_lobby_mining_stone_pick"
    const val MINING_STONE: String = "loc.tempoross_lobby_mining_stone"
    const val BRONZE_PICKAXE: String = "obj.bronze_pickaxe"
    const val COINS: String = "obj.coins"

    val SPIRIT_ANGLER_AMBIENT: List<String> =
        listOf(
            "npc.tempoross_lobby_spirit_angler_man_1",
            "npc.tempoross_lobby_spirit_angler_man_2",
            "npc.tempoross_lobby_spirit_angler_woman_1",
            "npc.tempoross_lobby_spirit_angler_woman_2",
        )

    val FERRY_TO_RUINS: CoordGrid = CoordGrid(3148, 2843, 0)
    val FERRY_TO_AL_KHARID: CoordGrid = CoordGrid(3272, 3143, 0)

    const val SMALL_NET: String = "obj.net"
    const val BIG_NET: String = "obj.big_net"
    const val SPIRIT_FLAKES: String = "obj.spirit_flakes"
    const val SPIRIT_FLAKES_EXTRA_CHANCE: Int = 50
    val RADA_BLESSINGS: List<String> =
        listOf(
            "obj.zeah_blessing_easy",
            "obj.zeah_blessing_medium",
            "obj.zeah_blessing_hard",
            "obj.zeah_blessing_elite",
        )
    const val REWARD_CASKET: String = "obj.tempoross_reward_casket"
    const val FISH_BARREL: String = "obj.fish_barrel_closed"
    val OPEN_FISH_BARRELS: List<String> =
        listOf(
            "obj.fish_barrel_open",
            "obj.fish_sack_barrel_open",
        )
    const val FISH_BARREL_CAPACITY: Int = 28
    const val TACKLE_BOX: String = "obj.tackle_box"
    const val TOME_OF_WATER: String = "obj.tome_of_water_uncharged"
    const val BIG_HARPOONFISH: String = "obj.poh_trophydrop_harpoonfish"
    const val SOAKED_PAGE: String = "obj.soaked_page"
    const val SHIPS_LOG: String = "obj.tempoross_book_ships_log"
    const val RESEARCH_NOTES: String = "obj.tempoross_book_research_notes"
    const val DAMP_EGG: String = "obj.tempoross_damp_egg"
    const val EGG: String = "obj.egg"
    const val RAW_SALMON: String = "obj.raw_salmon"
    const val SALMON: String = "obj.salmon"

    val REWARD_POOL_LOCS: List<String> =
        listOf(REWARD_POOL) +
            (0..8).map { "loc.tempoross_rewardpool_$it" }

    val FISH_BARREL_VARIANTS: List<String> =
        listOf(
            "obj.fish_barrel_closed",
            "obj.fish_barrel_open",
            "obj.fish_sack_barrel_closed",
            "obj.fish_sack_barrel_open",
        )

    data class OutfitPart(
        val part: String,
        val trawler: String,
        val spirit: String,
        val unlock: String,
    )

    val OUTFIT_PARTS: List<OutfitPart> =
        listOf(
            OutfitPart(
                "hat",
                "obj.trawler_reward_hat",
                "obj.spirit_angler_hat",
                VARBIT_SPIRIT_ANGLER_HAT,
            ),
            OutfitPart(
                "top",
                "obj.trawler_reward_top",
                "obj.spirit_angler_top",
                VARBIT_SPIRIT_ANGLER_TOP,
            ),
            OutfitPart(
                "legs",
                "obj.trawler_reward_legs",
                "obj.spirit_angler_legs",
                VARBIT_SPIRIT_ANGLER_LEGS,
            ),
            OutfitPart(
                "boots",
                "obj.trawler_reward_boots",
                "obj.spirit_angler_boots",
                VARBIT_SPIRIT_ANGLER_BOOTS,
            ),
        )

    const val RAW_HARPOONFISH: String = "obj.tempoross_raw_harpoonfish"
    const val COOKED_HARPOONFISH: String = "obj.tempoross_harpoonfish"
    const val CRYSTAL_HARPOONFISH: String = "obj.tempoross_crystallised_harpoonfish"

    const val HARPOON: String = "obj.harpoon"
    const val BARB_TAIL_HARPOON: String = "obj.hunting_barbed_harpoon"
    const val DRAGON_HARPOON: String = "obj.dragon_harpoon"
    const val INFERNAL_HARPOON: String = "obj.infernal_harpoon"
    const val CRYSTAL_HARPOON: String = "obj.crystal_harpoon"
    const val CRYSTAL_HARPOON_CHARGED: String = "obj.crystal_harpoon_fishing"
    const val CRYSTAL_HARPOON_INACTIVE: String = "obj.crystal_harpoon_inactive"

    const val BUCKET: String = "obj.bucket_empty"
    const val WATER_BUCKET: String = "obj.bucket_water"
    const val ROPE: String = "obj.rope"
    const val HAMMER: String = "obj.hammer"
    const val IMCANDO_HAMMER: String = "obj.imcando_hammer"
    const val IMCANDO_HAMMER_OFFHAND: String = "obj.imcando_hammer_offhand"
    const val POH_HOUSE_VARBIT: String = "varbit.poh_house_location"

    val SPIRIT_ANGLER: List<String> =
        listOf(
            "obj.spirit_angler_hat",
            "obj.spirit_angler_top",
            "obj.spirit_angler_legs",
            "obj.spirit_angler_boots",
        )

    const val HARPOON_ANIM: String = "seq.human_harpoon"
    const val BAREHAND_ANIM: String = "seq.brut_player_hand_fishing_start"
    const val COOK_ANIM: String = "seq.human_cooking"

    const val SHRINE: String = "loc.tempoross_shrine_fire"

    const val CRATE_HARPOON: String = "loc.tempoross_crate_harpoon"
    const val CRATE_BUCKET: String = "loc.tempoross_crate_bucket"
    const val CRATE_ROPE: String = "loc.tempoross_crate_rope"
    const val CRATE_HAMMER: String = "loc.tempoross_crate_hammer"

    val PUMPS: List<String> =
        listOf("loc.tempoross_water_pump", "loc.tempoross_water_pump_dock")

    val CANNON_SOURCES: List<CoordGrid> =
        listOf(
            CoordGrid(3040, 2851, 0),
            CoordGrid(3040, 2847, 0),
            CoordGrid(3054, 2851, 0),
            CoordGrid(3054, 2847, 0),
        )

    val CANNON_LOC_COORDS: List<CoordGrid> =
        listOf(
            CoordGrid(3038, 2851, 0),
            CoordGrid(3038, 2846, 0),
            CoordGrid(3054, 2851, 0),
            CoordGrid(3054, 2846, 0),
        )

    val TORRENT_SOURCE: CoordGrid = CoordGrid(3047, 2849, 0)

    val DEBRIS_LOCS: List<String> =
        listOf(
            "loc.tempoross_debris_1",
            "loc.tempoross_debris_2",
            "loc.tempoross_debris_3",
            "loc.tempoross_debris_4",
        )

    val DEBRIS_SITES: List<CoordGrid> =
        listOf(
            CoordGrid(3031, 2859, 0),
            CoordGrid(3060, 2861, 0),
            CoordGrid(3030, 2864, 0),
            CoordGrid(3055, 2832, 0),
        )

    val CANNON_LOCS: List<String> =
        listOf(
            "loc.tempoross_cannon_1",
            "loc.tempoross_cannon_2",
            "loc.tempoross_cannon_3",
            "loc.tempoross_cannon_4",
        )

    val CANNON_DISABLED_LOCS: List<String> =
        listOf(
            "loc.tempoross_cannon_1_disabled",
            "loc.tempoross_cannon_2_disabled",
            "loc.tempoross_cannon_3_disabled",
            "loc.tempoross_cannon_4_disabled",
        )

    val CRATE_EMPTY_LOCS: List<String> =
        listOf(
            "loc.tempoross_crate_ammunition_empty_1",
            "loc.tempoross_crate_ammunition_empty_2",
            "loc.tempoross_crate_ammunition_empty_3",
            "loc.tempoross_crate_ammunition_empty_4",
        )

    val CRATE_HALF_LOCS: List<String> =
        listOf(
            "loc.tempoross_crate_ammunition_50_1",
            "loc.tempoross_crate_ammunition_50_2",
            "loc.tempoross_crate_ammunition_50_3",
            "loc.tempoross_crate_ammunition_50_4",
        )

    val CRATE_FULL_LOCS: List<String> =
        listOf(
            "loc.tempoross_crate_ammunition_100_1",
            "loc.tempoross_crate_ammunition_100_2",
            "loc.tempoross_crate_ammunition_100_3",
            "loc.tempoross_crate_ammunition_100_4",
        )

    const val BOSS_UNENGAGED: String = "npc.tempoross_boss_unengaged"
    const val BOSS_WHIRLPOOL: String = "npc.tempoross_boss_whirlpool"
    const val BOSS_READY: String = "npc.tempoross_boss_ready"
    const val BOSS_ENRAGED: String = "npc.tempoross_boss_enraged"

    const val SPIRIT_POOL_INACTIVE: String = "npc.tempoross_p2_fishingspot_inactive"
    const val SPIRIT_POOL_ACTIVE: String = "npc.tempoross_p2_fishingspot"

    const val SPECIAL_FISHING_SPOT: String = "npc.tempoross_harpoonfish_fishingspot_special"

    const val HARPOONFISH_PROJECTILE_RAW: String =
        "spotanim.tempoross_harpoonfish_projectile_raw"
    const val HARPOONFISH_PROJECTILE: String = "spotanim.tempoross_harpoonfish_projectile"
    const val HARPOONFISH_PROJECTILE_CRYSTAL: String =
        "spotanim.tempoross_harpoonfish_projectile_crystallised"
    const val HARPOONFISH_PROJECTILE_IMPACT: String =
        "spotanim.tempoross_harpoonfish_projectile_impact"

    fun startingEnergy(players: Int): Int = scaledMeter(players, solo = 2683, mass = 1800)

    fun startingEssence(players: Int): Int = scaledMeter(players, solo = 2492, mass = 1700)

    private fun scaledMeter(players: Int, solo: Int, mass: Int): Int {
        val count = players.coerceIn(1, MAX_PLAYERS)
        val perPlayer = solo - (solo - mass) * (count - 1) / (MAX_PLAYERS - 1)
        return count * perPlayer
    }

    fun xpBase(base: Int): Double {
        val level = base.coerceIn(35, 99)
        return if (level < 70) {
            Math.floor(450.0 + 550.0 * (level - 35) / 64.0)
        } else {
            Math.floor(890.0 + 110.0 * (level - 70) / 29.0)
        }
    }

    fun catchXp(base: Int): Double = xpBase(base) / 100.0

    fun depositXp(base: Int): Double = xpBase(base) / 10.0

    fun poolXp(base: Int): Double = xpBase(base) * 11.0 / 100.0

    fun energyRegenPerTick(energyMax: Int): Int =
        maxOf(1, (energyMax + ENERGY_REGEN_DIVISOR - 1) / ENERGY_REGEN_DIVISOR)

    fun anchorBreakChance(storm: Int): Int {
        val spread = ANCHOR_BREAK_MAX_PERCENT - ANCHOR_BREAK_MIN_PERCENT
        return ANCHOR_BREAK_MIN_PERCENT + storm.coerceIn(0, STORM_MAX) * spread / STORM_MAX
    }

    fun guaranteedPermits(points: Int): Int {
        if (points < PERMIT_BASE_POINTS) return 0
        return 1 + (points - PERMIT_BASE_POINTS) / PERMIT_STEP_POINTS
    }

    fun permitsFor(points: Int, randomChance: Int): Int {
        if (points < PERMIT_BASE_POINTS) return 0
        val over = points - PERMIT_BASE_POINTS
        val guaranteed = 1 + over / PERMIT_STEP_POINTS
        val remainder = over % PERMIT_STEP_POINTS
        val bonus = if (randomChance < remainder) 1 else 0
        return (guaranteed + bonus).coerceAtMost(MAX_PERMITS)
    }

    data class ArenaSpawn(
        val npc: String,
        val source: CoordGrid,
        val facing: Direction = Direction.South,
    )

    val BOSS: ArenaSpawn = ArenaSpawn(BOSS_WHIRLPOOL, CoordGrid(3043, 2845, 0))

    val FISHING_SPOTS: List<ArenaSpawn> =
        listOf(
            ArenaSpawn("npc.tempoross_harpoonfish_fishingspot_north", CoordGrid(3037, 2868, 0)),
            ArenaSpawn("npc.tempoross_harpoonfish_fishingspot_north", CoordGrid(3051, 2866, 0)),
            ArenaSpawn("npc.tempoross_harpoonfish_fishingspot_south", CoordGrid(3036, 2835, 0)),
            ArenaSpawn("npc.tempoross_harpoonfish_fishingspot_south", CoordGrid(3048, 2829, 0)),
        )

    val NORTH_FISHING_TILES: List<CoordGrid> =
        listOf(
            CoordGrid(3037, 2868, 0),
            CoordGrid(3038, 2868, 0),
            CoordGrid(3048, 2873, 0),
            CoordGrid(3051, 2866, 0),
            CoordGrid(3051, 2867, 0),
        )

    val SOUTH_FISHING_TILES: List<CoordGrid> =
        listOf(
            CoordGrid(3036, 2835, 0),
            CoordGrid(3037, 2835, 0),
            CoordGrid(3046, 2826, 0),
            CoordGrid(3046, 2827, 0),
            CoordGrid(3048, 2829, 0),
        )

    val SPECIAL_FISHING_TILES: List<CoordGrid> = NORTH_FISHING_TILES + SOUTH_FISHING_TILES

    val FISHING_SPOT_TILES: List<List<CoordGrid>> =
        listOf(
            NORTH_FISHING_TILES,
            NORTH_FISHING_TILES,
            SOUTH_FISHING_TILES,
            SOUTH_FISHING_TILES,
        )

    val SPIRIT_POOLS: List<CoordGrid> =
        listOf(CoordGrid(3046, 2843, 0), CoordGrid(3046, 2853, 0))

    val AMMO_CRATES: List<ArenaSpawn> =
        listOf(
            ArenaSpawn("npc.tempoross_npc_crate_ammunition_1", CoordGrid(3038, 2850, 0)),
            ArenaSpawn("npc.tempoross_npc_crate_ammunition_2", CoordGrid(3038, 2848, 0)),
            ArenaSpawn("npc.tempoross_npc_crate_ammunition_3", CoordGrid(3056, 2850, 0)),
            ArenaSpawn("npc.tempoross_npc_crate_ammunition_4", CoordGrid(3056, 2848, 0)),
        )

    val CANNONEERS: List<ArenaSpawn> =
        listOf(
            ArenaSpawn("npc.tempoross_instance_cannoner_1", CoordGrid(3039, 2850, 0), Direction.West),
            ArenaSpawn("npc.tempoross_instance_cannoner_2", CoordGrid(3039, 2848, 0), Direction.West),
            ArenaSpawn("npc.tempoross_instance_cannoner_3", CoordGrid(3055, 2850, 0), Direction.East),
            ArenaSpawn("npc.tempoross_instance_cannoner_4", CoordGrid(3055, 2848, 0), Direction.East),
        )

    val HOSTS: List<ArenaSpawn> =
        listOf(
            ArenaSpawn("npc.tempoross_instance_host_w", CoordGrid(3036, 2852, 0), Direction.East),
            ArenaSpawn("npc.tempoross_instance_host_n", CoordGrid(3043, 2869, 0), Direction.South),
            ArenaSpawn("npc.tempoross_instance_host_e", CoordGrid(3058, 2846, 0), Direction.West),
            ArenaSpawn("npc.tempoross_instance_host_s", CoordGrid(3041, 2834, 0), Direction.North),
        )

    val HOST_VICTORY: List<String> =
        listOf(
            "npc.tempoross_instance_host_w_victory",
            "npc.tempoross_instance_host_n_victory",
            "npc.tempoross_instance_host_e_victory",
            "npc.tempoross_instance_host_s_victory",
        )

    data class Anchor(
        val source: CoordGrid,
        val normal: String,
        val broken: String,
        val tetherValue: Int,
        val mast: Boolean,
    )

    val ANCHORS: List<Anchor> =
        listOf(
            Anchor(
                CoordGrid(3044, 2867, 0),
                "loc.tempoross_totem_north",
                "loc.tempoross_totem_north_broken",
                1,
                false,
            ),
            Anchor(
                CoordGrid(3036, 2849, 0),
                "loc.tempoross_mast_bottom_west",
                "loc.tempoross_mast_bottom_west_broken",
                2,
                true,
            ),
            Anchor(
                CoordGrid(3058, 2849, 0),
                "loc.tempoross_mast_bottom_east",
                "loc.tempoross_mast_bottom_east_broken",
                3,
                true,
            ),
            Anchor(
                CoordGrid(3043, 2833, 0),
                "loc.tempoross_totem_south",
                "loc.tempoross_totem_south_broken",
                4,
                false,
            ),
        )

    val ANCHOR_OPS: List<String> =
        ANCHORS.flatMap { listOf(it.normal, it.broken) } +
            listOf(
                "loc.tempoross_mast_bottom_tethered",
                "loc.tempoross_mast_bottom_untethered",
                "loc.tempoross_totem_tethered",
                "loc.tempoross_totem_untethered",
            )

    const val FIRE_NPC: String = "npc.tempoross_fire_hitbox"
    const val FIRE_LOC: String = "loc.tempoross_fire_visuals"
    const val LIGHTNING_CLOUD: String = "npc.tempoross_lightning_cloud"
    const val LIGHTNING_STRIKE: String = "npc.tempoross_lightning_strike"
    const val LIGHTNING_SHADOW: String = "loc.tempoross_lightning_shadow"
    const val LIGHTNING_SHADOW_SHORT: String = "loc.tempoross_lightning_shadow_short"

    data class FireSite(val source: CoordGrid, val region: Int)

    enum class Attack {
        Wave,
        Lightning,
        Torrent,
    }

    fun attackForStep(step: Int): Attack =
        when (step % 4) {
            0, 2 -> Attack.Wave
            1 -> Attack.Lightning
            else -> Attack.Torrent
        }

    val FIRE_SITES: List<FireSite> =
        listOf(
            FireSite(CoordGrid(3046, 2860, 0), 0),
            FireSite(CoordGrid(3046, 2861, 0), 0),
            FireSite(CoordGrid(3044, 2862, 0), 0),
            FireSite(CoordGrid(3046, 2862, 0), 0),
            FireSite(CoordGrid(3044, 2863, 0), 0),
            FireSite(CoordGrid(3043, 2864, 0), 0),
            FireSite(CoordGrid(3044, 2864, 0), 0),
            FireSite(CoordGrid(3045, 2864, 0), 0),
            FireSite(CoordGrid(3047, 2864, 0), 0),
            FireSite(CoordGrid(3048, 2864, 0), 0),
            FireSite(CoordGrid(3042, 2865, 0), 0),
            FireSite(CoordGrid(3044, 2865, 0), 0),
            FireSite(CoordGrid(3045, 2865, 0), 0),
            FireSite(CoordGrid(3046, 2865, 0), 0),
            FireSite(CoordGrid(3042, 2866, 0), 0),
            FireSite(CoordGrid(3045, 2866, 0), 0),
            FireSite(CoordGrid(3049, 2866, 0), 0),
            FireSite(CoordGrid(3042, 2867, 0), 0),
            FireSite(CoordGrid(3045, 2867, 0), 0),
            FireSite(CoordGrid(3046, 2867, 0), 0),
            FireSite(CoordGrid(3047, 2867, 0), 0),
            FireSite(CoordGrid(3048, 2867, 0), 0),
            FireSite(CoordGrid(3049, 2867, 0), 0),
            FireSite(CoordGrid(3040, 2868, 0), 0),
            FireSite(CoordGrid(3044, 2868, 0), 0),
            FireSite(CoordGrid(3046, 2868, 0), 0),
            FireSite(CoordGrid(3037, 2869, 0), 0),
            FireSite(CoordGrid(3038, 2869, 0), 0),
            FireSite(CoordGrid(3039, 2869, 0), 0),
            FireSite(CoordGrid(3045, 2869, 0), 0),
            FireSite(CoordGrid(3046, 2869, 0), 0),
            FireSite(CoordGrid(3048, 2869, 0), 0),
            FireSite(CoordGrid(3036, 2870, 0), 0),
            FireSite(CoordGrid(3040, 2870, 0), 0),
            FireSite(CoordGrid(3041, 2870, 0), 0),
            FireSite(CoordGrid(3043, 2870, 0), 0),
            FireSite(CoordGrid(3044, 2870, 0), 0),
            FireSite(CoordGrid(3046, 2870, 0), 0),
            FireSite(CoordGrid(3032, 2871, 0), 0),
            FireSite(CoordGrid(3034, 2871, 0), 0),
            FireSite(CoordGrid(3039, 2871, 0), 0),
            FireSite(CoordGrid(3041, 2872, 0), 0),
            FireSite(CoordGrid(3043, 2872, 0), 0),
            FireSite(CoordGrid(3031, 2873, 0), 0),
            FireSite(CoordGrid(3046, 2873, 0), 0),
            FireSite(CoordGrid(3044, 2874, 0), 0),
            FireSite(CoordGrid(3029, 2875, 0), 0),
            FireSite(CoordGrid(3037, 2844, 0), 1),
            FireSite(CoordGrid(3035, 2845, 0), 1),
            FireSite(CoordGrid(3034, 2847, 0), 1),
            FireSite(CoordGrid(3036, 2847, 0), 1),
            FireSite(CoordGrid(3034, 2849, 0), 1),
            FireSite(CoordGrid(3035, 2850, 0), 1),
            FireSite(CoordGrid(3036, 2850, 0), 1),
            FireSite(CoordGrid(3033, 2852, 0), 1),
            FireSite(CoordGrid(3035, 2853, 0), 1),
            FireSite(CoordGrid(3037, 2854, 0), 1),
            FireSite(CoordGrid(3056, 2843, 0), 2),
            FireSite(CoordGrid(3057, 2844, 0), 2),
            FireSite(CoordGrid(3058, 2844, 0), 2),
            FireSite(CoordGrid(3060, 2844, 0), 2),
            FireSite(CoordGrid(3059, 2846, 0), 2),
            FireSite(CoordGrid(3057, 2847, 0), 2),
            FireSite(CoordGrid(3058, 2847, 0), 2),
            FireSite(CoordGrid(3059, 2848, 0), 2),
            FireSite(CoordGrid(3059, 2849, 0), 2),
            FireSite(CoordGrid(3059, 2850, 0), 2),
            FireSite(CoordGrid(3057, 2851, 0), 2),
            FireSite(CoordGrid(3058, 2851, 0), 2),
            FireSite(CoordGrid(3056, 2853, 0), 2),
            FireSite(CoordGrid(3058, 2853, 0), 2),
            FireSite(CoordGrid(3035, 2824, 0), 3),
            FireSite(CoordGrid(3041, 2824, 0), 3),
            FireSite(CoordGrid(3038, 2825, 0), 3),
            FireSite(CoordGrid(3043, 2825, 0), 3),
            FireSite(CoordGrid(3037, 2828, 0), 3),
            FireSite(CoordGrid(3044, 2828, 0), 3),
            FireSite(CoordGrid(3042, 2830, 0), 3),
            FireSite(CoordGrid(3047, 2830, 0), 3),
            FireSite(CoordGrid(3035, 2831, 0), 3),
            FireSite(CoordGrid(3038, 2831, 0), 3),
            FireSite(CoordGrid(3041, 2831, 0), 3),
            FireSite(CoordGrid(3042, 2831, 0), 3),
            FireSite(CoordGrid(3043, 2831, 0), 3),
            FireSite(CoordGrid(3044, 2831, 0), 3),
            FireSite(CoordGrid(3029, 2832, 0), 3),
            FireSite(CoordGrid(3032, 2832, 0), 3),
            FireSite(CoordGrid(3033, 2832, 0), 3),
            FireSite(CoordGrid(3041, 2832, 0), 3),
            FireSite(CoordGrid(3046, 2832, 0), 3),
            FireSite(CoordGrid(3047, 2832, 0), 3),
            FireSite(CoordGrid(3049, 2832, 0), 3),
            FireSite(CoordGrid(3027, 2833, 0), 3),
            FireSite(CoordGrid(3034, 2833, 0), 3),
            FireSite(CoordGrid(3036, 2833, 0), 3),
            FireSite(CoordGrid(3037, 2833, 0), 3),
            FireSite(CoordGrid(3038, 2833, 0), 3),
            FireSite(CoordGrid(3044, 2833, 0), 3),
            FireSite(CoordGrid(3045, 2833, 0), 3),
            FireSite(CoordGrid(3029, 2834, 0), 3),
            FireSite(CoordGrid(3042, 2834, 0), 3),
            FireSite(CoordGrid(3043, 2834, 0), 3),
            FireSite(CoordGrid(3047, 2834, 0), 3),
            FireSite(CoordGrid(3024, 2835, 0), 3),
            FireSite(CoordGrid(3040, 2835, 0), 3),
            FireSite(CoordGrid(3049, 2835, 0), 3),
            FireSite(CoordGrid(3026, 2836, 0), 3),
            FireSite(CoordGrid(3042, 2836, 0), 3),
            FireSite(CoordGrid(3046, 2836, 0), 3),
            FireSite(CoordGrid(3047, 2836, 0), 3),
            FireSite(CoordGrid(3023, 2838, 0), 3),
            FireSite(CoordGrid(3047, 2838, 0), 3),
        )

    // First-observed subset of the cove's map npcs; the full audit is a later milestone.
    val AMBIENT: List<ArenaSpawn> =
        listOf(
            ArenaSpawn("npc.tempoross_island_crab", CoordGrid(3011, 2861, 0), Direction.North),
            ArenaSpawn("npc.tempoross_island_crab", CoordGrid(3015, 2854, 0), Direction.North),
            ArenaSpawn("npc.tempoross_island_crab", CoordGrid(3016, 2858, 0), Direction.East),
            ArenaSpawn("npc.tempoross_island_crab", CoordGrid(3024, 2852, 0), Direction.South),
            ArenaSpawn("npc.tempoross_island_crab", CoordGrid(3038, 2875, 0), Direction.South),
            ArenaSpawn("npc.tempoross_island_crab", CoordGrid(3042, 2837, 0), Direction.North),
            ArenaSpawn("npc.tempoross_island_crab", CoordGrid(3043, 2871, 0), Direction.South),
            ArenaSpawn("npc.tempoross_island_crab", CoordGrid(3047, 2830, 0), Direction.South),
            ArenaSpawn("npc.tempoross_island_crab", CoordGrid(3048, 2865, 0), Direction.South),
            ArenaSpawn("npc.seabird1", CoordGrid(3012, 2840, 0), Direction.North),
            ArenaSpawn("npc.seabird1", CoordGrid(3012, 2852, 0), Direction.North),
            ArenaSpawn("npc.seabird1", CoordGrid(3012, 2874, 0), Direction.South),
            ArenaSpawn("npc.seabird1", CoordGrid(3015, 2818, 0), Direction.North),
            ArenaSpawn("npc.seabird1", CoordGrid(3051, 2824, 0), Direction.North),
            ArenaSpawn("npc.seabird1", CoordGrid(3053, 2872, 0), Direction.East),
            ArenaSpawn("npc.seabird1", CoordGrid(3054, 2867, 0), Direction.East),
            ArenaSpawn("npc.seabird1", CoordGrid(3054, 2870, 0), Direction.South),
            ArenaSpawn("npc.seabird1", CoordGrid(3055, 2825, 0), Direction.North),
            ArenaSpawn("npc.seabird1", CoordGrid(3062, 2842, 0), Direction.North),
            ArenaSpawn("npc.seabird1", CoordGrid(3069, 2862, 0), Direction.East),
        )
}

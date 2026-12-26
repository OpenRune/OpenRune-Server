package org.rsmod.content.skills.sailing

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.player.protect.ProtectedAccess

/**
 * The lost schematics: each one read teaches a boat part or facility, and until it's read the
 * shipyard won't build what it covers. Their objs, the varbits that remember them and the rows
 */
public object LostSchematics {
    public class Schematic(
        /** The schematic itself, as `obj.lost_schematic_*`. */
        public val obj: String,
        /** Set to 1 once it's read, as `varbit.lost_schematic_*`. */
        public val varbit: String,
        /** What it teaches, as the read message names it. */
        public val teaches: String,
        /** The `dbrow.*` parts and facilities it unlocks. */
        public val rows: List<String>,
        /** The treasure map that leads to its lockbox, and what reading the map says. */
        public val map: String?,
        public val directions: String?,
        /** The lockbox the map's key opens, for the schematics found in one. */
        public val box: Lockbox? = null,
    )

    /**
     * A schematic's lockbox: [closed] (and [open] while it's being opened), the varbit set once its
     * key has been used, the key and where it's dug up (level 0).
     */
    public class Lockbox(
        public val closed: String,
        public val open: String,
        public val unlocked: String,
        public val key: String,
        public val digX: Int,
        public val digZ: Int,
    )

    public val all: List<Schematic> =
        listOf(
            Schematic(
                "obj.lost_schematic_salvaging_station",
                "varbit.lost_schematic_salvaging_station",
                "salvaging stations",
                listOf(
                    "dbrow.sailing_boat_facility_salvaging_station_2x5a",
                    "dbrow.sailing_boat_facility_salvaging_station_2x5b",
                    "dbrow.sailing_boat_facility_salvaging_station_3x8",
                ),
                "obj.lost_schematic_map_chinchompa",
                "On the Pandemonium, you'll dig on dry land, but make sure to move as far east as you can.",
                Lockbox(
                    "loc.lost_schematic_box_chinchompa_closed",
                    "loc.lost_schematic_box_chinchompa_open",
                    "varbit.lost_schematic_chinchompa_unlocked",
                    "obj.lost_schematic_key_chinchompa",
                    3050,
                    2995,
                ),
            ),
            Schematic(
                "obj.lost_schematic_gale_catcher",
                "varbit.lost_schematic_gale_catcher",
                "gale catchers",
                listOf("dbrow.sailing_boat_facility_gale_catcher"),
                "obj.lost_schematic_map_anglers",
                "On the Onyx Crest, dig where lots of gold is close, but your gems are closer.",
                Lockbox(
                    "loc.lost_schematic_box_anglers_closed",
                    "loc.lost_schematic_box_anglers_open",
                    "varbit.lost_schematic_anglers_unlocked",
                    "obj.lost_schematic_key_anglers",
                    2979,
                    2255,
                ),
            ),
            Schematic(
                "obj.lost_schematic_eternal_brazier",
                "varbit.lost_schematic_eternal_brazier",
                "eternal braziers",
                listOf(
                    "dbrow.sailing_boat_facility_1x3_eternal_brazier",
                    "dbrow.sailing_boat_facility_2x5_eternal_brazier",
                    "dbrow.sailing_boat_facility_3x8_eternal_brazier",
                ),
                "obj.lost_schematic_map_buccaneers",
                "On the Tear of the Soul, dig directly between the longest straight line 'tween two pieces of green.",
                Lockbox(
                    "loc.lost_schematic_box_buccaneers_closed",
                    "loc.lost_schematic_box_buccaneers_open",
                    "varbit.lost_schematic_buccaneers_unlocked",
                    "obj.lost_schematic_key_buccaneers",
                    2318,
                    2779,
                ),
            ),
            Schematic(
                "obj.lost_schematic_dragon_salvaging_hook",
                "varbit.lost_schematic_dragon_salvaging_hook",
                "dragon salvaging hooks",
                listOf(
                    "dbrow.sailing_boat_facility_salvaging_hook_dragon",
                    "dbrow.sailing_boat_facility_salvaging_hook_dragon_raft",
                    "dbrow.sailing_boat_facility_salvaging_hook_dragon_large",
                    "dbrow.sailing_boat_facility_salvaging_hook_dragon_large_b",
                ),
                "obj.lost_schematic_map_lledrith",
                "On Ynysdail, dig where you dock, then figure out a safer place to bury the key.",
                Lockbox(
                    "loc.lost_schematic_box_lledrith_closed",
                    "loc.lost_schematic_box_lledrith_open",
                    "varbit.lost_schematic_lledrith_unlocked",
                    "obj.lost_schematic_key_lledrith",
                    2223,
                    3467,
                ),
            ),
            Schematic(
                "obj.lost_schematic_rosewood_cargohold",
                "varbit.lost_schematic_rosewood_cargo_hold",
                "rosewood cargo holds",
                listOf(
                    "dbrow.sailing_boat_facility_cargo_hold_rosewood_raft",
                    "dbrow.sailing_boat_facility_cargo_hold_rosewood_2x5",
                    "dbrow.sailing_boat_facility_cargo_hold_rosewood_large",
                ),
                "obj.lost_schematic_map_crownjewel",
                "On Minotaurs' Rest, starting just outside the beastmasters door, move one pace south for each " +
                    "capybara and one pace west for each crab.",
                Lockbox(
                    "loc.lost_schematic_box_crownjewel_closed",
                    "loc.lost_schematic_box_crownjewel_open",
                    "varbit.lost_schematic_crownjewel_unlocked",
                    "obj.lost_schematic_key_crownjewel",
                    1961,
                    3102,
                ),
            ),
            Schematic(
                "obj.lost_schematic_dragon_cannon",
                "varbit.lost_schematic_dragon_cannon",
                "dragon cannons",
                listOf("dbrow.sailing_boat_facility_dragon_cannon"),
                "obj.lost_schematic_map_deepfin",
                "On Buccaneers' Haven, find a cell yet unclaimed, then dig where you'd rest your head if you stayed.",
                Lockbox(
                    "loc.lost_schematic_box_deepfin_closed",
                    "loc.lost_schematic_box_deepfin_open",
                    "varbit.lost_schematic_deepfin_unlocked",
                    "obj.lost_schematic_key_deepfin",
                    2054,
                    10092,
                ),
            ),
            Schematic(
                "obj.lost_schematic_rosewood_hull",
                "varbit.lost_schematic_rosewood_hull",
                "rosewood hulls",
                listOf(
                    "dbrow.sailing_boat_rosewood_hull_2x5",
                    "dbrow.sailing_boat_rosewood_hull_large",
                    "dbrow.sailing_boat_rosewood_raft_base",
                ),
                "obj.lost_schematic_map_shimmering",
                "On the Isle of Bones, dig on the beach, but not on a rock, and not next to nor in line with any " +
                    "bones that they've dropped.",
                Lockbox(
                    "loc.lost_schematic_box_shimmering_closed",
                    "loc.lost_schematic_box_shimmering_open",
                    "varbit.lost_schematic_shimmering_unlocked",
                    "obj.lost_schematic_key_shimmering",
                    2530,
                    2529,
                ),
            ),
            Schematic(
                "obj.lost_schematic_rosewood_sail",
                "varbit.lost_schematic_rosewood_sail",
                "rosewood & cotton sails",
                listOf(
                    "dbrow.sailing_boat_rosewood_mast_raft",
                    "dbrow.sailing_boat_rosewood_mast_2x5",
                    "dbrow.sailing_boat_rosewood_mast_large",
                ),
                "obj.lost_schematic_map_brittle",
                "On Charred Island, trace the seaweed up north, then walk six paces west and six paces north.",
                Lockbox(
                    "loc.lost_schematic_box_brittle_closed",
                    "loc.lost_schematic_box_brittle_open",
                    "varbit.lost_schematic_brittle_unlocked",
                    "obj.lost_schematic_key_brittle",
                    2646,
                    2419,
                ),
            ),
            Schematic(
                "obj.lost_schematic_dragon_tiller",
                "varbit.lost_schematic_dragon_tiller",
                "dragon helms",
                listOf(
                    "dbrow.sailing_boat_dragon_steering_raft",
                    "dbrow.sailing_boat_dragon_steering_2x5",
                    "dbrow.sailing_boat_dragon_steering_large",
                ),
                "obj.lost_schematic_map_sunbleak",
                "On Laguna Aurorae, step out your front door to face the sunrise, then take another step for each " +
                    "of your neighbours.",
                Lockbox(
                    "loc.lost_schematic_box_sunbleak_closed",
                    "loc.lost_schematic_box_sunbleak_open",
                    "varbit.lost_schematic_sunbleak_unlocked",
                    "obj.lost_schematic_key_sunbleak",
                    1161,
                    2779,
                ),
            ),
            Schematic(
                "obj.lost_schematic_dragon_keel",
                "varbit.lost_schematic_dragon_keel",
                "dragon keels",
                listOf("dbrow.sailing_boat_dragon_keel_2x5", "dbrow.sailing_boat_dragon_keel_large"),
                "obj.lost_schematic_map_grimstone",
                "On Drumstick Isle, complete the square.",
                Lockbox(
                    "loc.lost_schematic_box_grimstone_closed",
                    "loc.lost_schematic_box_grimstone_open",
                    "varbit.lost_schematic_grimstone_unlocked",
                    "obj.lost_schematic_key_grimstone",
                    2151,
                    3557,
                ),
            ),
            Schematic(
                "obj.lost_schematic_ballistic_attractor",
                "varbit.lost_schematic_ballistic_attractor",
                "ballistic attractors",
                listOf("dbrow.sailing_boat_facility_ballistic_attractor"),
                null,
                null,
            ),
            Schematic(
                "obj.lost_schematic_bosuns_workbench",
                "varbit.lost_schematic_bosuns_workbench",
                "bosun's workbenches",
                listOf("dbrow.sailing_boat_facility_bosuns_workbench"),
                null,
                null,
            ),
        )

    private val byRow: Map<Int, Schematic> by lazy {
        all.flatMap { schematic -> schematic.rows.map { it.asRSCM(RSCMType.DBROW) to schematic } }.toMap()
    }

    /** The schematic a part or facility row needs read before it's built, where it needs one. */
    public fun forRow(row: Int): Schematic? = byRow[row]

    /** Read already, or carried, worn or banked: nothing more comes from its lockbox. */
    public fun unavailable(access: ProtectedAccess, schematic: Schematic): Boolean =
        access.player.vars[schematic.varbit] > 0 || owns(access, schematic.obj)

    public fun owns(access: ProtectedAccess, obj: String): Boolean = obj in access.inv || obj in access.worn || obj in access.bank

    public const val NO_ROOM: String = "You don't have enough inventory space."

    public const val NOT_READ: String = "You need to find and read the relevant schematic before you can build that."
}

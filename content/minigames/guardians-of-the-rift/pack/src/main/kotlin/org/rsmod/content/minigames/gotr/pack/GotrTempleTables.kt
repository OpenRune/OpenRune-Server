package org.rsmod.content.minigames.gotr.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType
import dev.openrune.util.Coord

object GotrTempleTables {
    private const val PORTAL_ID = 0
    private const val PORTAL_CATALYTIC = 1
    private const val PORTAL_NAME = 2
    private const val PORTAL_LOC = 3
    private const val PORTAL_COORD = 4
    private const val PORTAL_TALISMAN = 5
    private const val PORTAL_TOGGLE = 6
    private const val PORTAL_ALTAR = 7
    private const val PORTAL_CELL = 8
    private const val PORTAL_LANDINGS = 9
    private const val PORTAL_MODEL = 10
    private const val PORTAL_COLOUR = 11
    private const val PORTAL_QUEST = 12
    private const val PORTAL_QUEST_NAME = 13

    private const val SHORTCUT_ID = 0
    private const val SHORTCUT_SIDE = 1
    private const val SHORTCUT_COORD = 2

    private const val SITE_TILE = 0
    private const val SITE_TILE_ANGLE = 1
    private const val SITE_BARRIER = 2
    private const val SITE_BARRIER_ANGLE = 3
    private const val SITE_LARGE = 4
    private const val SITE_PUSH = 5

    private const val YELLOW_MODEL = 44090
    private const val YELLOW = 15855475
    private const val RED_MODEL = 44092
    private const val RED = 16293385
    private const val BLUE_MODEL = 44091
    private const val BLUE = 527582
    private const val GREEN_MODEL = 44089
    private const val GREEN = 2809369

    /** [PORTAL_ID] is the number the heads-up display uses for the altar within its own type. */
    fun portals() =
        dbTable("dbtable.gotr_portal", serverOnly = true) {
            column("id", PORTAL_ID, VarType.INT)
            column("catalytic", PORTAL_CATALYTIC, VarType.BOOLEAN)
            column("name", PORTAL_NAME, VarType.STRING)
            column("portal", PORTAL_LOC, VarType.LOC)
            column("coord", PORTAL_COORD, VarType.COORDGRID)
            column("talisman", PORTAL_TALISMAN, VarType.OBJ)
            column("toggle", PORTAL_TOGGLE, VarType.STRING)
            column("altar", PORTAL_ALTAR, VarType.LOC)
            column("cell", PORTAL_CELL, VarType.OBJ)
            column("landings", PORTAL_LANDINGS, VarType.COORDGRID)
            column("model", PORTAL_MODEL, VarType.INT)
            column("colour", PORTAL_COLOUR, VarType.INT)
            column("quest", PORTAL_QUEST, VarType.STRING)
            column("quest_name", PORTAL_QUEST_NAME, VarType.STRING)

            fun portal(
                row: String,
                id: Int,
                catalytic: Boolean,
                name: String,
                loc: String,
                coord: Coord,
                talisman: String,
                toggle: String,
                altar: String,
                cell: String,
                landings: List<Coord>,
                model: Int,
                colour: Int,
                quest: String? = null,
                questName: String? = null,
            ) {
                row(row) {
                    column(PORTAL_ID, id)
                    column(PORTAL_CATALYTIC, catalytic)
                    column(PORTAL_NAME, name)
                    columnRSCM(PORTAL_LOC, loc)
                    column(PORTAL_COORD, coord.pack())
                    columnRSCM(PORTAL_TALISMAN, talisman)
                    column(PORTAL_TOGGLE, toggle)
                    columnRSCM(PORTAL_ALTAR, altar)
                    columnRSCM(PORTAL_CELL, cell)
                    column(PORTAL_LANDINGS, *landings.map { it.pack() }.toTypedArray())
                    column(PORTAL_MODEL, model)
                    column(PORTAL_COLOUR, colour)
                    if (quest != null) column(PORTAL_QUEST, quest)
                    if (questName != null) column(PORTAL_QUEST_NAME, questName)
                }
            }

            portal(
                "dbrow.gotr_portal_air",
                id = 1,
                catalytic = false,
                name = "Air",
                loc = "loc.gotr_portal_air",
                coord = Coord(3617, 9494),
                talisman = "obj.gotr_portal_talisman_air",
                toggle = "varbit.gotr_talisman_toggle_air",
                altar = "loc.air_altar",
                cell = "obj.gotr_cell_tier1",
                landings = listOf(Coord(2841, 4829)),
                model = 38742,
                colour = 15724013,
            )
            portal(
                "dbrow.gotr_portal_water",
                id = 2,
                catalytic = false,
                name = "Water",
                loc = "loc.gotr_portal_water",
                coord = Coord(3623, 9500),
                talisman = "obj.gotr_portal_talisman_water",
                toggle = "varbit.gotr_talisman_toggle_water",
                altar = "loc.water_altar",
                cell = "obj.gotr_cell_tier2",
                landings = listOf(Coord(2726, 4832)),
                model = BLUE_MODEL,
                colour = BLUE,
            )
            portal(
                "dbrow.gotr_portal_earth",
                id = 3,
                catalytic = false,
                name = "Earth",
                loc = "loc.gotr_portal_earth",
                coord = Coord(3623, 9505),
                talisman = "obj.gotr_portal_talisman_earth",
                toggle = "varbit.gotr_talisman_toggle_earth",
                altar = "loc.earth_altar",
                cell = "obj.gotr_cell_tier3",
                landings = listOf(Coord(2656, 4829)),
                model = GREEN_MODEL,
                colour = GREEN,
            )
            portal(
                "dbrow.gotr_portal_fire",
                id = 4,
                catalytic = false,
                name = "Fire",
                loc = "loc.gotr_portal_fire",
                coord = Coord(3617, 9511),
                talisman = "obj.gotr_portal_talisman_fire",
                toggle = "varbit.gotr_talisman_toggle_fire",
                altar = "loc.fire_altar",
                cell = "obj.gotr_cell_tier4",
                landings = listOf(Coord(2574, 4849)),
                model = RED_MODEL,
                colour = RED,
            )
            portal(
                "dbrow.gotr_portal_mind",
                id = 1,
                catalytic = true,
                name = "Mind",
                loc = "loc.gotr_portal_mind",
                coord = Coord(3612, 9494),
                talisman = "obj.gotr_portal_talisman_mind",
                toggle = "varbit.gotr_talisman_toggle_mind",
                altar = "loc.mind_altar",
                cell = "obj.gotr_cell_tier1",
                landings = listOf(Coord(2793, 4828)),
                model = RED_MODEL,
                colour = RED,
            )
            portal(
                "dbrow.gotr_portal_body",
                id = 2,
                catalytic = true,
                name = "Body",
                loc = "loc.gotr_portal_body",
                coord = Coord(3608, 9496),
                talisman = "obj.gotr_portal_talisman_body",
                toggle = "varbit.gotr_talisman_toggle_body",
                altar = "loc.body_altar",
                cell = "obj.gotr_cell_tier1",
                landings = listOf(Coord(2521, 4834)),
                model = BLUE_MODEL,
                colour = BLUE,
            )
            portal(
                "dbrow.gotr_portal_cosmic",
                id = 3,
                catalytic = true,
                name = "Cosmic",
                loc = "loc.gotr_portal_cosmic",
                coord = Coord(3621, 9496),
                talisman = "obj.gotr_portal_talisman_cosmic",
                toggle = "varbit.gotr_talisman_toggle_cosmic",
                altar = "loc.cosmic_altar",
                cell = "obj.gotr_cell_tier2",
                landings =
                    listOf(
                        Coord(2142, 4853),
                        Coord(2122, 4833),
                        Coord(2142, 4813),
                        Coord(2162, 4833),
                    ),
                model = YELLOW_MODEL,
                colour = YELLOW,
                quest = "quest_lostcity",
                questName = "Lost City",
            )
            portal(
                "dbrow.gotr_portal_chaos",
                id = 4,
                catalytic = true,
                name = "Chaos",
                loc = "loc.gotr_portal_chaos",
                coord = Coord(3606, 9500),
                talisman = "obj.gotr_portal_talisman_chaos",
                toggle = "varbit.gotr_talisman_toggle_chaos",
                altar = "loc.chaos_altar",
                cell = "obj.gotr_cell_tier2",
                landings = listOf(Coord(2281, 4837)),
                model = RED_MODEL,
                colour = RED,
            )
            portal(
                "dbrow.gotr_portal_nature",
                id = 5,
                catalytic = true,
                name = "Nature",
                loc = "loc.gotr_portal_nature",
                coord = Coord(3621, 9509),
                talisman = "obj.gotr_portal_talisman_nature",
                toggle = "varbit.gotr_talisman_toggle_nature",
                altar = "loc.nature_altar",
                cell = "obj.gotr_cell_tier3",
                landings = listOf(Coord(2400, 4835)),
                model = GREEN_MODEL,
                colour = GREEN,
            )
            portal(
                "dbrow.gotr_portal_law",
                id = 6,
                catalytic = true,
                name = "Law",
                loc = "loc.gotr_portal_law",
                coord = Coord(3608, 9509),
                talisman = "obj.gotr_portal_talisman_law",
                toggle = "varbit.gotr_talisman_toggle_law",
                altar = "loc.law_altar",
                cell = "obj.gotr_cell_tier3",
                landings = listOf(Coord(2464, 4821), Coord(2464, 4818)),
                model = BLUE_MODEL,
                colour = BLUE,
                quest = "quest_trollstronghold",
                questName = "Troll Stronghold",
            )
            // UNVERIFIED: no recording enters the last two altars, so their colours are guesses.
            portal(
                "dbrow.gotr_portal_death",
                id = 7,
                catalytic = true,
                name = "Death",
                loc = "loc.gotr_portal_death",
                coord = Coord(3606, 9505),
                talisman = "obj.gotr_portal_talisman_death",
                toggle = "varbit.gotr_talisman_toggle_death",
                altar = "loc.death_altar",
                cell = "obj.gotr_cell_tier4",
                landings = listOf(Coord(2208, 4830)),
                model = 38742,
                colour = 15724013,
                quest = "quest_mourningsendpart2",
                questName = "Mourning's End Part II",
            )
            portal(
                "dbrow.gotr_portal_blood",
                id = 8,
                catalytic = true,
                name = "Blood",
                loc = "loc.gotr_portal_blood",
                coord = Coord(3612, 9511),
                talisman = "obj.gotr_portal_talisman_blood",
                toggle = "varbit.gotr_talisman_toggle_blood",
                altar = "loc.blood_altar",
                cell = "obj.gotr_cell_tier4",
                landings = listOf(Coord(3225, 4832)),
                model = RED_MODEL,
                colour = RED,
                quest = "quest_sinsofthefather",
                questName = "Sins of the Father",
            )
        }

    fun shortcuts() =
        dbTable("dbtable.gotr_shortcut", serverOnly = true) {
            column("id", SHORTCUT_ID, VarType.INT)
            column("side", SHORTCUT_SIDE, VarType.STRING)
            column("coord", SHORTCUT_COORD, VarType.COORDGRID)

            fun shortcut(row: String, id: Int, side: String, coord: Coord) {
                row(row) {
                    column(SHORTCUT_ID, id)
                    column(SHORTCUT_SIDE, side)
                    column(SHORTCUT_COORD, coord.pack())
                }
            }

            shortcut("dbrow.gotr_shortcut_east", 1, "east", Coord(3627, 9503))
            shortcut("dbrow.gotr_shortcut_south_east", 2, "south east", Coord(3627, 9493))
            shortcut("dbrow.gotr_shortcut_south_west", 3, "south west", Coord(3603, 9493))
            shortcut("dbrow.gotr_shortcut_south", 4, "south", Coord(3615, 9487))
        }

    /**
     * Rows run from east to west, the order in which the rift's surge hits the barriers.
     *
     * UNVERIFIED: only the push tiles of the east and west sites are recorded.
     */
    fun barrierSites() =
        dbTable("dbtable.gotr_barrier_site", serverOnly = true) {
            column("tile", SITE_TILE, VarType.COORDGRID)
            column("tile_angle", SITE_TILE_ANGLE, VarType.INT)
            column("barrier", SITE_BARRIER, VarType.COORDGRID)
            column("barrier_angle", SITE_BARRIER_ANGLE, VarType.INT)
            column("large", SITE_LARGE, VarType.BOOLEAN)
            column("push", SITE_PUSH, VarType.COORDGRID)

            fun site(
                row: String,
                tile: Coord,
                tileAngle: Int,
                barrier: Coord,
                angle: Int,
                large: Boolean,
                push: Coord,
            ) {
                row(row) {
                    column(SITE_TILE, tile.pack())
                    column(SITE_TILE_ANGLE, tileAngle)
                    column(SITE_BARRIER, barrier.pack())
                    column(SITE_BARRIER_ANGLE, angle)
                    column(SITE_LARGE, large)
                    column(SITE_PUSH, push.pack())
                }
            }

            site(
                "dbrow.gotr_barrier_site_east",
                tile = Coord(3622, 9503),
                tileAngle = 1,
                barrier = Coord(3623, 9502),
                angle = 3,
                large = true,
                push = Coord(3626, 9503),
            )
            site(
                "dbrow.gotr_barrier_site_north_east_outer",
                tile = Coord(3621, 9507),
                tileAngle = 1,
                barrier = Coord(3622, 9507),
                angle = 2,
                large = false,
                push = Coord(3624, 9509),
            )
            site(
                "dbrow.gotr_barrier_site_north_east_inner",
                tile = Coord(3619, 9509),
                tileAngle = 0,
                barrier = Coord(3619, 9510),
                angle = 2,
                large = false,
                push = Coord(3621, 9512),
            )
            site(
                "dbrow.gotr_barrier_site_north",
                tile = Coord(3615, 9510),
                tileAngle = 0,
                barrier = Coord(3614, 9511),
                angle = 0,
                large = true,
                push = Coord(3615, 9514),
            )
            site(
                "dbrow.gotr_barrier_site_north_west_inner",
                tile = Coord(3611, 9509),
                tileAngle = 0,
                barrier = Coord(3610, 9510),
                angle = 1,
                large = false,
                push = Coord(3609, 9512),
            )
            site(
                "dbrow.gotr_barrier_site_north_west_outer",
                tile = Coord(3609, 9507),
                tileAngle = 3,
                barrier = Coord(3607, 9507),
                angle = 1,
                large = false,
                push = Coord(3606, 9509),
            )
            site(
                "dbrow.gotr_barrier_site_west",
                tile = Coord(3608, 9503),
                tileAngle = 3,
                barrier = Coord(3605, 9502),
                angle = 1,
                large = true,
                push = Coord(3604, 9505),
            )
        }
}

package org.rsmod.content.minigames.mahoganyhomes.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType
import dev.openrune.rscm.RSCM.asRSCM

object MahoganyHomesClients {
    private const val ID = 0
    private const val NAME = 1
    private const val NPC = 2
    private const val AREA = 3
    private const val DIRECTIONS = 4
    private const val FEMALE = 5
    private const val HOTSPOTS = 6
    private const val LAYOUTS = 7

    private const val BITS_PER_HOTSPOT = 4

    private const val STEEL_BAR = true
    private const val PLANK = false

    private class Hotspot(val loc: String, val noun: String, val planks: Int, val steelBar: Boolean)

    private fun furniture(loc: String, noun: String, planks: Int) = Hotspot(loc, noun, planks, PLANK)

    private fun fixture(loc: String, noun: String, steelBar: Boolean) = Hotspot(loc, noun, 0, steelBar)

    /** A digit per hotspot, first hotspot first: 0 is left alone, 1 is broken, 3 has to be replaced. */
    private fun packLayout(layout: String): Int =
        layout.foldIndexed(0) { index, packed, state ->
            packed or (state.digitToInt() shl (index * BITS_PER_HOTSPOT))
        }

    /**
     * Hotspots are the loc, what the client calls it, the planks it takes to build (0 for something
     * that only gets repaired) and whether the repair takes a steel bar. Layouts are the contract
     * tier and the hotspot states as `varp.construction_contract_building_display` holds them.
     */
    fun clients() =
        dbTable("dbtable.mahogany_homes_client", serverOnly = true) {
            column("id", ID, VarType.INT)
            column("name", NAME, VarType.STRING)
            column("npc", NPC, VarType.NPC)
            column("area", AREA, VarType.AREA)
            column("directions", DIRECTIONS, VarType.STRING)
            column("female", FEMALE, VarType.BOOLEAN)
            column("hotspots", HOTSPOTS, VarType.LOC, VarType.STRING, VarType.INT, VarType.BOOLEAN)
            column("layouts", LAYOUTS, VarType.INT, VarType.INT)

            fun client(
                row: String,
                id: Int,
                name: String,
                npc: String,
                area: String,
                directions: String,
                female: Boolean,
                hotspots: List<Hotspot>,
                beginner: List<String>,
                novice: List<String>,
                adept: List<String>,
                expert: List<String>,
            ) {
                val tiers = listOf(beginner, novice, adept, expert)
                val layouts =
                    tiers.flatMapIndexed { index, tier ->
                        tier.flatMap { listOf(index + 1, packLayout(it)) }
                    }
                row(row) {
                    column(ID, id)
                    column(NAME, name)
                    columnRSCM(NPC, npc)
                    columnRSCM(AREA, area)
                    column(DIRECTIONS, directions)
                    column(FEMALE, female)
                    column(
                        HOTSPOTS,
                        *hotspots
                            .flatMap { listOf<Any>(it.loc.asRSCM(), it.noun, it.planks, it.steelBar) }
                            .toTypedArray(),
                    )
                    column(LAYOUTS, *layouts.toTypedArray())
                }
            }

            client(
                "dbrow.mahogany_homes_client_bob",
                id = 1,
                name = "Bob",
                npc = "npc.con_contract_client_1",
                area = "area.mahogany_homes_bob",
                directions = "<col=ff0000>Bob </col>in north-east <col=ff0000>Varrock</col>, opposite the church.",
                female = false,
                hotspots =
                    listOf(
                        furniture("loc.con_contract_varrock_north_hotspot1", "table", planks = 4),
                        fixture("loc.con_contract_varrock_north_hotspot2", "clock", PLANK),
                        furniture("loc.con_contract_varrock_north_hotspot3", "cabinet", planks = 2),
                        furniture("loc.con_contract_varrock_north_hotspot4", "cabinet", planks = 2),
                        furniture("loc.con_contract_varrock_north_hotspot5", "bookcase", planks = 2),
                        furniture("loc.con_contract_varrock_north_hotspot6", "bookcase", planks = 2),
                        furniture("loc.con_contract_varrock_north_hotspot7", "wardrobe", planks = 2),
                        furniture("loc.con_contract_varrock_north_hotspot8", "drawer", planks = 2),
                    ),
                beginner = listOf("30303333", "31330033", "31333300"),
                novice = listOf("30303333", "31330033", "31333300"),
                adept = listOf("30303333", "31330033", "31333333"),
                expert = listOf("30333333", "31333333"),
            )
            client(
                "dbrow.mahogany_homes_client_jeff",
                id = 2,
                name = "Jeff",
                npc = "npc.con_contract_client_2",
                area = "area.mahogany_homes_jeff",
                directions = "<col=ff0000>Jeff</col> in the middle of <col=ff0000>Varrock</col>, west of the museum.",
                female = false,
                hotspots =
                    listOf(
                        furniture("loc.con_contract_varrock_mid_hotspot1", "table", planks = 3),
                        furniture("loc.con_contract_varrock_mid_hotspot2", "bookcase", planks = 2),
                        furniture("loc.con_contract_varrock_mid_hotspot3", "shelf", planks = 2),
                        furniture("loc.con_contract_varrock_mid_hotspot4", "bed", planks = 3),
                        furniture("loc.con_contract_varrock_mid_hotspot5", "drawer", planks = 2),
                        furniture("loc.con_contract_varrock_mid_hotspot6", "dresser", planks = 2),
                        fixture("loc.con_contract_varrock_mid_hotspot7", "mirror", PLANK),
                        furniture("loc.con_contract_varrock_mid_hotspot8", "chair", planks = 1),
                    ),
                beginner = listOf("00333313", "33300313", "33333010"),
                novice = listOf("00333313", "33300313", "33333010"),
                adept = listOf("33300313", "33333010", "33333313"),
                expert = listOf("33333303", "33333313"),
            )
            client(
                "dbrow.mahogany_homes_client_sarah",
                id = 3,
                name = "Sarah",
                npc = "npc.con_contract_client_3",
                area = "area.mahogany_homes_sarah",
                directions = "<col=ff0000>Sarah</col> along the south wall of <col=ff0000>Varrock</col>.",
                female = true,
                hotspots =
                    listOf(
                        furniture("loc.con_contract_varrock_south_hotspot1", "table", planks = 3),
                        furniture("loc.con_contract_varrock_south_hotspot2", "bed", planks = 2),
                        furniture("loc.con_contract_varrock_south_hotspot3", "dresser", planks = 2),
                        furniture("loc.con_contract_varrock_south_hotspot4", "small table", planks = 2),
                        fixture("loc.con_contract_varrock_south_hotspot5", "range", STEEL_BAR),
                        furniture("loc.con_contract_varrock_south_hotspot6", "shelf", planks = 2),
                    ),
                beginner = listOf("33330300", "33331300"),
                novice = listOf("33330300", "33331300"),
                adept = listOf("33330300", "33331300"),
                expert = listOf("33330300", "33331300"),
            )
            client(
                "dbrow.mahogany_homes_client_tau",
                id = 4,
                name = "Tau",
                npc = "npc.con_contract_client_4",
                area = "area.mahogany_homes_tau",
                directions = "<col=ff0000>Tau</col>, south east of the fountain in <col=ff0000>Falador</col>.",
                female = true,
                hotspots =
                    listOf(
                        fixture("loc.con_contract_falador_southeast_hotspot1", "sink", STEEL_BAR),
                        furniture("loc.con_contract_falador_southeast_hotspot2", "table", planks = 3),
                        furniture("loc.con_contract_falador_southeast_hotspot3", "table", planks = 3),
                        furniture("loc.con_contract_falador_southeast_hotspot4", "cupboard", planks = 2),
                        furniture("loc.con_contract_falador_southeast_hotspot5", "shelf", planks = 2),
                        furniture("loc.con_contract_falador_southeast_hotspot6", "shelf", planks = 2),
                        fixture("loc.con_contract_falador_southeast_hotspot7", "hat stand", PLANK),
                    ),
                beginner = listOf("03333300", "10333300", "13033010", "13033310"),
                novice = listOf("03333300", "13033010", "13033310"),
                adept = listOf("03333300", "03333310", "13033300"),
                expert = listOf("03333310", "13333300", "13333310"),
            )
            client(
                "dbrow.mahogany_homes_client_norman",
                id = 5,
                name = "Norman",
                npc = "npc.falador_man4",
                area = "area.mahogany_homes_norman",
                directions = "<col=ff0000>Norman</col>, south of the fountain in <col=ff0000>Falador</col>.",
                female = false,
                hotspots =
                    listOf(
                        fixture("loc.con_contract_falador_south_hotspot1", "range", STEEL_BAR),
                        fixture("loc.con_contract_falador_south_hotspot2", "clock", PLANK),
                        furniture("loc.con_contract_falador_south_hotspot3", "table", planks = 3),
                        furniture("loc.con_contract_falador_south_hotspot4", "bed", planks = 3),
                        furniture("loc.con_contract_falador_south_hotspot5", "bookcase", planks = 2),
                        furniture("loc.con_contract_falador_south_hotspot6", "drawer", planks = 2),
                        furniture("loc.con_contract_falador_south_hotspot7", "small table", planks = 2),
                    ),
                beginner = listOf("01333300", "11330330"),
                novice = listOf("01333300", "10333300", "11330330"),
                adept = listOf("01330330", "10303330", "11333330"),
                expert = listOf("01333330", "10333330", "11333330"),
            )
            client(
                "dbrow.mahogany_homes_client_larry",
                id = 6,
                name = "Larry",
                npc = "npc.con_contract_client_5",
                area = "area.mahogany_homes_larry",
                directions = "<col=ff0000>Larry</col>, north of the fountain in <col=ff0000>Falador</col>.",
                female = false,
                hotspots =
                    listOf(
                        fixture("loc.con_contract_falador_north_hotspot1", "range", STEEL_BAR),
                        furniture("loc.con_contract_falador_north_hotspot2", "drawer", planks = 2),
                        furniture("loc.con_contract_falador_north_hotspot3", "drawer", planks = 2),
                        furniture("loc.con_contract_falador_north_hotspot4", "table", planks = 3),
                        fixture("loc.con_contract_falador_north_hotspot5", "hat stand", PLANK),
                        furniture("loc.con_contract_falador_north_hotspot6", "table", planks = 3),
                        fixture("loc.con_contract_falador_north_hotspot7", "clock", PLANK),
                    ),
                beginner = listOf("03331300", "03331310", "13331000"),
                novice = listOf("03331300", "03331310", "13331000"),
                adept = listOf("03331300", "13301310", "13331310"),
                expert = listOf("03331310", "13331310"),
            )
            client(
                "dbrow.mahogany_homes_client_noella",
                id = 7,
                name = "Noella",
                npc = "npc.con_contract_client_6",
                area = "area.mahogany_homes_noella",
                directions = "<col=ff0000>Noella</col>, north of East <col=ff0000>Ardougne market</col>.",
                female = true,
                hotspots =
                    listOf(
                        furniture("loc.con_contract_ardy_north_hotspot1", "dresser", planks = 2),
                        furniture("loc.con_contract_ardy_north_hotspot2", "cupboard", planks = 2),
                        fixture("loc.con_contract_ardy_north_hotspot3", "hat stand", PLANK),
                        fixture("loc.con_contract_ardy_north_hotspot4", "mirror", PLANK),
                        furniture("loc.con_contract_ardy_north_hotspot5", "drawer", planks = 2),
                        furniture("loc.con_contract_ardy_north_hotspot6", "table", planks = 3),
                        furniture("loc.con_contract_ardy_north_hotspot7", "table", planks = 3),
                        fixture("loc.con_contract_ardy_north_hotspot8", "clock", PLANK),
                    ),
                beginner = listOf("00113331", "33010331", "33103301"),
                novice = listOf("00113331", "33010331", "33103301"),
                adept = listOf("33013330", "33113300", "33113331"),
                expert = listOf("33013331", "33113301", "33113331"),
            )
            client(
                "dbrow.mahogany_homes_client_ross",
                id = 8,
                name = "Ross",
                npc = "npc.con_contract_client_7",
                area = "area.mahogany_homes_ross",
                directions = "<col=ff0000>Ross</col>, north of the church in East <col=ff0000>Ardougne</col>.",
                female = false,
                hotspots =
                    listOf(
                        fixture("loc.con_contract_ardy_west_hotspot1", "range", STEEL_BAR),
                        furniture("loc.con_contract_ardy_west_hotspot2", "drawer", planks = 2),
                        furniture("loc.con_contract_ardy_west_hotspot3", "drawer", planks = 2),
                        furniture("loc.con_contract_ardy_west_hotspot4", "bed", planks = 3),
                        fixture("loc.con_contract_ardy_west_hotspot5", "hat stand", PLANK),
                        furniture("loc.con_contract_ardy_west_hotspot6", "bed", planks = 2),
                        fixture("loc.con_contract_ardy_west_hotspot7", "mirror", PLANK),
                    ),
                beginner = listOf("03301310", "03331310", "13331000"),
                novice = listOf("03301310", "03331310", "13331000"),
                adept = listOf("13301310", "13331000", "13331310"),
                expert = listOf("03331310", "13331300", "13331310"),
            )
            client(
                "dbrow.mahogany_homes_client_jess",
                id = 9,
                name = "Jess",
                npc = "npc.con_contract_client_8",
                area = "area.mahogany_homes_jess",
                directions = "<col=ff0000>Jess</col>, upstairs of the building south of the church in East <col=ff0000>Ardougne</col>.",
                female = true,
                hotspots =
                    listOf(
                        furniture("loc.con_contract_ardy_south_hotspot1", "drawer", planks = 2),
                        furniture("loc.con_contract_ardy_south_hotspot2", "drawer", planks = 2),
                        furniture("loc.con_contract_ardy_south_hotspot3", "cabinet", planks = 2),
                        furniture("loc.con_contract_ardy_south_hotspot4", "cabinet", planks = 2),
                        furniture("loc.con_contract_ardy_south_hotspot5", "bed", planks = 3),
                        furniture("loc.con_contract_ardy_south_hotspot6", "table", planks = 3),
                        fixture("loc.con_contract_ardy_south_hotspot7", "clock", PLANK),
                        fixture("loc.con_contract_ardy_south_hotspot8", "bath", STEEL_BAR),
                    ),
                beginner = listOf("00333310", "33003310", "33330011"),
                novice = listOf("00333310", "33003310", "33330011"),
                adept = listOf("33333010", "33333011", "33333311"),
                expert = listOf("33333301", "33333310", "33333311"),
            )
            client(
                "dbrow.mahogany_homes_client_mariah",
                id = 10,
                name = "Mariah",
                npc = "npc.con_contract_client_9",
                area = "area.mahogany_homes_mariah",
                directions = "<col=ff0000>Mariah</col>, west of the estate agents in <col=ff0000>Hosidius</col>.",
                female = true,
                hotspots =
                    listOf(
                        furniture("loc.con_contract_hosidius_north_hotspot1", "table", planks = 3),
                        fixture("loc.con_contract_hosidius_north_hotspot2", "sink", STEEL_BAR),
                        furniture("loc.con_contract_hosidius_north_hotspot3", "shelf", planks = 2),
                        furniture("loc.con_contract_hosidius_north_hotspot4", "cupboard", planks = 2),
                        furniture("loc.con_contract_hosidius_north_hotspot5", "bed", planks = 2),
                        furniture("loc.con_contract_hosidius_north_hotspot6", "small table", planks = 2),
                        furniture("loc.con_contract_hosidius_north_hotspot7", "small table", planks = 2),
                        fixture("loc.con_contract_hosidius_north_hotspot8", "hat stand", PLANK),
                    ),
                beginner = listOf("00033331", "01333001", "31333300"),
                novice = listOf("00033331", "01333001", "31333300"),
                adept = listOf("30330331", "31333300", "31333331"),
                expert = listOf("30333331", "31333330", "31333331"),
            )
            client(
                "dbrow.mahogany_homes_client_leela",
                id = 11,
                name = "Leela",
                npc = "npc.con_contract_client_10",
                area = "area.mahogany_homes_leela",
                directions = "<col=ff0000>Leela</col>, east of the town market in <col=ff0000>Hosidius</col>.",
                female = true,
                hotspots =
                    listOf(
                        furniture("loc.con_contract_hosidius_east_hotspot1", "small table", planks = 2),
                        furniture("loc.con_contract_hosidius_east_hotspot2", "small table", planks = 2),
                        fixture("loc.con_contract_hosidius_east_hotspot3", "sink", STEEL_BAR),
                        furniture("loc.con_contract_hosidius_east_hotspot4", "bed", planks = 3),
                        furniture("loc.con_contract_hosidius_east_hotspot5", "table", planks = 3),
                        fixture("loc.con_contract_hosidius_east_hotspot6", "mirror", PLANK),
                        furniture("loc.con_contract_hosidius_east_hotspot7", "cupboard", planks = 2),
                    ),
                beginner = listOf("00033130", "00133130", "33130100"),
                novice = listOf("00033130", "00133130", "33130100"),
                adept = listOf("00133130", "33030130", "33130130"),
                expert = listOf("33033130", "33133030", "33133130"),
            )
            client(
                "dbrow.mahogany_homes_client_barbara",
                id = 12,
                name = "Barbara",
                npc = "npc.con_contract_client_11",
                area = "area.mahogany_homes_barbara",
                directions = "<col=ff0000>Barbara</col>, south of <col=ff0000>Hosidius</col>, near the mill.",
                female = true,
                hotspots =
                    listOf(
                        fixture("loc.con_contract_hosidius_south_hotspot1", "clock", PLANK),
                        fixture("loc.con_contract_hosidius_south_hotspot2", "range", STEEL_BAR),
                        furniture("loc.con_contract_hosidius_south_hotspot3", "table", planks = 3),
                        furniture("loc.con_contract_hosidius_south_hotspot4", "drawer", planks = 2),
                        furniture("loc.con_contract_hosidius_south_hotspot5", "bed", planks = 2),
                        furniture("loc.con_contract_hosidius_south_hotspot6", "chair", planks = 1),
                        furniture("loc.con_contract_hosidius_south_hotspot7", "chair", planks = 1),
                    ),
                beginner = listOf("01333000", "10333000", "11000330"),
                novice = listOf("01333000", "10333000", "11000330"),
                adept = listOf("01333330", "10333330", "11333330"),
                expert = listOf("01333330", "10333330", "11333330"),
            )
        }
}

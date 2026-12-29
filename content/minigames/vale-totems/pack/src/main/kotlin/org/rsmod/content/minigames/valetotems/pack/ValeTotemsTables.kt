package org.rsmod.content.minigames.valetotems.pack

import dev.openrune.definition.dbtables.DBRowBuilder
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType
import dev.openrune.pack.columnCoord
import org.rsmod.map.CoordGrid

/** Rows are in the order the ents visit the sites, which is the order the varbits number them. */
object ValeTotemsTables {
    private const val SITE_BASE = 0
    private const val SITE_OFFERINGS = 1
    private const val SITE_ENT = 2
    private const val SITE_SPIRITS = 3
    private const val SITE_BASE_VARBIT = 4
    private const val SITE_CARVED_VARBIT = 5
    private const val SITE_PART_VARBITS = 6
    private const val SITE_DECORATIONS_VARBIT = 7
    private const val SITE_DECAY_VARBIT = 8
    private const val SITE_POINTS_VARBIT = 9
    private const val SITE_ANIMAL_VARBITS = 10
    private const val SITE_SPIRIT_VARBITS = 11
    private const val SITE_TRAIL_BUFF_VARBIT = 12
    private const val SITE_TOTEM = 13
    private const val SITE_OFFERINGS_TILE = 14
    private const val SITE_ENT_TILE = 15
    private const val SITE_SPIRIT_TILES = 16
    private const val SITE_SCENERY = 17
    private const val SITE_TO_SCENERY = 18
    private const val SITE_SCENERY_TICK = 19
    private const val SITE_TO_TOTEM = 20

    private const val WOOD_NAME = 0
    private const val WOOD_LOGS = 1
    private const val WOOD_STAGE = 2
    private const val WOOD_LEVEL = 3
    private const val WOOD_CARVE_XP_TENTHS = 4
    private const val WOOD_DECORATE_XP_TENTHS = 5
    private const val WOOD_VISITS = 6
    private const val WOOD_OFFERINGS = 7
    private const val WOOD_DECORATIONS = 8
    private const val WOOD_DECORATION_LEVELS = 9

    private const val SPIRIT_NAME = 0
    private const val SPIRIT_STAGE = 1
    private const val SPIRIT_ICON = 2
    private const val SPIRIT_CARVED_ICON = 3
    private const val SPIRIT_SPAWN_SEQ = 4
    private const val SPIRIT_DESPAWN_SEQ = 5
    private const val SPIRIT_SPAWN_SPOT = 6
    private const val SPIRIT_DESPAWN_SPOT = 7
    private const val SPIRIT_CUTSCENE_NPC = 8

    private const val TRADE_IN_REWARD = 0
    private const val TRADE_IN_POINTS = 1

    // The walks are the tiles ents took in live recordings, and scenery_tick is when they got there,
    // counted from all ents arriving at their totems.
    // UNVERIFIED: a few short stretches between recorded tiles are pathfound, most of them around
    // the scenery of site 3. The tiles the spirits start on are picked by hand.
    fun sites() =
        dbTable("dbtable.vale_totems_sites", serverOnly = true) {
            column("base", SITE_BASE, VarType.LOC)
            column("offerings", SITE_OFFERINGS, VarType.LOC)
            column("ent", SITE_ENT, VarType.NPC)
            column("spirits", SITE_SPIRITS, VarType.NPC)
            column("base_varbit", SITE_BASE_VARBIT, VarType.INT)
            column("carved_varbit", SITE_CARVED_VARBIT, VarType.INT)
            column("part_varbits", SITE_PART_VARBITS, VarType.INT)
            column("decorations_varbit", SITE_DECORATIONS_VARBIT, VarType.INT)
            column("decay_varbit", SITE_DECAY_VARBIT, VarType.INT)
            column("points_varbit", SITE_POINTS_VARBIT, VarType.INT)
            column("animal_varbits", SITE_ANIMAL_VARBITS, VarType.INT)
            column("spirit_varbits", SITE_SPIRIT_VARBITS, VarType.INT)
            column("trail_buff_varbit", SITE_TRAIL_BUFF_VARBIT, VarType.INT)
            column("totem", SITE_TOTEM, VarType.COORDGRID)
            column("offerings_tile", SITE_OFFERINGS_TILE, VarType.COORDGRID)
            column("ent_tile", SITE_ENT_TILE, VarType.COORDGRID)
            column("spirit_tiles", SITE_SPIRIT_TILES, VarType.COORDGRID)
            column("scenery", SITE_SCENERY, VarType.COORDGRID)
            column("to_scenery", SITE_TO_SCENERY, VarType.COORDGRID)
            column("scenery_tick", SITE_SCENERY_TICK, VarType.INT)
            column("to_totem", SITE_TO_TOTEM, VarType.COORDGRID)

            fun site(
                row: String,
                base: String,
                offerings: String,
                ent: String,
                spirits: List<String>,
                baseVarbit: String,
                carvedVarbit: String,
                partVarbits: List<String>,
                decorationsVarbit: String,
                decayVarbit: String,
                pointsVarbit: String,
                animalVarbits: List<String>,
                spiritVarbits: List<String>,
                trailBuffVarbit: String,
                totem: CoordGrid,
                offeringsTile: CoordGrid,
                entTile: CoordGrid,
                spiritTiles: List<CoordGrid>,
                scenery: List<CoordGrid>,
                toScenery: List<CoordGrid>,
                sceneryTick: Int,
                toTotem: List<CoordGrid>,
            ) {
                row(row) {
                    columnRSCM(SITE_BASE, base)
                    columnRSCM(SITE_OFFERINGS, offerings)
                    columnRSCM(SITE_ENT, ent)
                    columnRSCM(SITE_SPIRITS, *spirits.toTypedArray())
                    columnRSCM(SITE_BASE_VARBIT, baseVarbit)
                    columnRSCM(SITE_CARVED_VARBIT, carvedVarbit)
                    columnRSCM(SITE_PART_VARBITS, *partVarbits.toTypedArray())
                    columnRSCM(SITE_DECORATIONS_VARBIT, decorationsVarbit)
                    columnRSCM(SITE_DECAY_VARBIT, decayVarbit)
                    columnRSCM(SITE_POINTS_VARBIT, pointsVarbit)
                    columnRSCM(SITE_ANIMAL_VARBITS, *animalVarbits.toTypedArray())
                    columnRSCM(SITE_SPIRIT_VARBITS, *spiritVarbits.toTypedArray())
                    columnRSCM(SITE_TRAIL_BUFF_VARBIT, trailBuffVarbit)
                    columnCoord(SITE_TOTEM, totem)
                    columnCoord(SITE_OFFERINGS_TILE, offeringsTile)
                    columnCoord(SITE_ENT_TILE, entTile)
                    columnCoords(SITE_SPIRIT_TILES, spiritTiles)
                    columnCoords(SITE_SCENERY, scenery)
                    columnCoords(SITE_TO_SCENERY, toScenery)
                    column(SITE_SCENERY_TICK, sceneryTick)
                    columnCoords(SITE_TO_TOTEM, toTotem)
                }
            }

            site(
                "dbrow.vale_totems_site_1",
                base = "loc.ent_totems_site_1_base",
                offerings = "loc.ent_totems_site_1_offerings",
                ent = "npc.ent_totems_ent_destination_1",
                spirits = listOf(
                    "npc.ent_totems_site_1_animal_a_1",
                    "npc.ent_totems_site_1_animal_b_1",
                    "npc.ent_totems_site_1_animal_c_1",
                    "npc.ent_totems_site_1_animal_d_1",
                    "npc.ent_totems_site_1_animal_e_1",
                ),
                baseVarbit = "varbit.ent_totems_site_1_base",
                carvedVarbit = "varbit.ent_totems_site_1_base_carved",
                partVarbits = listOf(
                    "varbit.ent_totems_site_1_low",
                    "varbit.ent_totems_site_1_mid",
                    "varbit.ent_totems_site_1_top",
                ),
                decorationsVarbit = "varbit.ent_totems_site_1_decorations",
                decayVarbit = "varbit.ent_totems_site_1_decay",
                pointsVarbit = "varbit.ent_totems_site_1_points",
                animalVarbits = listOf(
                    "varbit.ent_totems_site_1_animal_1",
                    "varbit.ent_totems_site_1_animal_2",
                    "varbit.ent_totems_site_1_animal_3",
                ),
                spiritVarbits = listOf(
                    "varbit.ent_totems_site_1_multianimal_a_1",
                    "varbit.ent_totems_site_1_multianimal_b_1",
                    "varbit.ent_totems_site_1_multianimal_c_1",
                    "varbit.ent_totems_site_1_multianimal_d_1",
                    "varbit.ent_totems_site_1_multianimal_e_1",
                ),
                trailBuffVarbit = "varbit.ent_totems_site_1_trail_buff_active",
                totem = CoordGrid(1370, 3375, 0),
                offeringsTile = CoordGrid(1370, 3374, 0),
                entTile = CoordGrid(1370, 3372, 0),
                spiritTiles = listOf(
                    CoordGrid(1367, 3372, 0),
                    CoordGrid(1371, 3382, 0),
                    CoordGrid(1364, 3380, 0),
                    CoordGrid(1373, 3376, 0),
                    CoordGrid(1377, 3382, 0),
                ),
                scenery = listOf(
                    CoordGrid(1382, 3348, 0),
                    CoordGrid(1384, 3351, 0),
                    CoordGrid(1386, 3347, 0),
                ),
                toScenery = listOf(
                    CoordGrid(1397, 3331, 0),
                    CoordGrid(1396, 3333, 0),
                    CoordGrid(1395, 3335, 0),
                    CoordGrid(1393, 3336, 0),
                    CoordGrid(1392, 3336, 0),
                    CoordGrid(1391, 3337, 0),
                    CoordGrid(1391, 3342, 0),
                    CoordGrid(1391, 3344, 0),
                    CoordGrid(1386, 3344, 0),
                    CoordGrid(1385, 3345, 0),
                    CoordGrid(1384, 3346, 0),
                    CoordGrid(1384, 3349, 0),
                ),
                sceneryTick = 46,
                toTotem = listOf(
                    CoordGrid(1385, 3349, 0),
                    CoordGrid(1386, 3351, 0),
                    CoordGrid(1386, 3353, 0),
                    CoordGrid(1385, 3355, 0),
                    CoordGrid(1385, 3362, 0),
                    CoordGrid(1374, 3362, 0),
                    CoordGrid(1372, 3363, 0),
                    CoordGrid(1370, 3365, 0),
                    CoordGrid(1369, 3367, 0),
                    CoordGrid(1369, 3371, 0),
                ),
            )
            site(
                "dbrow.vale_totems_site_2",
                base = "loc.ent_totems_site_2_base",
                offerings = "loc.ent_totems_site_2_offerings",
                ent = "npc.ent_totems_ent_destination_2",
                spirits = listOf(
                    "npc.ent_totems_site_2_animal_a_1",
                    "npc.ent_totems_site_2_animal_b_1",
                    "npc.ent_totems_site_2_animal_c_1",
                    "npc.ent_totems_site_2_animal_d_1",
                    "npc.ent_totems_site_2_animal_e_1",
                ),
                baseVarbit = "varbit.ent_totems_site_2_base",
                carvedVarbit = "varbit.ent_totems_site_2_base_carved",
                partVarbits = listOf(
                    "varbit.ent_totems_site_2_low",
                    "varbit.ent_totems_site_2_mid",
                    "varbit.ent_totems_site_2_top",
                ),
                decorationsVarbit = "varbit.ent_totems_site_2_decorations",
                decayVarbit = "varbit.ent_totems_site_2_decay",
                pointsVarbit = "varbit.ent_totems_site_2_points",
                animalVarbits = listOf(
                    "varbit.ent_totems_site_2_animal_1",
                    "varbit.ent_totems_site_2_animal_2",
                    "varbit.ent_totems_site_2_animal_3",
                ),
                spiritVarbits = listOf(
                    "varbit.ent_totems_site_2_multianimal_a_1",
                    "varbit.ent_totems_site_2_multianimal_b_1",
                    "varbit.ent_totems_site_2_multianimal_c_1",
                    "varbit.ent_totems_site_2_multianimal_d_1",
                    "varbit.ent_totems_site_2_multianimal_e_1",
                ),
                trailBuffVarbit = "varbit.ent_totems_site_2_trail_buff_active",
                totem = CoordGrid(1346, 3319, 0),
                offeringsTile = CoordGrid(1347, 3319, 0),
                entTile = CoordGrid(1348, 3319, 0),
                spiritTiles = listOf(
                    CoordGrid(1344, 3322, 0),
                    CoordGrid(1339, 3312, 0),
                    CoordGrid(1350, 3312, 0),
                    CoordGrid(1351, 3319, 0),
                    CoordGrid(1349, 3324, 0),
                ),
                scenery = listOf(
                    CoordGrid(1345, 3337, 0),
                    CoordGrid(1346, 3333, 0),
                    CoordGrid(1351, 3333, 0),
                ),
                toScenery = listOf(
                    CoordGrid(1370, 3369, 0),
                    CoordGrid(1369, 3367, 0),
                    CoordGrid(1369, 3366, 0),
                    CoordGrid(1370, 3365, 0),
                    CoordGrid(1372, 3363, 0),
                    CoordGrid(1374, 3361, 0),
                    CoordGrid(1375, 3359, 0),
                    CoordGrid(1376, 3357, 0),
                    CoordGrid(1374, 3355, 0),
                    CoordGrid(1372, 3353, 0),
                    CoordGrid(1372, 3347, 0),
                    CoordGrid(1370, 3345, 0),
                    CoordGrid(1369, 3344, 0),
                    CoordGrid(1366, 3341, 0),
                    CoordGrid(1365, 3341, 0),
                    CoordGrid(1363, 3339, 0),
                    CoordGrid(1352, 3339, 0),
                    CoordGrid(1349, 3336, 0),
                ),
                sceneryTick = 55,
                toTotem = listOf(
                    CoordGrid(1349, 3331, 0),
                    CoordGrid(1350, 3329, 0),
                    CoordGrid(1350, 3326, 0),
                    CoordGrid(1349, 3325, 0),
                    CoordGrid(1349, 3320, 0),
                ),
            )
            site(
                "dbrow.vale_totems_site_3",
                base = "loc.ent_totems_site_3_base",
                offerings = "loc.ent_totems_site_3_offerings",
                ent = "npc.ent_totems_ent_destination_3",
                spirits = listOf(
                    "npc.ent_totems_site_3_animal_a_1",
                    "npc.ent_totems_site_3_animal_b_1",
                    "npc.ent_totems_site_3_animal_c_1",
                    "npc.ent_totems_site_3_animal_d_1",
                    "npc.ent_totems_site_3_animal_e_1",
                ),
                baseVarbit = "varbit.ent_totems_site_3_base",
                carvedVarbit = "varbit.ent_totems_site_3_base_carved",
                partVarbits = listOf(
                    "varbit.ent_totems_site_3_low",
                    "varbit.ent_totems_site_3_mid",
                    "varbit.ent_totems_site_3_top",
                ),
                decorationsVarbit = "varbit.ent_totems_site_3_decorations",
                decayVarbit = "varbit.ent_totems_site_3_decay",
                pointsVarbit = "varbit.ent_totems_site_3_points",
                animalVarbits = listOf(
                    "varbit.ent_totems_site_3_animal_1",
                    "varbit.ent_totems_site_3_animal_2",
                    "varbit.ent_totems_site_3_animal_3",
                ),
                spiritVarbits = listOf(
                    "varbit.ent_totems_site_3_multianimal_a_1",
                    "varbit.ent_totems_site_3_multianimal_b_1",
                    "varbit.ent_totems_site_3_multianimal_c_1",
                    "varbit.ent_totems_site_3_multianimal_d_1",
                    "varbit.ent_totems_site_3_multianimal_e_1",
                ),
                trailBuffVarbit = "varbit.ent_totems_site_3_trail_buff_active",
                totem = CoordGrid(1385, 3274, 0),
                offeringsTile = CoordGrid(1385, 3275, 0),
                entTile = CoordGrid(1385, 3276, 0),
                spiritTiles = listOf(
                    CoordGrid(1384, 3271, 0),
                    CoordGrid(1382, 3281, 0),
                    CoordGrid(1392, 3267, 0),
                    CoordGrid(1390, 3275, 0),
                    CoordGrid(1384, 3277, 0),
                ),
                scenery = listOf(
                    CoordGrid(1360, 3290, 0),
                    CoordGrid(1356, 3290, 0),
                    CoordGrid(1355, 3294, 0),
                ),
                toScenery = listOf(
                    CoordGrid(1350, 3319, 0),
                    CoordGrid(1351, 3318, 0),
                    CoordGrid(1353, 3316, 0),
                    CoordGrid(1353, 3312, 0),
                    CoordGrid(1354, 3310, 0),
                    CoordGrid(1354, 3302, 0),
                    CoordGrid(1354, 3300, 0),
                    CoordGrid(1357, 3297, 0),
                    CoordGrid(1357, 3293, 0),
                    CoordGrid(1358, 3292, 0),
                ),
                sceneryTick = 45,
                toTotem = listOf(
                    CoordGrid(1363, 3292, 0),
                    CoordGrid(1366, 3289, 0),
                    CoordGrid(1367, 3289, 0),
                    CoordGrid(1368, 3290, 0),
                    CoordGrid(1375, 3290, 0),
                    CoordGrid(1378, 3287, 0),
                    CoordGrid(1378, 3285, 0),
                    CoordGrid(1381, 3282, 0),
                    CoordGrid(1381, 3281, 0),
                    CoordGrid(1383, 3279, 0),
                    CoordGrid(1385, 3277, 0),
                ),
            )
            site(
                "dbrow.vale_totems_site_4",
                base = "loc.ent_totems_site_4_base",
                offerings = "loc.ent_totems_site_4_offerings",
                ent = "npc.ent_totems_ent_destination_4",
                spirits = listOf(
                    "npc.ent_totems_site_4_animal_a_1",
                    "npc.ent_totems_site_4_animal_b_1",
                    "npc.ent_totems_site_4_animal_c_1",
                    "npc.ent_totems_site_4_animal_d_1",
                    "npc.ent_totems_site_4_animal_e_1",
                ),
                baseVarbit = "varbit.ent_totems_site_4_base",
                carvedVarbit = "varbit.ent_totems_site_4_base_carved",
                partVarbits = listOf(
                    "varbit.ent_totems_site_4_low",
                    "varbit.ent_totems_site_4_mid",
                    "varbit.ent_totems_site_4_top",
                ),
                decorationsVarbit = "varbit.ent_totems_site_4_decorations",
                decayVarbit = "varbit.ent_totems_site_4_decay",
                pointsVarbit = "varbit.ent_totems_site_4_points",
                animalVarbits = listOf(
                    "varbit.ent_totems_site_4_animal_1",
                    "varbit.ent_totems_site_4_animal_2",
                    "varbit.ent_totems_site_4_animal_3",
                ),
                spiritVarbits = listOf(
                    "varbit.ent_totems_site_4_multianimal_a_1",
                    "varbit.ent_totems_site_4_multianimal_b_1",
                    "varbit.ent_totems_site_4_multianimal_c_1",
                    "varbit.ent_totems_site_4_multianimal_d_1",
                    "varbit.ent_totems_site_4_multianimal_e_1",
                ),
                trailBuffVarbit = "varbit.ent_totems_site_4_trail_buff_active",
                totem = CoordGrid(1413, 3286, 0),
                offeringsTile = CoordGrid(1412, 3286, 0),
                entTile = CoordGrid(1410, 3286, 0),
                spiritTiles = listOf(
                    CoordGrid(1410, 3286, 0),
                    CoordGrid(1412, 3292, 0),
                    CoordGrid(1406, 3289, 0),
                    CoordGrid(1409, 3289, 0),
                    CoordGrid(1412, 3289, 0),
                ),
                scenery = listOf(
                    CoordGrid(1408, 3294, 0),
                    CoordGrid(1403, 3298, 0),
                    CoordGrid(1404, 3293, 0),
                ),
                toScenery = listOf(
                    CoordGrid(1385, 3277, 0),
                    CoordGrid(1384, 3279, 0),
                    CoordGrid(1382, 3281, 0),
                    CoordGrid(1382, 3282, 0),
                    CoordGrid(1381, 3283, 0),
                    CoordGrid(1381, 3285, 0),
                    CoordGrid(1379, 3287, 0),
                    CoordGrid(1379, 3291, 0),
                    CoordGrid(1384, 3296, 0),
                    CoordGrid(1397, 3296, 0),
                    CoordGrid(1398, 3297, 0),
                    CoordGrid(1398, 3298, 0),
                    CoordGrid(1398, 3299, 0),
                    CoordGrid(1399, 3300, 0),
                    CoordGrid(1405, 3300, 0),
                    CoordGrid(1407, 3298, 0),
                ),
                sceneryTick = 58,
                toTotem = listOf(
                    CoordGrid(1408, 3298, 0),
                    CoordGrid(1409, 3298, 0),
                    CoordGrid(1412, 3295, 0),
                    CoordGrid(1412, 3290, 0),
                    CoordGrid(1410, 3288, 0),
                ),
            )
            site(
                "dbrow.vale_totems_site_5",
                base = "loc.ent_totems_site_5_base",
                offerings = "loc.ent_totems_site_5_offerings",
                ent = "npc.ent_totems_ent_destination_5",
                spirits = listOf(
                    "npc.ent_totems_site_5_animal_a_1",
                    "npc.ent_totems_site_5_animal_b_1",
                    "npc.ent_totems_site_5_animal_c_1",
                    "npc.ent_totems_site_5_animal_d_1",
                    "npc.ent_totems_site_5_animal_e_1",
                ),
                baseVarbit = "varbit.ent_totems_site_5_base",
                carvedVarbit = "varbit.ent_totems_site_5_base_carved",
                partVarbits = listOf(
                    "varbit.ent_totems_site_5_low",
                    "varbit.ent_totems_site_5_mid",
                    "varbit.ent_totems_site_5_top",
                ),
                decorationsVarbit = "varbit.ent_totems_site_5_decorations",
                decayVarbit = "varbit.ent_totems_site_5_decay",
                pointsVarbit = "varbit.ent_totems_site_5_points",
                animalVarbits = listOf(
                    "varbit.ent_totems_site_5_animal_1",
                    "varbit.ent_totems_site_5_animal_2",
                    "varbit.ent_totems_site_5_animal_3",
                ),
                spiritVarbits = listOf(
                    "varbit.ent_totems_site_5_multianimal_a_1",
                    "varbit.ent_totems_site_5_multianimal_b_1",
                    "varbit.ent_totems_site_5_multianimal_c_1",
                    "varbit.ent_totems_site_5_multianimal_d_1",
                    "varbit.ent_totems_site_5_multianimal_e_1",
                ),
                trailBuffVarbit = "varbit.ent_totems_site_5_trail_buff_active",
                totem = CoordGrid(1438, 3305, 0),
                offeringsTile = CoordGrid(1438, 3306, 0),
                entTile = CoordGrid(1437, 3307, 0),
                spiritTiles = listOf(
                    CoordGrid(1435, 3302, 0),
                    CoordGrid(1437, 3310, 0),
                    CoordGrid(1442, 3302, 0),
                    CoordGrid(1442, 3307, 0),
                    CoordGrid(1433, 3306, 0),
                ),
                scenery = listOf(
                    CoordGrid(1425, 3309, 0),
                    CoordGrid(1426, 3305, 0),
                    CoordGrid(1421, 3303, 0),
                ),
                toScenery = listOf(
                    CoordGrid(1410, 3289, 0),
                    CoordGrid(1412, 3289, 0),
                    CoordGrid(1414, 3291, 0),
                    CoordGrid(1418, 3295, 0),
                    CoordGrid(1418, 3297, 0),
                    CoordGrid(1419, 3298, 0),
                    CoordGrid(1419, 3308, 0),
                    CoordGrid(1421, 3308, 0),
                    CoordGrid(1422, 3309, 0),
                ),
                sceneryTick = 42,
                toTotem = listOf(
                    CoordGrid(1422, 3318, 0),
                    CoordGrid(1429, 3318, 0),
                    CoordGrid(1430, 3317, 0),
                    CoordGrid(1436, 3317, 0),
                    CoordGrid(1436, 3315, 0),
                    CoordGrid(1437, 3314, 0),
                    CoordGrid(1437, 3309, 0),
                ),
            )
            site(
                "dbrow.vale_totems_site_6",
                base = "loc.ent_totems_site_6_base",
                offerings = "loc.ent_totems_site_6_offerings",
                ent = "npc.ent_totems_ent_destination_6",
                spirits = listOf(
                    "npc.ent_totems_site_6_animal_a_1",
                    "npc.ent_totems_site_6_animal_b_1",
                    "npc.ent_totems_site_6_animal_c_1",
                    "npc.ent_totems_site_6_animal_d_1",
                    "npc.ent_totems_site_6_animal_e_1",
                ),
                baseVarbit = "varbit.ent_totems_site_6_base",
                carvedVarbit = "varbit.ent_totems_site_6_base_carved",
                partVarbits = listOf(
                    "varbit.ent_totems_site_6_low",
                    "varbit.ent_totems_site_6_mid",
                    "varbit.ent_totems_site_6_top",
                ),
                decorationsVarbit = "varbit.ent_totems_site_6_decorations",
                decayVarbit = "varbit.ent_totems_site_6_decay",
                pointsVarbit = "varbit.ent_totems_site_6_points",
                animalVarbits = listOf(
                    "varbit.ent_totems_site_6_animal_1",
                    "varbit.ent_totems_site_6_animal_2",
                    "varbit.ent_totems_site_6_animal_3",
                ),
                spiritVarbits = listOf(
                    "varbit.ent_totems_site_6_multianimal_a_1",
                    "varbit.ent_totems_site_6_multianimal_b_1",
                    "varbit.ent_totems_site_6_multianimal_c_1",
                    "varbit.ent_totems_site_6_multianimal_d_1",
                    "varbit.ent_totems_site_6_multianimal_e_1",
                ),
                trailBuffVarbit = "varbit.ent_totems_site_6_trail_buff_active",
                totem = CoordGrid(1477, 3332, 0),
                offeringsTile = CoordGrid(1478, 3332, 0),
                entTile = CoordGrid(1479, 3332, 0),
                spiritTiles = listOf(
                    CoordGrid(1479, 3329, 0),
                    CoordGrid(1470, 3339, 0),
                    CoordGrid(1484, 3325, 0),
                    CoordGrid(1479, 3325, 0),
                    CoordGrid(1483, 3329, 0),
                ),
                scenery = listOf(
                    CoordGrid(1465, 3315, 0),
                    CoordGrid(1467, 3308, 0),
                    CoordGrid(1470, 3310, 0),
                ),
                toScenery = listOf(
                    CoordGrid(1437, 3314, 0),
                    CoordGrid(1438, 3315, 0),
                    CoordGrid(1443, 3315, 0),
                    CoordGrid(1445, 3315, 0),
                    CoordGrid(1446, 3315, 0),
                    CoordGrid(1447, 3314, 0),
                    CoordGrid(1448, 3314, 0),
                    CoordGrid(1450, 3312, 0),
                    CoordGrid(1468, 3312, 0),
                ),
                sceneryTick = 52,
                toTotem = listOf(
                    CoordGrid(1468, 3313, 0),
                    CoordGrid(1469, 3315, 0),
                    CoordGrid(1470, 3317, 0),
                    CoordGrid(1470, 3319, 0),
                    CoordGrid(1472, 3321, 0),
                    CoordGrid(1474, 3322, 0),
                    CoordGrid(1476, 3324, 0),
                    CoordGrid(1477, 3325, 0),
                    CoordGrid(1479, 3325, 0),
                    CoordGrid(1479, 3330, 0),
                ),
            )
            site(
                "dbrow.vale_totems_site_7",
                base = "loc.ent_totems_site_7_base",
                offerings = "loc.ent_totems_site_7_offerings",
                ent = "npc.ent_totems_ent_destination_7",
                spirits = listOf(
                    "npc.ent_totems_site_7_animal_a_1",
                    "npc.ent_totems_site_7_animal_b_1",
                    "npc.ent_totems_site_7_animal_c_1",
                    "npc.ent_totems_site_7_animal_d_1",
                    "npc.ent_totems_site_7_animal_e_1",
                ),
                baseVarbit = "varbit.ent_totems_site_7_base",
                carvedVarbit = "varbit.ent_totems_site_7_base_carved",
                partVarbits = listOf(
                    "varbit.ent_totems_site_7_low",
                    "varbit.ent_totems_site_7_mid",
                    "varbit.ent_totems_site_7_top",
                ),
                decorationsVarbit = "varbit.ent_totems_site_7_decorations",
                decayVarbit = "varbit.ent_totems_site_7_decay",
                pointsVarbit = "varbit.ent_totems_site_7_points",
                animalVarbits = listOf(
                    "varbit.ent_totems_site_7_animal_1",
                    "varbit.ent_totems_site_7_animal_2",
                    "varbit.ent_totems_site_7_animal_3",
                ),
                spiritVarbits = listOf(
                    "varbit.ent_totems_site_7_multianimal_a_1",
                    "varbit.ent_totems_site_7_multianimal_b_1",
                    "varbit.ent_totems_site_7_multianimal_c_1",
                    "varbit.ent_totems_site_7_multianimal_d_1",
                    "varbit.ent_totems_site_7_multianimal_e_1",
                ),
                trailBuffVarbit = "varbit.ent_totems_site_7_trail_buff_active",
                totem = CoordGrid(1453, 3341, 0),
                offeringsTile = CoordGrid(1452, 3341, 0),
                entTile = CoordGrid(1450, 3341, 0),
                spiritTiles = listOf(
                    CoordGrid(1450, 3340, 0),
                    CoordGrid(1446, 3345, 0),
                    CoordGrid(1446, 3342, 0),
                    CoordGrid(1453, 3338, 0),
                    CoordGrid(1448, 3341, 0),
                ),
                scenery = listOf(
                    CoordGrid(1433, 3334, 0),
                    CoordGrid(1432, 3330, 0),
                    CoordGrid(1438, 3330, 0),
                ),
                toScenery = listOf(
                    CoordGrid(1479, 3325, 0),
                    CoordGrid(1477, 3325, 0),
                    CoordGrid(1475, 3323, 0),
                    CoordGrid(1473, 3322, 0),
                    CoordGrid(1472, 3320, 0),
                    CoordGrid(1470, 3320, 0),
                    CoordGrid(1468, 3319, 0),
                    CoordGrid(1466, 3319, 0),
                    CoordGrid(1464, 3321, 0),
                    CoordGrid(1463, 3322, 0),
                    CoordGrid(1454, 3322, 0),
                    CoordGrid(1450, 3326, 0),
                    CoordGrid(1449, 3327, 0),
                    CoordGrid(1438, 3327, 0),
                    CoordGrid(1436, 3329, 0),
                    CoordGrid(1436, 3332, 0),
                ),
                sceneryTick = 55,
                toTotem = listOf(
                    CoordGrid(1435, 3333, 0),
                    CoordGrid(1435, 3343, 0),
                    CoordGrid(1435, 3344, 0),
                    CoordGrid(1436, 3345, 0),
                    CoordGrid(1442, 3345, 0),
                    CoordGrid(1446, 3341, 0),
                    CoordGrid(1448, 3341, 0),
                ),
            )
            site(
                "dbrow.vale_totems_site_8",
                base = "loc.ent_totems_site_8_base",
                offerings = "loc.ent_totems_site_8_offerings",
                ent = "npc.ent_totems_ent_destination_8",
                spirits = listOf(
                    "npc.ent_totems_site_8_animal_a_1",
                    "npc.ent_totems_site_8_animal_b_1",
                    "npc.ent_totems_site_8_animal_c_1",
                    "npc.ent_totems_site_8_animal_d_1",
                    "npc.ent_totems_site_8_animal_e_1",
                ),
                baseVarbit = "varbit.ent_totems_site_8_base",
                carvedVarbit = "varbit.ent_totems_site_8_base_carved",
                partVarbits = listOf(
                    "varbit.ent_totems_site_8_low",
                    "varbit.ent_totems_site_8_mid",
                    "varbit.ent_totems_site_8_top",
                ),
                decorationsVarbit = "varbit.ent_totems_site_8_decorations",
                decayVarbit = "varbit.ent_totems_site_8_decay",
                pointsVarbit = "varbit.ent_totems_site_8_points",
                animalVarbits = listOf(
                    "varbit.ent_totems_site_8_animal_1",
                    "varbit.ent_totems_site_8_animal_2",
                    "varbit.ent_totems_site_8_animal_3",
                ),
                spiritVarbits = listOf(
                    "varbit.ent_totems_site_8_multianimal_a_1",
                    "varbit.ent_totems_site_8_multianimal_b_1",
                    "varbit.ent_totems_site_8_multianimal_c_1",
                    "varbit.ent_totems_site_8_multianimal_d_1",
                    "varbit.ent_totems_site_8_multianimal_e_1",
                ),
                trailBuffVarbit = "varbit.ent_totems_site_8_trail_buff_active",
                totem = CoordGrid(1398, 3329, 0),
                offeringsTile = CoordGrid(1398, 3330, 0),
                entTile = CoordGrid(1398, 3331, 0),
                spiritTiles = listOf(
                    CoordGrid(1395, 3326, 0),
                    CoordGrid(1395, 3336, 0),
                    CoordGrid(1405, 3331, 0),
                    CoordGrid(1401, 3330, 0),
                    CoordGrid(1403, 3335, 0),
                ),
                scenery = listOf(
                    CoordGrid(1415, 3335, 0),
                    CoordGrid(1414, 3333, 0),
                    CoordGrid(1410, 3335, 0),
                ),
                toScenery = listOf(
                    CoordGrid(1446, 3341, 0),
                    CoordGrid(1442, 3345, 0),
                    CoordGrid(1429, 3345, 0),
                    CoordGrid(1428, 3346, 0),
                    CoordGrid(1426, 3346, 0),
                    CoordGrid(1425, 3345, 0),
                    CoordGrid(1422, 3345, 0),
                    CoordGrid(1420, 3344, 0),
                    CoordGrid(1413, 3337, 0),
                ),
                sceneryTick = 52,
                toTotem = listOf(
                    CoordGrid(1408, 3337, 0),
                    CoordGrid(1408, 3336, 0),
                    CoordGrid(1407, 3334, 0),
                    CoordGrid(1405, 3332, 0),
                    CoordGrid(1402, 3332, 0),
                    CoordGrid(1400, 3330, 0),
                ),
            )
        }

    fun woods() =
        dbTable("dbtable.vale_totems_woods", serverOnly = true) {
            column("name", WOOD_NAME, VarType.STRING)
            column("logs", WOOD_LOGS, VarType.OBJ)
            column("stage", WOOD_STAGE, VarType.INT)
            column("level", WOOD_LEVEL, VarType.INT)
            column("carve_xp_tenths", WOOD_CARVE_XP_TENTHS, VarType.INT)
            column("decorate_xp_tenths", WOOD_DECORATE_XP_TENTHS, VarType.INT)
            column("visits", WOOD_VISITS, VarType.INT)
            column("offerings", WOOD_OFFERINGS, VarType.INT)
            column("decorations", WOOD_DECORATIONS, VarType.OBJ)
            column("decoration_levels", WOOD_DECORATION_LEVELS, VarType.INT)

            fun wood(
                row: String,
                name: String,
                logs: String,
                stage: Int,
                level: Int,
                carveXpTenths: Int,
                decorateXpTenths: Int,
                visits: Int,
                offerings: List<Int>,
                decorations: List<Pair<String, Int>>,
            ) {
                row(row) {
                    column(WOOD_NAME, name)
                    columnRSCM(WOOD_LOGS, logs)
                    column(WOOD_STAGE, stage)
                    column(WOOD_LEVEL, level)
                    column(WOOD_CARVE_XP_TENTHS, carveXpTenths)
                    column(WOOD_DECORATE_XP_TENTHS, decorateXpTenths)
                    column(WOOD_VISITS, visits)
                    column(WOOD_OFFERINGS, *offerings.toTypedArray())
                    columnRSCM(WOOD_DECORATIONS, *decorations.map { it.first }.toTypedArray())
                    column(WOOD_DECORATION_LEVELS, *decorations.map { it.second }.toTypedArray())
                }
            }

            wood(
                "dbrow.vale_totems_wood_oak",
                name = "oak",
                logs = "obj.oak_logs",
                stage = 1,
                level = 20,
                carveXpTenths = 125,
                decorateXpTenths = 512,
                visits = 2,
                offerings = listOf(2, 4, 6, 8, 10),
                decorations = listOf(
                    "obj.unstrung_oak_shortbow" to 20,
                    "obj.oak_shortbow" to 20,
                    "obj.xbows_crossbow_stock_oak" to 24,
                    "obj.unstrung_oak_longbow" to 25,
                    "obj.oak_longbow" to 25,
                    "obj.oak_shield" to 27,
                ),
            )
            wood(
                "dbrow.vale_totems_wood_willow",
                name = "willow",
                logs = "obj.willow_logs",
                stage = 2,
                level = 35,
                carveXpTenths = 317,
                decorateXpTenths = 1269,
                visits = 3,
                offerings = listOf(2, 4, 6, 8, 10),
                decorations = listOf(
                    "obj.unstrung_willow_shortbow" to 35,
                    "obj.willow_shortbow" to 35,
                    "obj.xbows_crossbow_stock_willow" to 39,
                    "obj.unstrung_willow_longbow" to 40,
                    "obj.willow_longbow" to 40,
                    "obj.willow_shield" to 42,
                ),
            )
            wood(
                "dbrow.vale_totems_wood_maple",
                name = "maple",
                logs = "obj.maple_logs",
                stage = 3,
                level = 50,
                carveXpTenths = 508,
                decorateXpTenths = 2010,
                visits = 4,
                offerings = listOf(2, 4, 6, 8, 10),
                decorations = listOf(
                    "obj.unstrung_maple_shortbow" to 50,
                    "obj.maple_shortbow" to 50,
                    "obj.xbows_crossbow_stock_maple" to 54,
                    "obj.unstrung_maple_longbow" to 55,
                    "obj.maple_longbow" to 55,
                    "obj.maple_shield" to 57,
                ),
            )
            wood(
                "dbrow.vale_totems_wood_yew",
                name = "yew",
                logs = "obj.yew_logs",
                stage = 4,
                level = 65,
                carveXpTenths = 826,
                decorateXpTenths = 3262,
                visits = 5,
                offerings = listOf(3, 5, 8, 10, 13),
                decorations = listOf(
                    "obj.unstrung_yew_shortbow" to 65,
                    "obj.yew_shortbow" to 65,
                    "obj.xbows_crossbow_stock_yew" to 69,
                    "obj.unstrung_yew_longbow" to 70,
                    "obj.yew_longbow" to 70,
                    "obj.yew_shield" to 72,
                ),
            )
            wood(
                "dbrow.vale_totems_wood_magic",
                name = "magic",
                logs = "obj.magic_logs",
                stage = 5,
                level = 80,
                carveXpTenths = 1561,
                decorateXpTenths = 6198,
                visits = 6,
                offerings = listOf(3, 6, 9, 12, 15),
                decorations = listOf(
                    "obj.unstrung_magic_shortbow" to 80,
                    "obj.magic_shortbow" to 80,
                    "obj.xbows_crossbow_stock_magic" to 84,
                    "obj.unstrung_magic_longbow" to 85,
                    "obj.magic_longbow" to 85,
                    "obj.magic_shield" to 87,
                ),
            )
            wood(
                "dbrow.vale_totems_wood_redwood",
                name = "redwood",
                logs = "obj.redwood_logs",
                stage = 6,
                level = 90,
                carveXpTenths = 2213,
                decorateXpTenths = 7255,
                visits = 7,
                offerings = listOf(3, 6, 9, 12, 15),
                decorations = listOf(
                    "obj.redwood_hiking_staff" to 90,
                    "obj.redwood_shield" to 92,
                ),
            )
        }

    fun spirits() =
        dbTable("dbtable.vale_totems_spirits", serverOnly = true) {
            column("name", SPIRIT_NAME, VarType.STRING)
            column("stage", SPIRIT_STAGE, VarType.INT)
            column("icon", SPIRIT_ICON, VarType.OBJ)
            column("carved_icon", SPIRIT_CARVED_ICON, VarType.OBJ)
            column("spawn_seq", SPIRIT_SPAWN_SEQ, VarType.SEQ)
            column("despawn_seq", SPIRIT_DESPAWN_SEQ, VarType.SEQ)
            column("spawn_spot", SPIRIT_SPAWN_SPOT, VarType.INT)
            column("despawn_spot", SPIRIT_DESPAWN_SPOT, VarType.INT)
            column("cutscene_npc", SPIRIT_CUTSCENE_NPC, VarType.NPC)

            fun spirit(
                row: String,
                name: String,
                stage: Int,
                icon: String,
                carvedIcon: String,
                spawnSeq: String,
                despawnSeq: String,
                spawnSpot: String,
                despawnSpot: String,
                cutsceneNpc: String,
            ) {
                row(row) {
                    column(SPIRIT_NAME, name)
                    column(SPIRIT_STAGE, stage)
                    columnRSCM(SPIRIT_ICON, icon)
                    columnRSCM(SPIRIT_CARVED_ICON, carvedIcon)
                    columnRSCM(SPIRIT_SPAWN_SEQ, spawnSeq)
                    columnRSCM(SPIRIT_DESPAWN_SEQ, despawnSeq)
                    columnRSCM(SPIRIT_SPAWN_SPOT, spawnSpot)
                    columnRSCM(SPIRIT_DESPAWN_SPOT, despawnSpot)
                    columnRSCM(SPIRIT_CUTSCENE_NPC, cutsceneNpc)
                }
            }

            spirit(
                "dbrow.vale_totems_spirit_bison",
                name = "Buffalo",
                stage = 10,
                icon = "obj.ent_totems_animal_icon_a",
                carvedIcon = "obj.ent_totems_animal_icon_a_disabled",
                spawnSeq = "seq.npc_nature_spirit_bison_spawn",
                despawnSeq = "seq.npc_nature_spirit_bison_despawn",
                spawnSpot = "spotanim.vfx_nature_spirit_bison_spawn",
                despawnSpot = "spotanim.vfx_nature_spirit_bison_despawn",
                cutsceneNpc = "npc.ent_totems_animal_a_cs",
            )
            spirit(
                "dbrow.vale_totems_spirit_jaguar",
                name = "Jaguar",
                stage = 11,
                icon = "obj.ent_totems_animal_icon_b",
                carvedIcon = "obj.ent_totems_animal_icon_b_disabled",
                spawnSeq = "seq.npc_nature_spirit_jaguar_spawn",
                despawnSeq = "seq.npc_nature_spirit_jaguar_despawn",
                spawnSpot = "spotanim.vfx_nature_spirit_jaguar_spawn",
                despawnSpot = "spotanim.vfx_nature_spirit_jaguar_despawn",
                cutsceneNpc = "npc.ent_totems_animal_b_cs",
            )
            spirit(
                "dbrow.vale_totems_spirit_eagle",
                name = "Eagle",
                stage = 12,
                icon = "obj.ent_totems_animal_icon_c",
                carvedIcon = "obj.ent_totems_animal_icon_c_disabled",
                spawnSeq = "seq.npc_nature_spirit_eagle_spawn",
                despawnSeq = "seq.npc_nature_spirit_eagle_despawn",
                spawnSpot = "spotanim.vfx_nature_spirit_eagle_spawn",
                despawnSpot = "spotanim.vfx_nature_spirit_eagle_despawn",
                cutsceneNpc = "npc.ent_totems_animal_c_cs",
            )
            spirit(
                "dbrow.vale_totems_spirit_snake",
                name = "Snake",
                stage = 13,
                icon = "obj.ent_totems_animal_icon_d",
                carvedIcon = "obj.ent_totems_animal_icon_d_disabled",
                spawnSeq = "seq.npc_nature_spirit_snake_spawn",
                despawnSeq = "seq.npc_nature_spirit_snake_despawn",
                spawnSpot = "spotanim.vfx_nature_spirit_snake_spawn",
                despawnSpot = "spotanim.vfx_nature_spirit_snake_despawn",
                cutsceneNpc = "npc.ent_totems_animal_d_cs",
            )
            spirit(
                "dbrow.vale_totems_spirit_scorpion",
                name = "Scorpion",
                stage = 14,
                icon = "obj.ent_totems_animal_icon_e",
                carvedIcon = "obj.ent_totems_animal_icon_e_disabled",
                spawnSeq = "seq.npc_nature_spirit_scorpion_spawn",
                despawnSeq = "seq.npc_nature_spirit_scorpion_despawn",
                spawnSpot = "spotanim.vfx_nature_spirit_scorpion_spawn",
                despawnSpot = "spotanim.vfx_nature_spirit_scorpion_despawn",
                cutsceneNpc = "npc.ent_totems_animal_e_cs",
            )
        }

    /** The offering uniques Ranulph takes back for Vale Research Points. */
    fun tradeIns() =
        dbTable("dbtable.vale_totems_trade_ins", serverOnly = true) {
            column("reward", TRADE_IN_REWARD, VarType.OBJ)
            column("points", TRADE_IN_POINTS, VarType.INT)

            fun tradeIn(row: String, reward: String, points: Int) {
                row(row) {
                    columnRSCM(TRADE_IN_REWARD, reward)
                    column(TRADE_IN_POINTS, points)
                }
            }

            tradeIn("dbrow.vale_totems_trade_in_knife", "obj.fletching_knife", points = 175)
            tradeIn("dbrow.vale_totems_trade_in_spool", "obj.bowstring_spool", points = 125)
            tradeIn("dbrow.vale_totems_trade_in_mask", "obj.greenman_mask", points = 125)
        }

    private fun DBRowBuilder.columnCoords(id: Int, coords: List<CoordGrid>) {
        column(id, *coords.map { it.packed }.toTypedArray())
    }
}

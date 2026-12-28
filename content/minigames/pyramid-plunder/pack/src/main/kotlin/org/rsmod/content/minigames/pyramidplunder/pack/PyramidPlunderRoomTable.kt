package org.rsmod.content.minigames.pyramidplunder.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType
import dev.openrune.pack.columnCoord
import org.rsmod.map.CoordGrid

object PyramidPlunderRoomTable {
    const val COL_NUMBER = 0
    const val COL_LEVEL = 1
    const val COL_ENTRY = 2
    const val COL_SOUTH_WEST = 3
    const val COL_NORTH_EAST = 4
    const val COL_TRAP_SOUTH_WEST = 5
    const val COL_TRAP_NORTH_EAST = 6
    const val COL_URN_XP = 7
    const val COL_SNAKE_CHECK_XP = 8
    const val COL_CHEST_XP = 9
    const val COL_DOOR_XP = 10
    const val COL_SARCOPHAGUS_XP = 11
    const val COL_ROCKY_CHANCE = 12

    fun rooms(): DBTable =
        dbTable("dbtable.pyramid_plunder_room", serverOnly = true) {
            column("number", COL_NUMBER, VarType.INT)
            column("level", COL_LEVEL, VarType.INT)
            column("entry", COL_ENTRY, VarType.COORDGRID)
            column("south_west", COL_SOUTH_WEST, VarType.COORDGRID)
            column("north_east", COL_NORTH_EAST, VarType.COORDGRID)
            column("trap_south_west", COL_TRAP_SOUTH_WEST, VarType.COORDGRID)
            column("trap_north_east", COL_TRAP_NORTH_EAST, VarType.COORDGRID)
            column("urn_xp", COL_URN_XP, VarType.INT)
            column("snake_check_xp", COL_SNAKE_CHECK_XP, VarType.INT)
            column("chest_xp", COL_CHEST_XP, VarType.INT)
            column("door_xp", COL_DOOR_XP, VarType.INT)
            column("sarcophagus_xp", COL_SARCOPHAGUS_XP, VarType.INT)
            column("rocky_chance", COL_ROCKY_CHANCE, VarType.INT)

            fun room(
                row: String,
                number: Int,
                level: Int,
                entry: CoordGrid,
                bounds: Pair<CoordGrid, CoordGrid>,
                trap: Pair<CoordGrid, CoordGrid>,
                urnXp: Int,
                snakeCheckXp: Int,
                chestXp: Int,
                doorXp: Int,
                sarcophagusXp: Int,
                rockyChance: Int,
            ) =
                row(row) {
                    column(COL_NUMBER, number)
                    column(COL_LEVEL, level)
                    columnCoord(COL_ENTRY, entry)
                    columnCoord(COL_SOUTH_WEST, bounds.first)
                    columnCoord(COL_NORTH_EAST, bounds.second)
                    columnCoord(COL_TRAP_SOUTH_WEST, trap.first)
                    columnCoord(COL_TRAP_NORTH_EAST, trap.second)
                    column(COL_URN_XP, urnXp)
                    column(COL_SNAKE_CHECK_XP, snakeCheckXp)
                    column(COL_CHEST_XP, chestXp)
                    column(COL_DOOR_XP, doorXp)
                    column(COL_SARCOPHAGUS_XP, sarcophagusXp)
                    column(COL_ROCKY_CHANCE, rockyChance)
                }

            room(
                row = "dbrow.pyramid_plunder_room_1",
                number = 1,
                level = 21,
                entry = CoordGrid(1927, 4477),
                bounds = CoordGrid(1920, 4463) to CoordGrid(1935, 4479),
                trap = CoordGrid(1926, 4472) to CoordGrid(1929, 4473),
                urnXp = 60,
                snakeCheckXp = 20,
                chestXp = 40,
                doorXp = 40,
                sarcophagusXp = 20,
                rockyChance = 41355,
            )
            room(
                row = "dbrow.pyramid_plunder_room_2",
                number = 2,
                level = 31,
                entry = CoordGrid(1954, 4477),
                bounds = CoordGrid(1948, 4462) to CoordGrid(1961, 4479),
                trap = CoordGrid(1953, 4473) to CoordGrid(1956, 4474),
                urnXp = 90,
                snakeCheckXp = 30,
                chestXp = 60,
                doorXp = 60,
                sarcophagusXp = 30,
                rockyChance = 29540,
            )
            room(
                row = "dbrow.pyramid_plunder_room_3",
                number = 3,
                level = 41,
                entry = CoordGrid(1977, 4471),
                bounds = CoordGrid(1968, 4453) to CoordGrid(1981, 4473),
                trap = CoordGrid(1975, 4465) to CoordGrid(1978, 4466),
                urnXp = 150,
                snakeCheckXp = 50,
                chestXp = 100,
                doorXp = 100,
                sarcophagusXp = 50,
                rockyChance = 25847,
            )
            room(
                row = "dbrow.pyramid_plunder_room_4",
                number = 4,
                level = 51,
                entry = CoordGrid(1927, 4453),
                bounds = CoordGrid(1927, 4447) to CoordGrid(1943, 4460),
                trap = CoordGrid(1930, 4451) to CoordGrid(1931, 4454),
                urnXp = 215,
                snakeCheckXp = 70,
                chestXp = 140,
                doorXp = 140,
                sarcophagusXp = 70,
                rockyChance = 20678,
            )
            room(
                row = "dbrow.pyramid_plunder_room_5",
                number = 5,
                level = 61,
                entry = CoordGrid(1965, 4444),
                bounds = CoordGrid(1951, 4443) to CoordGrid(1967, 4456),
                trap = CoordGrid(1961, 4443) to CoordGrid(1962, 4446),
                urnXp = 300,
                snakeCheckXp = 100,
                chestXp = 200,
                doorXp = 200,
                sarcophagusXp = 100,
                rockyChance = 20678,
            )
            room(
                row = "dbrow.pyramid_plunder_room_6",
                number = 6,
                level = 71,
                entry = CoordGrid(1927, 4424),
                bounds = CoordGrid(1922, 4422) to CoordGrid(1932, 4441),
                trap = CoordGrid(1925, 4427) to CoordGrid(1928, 4428),
                urnXp = 450,
                snakeCheckXp = 150,
                chestXp = 300,
                doorXp = 300,
                sarcophagusXp = 150,
                rockyChance = 20678,
            )
            room(
                row = "dbrow.pyramid_plunder_room_7",
                number = 7,
                level = 81,
                entry = CoordGrid(1943, 4421),
                bounds = CoordGrid(1942, 4419) to CoordGrid(1956, 4434),
                trap = CoordGrid(1943, 4424) to CoordGrid(1946, 4425),
                urnXp = 675,
                snakeCheckXp = 225,
                chestXp = 450,
                doorXp = 450,
                sarcophagusXp = 225,
                rockyChance = 10339,
            )
            room(
                row = "dbrow.pyramid_plunder_room_8",
                number = 8,
                level = 91,
                entry = CoordGrid(1974, 4420),
                bounds = CoordGrid(1966, 4418) to CoordGrid(1980, 4438),
                trap = CoordGrid(1973, 4423) to CoordGrid(1976, 4424),
                urnXp = 825,
                snakeCheckXp = 275,
                chestXp = 550,
                doorXp = 0,
                sarcophagusXp = 275,
                rockyChance = 6893,
            )
        }
}

package org.rsmod.content.raids.cox.layout

import kotlin.random.Random

enum class CoxRoomKind {
    Start,
    End,
    Scavengers,
    Combat,
    Farming,
    Puzzle,
}

/** Each room's 4x4-zone block on the cache's raid map: its zone row and the level it sits on. */
enum class CoxRoomType(val zoneZ: Int, val level: Int, val kind: CoxRoomKind) {
    FloorEndDownstairs(644, 0, CoxRoomKind.End),
    FloorStartUpstairs(712, 0, CoxRoomKind.Start),
    RaidStart(648, 0, CoxRoomKind.Start),
    SmallScavengerRunt(652, 0, CoxRoomKind.Scavengers),
    LizardmenShaman(656, 0, CoxRoomKind.Combat),
    VasaNistirio(660, 0, CoxRoomKind.Combat),
    Vanguard(664, 0, CoxRoomKind.Combat),
    IceDemon(668, 0, CoxRoomKind.Puzzle),
    CreatureKeeper(672, 0, CoxRoomKind.Puzzle),
    ResourcesA(680, 0, CoxRoomKind.Farming),
    LargeScavengerBeast(652, 1, CoxRoomKind.Scavengers),
    DarkAltarRoom(656, 1, CoxRoomKind.Combat),
    Tekton(660, 1, CoxRoomKind.Combat),
    Muttadiles(664, 1, CoxRoomKind.Combat),
    DeathlyRoom(668, 1, CoxRoomKind.Puzzle),
    ResourcesB(680, 1, CoxRoomKind.Farming),
    Guardians(656, 2, CoxRoomKind.Combat),
    Vespula(660, 2, CoxRoomKind.Combat),
    CrabPuzzle(668, 2, CoxRoomKind.Puzzle),
}

/** The way the path runs; its ordinal is the clockwise rotation a room entered this way is copied with. */
enum class CoxDirection(val dx: Int, val dz: Int) {
    North(0, 1),
    East(1, 0),
    South(0, -1),
    West(-1, 0);

    val left: CoxDirection
        get() = entries[(ordinal + 3) % 4]
}

/**
 * A room laid on the raid's grid: the way the path enters it (the rotation it is copied with) and
 * which of the cache's three versions it uses (the path turning left, straight on, or right).
 */
data class CoxPlacedRoom(
    val type: CoxRoomType,
    val gridX: Int,
    val gridZ: Int,
    val entry: CoxDirection,
    val variant: Int,
    val sourceZoneZ: Int = type.zoneZ,
) {
    val rotation: Int
        get() = entry.ordinal

    val sourceZoneX: Int
        get() = CoxLayouts.VARIANT_ZONE_X[variant]
}

data class CoxLayout(val pattern: String?, val challenge: Boolean, val floors: List<List<CoxPlacedRoom>>) {
    val rooms: List<CoxPlacedRoom>
        get() = floors.flatten()
}

enum class CoxLayoutPool {
    Small,
    Large,
    Full,
}

/**
 * How a raid's rooms are drawn and laid out. rsprox captures and the Wiki give the patterns, the
 * two combat rotations and Challenge Mode's fixed floors; how rooms are drawn from them is an
 * estimate.
 */
object CoxLayouts {
    const val ROOM_ZONES = 4
    val VARIANT_ZONE_X = listOf(408, 412, 416)
    const val MIDDLE_END_ZONE_Z = 640
    val FLOOR_LEVELS = listOf(3, 2, 1)
    private const val LARGE_FLOOR_ROOMS = 8
    private const val PALETTE_START = 7

    private val SCAVENGER_ROOMS = listOf(CoxRoomType.SmallScavengerRunt, CoxRoomType.LargeScavengerBeast)
    private val FARMING_ROOMS = listOf(CoxRoomType.ResourcesA, CoxRoomType.ResourcesB)
    private val PUZZLE_ROOMS =
        listOf(
            CoxRoomType.IceDemon,
            CoxRoomType.CreatureKeeper,
            CoxRoomType.DeathlyRoom,
            CoxRoomType.CrabPuzzle,
        )

    val BOSS_ROTATIONS =
        listOf(
            listOf(
                CoxRoomType.Tekton,
                CoxRoomType.VasaNistirio,
                CoxRoomType.Guardians,
                CoxRoomType.DarkAltarRoom,
                CoxRoomType.LizardmenShaman,
                CoxRoomType.Muttadiles,
                CoxRoomType.Vanguard,
                CoxRoomType.Vespula,
            ),
            listOf(
                CoxRoomType.Tekton,
                CoxRoomType.Muttadiles,
                CoxRoomType.Guardians,
                CoxRoomType.Vespula,
                CoxRoomType.LizardmenShaman,
                CoxRoomType.VasaNistirio,
                CoxRoomType.Vanguard,
                CoxRoomType.DarkAltarRoom,
            ),
        )

    /** Room kinds (# start, * end, S scavengers, C combat, F farming, P puzzle), then the way into each. */
    val LAYOUT_CODES =
        listOf(
            "#FSCCP*#PCSCF* - #WNWSWN#ESEENW",
            "#FSCCS*#PCPSF* - #WSEEEN#WSWNWS",
            "#FSCPC*#CSCPF* - #WNWWSE#EENWWW",
            "#SCCFC*#PSCSF* - #EEENWW#WSEEEN",
            "#SCCFP*#CCSPF* - #NESEEN#WSWNWS",
            "#SCFCP*#CCSPF* - #ESEENW#ESWWNW",
            "#SCFCP*#CSCFS* - #ENEESW#ENWWSW",
            "#SCFPC*#CSPCF* - #WSWWNE#WSEENE",
            "#SCFPC*#PCCSF* - #WSEENE#WWWSEE",
            "#SCFPC*#SCPCF* - #NESENE#WSWWNE",
            "#SCPFC*#CCPSF* - #NWWWSE#WNEESE",
            "#SCPFC*#CSPCF* - #NEEESW#WWNEEE",
            "#SCPFC*#CSPSF* - #WWSEEE#NWSWWN",
            "#SCSPF*#CCSPF* - #ESWWNW#ESENES",
            "#SFCCP*#CSCPF* - #WNEESE#NWSWWN",
            "#SFCCS*#PCPSF* - #ENWWSW#ENESEN",
            "#SPCFC*#CSPCF* - #WWNEEE#WSWNWS",
            "#SPCFC*#SCCPF* - #ESENES#WWWNEE",
            "#SPSFP*#CCCSF* - #NWSWWN#ESEENW",
            "#SCFCP*#CSCPF* - #ENESEN#WWWSEE",
            "#SCPFC*#PCSCF* - #WNEEES#NWSWNW",
            "#FSPCC*#PSCCF* - #WWWSEE#ENWWSW",
            "#FSCCP*#PCSCF* - #ENWWWS#NEESEN",
            "#SCPFC*#CCSSF* - #NEESEN#WSWWNE",
            "#SFCCPC*#PCSCPF* - #WSEENES#WWWNEEE",
            "#SCFCPC*#CPPCSF* - #ESWWNWS#NESENES",
            "#SCCFPC*#CPCSPF* - #NESEENW#ESWWNWS",
        )

    /** Challenge Mode's fixed floors (Wiki): each room and the way the path leaves it. */
    private val CHALLENGE_FLOORS =
        listOf(
            listOf(
                CoxRoomType.RaidStart to CoxDirection.West,
                CoxRoomType.Tekton to CoxDirection.West,
                CoxRoomType.CrabPuzzle to CoxDirection.North,
                CoxRoomType.SmallScavengerRunt to CoxDirection.East,
                CoxRoomType.IceDemon to CoxDirection.East,
                CoxRoomType.LizardmenShaman to CoxDirection.East,
                CoxRoomType.ResourcesB to CoxDirection.South,
                CoxRoomType.FloorEndDownstairs to CoxDirection.South,
            ),
            listOf(
                CoxRoomType.FloorStartUpstairs to CoxDirection.West,
                CoxRoomType.Vanguard to CoxDirection.West,
                CoxRoomType.CreatureKeeper to CoxDirection.West,
                CoxRoomType.SmallScavengerRunt to CoxDirection.North,
                CoxRoomType.Vespula to CoxDirection.East,
                CoxRoomType.ResourcesA to CoxDirection.East,
                CoxRoomType.DeathlyRoom to CoxDirection.East,
                CoxRoomType.FloorEndDownstairs to CoxDirection.East,
            ),
            listOf(
                CoxRoomType.FloorStartUpstairs to CoxDirection.West,
                CoxRoomType.Guardians to CoxDirection.West,
                CoxRoomType.VasaNistirio to CoxDirection.West,
                CoxRoomType.SmallScavengerRunt to CoxDirection.South,
                CoxRoomType.DarkAltarRoom to CoxDirection.East,
                CoxRoomType.Muttadiles to CoxDirection.East,
                CoxRoomType.ResourcesB to CoxDirection.East,
                CoxRoomType.FloorEndDownstairs to CoxDirection.East,
            ),
        )

    data class PatternRoom(val kind: CoxRoomKind, val direction: CoxDirection?)

    data class Pattern(val code: String, val rooms: List<PatternRoom>) {
        val isLarge: Boolean
            get() = rooms.size == 2 * LARGE_FLOOR_ROOMS
    }

    val PATTERNS: List<Pattern> = LAYOUT_CODES.map { Pattern(it, parse(it)) }

    fun parse(code: String): List<PatternRoom> {
        val (kinds, directions) = code.split(" - ")
        return kinds.mapIndexed { index, char ->
            val kind =
                when (char) {
                    '#' -> CoxRoomKind.Start
                    '*' -> CoxRoomKind.End
                    'S' -> CoxRoomKind.Scavengers
                    'C' -> CoxRoomKind.Combat
                    'F' -> CoxRoomKind.Farming
                    else -> CoxRoomKind.Puzzle
                }
            val direction =
                when (directions.getOrNull(index)) {
                    'N' -> CoxDirection.North
                    'E' -> CoxDirection.East
                    'S' -> CoxDirection.South
                    'W' -> CoxDirection.West
                    else -> null
                }
            PatternRoom(kind, direction)
        }
    }

    data class DrawnRoom(val type: CoxRoomType, val direction: CoxDirection?)

    fun forPool(pool: CoxLayoutPool, challenge: Boolean, random: Random): CoxLayout =
        when {
            challenge -> fullLayout(challenge = true)
            pool == CoxLayoutPool.Full -> fullLayout(challenge = false)
            pool == CoxLayoutPool.Large -> normalLayout(random, PATTERNS.filter { it.isLarge })
            else -> normalLayout(random, PATTERNS.filterNot { it.isLarge })
        }

    /** A pattern's rooms, drawn and split into its two floors. */
    fun drawRooms(pattern: Pattern, random: Random): List<List<DrawnRoom>> {
        val forward = BOSS_ROTATIONS[random.nextInt(BOSS_ROTATIONS.size)]
        val rotation = if (random.nextBoolean()) forward else forward.reversed()
        val combatCount = pattern.rooms.count { it.kind == CoxRoomKind.Combat }
        val start = random.nextInt(rotation.size)
        val combat = ArrayDeque(List(combatCount) { rotation[(start + it) % rotation.size] })
        val puzzles = PUZZLE_ROOMS.toMutableList()
        repeat(2) { puzzles.removeAt(random.nextInt(puzzles.size)) }
        val pools =
            mapOf(
                CoxRoomKind.Scavengers to SCAVENGER_ROOMS.toMutableList(),
                CoxRoomKind.Farming to FARMING_ROOMS.toMutableList(),
                CoxRoomKind.Puzzle to puzzles,
            )
        val all =
            mapOf(
                CoxRoomKind.Scavengers to SCAVENGER_ROOMS,
                CoxRoomKind.Farming to FARMING_ROOMS,
                CoxRoomKind.Puzzle to PUZZLE_ROOMS,
            )
        val rooms =
            pattern.rooms.mapIndexed { index, (kind, direction) ->
                val type =
                    when (kind) {
                        CoxRoomKind.Start ->
                            if (index == 0) CoxRoomType.RaidStart else CoxRoomType.FloorStartUpstairs
                        CoxRoomKind.End -> CoxRoomType.FloorEndDownstairs
                        CoxRoomKind.Combat -> combat.removeFirst()
                        else -> {
                            val pool = pools.getValue(kind)
                            if (pool.isNotEmpty()) pool.removeAt(random.nextInt(pool.size))
                            else all.getValue(kind).let { it[random.nextInt(it.size)] }
                        }
                    }
                DrawnRoom(type, direction)
            }
        val half = rooms.size / 2
        return listOf(rooms.subList(0, half), rooms.subList(half, rooms.size))
    }

    fun normalLayout(random: Random, patterns: List<Pattern>): CoxLayout {
        val pattern = patterns[random.nextInt(patterns.size)]
        val floors =
            drawRooms(pattern, random).mapIndexed { floor, rooms ->
                val first =
                    when (rooms.getOrNull(1)?.direction) {
                        CoxDirection.West -> CoxDirection.West
                        CoxDirection.North -> CoxDirection.North
                        else -> CoxDirection.East
                    }
                val palette = Palette(first)
                rooms.forEachIndexed { index, room ->
                    val leave = rooms.getOrNull(index + 1)?.direction ?: CoxDirection.South
                    palette.add(room.type, leave, lastFloor = floor == 1)
                }
                palette.cropped()
            }
        return CoxLayout(pattern.code, challenge = false, floors)
    }

    fun fullLayout(challenge: Boolean): CoxLayout {
        val floors =
            CHALLENGE_FLOORS.mapIndexed { floor, rooms ->
                val palette = Palette(CoxDirection.North)
                for ((type, leave) in rooms) {
                    palette.add(type, leave, lastFloor = floor == CHALLENGE_FLOORS.lastIndex)
                }
                val laid = palette.cropped()
                if (floor == 1) {
                    laid.map {
                        if (it.type == CoxRoomType.FloorEndDownstairs) {
                            it.copy(sourceZoneZ = MIDDLE_END_ZONE_Z)
                        } else {
                            it
                        }
                    }
                } else {
                    laid
                }
            }
        return CoxLayout(pattern = null, challenge = challenge, floors)
    }

    /** The layout's size in zones. */
    fun zoneSize(layout: CoxLayout): Pair<Int, Int> {
        val width = layout.rooms.maxOf { (it.gridX + 1) * ROOM_ZONES }
        val length = layout.rooms.maxOf { (it.gridZ + 1) * ROOM_ZONES }
        return width to length
    }

    private class Palette(private var lastDirection: CoxDirection) {
        private var x = PALETTE_START
        private var z = PALETTE_START
        private val rooms = mutableListOf<CoxPlacedRoom>()

        fun add(type: CoxRoomType, leave: CoxDirection, lastFloor: Boolean) {
            val placed =
                when (type) {
                    CoxRoomType.RaidStart -> {
                        val variant =
                            when (leave) {
                                CoxDirection.West -> 0
                                CoxDirection.North -> 1
                                else -> 2
                            }
                        CoxPlacedRoom(type, x, z, CoxDirection.North, variant)
                    }
                    CoxRoomType.FloorEndDownstairs ->
                        CoxPlacedRoom(type, x, z, lastDirection, if (lastFloor) 1 else 0)
                    else -> {
                        val variant =
                            when (leave) {
                                lastDirection -> 1
                                lastDirection.left -> 0
                                else -> 2
                            }
                        CoxPlacedRoom(type, x, z, lastDirection, variant)
                    }
                }
            rooms += placed
            x += leave.dx
            z += leave.dz
            lastDirection = leave
        }

        fun cropped(): List<CoxPlacedRoom> {
            val minX = rooms.minOf { it.gridX }
            val minZ = rooms.minOf { it.gridZ }
            return rooms.map { it.copy(gridX = it.gridX - minX, gridZ = it.gridZ - minZ) }
        }
    }
}

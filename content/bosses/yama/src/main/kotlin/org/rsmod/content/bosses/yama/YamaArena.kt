package org.rsmod.content.bosses.yama

import org.rsmod.game.loc.LocAngle
import org.rsmod.map.CoordGrid

internal object YamaVarns {
    const val ELEMENT = "varn.yama_element"
    const val SINCE_SPECIAL = "varn.yama_since_special"
    const val HAZARD = "varn.yama_hazard"
    const val SHADOW_SPECIALS_TO_FLARE = "varn.yama_shadow_specials_to_flare"
    const val FLARE_CURSOR = "varn.yama_flare_cursor"
    const val TURN = "varn.yama_turn"
    const val RESIST = "varn.yama_resist"
    const val FIRE_IMMUNE_UNTIL = "varn.yama_fire_immune_until"
    const val SHADOW_IMMUNE_UNTIL = "varn.yama_shadow_immune_until"
    const val FIRE_REARM_AT = "varn.yama_fire_rearm_at"
    const val SHADOW_REARM_AT = "varn.yama_shadow_rearm_at"
    const val GLYPH_THRONE_WEST = "varn.yama_glyph_throne_west"
    const val GLYPH_THRONE_EAST = "varn.yama_glyph_throne_east"
    const val GLYPH_SOUTH = "varn.yama_glyph_south"
    const val GLYPH_WEST = "varn.yama_glyph_west"
    const val GLYPH_EAST = "varn.yama_glyph_east"
    const val STREAK_ROWS = "varn.yama_streak_rows"
    const val FLARE_DAMAGE = "varn.yama_flare_damage"
}

/** Static domain coordinates; the instance copy is resolved through the instance manager. */
internal object YamaArena {
    val YAMA_SPAWN = CoordGrid(1501, 10076, 0)
    const val YAMA_SIZE = 5

    val THRONE = CoordGrid(1500, 10089, 0)
    val ARRIVAL = CoordGrid(1503, 10050, 0)
    val RETURN_TILE = CoordGrid(1504, 10086, 0)
    val LOOT_TILE = CoordGrid(1503, 10088, 0)

    val FIREWALL =
        listOf(
            CoordGrid(1502, 10067, 0) to LocAngle.West,
            CoordGrid(1503, 10067, 0) to LocAngle.South,
            CoordGrid(1504, 10067, 0) to LocAngle.North,
        )

    /** The throne pair and the south glyph take the phase's first special element; the sides the other. */
    val GLYPHS =
        listOf(
            Glyph(YamaVarns.GLYPH_THRONE_WEST, dx = -4, dz = 8, throneSide = true),
            Glyph(YamaVarns.GLYPH_THRONE_EAST, dx = 6, dz = 8, throneSide = true),
            Glyph(YamaVarns.GLYPH_SOUTH, dx = 1, dz = -4, throneSide = true),
            Glyph(YamaVarns.GLYPH_WEST, dx = -6, dz = 1, throneSide = false),
            Glyph(YamaVarns.GLYPH_EAST, dx = 8, dz = 1, throneSide = false),
        )

    /** Walkable arena floor as `dz to dx range` rows, relative to Yama's spawn tile. */
    val FLOOR_ROWS: List<Pair<Int, IntRange>> =
        listOf(
            -8 to -1..5,
            -7 to -8..11,
            -6 to -11..12,
            -5 to -11..12,
            -4 to -11..13,
            -3 to -10..14,
            -2 to -12..15,
            -1 to -11..13,
            0 to -11..13,
            1 to -11..13,
            2 to -10..13,
            3 to -10..14,
            4 to -10..14,
            5 to -11..14,
            6 to -11..14,
            7 to -11..14,
            8 to -10..15,
            9 to -11..15,
            10 to -9..-9,
            10 to -6..14,
            11 to -4..9,
            12 to -3..6,
            14 to -1..6,
            15 to -2..6,
            16 to -2..6,
            17 to -2..6,
        )

    /** Rows a fire streak can run along; it starts one tile past the row's end unless overridden here. */
    val STREAK_ROWS = -8..12
    val STREAK_EAST_START = mapOf(-8 to -13)
    val STREAK_WEST_START = mapOf(12 to 18)

    /** Void flare tiles (south-west tile), taken in this order and wrapping round across the fight. */
    val FLARE_TILES = listOf(9 to 5, -3 to -3, -6 to 5, 6 to -3)

    const val DOMAIN_REGION = 5789
    const val ARENA_REGION = 6045
}

/** A 3x3 glyph loc; [dx]/[dz] place its south-west tile relative to Yama's spawn tile. */
internal data class Glyph(val varn: String, val dx: Int, val dz: Int, val throneSide: Boolean)

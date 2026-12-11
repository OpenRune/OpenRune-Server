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
}

/** Static domain coordinates; the instance copy is resolved through the instance manager. */
internal object YamaArena {
    val YAMA_SPAWN = CoordGrid(1501, 10076, 0)
    const val YAMA_SIZE = 5

    val THRONE = CoordGrid(1500, 10089, 0)
    val ARRIVAL = CoordGrid(1503, 10050, 0)

    val FIREWALL =
        listOf(
            CoordGrid(1502, 10067, 0) to LocAngle.West,
            CoordGrid(1503, 10067, 0) to LocAngle.South,
            CoordGrid(1504, 10067, 0) to LocAngle.North,
        )

    const val DOMAIN_REGION = 5789
    const val ARENA_REGION = 6045
}

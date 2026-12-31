package org.rsmod.content.bosses.muspah

/** Where a lightning cloud appears, relative to the boss's spawn tile, and how it drifts each tick. */
internal class CloudStart(val x: Int, val z: Int, val driftX: Int, val driftZ: Int)

/** One stop of the lightning teleport, relative to the boss's spawn tile. */
internal class TeleportStop(val x: Int, val z: Int, val clouds: IntRange, val starts: List<CloudStart>)

/** The stops of the lightning teleport in order; the boss runs through them more than twice. */
internal val TELEPORT_ROUTE: List<TeleportStop> =
    listOf(
        TeleportStop(
            x = 10,
            z = -1,
            clouds = 0..1,
            starts =
                drifting(-1, 0, 8 to -2, 8 to -1, 8 to 0, 8 to 1, 8 to 2, 8 to 3, 8 to 4) +
                    drifting(-1, -1, 8 to -3),
        ),
        TeleportStop(x = -4, z = 5, clouds = 1..3, starts = drifting(1, -1, 1 to 3, 2 to 3, 2 to 4)),
        TeleportStop(
            x = 1,
            z = -9,
            clouds = 1..4,
            starts =
                drifting(1, 0, 6 to -9, 6 to -8, 6 to -7, 3 to -10, 4 to -10, 5 to -10) +
                    drifting(0, 1, 1 to -4, 2 to -4, 3 to -4, 4 to -4, 5 to -5, 0 to -5, 0 to -6, 6 to -3) +
                    drifting(-1, 0, -1 to -9, -1 to -8) +
                    drifting(0, 0, 1 to -11),
        ),
        TeleportStop(x = 8, z = 5, clouds = 2..3, starts = drifting(-1, -1, 6 to 3, 7 to 3, 6 to 4)),
        TeleportStop(
            x = -6,
            z = -1,
            clouds = 2..4,
            starts =
                drifting(1, 0, 0 to -2, -4 to -2, -3 to -2, -2 to -2, -1 to -1, -1 to 0, -1 to 1) +
                    drifting(0, 1, -7 to 2, -6 to 4, -5 to 4, -4 to 4, -3 to 4, -2 to 3) +
                    drifting(0, -1, -6 to -3) +
                    drifting(1, -1, 0 to -3) +
                    drifting(0, 0, -8 to -1, -8 to 0, -7 to 3),
        ),
        TeleportStop(x = 7, z = -7, clouds = 0..3, starts = drifting(-1, 1, 5 to -2, 5 to -1, 6 to -1)),
        TeleportStop(
            x = 2,
            z = 4,
            clouds = 0..1,
            starts = drifting(0, -1, 1 to 2, 2 to 2, 3 to 2, 4 to 2, 5 to 2, 6 to 2, 7 to 2) + drifting(-1, -1, 0 to 2),
        ),
        TeleportStop(x = -5, z = -8, clouds = 0..2, starts = drifting(1, 1, 0 to -2, 1 to -2, 1 to -3)),
    )

private fun drifting(driftX: Int, driftZ: Int, vararg tiles: Pair<Int, Int>): List<CloudStart> =
    tiles.map { (x, z) -> CloudStart(x, z, driftX, driftZ) }

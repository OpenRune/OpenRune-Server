package org.rsmod.content.raids.tob.raid

import org.rsmod.map.CoordGrid

/**
 * The Theatre's rooms at their real-map tiles, which the raid's instance resolves (tsps
 * `Shared.TheatreOfBlood.js` `ROOMS`). Arrivals are captured except Sotetseg's and Verzik's; orator
 * tiles, spectator corners and jail alcoves are tsps estimates.
 */
enum class TobRoom(
    val wave: Int,
    val title: String,
    val music: String,
    val entrance: CoordGrid,
    val orator: Orator? = null,
    val jails: List<CoordGrid> = emptyList(),
    val chest: Placed? = null,
    val exit: Placed? = null,
) {
    Maiden(
        wave = 1,
        title = "The Maiden of Sugadinti",
        music = "midi.maiden_ambience",
        entrance = CoordGrid(3220, 4460, 0),
        orator = Orator("loc.tob_male_orator", CoordGrid(3192, 4447, 0), angle = 0),
        jails = tiles(0, 3166 to 4460, 3167 to 4460, 3166 to 4433, 3167 to 4433),
    ),
    Bloat(
        wave = 2,
        title = "The Pestilent Bloat",
        music = "midi.pestilent_bloat_ambience",
        entrance = CoordGrid(3322, 4448, 0),
        orator = Orator("loc.tob_female_orator", CoordGrid(3309, 4445, 0), angle = 2),
        jails = tiles(0, 3295 to 4459, 3296 to 4459, 3295 to 4436, 3296 to 4436),
        chest = Placed(CoordGrid(3269, 4449, 0), angle = 3),
    ),
    Nylocas(
        wave = 3,
        title = "The Nylocas",
        music = "midi.nylocas_ambience",
        entrance = CoordGrid(3295, 4283, 0),
        orator = Orator("loc.tob_male_orator", CoordGrid(3296, 4262, 0), angle = 0),
        jails = tiles(0, 3290 to 4257, 3287 to 4254, 3287 to 4243, 3304 to 4243),
    ),
    Sotetseg(
        wave = 4,
        title = "Sotetseg",
        music = "midi.sotetseg_ambience",
        entrance = CoordGrid(3279, 4293, 0),
        orator = Orator("loc.tob_male_orator", CoordGrid(3281, 4301, 0), angle = 1),
        jails = tiles(0, 3270 to 4313, 3270 to 4314, 3289 to 4313, 3289 to 4314),
        chest = Placed(CoordGrid(3281, 4293, 0), angle = 2),
    ),
    Xarpus(
        wave = 5,
        title = "Xarpus",
        music = "midi.xarpus_ambience",
        entrance = CoordGrid(3170, 4375, 1),
        orator = Orator("loc.tob_male_orator", CoordGrid(3169, 4376, 1), angle = 2),
        jails = tiles(1, 3157 to 4383, 3157 to 4391, 3183 to 4383, 3183 to 4387, 3183 to 4391),
    ),
    Verzik(
        wave = 6,
        title = "The Final Challenge",
        music = "midi.verzik_ambience",
        entrance = CoordGrid(3168, 4303, 0),
        jails = tiles(0, 3157 to 4325, 3159 to 4325, 3161 to 4325, 3175 to 4325, 3177 to 4325),
        exit = Placed(CoordGrid(3167, 4324, 0), angle = 0),
    ),
    Vault(
        wave = 7,
        title = "Verzik Vitur's Vault",
        music = "midi.verzik_defeated",
        entrance = CoordGrid(3237, 4307, 0),
    );

    val next: TobRoom?
        get() = entries.getOrNull(ordinal + 1)

    class Orator(val loc: String, val coords: CoordGrid, val angle: Int)

    class Placed(val coords: CoordGrid, val angle: Int)

    companion object {
        /** Outside the Theatre's entrance in Ver Sinhaza (tsps estimate). */
        val OUTSIDE = CoordGrid(3677, 3217, 0)

        /** The south-west corner of the Theatre's map squares (3136, 4224), in zones. */
        const val ZONE_X = 392
        const val ZONE_Z = 528
        const val ZONE_LENGTH = 32
    }
}

private fun tiles(level: Int, vararg tiles: Pair<Int, Int>): List<CoordGrid> =
    tiles.map { (x, z) -> CoordGrid(x, z, level) }

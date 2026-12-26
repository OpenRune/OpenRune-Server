package org.rsmod.content.skills.sailing

/**
 * Construction XP for building a boat part, which the cache doesn't hold: the OSRS Wiki's, from
 */
public object BoatPartXp {
    private val CORE: Map<BoatType, Map<BoatPart, IntArray>> =
        mapOf(
            BoatType.Raft to
                mapOf(
                    BoatPart.Hull to intArrayOf(19, 27, 41, 46, 70, 84, 93),
                    BoatPart.Sails to intArrayOf(20, 28, 41, 55, 85, 152, 175),
                    BoatPart.Helm to intArrayOf(76, 160, 260, 400, 480, 650, 780),
                ),
            BoatType.Skiff to
                mapOf(
                    BoatPart.Hull to intArrayOf(128, 238, 345, 588, 881, 1771, 2839),
                    BoatPart.Keel to intArrayOf(100, 200, 311, 511, 761, 1511, 2511),
                    BoatPart.Sails to intArrayOf(24, 36, 49, 70, 110, 197, 231),
                    BoatPart.Helm to intArrayOf(114, 240, 390, 600, 720, 975, 1410),
                ),
            BoatType.Sloop to
                mapOf(
                    BoatPart.Hull to intArrayOf(199, 373, 538, 919, 1380, 2779, 4474),
                    BoatPart.Keel to intArrayOf(160, 320, 491, 811, 1211, 2411, 4011),
                    BoatPart.Sails to intArrayOf(31, 46, 65, 90, 139, 250, 291),
                    BoatPart.Helm to intArrayOf(152, 320, 520, 800, 960, 1300, 1560),
                ),
        )

    /** A painted trim: 10 on a skiff, 20 on a sloop (Wiki: trims). */
    private val TRIM: Map<BoatType, Int> = mapOf(BoatType.Skiff to 10, BoatType.Sloop to 20)

    private const val FLAG = 34
    private const val BRAZIER = 1373

    /** A plain sail gives 1, any other pattern 10 (Wiki: Sail patterns). */
    private const val PLAIN_PATTERN = 1
    private const val PATTERN = 10

    public fun of(type: BoatType, option: PartOption): Double =
        when (option.part) {
            BoatPart.Trim -> if (option.index < BoatParts.UNPAINTED_TRIMS) 0 else TRIM[type] ?: 0
            BoatPart.Flag -> FLAG
            BoatPart.Brazier -> BRAZIER
            BoatPart.Pattern -> if (option.index == 0) PLAIN_PATTERN else PATTERN
            else -> CORE[type]?.get(option.part)?.getOrNull(option.index) ?: 0
        }.toDouble()
}

package org.rsmod.content.minigames.roguesden

/**
 * Nine dials on a grid of three by three. They are geared together: turning one drags the dials
 * next to it a quarter the other way. The door opens once all of them point up.
 *
 * How they are geared follows from the wiki's picture of a door after its first three turns.
 */
internal class DialPuzzle(directions: List<Int>) {
    /** Where the dials point, row by row, in clockwise quarters from the top. */
    private val directions = directions.toIntArray()

    val solved: Boolean
        get() = directions.all { it == UP }

    init {
        require(directions.size == DIALS)
    }

    operator fun get(dial: Int): Int = directions[dial]

    /** Turns [dial] a quarter and returns everything that moved. */
    fun turn(dial: Int, clockwise: Boolean): List<Turn> =
        (0 until DIALS).mapNotNull { other ->
            val apart = apart(dial, other)
            if (apart > 1) return@mapNotNull null
            val turn = Turn(other, directions[other], clockwise == (apart == 0))
            directions[other] = turn.to
            turn
        }

    private fun apart(dial: Int, other: Int): Int =
        Math.abs(dial / SIDE - other / SIDE) + Math.abs(dial % SIDE - other % SIDE)

    data class Turn(val dial: Int, val from: Int, val clockwise: Boolean) {
        val to: Int
            get() = (from + if (clockwise) 1 else QUARTERS - 1) % QUARTERS
    }

    companion object {
        const val DIALS = 9
        const val UP = 0
        private const val SIDE = 3
        private const val QUARTERS = 4
    }
}

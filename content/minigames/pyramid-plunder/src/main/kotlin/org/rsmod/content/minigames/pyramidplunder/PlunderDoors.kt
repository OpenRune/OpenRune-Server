package org.rsmod.content.minigames.pyramidplunder

import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.random.GameRandom
import org.rsmod.game.MapClock

/** Which doors lead onwards. The answer is the same for every player. */
@Singleton
class PlunderDoors
@Inject
constructor(private val random: GameRandom, private val clock: MapClock) {
    private val tombDoors = IntArray(PlunderRooms.count) { random.of(DOORS) }
    private var pyramidDoor = random.of(DOORS)
    private var pyramidTurnsAt = clock.cycle + PYRAMID_TURN_TICKS

    /** The entrance to the guardian's chamber, which moves as the pyramid turns. */
    fun pyramidDoor(): Int {
        if (clock.cycle >= pyramidTurnsAt) {
            pyramidDoor = random.of(DOORS)
            pyramidTurnsAt = clock.cycle + PYRAMID_TURN_TICKS
        }
        return pyramidDoor
    }

    fun tombDoor(room: Int): Int = tombDoors[room - 1]

    fun shuffleTombDoors() {
        for (index in tombDoors.indices) {
            tombDoors[index] = random.of(DOORS)
        }
    }

    companion object {
        const val DOORS = 4
        const val PYRAMID_TURN_TICKS = 2500
    }
}

package org.rsmod.content.bosses.zalcano

import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid

@Singleton
class ZalcanoArena
@Inject
constructor(
    private val locRepo: LocRepository,
    private val random: GameRandom,
) {
    private val rocks = mutableMapOf<ZalcanoRock, LocInfo>()

    var activeRock: ZalcanoRock? = null
        private set

    val activeRockLoc: LocInfo?
        get() = activeRock?.let { rocks[it] }

    fun isGlowing(coords: CoordGrid): Boolean = activeRockLoc?.coords == coords

    fun initialize() {
        if (rocks.isNotEmpty()) {
            return
        }
        val active = pickInitialRock()
        for (rock in ZalcanoRock.entries) {
            val loc = if (rock == active) ACTIVE_ROCK else PARTIAL_ROCK
            rocks[rock] =
                locRepo.add(
                    rock.coords,
                    loc,
                    Int.MAX_VALUE,
                    rock.angle,
                    LocShape.CentrepieceStraight,
                )
        }
        activeRock = active
    }

    fun swapActiveRock(deferPreviousPartial: Boolean = false): ZalcanoRock {
        if (rocks.isEmpty()) {
            initialize()
        }
        val previous = activeRock ?: pickInitialRock().also { activeRock = it }
        val next = pickRockExcept(previous)
        val previousLoc = rocks[previous] ?: error("Missing rock loc for $previous.")
        if (!deferPreviousPartial) {
            rocks[previous] =
                locRepo.add(
                    previousLoc.coords,
                    PARTIAL_ROCK,
                    Int.MAX_VALUE,
                    previous.angle,
                    LocShape.CentrepieceStraight,
                )
        }
        rocks[next] =
            locRepo.add(
                next.coords,
                ACTIVE_ROCK,
                Int.MAX_VALUE,
                next.angle,
                LocShape.CentrepieceStraight,
            )
        activeRock = next
        return next
    }

    fun resetForSpawn() {
        if (rocks.isEmpty()) {
            initialize()
            return
        }
        val active = pickInitialRock()
        for (rock in ZalcanoRock.entries) {
            val loc = rocks[rock] ?: continue
            rocks[rock] =
                locRepo.add(
                    loc.coords,
                    if (rock == active) ACTIVE_ROCK else PARTIAL_ROCK,
                    Int.MAX_VALUE,
                    rock.angle,
                    LocShape.CentrepieceStraight,
                )
        }
        activeRock = active
    }

    fun setDepleted() {
        for (rock in ZalcanoRock.entries) {
            val loc = rocks[rock] ?: continue
            rocks[rock] =
                locRepo.add(
                    loc.coords,
                    INACTIVE_ROCK,
                    Int.MAX_VALUE,
                    rock.angle,
                    LocShape.CentrepieceStraight,
                )
        }
        activeRock = null
    }

    fun setRockPartial(rock: ZalcanoRock) {
        if (activeRock == rock) {
            return
        }
        val loc = rocks[rock] ?: return
        rocks[rock] =
            locRepo.add(
                loc.coords,
                PARTIAL_ROCK,
                Int.MAX_VALUE,
                rock.angle,
                LocShape.CentrepieceStraight,
            )
    }

    private fun pickInitialRock(): ZalcanoRock =
        when (random.of(4)) {
            0, 1 -> ZalcanoRock.NORTH_EAST
            2 -> ZalcanoRock.SOUTH_EAST
            else -> ZalcanoRock.NORTH_WEST
        }

    private fun pickRockExcept(rock: ZalcanoRock): ZalcanoRock {
        val others = ZalcanoRock.entries.filter { it != rock }
        return random.pick(others)
    }

    enum class ZalcanoRock(val coords: CoordGrid, val angle: LocAngle) {
        SOUTH_EAST(CoordGrid(3040, 6040), LocAngle.West),
        SOUTH_WEST(CoordGrid(3025, 6040), LocAngle.North),
        NORTH_WEST(CoordGrid(3025, 6057), LocAngle.East),
        NORTH_EAST(CoordGrid(3040, 6057), LocAngle.South),
    }

    companion object {
        const val ACTIVE_ROCK = "loc.zalcano_rock_active"
        const val PARTIAL_ROCK = "loc.zalcano_rock_partial"
        const val INACTIVE_ROCK = "loc.zalcano_rock_inactive"

        val ARRIVAL = CoordGrid(3033, 6068)
        val BARRIER = CoordGrid(3033, 6062)
        val ALTAR = CoordGrid(3018, 6048)
        val FURNACE = CoordGrid(3046, 6048)
        val ENTRANCE = CoordGrid(3281, 6058)
    }
}

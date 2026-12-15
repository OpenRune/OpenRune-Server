package org.rsmod.api.game.process.npc.mode

import dev.openrune.types.MoveRestrict
import jakarta.inject.Inject
import org.rsmod.api.random.CoreRandom
import org.rsmod.api.random.GameRandom
import org.rsmod.game.entity.Npc
import org.rsmod.routefinder.collision.CollisionFlagMap

public class NpcWanderModeProcessor
@Inject
constructor(@CoreRandom private val random: GameRandom, private val collision: CollisionFlagMap) {
    private val Npc.shouldRespawn: Boolean
        get() = wanderIdleCycles >= RESPAWN_IDLE_REQUIREMENT

    public fun process(npc: Npc) {
        npc.updateIdleCycles()
        npc.processWander()
    }

    private fun Npc.updateIdleCycles() {
        if (hasMovedPreviousCycle) {
            wanderIdleCycles = 0
        } else {
            wanderIdleCycles++
        }
    }

    private fun Npc.processWander() {
        if (moveRestrict != MoveRestrict.NoMove && random.randomBoolean(8)) {
            val dest = random.of(spawnCoords, wanderRange)
            if (dest != coords) {
                walk(dest)
            }
        }
        if (shouldRespawn) {
            wanderIdleCycles = 0
            if (coords != spawnCoords) {
                teleport(collision, spawnCoords)
            }
        }
    }

    public companion object {
        public const val RESPAWN_IDLE_REQUIREMENT: Int = 500
    }
}

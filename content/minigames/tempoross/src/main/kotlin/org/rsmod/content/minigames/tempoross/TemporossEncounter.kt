package org.rsmod.content.minigames.tempoross

import org.rsmod.api.instances.InstanceId
import org.rsmod.content.minigames.tempoross.configs.TemporossConstants
import org.rsmod.game.entity.Npc
import org.rsmod.map.CoordGrid

class TemporossEncounter(val instanceId: InstanceId) {
    var phase: TemporossPhase = TemporossPhase.INTRO

    var solo: Boolean = false

    var startTick: Int = 0

    var startPlayers: Int = 1

    var enter: CoordGrid = CoordGrid.NULL

    var introEndTick: Int = 0

    var energyMax: Int = 0
    var energy: Int = 0
    var essenceMax: Int = 0
    var essence: Int = 0

    var storm: Int = 0

    var cycle: Int = 0

    var boss: Npc? = null

    val crateNpcs: MutableList<Npc> = mutableListOf()
    val fishingSpots: MutableList<Npc> = mutableListOf()
    val spiritPools: MutableList<Npc> = mutableListOf()
    val hosts: MutableList<Npc> = mutableListOf()

    val points: MutableMap<Long, Int> = HashMap()

    fun translate(source: CoordGrid): CoordGrid =
        CoordGrid(
            source.x + enter.x - TemporossConstants.ARENA_ENTER.x,
            source.z + enter.z - TemporossConstants.ARENA_ENTER.z,
            source.level,
        )

    fun pointsFor(playerId: Long): Int = points[playerId] ?: 0

    fun addPoints(playerId: Long, delta: Int) {
        require(delta >= 0)
        points[playerId] =
            (pointsFor(playerId).toLong() + delta).coerceAtMost(MAX_POINTS.toLong()).toInt()
    }

    companion object {
        const val MAX_POINTS: Int = 32_000
    }
}

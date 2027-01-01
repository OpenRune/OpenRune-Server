package org.rsmod.content.raids.toa.raid.encounter.scabaras.kephri

import org.rsmod.api.player.hit.queueHit
import org.rsmod.content.raids.toa.raid.encounter.ToaStage
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.game.movement.MoveSpeed
import org.rsmod.map.CoordGrid

internal class KephriAgile(private val room: KephriEncounter) {
    private val deps = room.raid.deps
    private val scarabs = ArrayList<Scarab>()

    private class Scarab(val npc: Npc, val activeCycle: Int) {
        var target: Player? = null
        var nextShot = activeCycle
        var fleeing = false
    }

    val count: Int
        get() = scarabs.size

    fun hatch(tile: CoordGrid) {
        val npc = room.spawn(KephriNpcs.AGILE_SCARAB, tile)
        npc.ignoreCombatInteractions = true
        npc.defaultMoveSpeed = MoveSpeed.Run
        npc.anim(KephriSeqs.SCARAB_SPAWN)
        scarabs += Scarab(npc, deps.mapClock.cycle + HATCH_TICKS)
    }

    fun clear() {
        for (scarab in scarabs) room.despawn(scarab.npc)
        scarabs.clear()
    }

    fun tick() {
        if (room.stage != ToaStage.STARTED || scarabs.isEmpty()) return
        val players = room.targets()
        for (scarab in scarabs.toList()) {
            val npc = scarab.npc
            if (!npc.isSlotAssigned || npc.hitpoints <= 0) {
                scarabs.remove(scarab)
            } else if (room.dung.hasPile(npc.coords)) {
                scarabs.remove(scarab)
                room.despawn(npc)
            } else if (deps.mapClock.cycle >= scarab.activeCycle) {
                act(scarab, players)
            }
        }
    }

    private fun act(scarab: Scarab, players: List<Player>) {
        val npc = scarab.npc
        val target = scarab.target?.takeIf { it in players } ?: pickTarget(scarab, players) ?: return
        val distance = npc.coords.chebyshevDistance(target.coords)
        if (distance <= SHOT_RANGE && deps.mapClock.cycle >= scarab.nextShot) shoot(scarab, target, distance)

        if (distance <= FLEE_RANGE) scarab.fleeing = true
        if (distance > SHOT_RANGE) scarab.fleeing = false
        when {
            scarab.fleeing -> npc.walk(awayFrom(npc.coords, target.coords))
            distance > SHOT_RANGE -> npc.walk(target.coords)
            else -> npc.abortRoute()
        }
    }

    private fun pickTarget(scarab: Scarab, players: List<Player>): Player? {
        val target = if (players.isEmpty()) null else players[deps.random.of(0, players.lastIndex)]
        scarab.target = target
        target?.let(scarab.npc::facePlayer)
        return target
    }

    private fun shoot(scarab: Scarab, target: Player, distance: Int) {
        val npc = scarab.npc
        scarab.nextShot = deps.mapClock.cycle + SHOT_SPEED
        npc.anim(KephriSeqs.SCARAB_ATTACK)
        deps.worldRepo.projAnim(
            projAnim(
                KephriSpots.SCARAB_SHOT,
                npc.coords,
                target.coords,
                SHOT_START_HEIGHT,
                SHOT_END_HEIGHT,
                SHOT_START_TIME,
                SHOT_FLIGHT_BASE + SHOT_FLIGHT_PER_TILE * distance,
                SHOT_ANGLE,
                SHOT_PROGRESS,
                target,
            )
        )
        // The raid level does not raise this scarab's stats.
        val landed = deps.accuracy.rollRangedAccuracy(npc, target, deps.random)
        val damage = if (landed) deps.random.of(0, SHOT_MAX_HIT) else 0
        target.queueHit(npc, SHOT_HIT_DELAY, HitType.Ranged, damage, deps.playerHitModifier)
    }

    private fun awayFrom(from: CoordGrid, target: CoordGrid): CoordGrid =
        from.translate(
            if (from.x <= target.x) -STEPS_PER_TICK else STEPS_PER_TICK,
            if (from.z <= target.z) -STEPS_PER_TICK else STEPS_PER_TICK,
        )

    private companion object {
        const val HATCH_TICKS = 4
        const val STEPS_PER_TICK = 2
        const val FLEE_RANGE = 4

        const val SHOT_RANGE = 6
        const val SHOT_SPEED = 4
        const val SHOT_MAX_HIT = 5
        const val SHOT_HIT_DELAY = 3
        const val SHOT_START_HEIGHT = 40
        const val SHOT_END_HEIGHT = 124
        const val SHOT_START_TIME = 60
        const val SHOT_FLIGHT_BASE = 50
        const val SHOT_FLIGHT_PER_TILE = 5
        const val SHOT_ANGLE = 16
        const val SHOT_PROGRESS = 64
    }
}

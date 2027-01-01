package org.rsmod.content.raids.toa.raid.encounter.scabaras.kephri

import dev.openrune.types.MoveRestrict
import kotlin.math.abs
import kotlin.math.min
import org.rsmod.content.raids.toa.raid.encounter.ToaStage
import org.rsmod.game.entity.Npc
import org.rsmod.game.movement.MoveSpeed
import org.rsmod.map.CoordGrid

internal class KephriSwarms(private val room: KephriEncounter) {
    private val deps = room.raid.deps
    private val swarms = ArrayList<Swarm>()
    private var anchor = 0
    private var spawning = false
    private var nextMedic = NEVER

    private class Swarm(
        val npc: Npc,
        val spawnedCycle: Int,
        val medic: Boolean = false,
        var spent: Boolean = false,
    )

    fun begin(stun: Int, guardians: Int, onEnd: () -> Unit) {
        spawning = true
        anchor = deps.random.of(0, ANCHORS.lastIndex)
        val overlords = room.raid.isActive("dbrow.toa_invocation_more_overlords")
        val count =
            when {
                stun == 1 -> if (overlords) FIRST_STUN_OVERLORDS else FIRST_STUN
                else -> if (overlords) SECOND_STUN_OVERLORDS else SECOND_STUN
            }
        room.schedule(FIRST_SWARM_DELAY + guardians) {
            next(index = 0, count, mayExtend = stun == 2, onEnd)
        }
    }

    private fun next(index: Int, count: Int, mayExtend: Boolean, onEnd: () -> Unit) {
        if (!spawning) return
        if (index == count) {
            if (mayExtend && room.shieldShare < EXTENSION_SHIELD) {
                next(index, count + EXTENSION, mayExtend = false, onEnd)
                return
            }
            spawning = false
            fade()
            onEnd()
            return
        }
        val triple = tripleEvery()
        spawn(triple = triple > 0 && (index + 1) % triple == 0)
        room.schedule(gapAfter(index)) { next(index + 1, count, mayExtend, onEnd) }
    }

    fun startMedic() {
        nextMedic =
            if (room.raid.isActive("dbrow.toa_invocation_medic")) deps.mapClock.cycle + MEDIC_INTERVAL else NEVER
    }

    fun tick() {
        if (room.stage != ToaStage.STARTED) return
        medicTick()
        swarms.removeIf { !it.npc.isSlotAssigned || it.npc.hitpoints <= 0 }
    }

    private fun medicTick() {
        val cycle = deps.mapClock.cycle
        if (nextMedic == NEVER || cycle < nextMedic) return
        nextMedic += MEDIC_INTERVAL
        if (!room.isStunned) spawnMedic()
    }

    fun clear() {
        nextMedic = NEVER
        spawning = false
        for (swarm in swarms) room.despawn(swarm.npc)
        swarms.clear()
    }

    fun spawnMedic() = spawn(triple = false, medic = true)

    private fun spawn(triple: Boolean, medic: Boolean = false) {
        val boss = room.kephri ?: return
        val span = ANCHORS[anchor]
        anchor = (anchor + deps.random.of(1, 2)) % ANCHORS.size
        val tiles =
            if (triple) span else listOf(span[deps.random.of(0, span.lastIndex)])
        for (tile in tiles) {
            val npc = room.spawn(KephriNpcs.SHIELD_SCARAB, room.coords(tile))
            npc.ignoreCombatInteractions = true
            // UNVERIFIED: no recording has Medic! on; the wiki has its swarms 50% slower.
            npc.defaultMoveSpeed = if (medic) MoveSpeed.Crawl else MoveSpeed.Walk
            npc.anim(KephriSeqs.SWARM_SPAWN)
            val swarm = Swarm(npc, deps.mapClock.cycle, medic)
            swarms += swarm
            room.schedule(WALK_DELAY) { approach(swarm, boss.kephriCentre) }
        }
    }

    private fun approach(swarm: Swarm, centre: CoordGrid) {
        val npc = swarm.npc
        if (swarm.spent || !npc.isSlotAssigned) return
        npc.walk(listOf(besideKephri(npc.coords, centre)), MoveRestrict.NoClip) {
            room.schedule(MERGE_DELAY) { merge(swarm) }
        }
    }

    private fun besideKephri(from: CoordGrid, centre: CoordGrid): CoordGrid {
        val sideways = abs(from.x - centre.x) > abs(from.z - centre.z)
        val reachX = if (sideways) ARRIVAL_DISTANCE else KephriCoords.CENTRE_OFFSET
        val reachZ = if (sideways) KephriCoords.CENTRE_OFFSET else ARRIVAL_DISTANCE
        return CoordGrid(
            from.x.coerceIn(centre.x - reachX, centre.x + reachX),
            from.z.coerceIn(centre.z - reachZ, centre.z + reachZ),
            from.level,
        )
    }

    private fun merge(swarm: Swarm) {
        val boss = room.kephri ?: return
        val npc = swarm.npc
        if (swarm.spent || !npc.isSlotAssigned || npc.hitpoints <= 0) return
        swarm.spent = true
        npc.anim(KephriSeqs.SWARM_INTEGRATE)
        deps.worldRepo.soundArea(npc.coords, KephriSynths.SWARM_ABSORB, radius = ABSORB_SOUND_RADIUS)
        val range = if (swarm.medic) MEDIC_RANGE else SHIELD_RANGE
        room.healKephri(boss.baseHitpointsLvl * deps.random.of(range.first, range.last) / PER_MILLE)
        room.schedule(MERGED_REMOVE_DELAY) { remove(npc) }
    }

    private fun fade() {
        for (swarm in swarms.toList()) {
            if (swarm.spent || swarm.medic) continue
            swarm.spent = true
            val age = deps.mapClock.cycle - swarm.spawnedCycle
            // One that has set out dies two ticks later, or when it would have merged.
            val delay = if (age <= WALK_DELAY) 0 else min(DEATH_DELAY, MERGE_AGE - age)
            if (delay <= 0) die(swarm.npc) else room.schedule(delay) { die(swarm.npc) }
        }
    }

    private fun die(npc: Npc) {
        if (!npc.isSlotAssigned || npc.hitpoints <= 0) return
        npc.anim(KephriSeqs.SWARM_DEATH)
        room.schedule(DEAD_REMOVE_DELAY) { remove(npc) }
    }

    private fun remove(npc: Npc) {
        swarms.removeIf { it.npc === npc }
        room.despawn(npc)
    }

    private fun tripleEvery(): Int =
        when (room.pathLevel) {
            in 0..1 -> 0
            in 2..3 -> 8
            in 4..5 -> 6
            else -> 4
        }

    internal companion object {
        const val FIRST_STUN = 28
        const val FIRST_STUN_OVERLORDS = 24
        const val SECOND_STUN = 12
        const val SECOND_STUN_OVERLORDS = 20

        const val EXTENSION = 12
        const val EXTENSION_SHIELD = 0.9

        const val FIRST_SWARM_DELAY = 4
        const val WALK_DELAY = 3
        const val MERGE_DELAY = 3
        const val MERGE_AGE = 10
        const val DEATH_DELAY = 2
        const val ABSORB_SOUND_RADIUS = 8
        const val ARRIVAL_DISTANCE = 3
        const val MERGED_REMOVE_DELAY = 3
        const val DEAD_REMOVE_DELAY = 2
        const val NEVER = Int.MIN_VALUE
        const val MEDIC_INTERVAL = 12
        val SHIELD_RANGE = 95..105
        val MEDIC_RANGE = 180..200
        const val PER_MILLE = 1000

        val ANCHORS =
            listOf(
                span(3559, 3559, 5411, 5413),
                span(3559, 3559, 5403, 5405),
                span(3551, 3553, 5400, 5400),
                span(3543, 3543, 5403, 5405),
                span(3543, 3543, 5411, 5413),
                span(3551, 3553, 5416, 5416),
            )

        fun span(minX: Int, maxX: Int, minZ: Int, maxZ: Int): List<CoordGrid> =
            (minX..maxX).flatMap { x -> (minZ..maxZ).map { z -> CoordGrid(x, z, 0) } }

        fun gapAfter(index: Int): Int =
            when {
                index < 3 -> 4
                index < 7 -> 3
                index < 11 -> 2
                else -> 1
            }
    }
}

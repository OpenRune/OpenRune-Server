package org.rsmod.content.raids.toa.raid.encounter.scabaras.kephri

import kotlin.math.roundToInt
import org.rsmod.api.mechanics.toxins.impl.PlayerPoison
import org.rsmod.api.player.hit.queueImpactHit
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.content.raids.toa.raid.encounter.ToaStage
import org.rsmod.content.raids.toa.raid.encounter.spotanim
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.Hit
import org.rsmod.game.hit.HitType
import org.rsmod.game.movement.MoveSpeed
import org.rsmod.map.CoordGrid

internal class KephriGuardians(private val room: KephriEncounter) {
    private val deps = room.raid.deps
    private val guardians = ArrayList<Guardian>()
    private var generation = 0

    enum class Kind {
        SPITTING,
        SOLDIER,
        ARCANE,
    }

    private class Guardian(val npc: Npc, val kind: Kind, val spawned: Int) {
        var nextAttack = 0
        var nextHeal = 0
        var chargeAt = 0
        var relocation = 0
        var hits = 0
        var poisonedOnce = false
        var relocating = false
        var faced: Player? = null
    }

    fun spawnFor(stun: Int): Int {
        val overlords = room.raid.isActive("dbrow.toa_invocation_more_overlords")
        val kinds =
            if (stun == 1) {
                listOfNotNull(Kind.SPITTING, Kind.SOLDIER.takeIf { overlords })
            } else {
                listOfNotNull(Kind.SOLDIER, Kind.ARCANE, Kind.SPITTING.takeIf { overlords })
            }
        val launched = generation
        for ((index, kind) in kinds.withIndex()) {
            room.schedule(index) { if (launched == generation) spawn(kind) }
        }
        return kinds.size
    }

    fun hit(npc: Npc, hit: Hit) {
        val guardian = guardians.firstOrNull { it.npc === npc } ?: return
        if (!hit.isFromPlayer) return
        deps.worldRepo.soundArea(centreOf(npc), KephriSynths.SCARAB_DEFEND, radius = DEFEND_SOUND_RADIUS)
        if (guardian.kind != Kind.ARCANE || guardian.relocating) return
        guardian.hits++
        if (hit.damage >= RELOCATE_DAMAGE || guardian.hits >= RELOCATE_BASE_HITS + room.teamSize) {
            relocate(guardian)
        }
    }

    fun clear() {
        generation++
        for (guardian in guardians) room.despawn(guardian.npc)
        guardians.clear()
    }

    fun tick() {
        if (room.stage != ToaStage.STARTED || guardians.isEmpty()) return
        val players = room.targets()
        val cycle = deps.mapClock.cycle
        for (guardian in guardians.toList()) {
            if (!guardian.npc.isSlotAssigned || guardian.npc.hitpoints <= 0) {
                guardians.remove(guardian)
                continue
            }
            when (guardian.kind) {
                Kind.SPITTING -> spit(guardian, players, cycle)
                Kind.SOLDIER -> soldier(guardian, cycle)
                Kind.ARCANE -> arcane(guardian, players, cycle)
            }
        }
    }

    fun spawnNow(kind: Kind) = spawn(kind)

    private fun spawn(kind: Kind) {
        val type =
            when (kind) {
                Kind.SPITTING -> KephriNpcs.GUARDIAN_RANGED
                Kind.SOLDIER -> KephriNpcs.GUARDIAN_MELEE
                Kind.ARCANE -> KephriNpcs.GUARDIAN_MAGE
            }
        val tile = room.coords(SPAWN_TILES.getValue(kind))
        val npc = room.spawn(type, tile)
        npc.ignoreCombatInteractions = kind != Kind.SOLDIER
        npc.anim(if (kind == Kind.ARCANE) KephriSeqs.FLYING_SPAWN else KephriSeqs.SCARAB_SPAWN)
        faceKephri(npc)
        val cycle = deps.mapClock.cycle
        val guardian = Guardian(npc, kind, cycle)
        guardian.nextAttack = cycle + FIRST_ATTACK
        guardian.nextHeal = cycle + healSpeed() + FIRST_HEAL_EXTRA
        if (kind == Kind.SOLDIER) npc.actionDelay = cycle + SOLDIER_FIRST_ATTACK
        if (kind == Kind.SPITTING) npc.defaultMoveSpeed = MoveSpeed.Walk
        guardian.chargeAt = cycle + CHARGE_START
        guardians += guardian
    }

    private fun spit(guardian: Guardian, players: List<Player>, cycle: Int) {
        val npc = guardian.npc
        val nearest = players.minByOrNull { it.coords.chebyshevDistance(npc.coords) }
        if (nearest != null && nearest !== guardian.faced) {
            guardian.faced = nearest
            npc.facePlayer(nearest)
        }
        if (nearest != null && !npc.isWithinDistance(nearest, SPIT_RANGE)) npc.walk(nearest.coords)
        if (cycle < guardian.nextAttack) return
        val inRange = players.filter { npc.isWithinDistance(it, SPIT_RANGE) }
        if (inRange.isEmpty()) return
        guardian.nextAttack = cycle + SPIT_SPEED
        npc.anim(KephriSeqs.SCARAB_RANGED)
        for (player in inRange) {
            val flight = SPIT_FLIGHT_BASE + SPIT_FLIGHT_PER_TILE * npc.distanceTo(player)
            projectile(KephriSpots.SCARAB_SHOT, centreOf(npc), player.coords, SPIT_HEIGHTS.flying(flight), player)
            room.schedule((flight / CYCLES_PER_TICK).coerceAtLeast(1)) {
                if (!npc.isSlotAssigned || room.stage != ToaStage.STARTED) return@schedule
                val damage = room.combatantOf(npc)?.rollScaled(SPIT_MAX_HIT) ?: 0
                player.queueImpactHit(
                    npc,
                    1,
                    HitType.Ranged,
                    damage,
                    deps.playerHitModifier,
                    penetration = PRAYER_IGNORED,
                )
                if (!guardian.poisonedOnce && !PlayerPoison.isPoisoned(player)) {
                    guardian.poisonedOnce = true
                    if (PlayerPoison.tryPoison(player, severity = POISON_SEVERITY)) {
                        player.mes(POISON_TEXT)
                    }
                }
            }
        }
    }

    private fun soldier(guardian: Guardian, cycle: Int) {
        if (cycle >= guardian.nextHeal) heal(guardian, cycle)
    }

    private fun heal(guardian: Guardian, cycle: Int) {
        guardian.nextHeal = cycle + healSpeed()
        val boss = room.kephri ?: return
        if (boss.hitpoints <= 0) return
        val npc = guardian.npc
        projectile(KephriSpots.MELEE_HEAL, centreOf(npc), boss.kephriCentre, HEAL_HEIGHTS)
        deps.worldRepo.soundArea(centreOf(npc), KephriSynths.SOLDIER_HEAL, radius = SOUND_RADIUS)
        deps.worldRepo.soundArea(
            boss.kephriCentre,
            KephriSynths.SWARM_ABSORB,
            delay = HEAL_LAND_CYCLES,
            radius = SOUND_RADIUS,
        )
        val share = npc.hitpoints.toDouble() / npc.baseHitpointsLvl.coerceAtLeast(1)
        room.healKephri((boss.baseHitpointsLvl * HEAL_SHARE * share).roundToInt())
    }

    // UNVERIFIED: recordings cover path levels 0 to 4; level 6 follows the same steps.
    private fun healSpeed(): Int = HEAL_SPEED - room.pathLevel / 2

    private fun arcane(guardian: Guardian, players: List<Player>, cycle: Int) {
        val npc = guardian.npc
        if (guardian.relocating) return
        val charged = cycle - guardian.chargeAt
        if (charged < 0) return
        if (charged < CHARGE_TICKS) {
            if (charged % CHARGE_PULSE == 0) {
                for ((dx, dz) in ARCANE_RING.take(charged / CHARGE_PULSE + 1)) {
                    deps.worldRepo.spotanimMap(spotanim(KephriSpots.MAGE_CHARGE), npc.coords.translate(dx, dz))
                }
                deps.worldRepo.soundArea(centreOf(npc), KephriSynths.ARCANE_CHARGE, radius = SOUND_RADIUS)
            }
            return
        }
        for ((dx, dz) in ARCANE_RING) {
            deps.worldRepo.spotanimMap(spotanim(KephriSpots.MAGE_RING), npc.coords.translate(dx, dz))
        }
        deps.worldRepo.soundArea(centreOf(npc), KephriSynths.ARCANE_CHARGE, radius = SOUND_RADIUS)
        deps.worldRepo.soundArea(centreOf(npc), KephriSynths.ARCANE_BLAST, radius = SOUND_RADIUS)
        for (player in players) {
            projectile(KephriSpots.MAGE_CHARGE, centreOf(npc), player.coords, BLAST_HEIGHTS, player)
            player.soundSynth(KephriSynths.ARCANE_BLAST_HIT, delay = BLAST_HEIGHTS.flight)
            room.schedule(BLAST_HIT_DELAY) {
                if (!npc.isSlotAssigned || room.stage != ToaStage.STARTED) return@schedule
                val combatant = room.combatantOf(npc) ?: return@schedule
                val damage = combatant.rollScaled(BLAST_MAX_HIT / 2, BLAST_MAX_HIT)
                player.queueImpactHit(
                    npc,
                    1,
                    HitType.Magic,
                    damage,
                    deps.playerHitModifier,
                    penetration = MAGIC_PENETRATION,
                )
            }
        }
        relocate(guardian, KephriSeqs.FLYING_BLAST)
    }

    private fun relocate(guardian: Guardian, vanish: String = KephriSeqs.FLYING_VANISH) {
        if (guardian.relocating) return
        guardian.relocating = true
        val npc = guardian.npc
        npc.anim(vanish)
        val launched = generation
        room.schedule(RELOCATE_DELAY) {
            if (launched == generation && npc.isSlotAssigned && room.stage == ToaStage.STARTED) {
                arrive(guardian)
            }
        }
    }

    private fun arrive(guardian: Guardian) {
        val npc = guardian.npc
        guardian.relocating = false
        guardian.relocation = (guardian.relocation + 1) % ARCANE_TILES.size
        guardian.hits = 0
        guardian.chargeAt = deps.mapClock.cycle + CHARGE_START
        npc.teleport(deps.collision, room.coords(ARCANE_TILES[guardian.relocation]))
        npc.anim(KephriSeqs.FLYING_SPAWN)
        faceKephri(npc)
        deps.worldRepo.soundArea(centreOf(npc), KephriSynths.ARCANE_TELEPORT, radius = SOUND_RADIUS)
    }

    private fun faceKephri(npc: Npc) {
        room.kephri?.let { npc.faceSquare(it.kephriCentre) }
    }

    private fun centreOf(npc: Npc): CoordGrid = npc.coords.translate(1, 1)

    private fun projectile(
        spot: String,
        from: CoordGrid,
        to: CoordGrid,
        heights: Heights,
        target: Player? = null,
    ) {
        deps.worldRepo.projAnim(
            projAnim(
                spot,
                from,
                to,
                heights.start,
                heights.end,
                heights.startTime,
                heights.flight,
                heights.angle,
                heights.progress,
                target,
            )
        )
    }

    private class Heights(
        val start: Int,
        val end: Int,
        val startTime: Int,
        val flight: Int,
        val angle: Int,
        val progress: Int,
    ) {
        fun flying(flight: Int) = Heights(start, end, startTime, flight, angle, progress)
    }

    private companion object {
        const val FIRST_ATTACK = 5
        const val SOLDIER_FIRST_ATTACK = 6
        const val FIRST_HEAL_EXTRA = 2
        const val CHARGE_START = 5
        const val CHARGE_TICKS = 24
        const val CHARGE_PULSE = 3
        const val SPIT_RANGE = 8
        const val SPIT_SPEED = 3
        const val SPIT_FLIGHT_BASE = 50
        const val SPIT_FLIGHT_PER_TILE = 5
        const val CYCLES_PER_TICK = 30
        const val RELOCATE_DELAY = 2
        const val SOUND_RADIUS = 9
        const val DEFEND_SOUND_RADIUS = 9
        const val HEAL_LAND_CYCLES = 30
        const val SPIT_MAX_HIT = 10
        const val POISON_SEVERITY = 30
        const val POISON_TEXT = "You have been poisoned!"
        const val PRAYER_IGNORED = 100
        const val HEAL_SPEED = 6
        const val HEAL_SHARE = 0.0175
        const val BLAST_MAX_HIT = 65
        const val BLAST_HIT_DELAY = 3
        const val MAGIC_PENETRATION = 33
        const val RELOCATE_DAMAGE = 39
        const val RELOCATE_BASE_HITS = 2

        val SPIT_HEIGHTS = Heights(96, 124, 36, 90, 16, 64)
        val HEAL_HEIGHTS = Heights(100, 250, 0, 30, 2, 30)
        val BLAST_HEIGHTS = Heights(0, 0, 0, 115, 20, 0)

        val ARCANE_RING = listOf(0 to 0, 0 to 1, 0 to 2, 1 to 2, 2 to 2, 2 to 1, 2 to 0, 1 to 0)

        val SPAWN_TILES =
            mapOf(
                Kind.SPITTING to CoordGrid(3556, 5413, 0),
                Kind.SOLDIER to CoordGrid(3556, 5407, 0),
                Kind.ARCANE to CoordGrid(3556, 5401, 0),
            )

        val ARCANE_TILES =
            listOf(
                CoordGrid(3556, 5401, 0),
                CoordGrid(3544, 5413, 0),
                CoordGrid(3550, 5401, 0),
                CoordGrid(3556, 5413, 0),
                CoordGrid(3544, 5401, 0),
                CoordGrid(3550, 5413, 0),
            )
    }
}

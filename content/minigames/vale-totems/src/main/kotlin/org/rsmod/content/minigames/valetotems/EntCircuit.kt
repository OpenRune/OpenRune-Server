package org.rsmod.content.minigames.valetotems

import dev.openrune.ServerCacheManager
import dev.openrune.types.MoveRestrict
import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.game.movement.MoveSpeed
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.collision.CollisionFlagMap

/**
 * Eight ents walk from site to site and all arrive at the same moment, once every [CYCLE] ticks.
 * The tick numbers count from that arrival and were read off live recordings.
 */
@Singleton
class EntCircuit
@Inject
constructor(
    private val sites: TotemSites,
    private val npcRepo: NpcRepository,
    private val locRepo: LocRepository,
    private val worldRepo: WorldRepository,
    private val playerList: PlayerList,
    private val collision: CollisionFlagMap,
    private val random: GameRandom,
) {
    private val ents = ArrayList<Ent>()
    private val trails = ArrayList<Trail>()
    private var clock = 0

    fun spawn() {
        for (site in sites.all) {
            val npc = Npc(site.row.entGameval, site.row.entTile)
            npc.mode = NpcMode.None
            npc.defaultMoveSpeed = MoveSpeed.Run
            npcRepo.add(npc, Int.MAX_VALUE)
            ents += Ent(npc, site)
        }
    }

    fun tick() {
        clock = (clock + 1) % CYCLE
        when (clock) {
            0 -> ents.forEach(::arrive)
            WORSHIP_TICK -> ents.forEach { it.npc.anim(WORSHIP_SEQ) }
            // Player queues run before this does, so the visit itself lands on the next tick.
            VISIT_TICK - 1 -> queueVisits()
            VISIT_TICK -> ents.forEach(::headForNextSite)
            LEAVE_TICK - 1 -> ents.forEach { it.walkToScenery() }
        }
        if (clock >= LEAVE_TICK) {
            ents.forEach(::travel)
        }
        trails.forEach(::ageTrail)
        trails.removeIf { it.age > TRAIL_TICKS }
    }

    /** True while an ent is standing still in front of the scenery on [tile]. */
    fun isAdmired(tile: CoordGrid): Boolean = ents.any { it.admired == tile }

    /** The trail part under [player], unless they already opened it. */
    fun openTrail(player: Player): OpenedTrail? {
        val uuid = player.uuid ?: return null
        val trail = trails.firstOrNull { player.coords in it.parts } ?: return null
        val opened = trail.opened.getOrPut(uuid) { HashSet() }
        if (!opened.add(player.coords)) return null
        val loc = trail.locs.first { it.coords == player.coords }
        val type = checkNotNull(ServerCacheManager.getObject(loc.id)) { "No loc ${loc.id}" }
        val part = BoundLocInfo(loc, type)
        return OpenedTrail(part, trail.ent.destination, complete = opened.size == TRAIL_PARTS.size)
    }

    private fun arrive(ent: Ent) {
        ent.npc.teleport(collision, ent.destination.row.entTile)
        ent.npc.resetAnim()
    }

    private fun queueVisits() {
        for (player in playerList) {
            if (player.miniquestStage >= Miniquest.STARTED) {
                player.queue("queue.vale_totems_visit", 1)
            }
        }
    }

    private fun headForNextSite(ent: Ent) {
        ent.destination = sites.next(ent.destination)
        ent.npc.transmog(ent.destination.row.ent, Int.MAX_VALUE)
        ent.pause = 0
        ent.trailTick = random.of(TRAIL_WINDOW)
    }

    private fun travel(ent: Ent) {
        val row = ent.destination.row
        if (ent.pause == 0 && ent.npc.coords == row.toScenery.last()) {
            ent.pause = 1
        }
        when (ent.pause) {
            0 -> ent.pace(row.sceneryTick - clock)
            in 1..PAUSE_TICKS -> admire(ent)
            else -> ent.pace(CYCLE - 1 - clock)
        }
        layTrail(ent)
    }

    private fun admire(ent: Ent) {
        when (ent.pause) {
            FIRST_LOOK,
            SECOND_LOOK -> {
                val tile = random.pick(ent.destination.row.scenery)
                ent.admired = tile
                ent.npc.faceSquare(tile, SCENERY_SIZE, SCENERY_SIZE)
            }
            SIGH -> worldRepo.soundArea(ent.npc, SIGH_SYNTH, radius = SIGH_RANGE)
            LAST_LOOK -> ent.admired = null
            PAUSE_TICKS -> ent.walkToTotem()
        }
        ent.pause++
    }

    private fun layTrail(ent: Ent) {
        val moving = ent.npc.routeDestination.isNotEmpty()
        if (clock == ent.trailTick) {
            if (moving) {
                trails += Trail(ent).also { it.add(ent.npc.coords, part = 0) }
            } else {
                ent.trailTick++
            }
        } else if (clock == ent.trailTick + TRAIL_PART_DELAY) {
            val trail = trails.lastOrNull { it.ent == ent && it.locs.size == 1 } ?: return
            if (ent.npc.coords in trail.parts) {
                ent.trailTick++
            } else {
                trail.add(ent.npc.coords, part = 1)
            }
        }
    }

    private fun Trail.add(coords: CoordGrid, part: Int) {
        val angle = random.pick(LocAngle.entries)
        val shape = LocShape.CentrepieceStraight
        val loc = locRepo.add(coords, TRAIL_PARTS[part], TRAIL_TICKS + 1, angle, shape)
        worldRepo.locAnim(loc, "seq.nature_ent01_trail01_inactive_spawn_to_idle")
        parts += coords
        locs += loc
    }

    private fun ageTrail(trail: Trail) {
        if (++trail.age == TRAIL_TICKS) {
            for (loc in trail.locs) {
                worldRepo.locAnim(loc, "seq.nature_ent01_trail01_inactive_despawn")
            }
        }
    }

    private class Ent(val npc: Npc, var destination: TotemSite) {
        var pause = 0
        var trailTick = 0
        var admired: CoordGrid? = null

        fun walkToScenery() = npc.walk(destination.row.toScenery, MoveRestrict.NoClip)

        fun walkToTotem() = npc.walk(destination.row.toTotem, MoveRestrict.NoClip)

        /** Runs only as long as it has to in order to arrive in [ticksLeft]. */
        fun pace(ticksLeft: Int) {
            var from = npc.coords
            var tiles = 0
            for (waypoint in npc.routeDestination.toList()) {
                tiles += from.chebyshevDistance(waypoint)
                from = waypoint
            }
            npc.moveSpeed = if (tiles > ticksLeft) MoveSpeed.Run else MoveSpeed.Walk
        }
    }

    private class Trail(val ent: Ent) {
        val parts = ArrayList<CoordGrid>()
        val locs = ArrayList<LocInfo>()
        val opened = HashMap<Long, MutableSet<CoordGrid>>()
        var age = 0
    }

    companion object {
        const val CYCLE = 80
        const val VISIT_TICK = 14

        private const val WORSHIP_TICK = 9
        private const val LEAVE_TICK = 24
        private const val WORSHIP_SEQ = "seq.npc_ent_worship_02"

        // The ent looks at one piece of scenery for two ticks and at another for eight.
        private const val FIRST_LOOK = 1
        private const val SECOND_LOOK = 3
        private const val SIGH = 4
        private const val LAST_LOOK = 11
        private const val PAUSE_TICKS = 12
        private const val SCENERY_SIZE = 2
        private const val SIGH_SYNTH = "synth.fletch_act_ent_admire_sigh_02"
        private const val SIGH_RANGE = 7

        private const val TRAIL_TICKS = 72
        private const val TRAIL_PART_DELAY = 2
        private val TRAIL_WINDOW = 28..71
        private val TRAIL_PARTS =
            listOf("loc.ent_totems_trail_part_0", "loc.ent_totems_trail_part_1")
    }
}

/** @property destination The site the ent that left the trail is walking to. */
class OpenedTrail(val part: BoundLocInfo, val destination: TotemSite, val complete: Boolean)

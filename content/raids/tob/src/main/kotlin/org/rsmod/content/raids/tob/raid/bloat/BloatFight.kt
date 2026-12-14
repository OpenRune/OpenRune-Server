package org.rsmod.content.raids.tob.raid.bloat

import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.route.RayCastValidator
import org.rsmod.content.raids.tob.raid.TobFight
import org.rsmod.content.raids.tob.raid.TobProjectile
import org.rsmod.content.raids.tob.raid.TobRaid
import org.rsmod.content.raids.tob.raid.TobRaids
import org.rsmod.content.raids.tob.raid.TobRoom
import org.rsmod.content.raids.tob.raid.distance
import org.rsmod.content.raids.tob.raid.isProtected
import org.rsmod.content.raids.tob.raid.scripted
import org.rsmod.content.raids.tob.raid.spotanimAt
import org.rsmod.content.raids.tob.raid.typeless
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.PathingEntity
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.Hit
import org.rsmod.game.hit.HitBuilder
import org.rsmod.game.hit.HitType
import org.rsmod.game.map.Direction
import org.rsmod.game.movement.MoveSpeed
import org.rsmod.map.CoordGrid

/**
 * The Pestilent Bloat (tsps `BloatRoom`). It walks a loop round the tank from the moment the room
 * is built; while it walks its flies bite everyone it can see and damage to it is halved. It
 * shuts down for 32 ticks between walks and stomps on the 30th. Below 90% hands fall while it
 * walks; between 60% and 40% it runs, and below 40% each hit flips walking and running.
 */
class BloatFight(raid: TobRaid, raids: TobRaids, private val rays: RayCastValidator) :
    TobFight(raid, TobRoom.Bloat, raids) {
    private var bloat: Npc? = null
    private var lethal = false
    private var dying = false

    private var asleep = false
    private var walkLeft = 0
    private var sleepTicks = 0
    private var turnCooldown = TURN_COOLDOWN
    private var sinceTurn = 99
    private var corner = 0
    private var reverse = false
    private var hitWhileAsleep = true
    private var running = false
    private var runs = false
    private var handTicks = 0

    override val ticksIdle: Boolean = true

    override fun onBuild() {
        reverse = deps.random.randomBoolean()
        val npc = spawn(if (raid.isEntry) ENTRY_BLOAT else BLOAT, START) ?: return
        npc.noneMode()
        npc.faceDirection(if (reverse) Direction.South else Direction.North)
        bloat = npc
        walkLeft = deps.random.of(FIRST_WALK_MIN, FIRST_WALK_MAX)
        corner = if (reverse) START_CORNER_REVERSE else START_CORNER_FORWARD
        headTo(npc, CORNERS[corner])
    }

    override fun healthBar(): Bar? = bloat?.let { Bar(maxOf(0, it.hitpoints), it.baseHitpointsLvl) }

    override fun hitpointsFloor(npc: Npc, hit: Hit): Int {
        if (npc !== bloat || !isStarted) return 0
        if (!dying && hit.damage >= npc.hitpoints) lethal = true
        return 1
    }

    override fun modifyHit(npc: Npc, hit: HitBuilder) {
        if (npc !== bloat) return
        if (asleep) {
            hitWhileAsleep = true
            return
        }
        hit.damage /= 2
        if (share(npc) < RUN_TOGGLE_BELOW) running = !running
    }

    override fun tick() {
        val npc = bloat ?: return
        if (dying) return
        if (lethal) {
            die(npc)
            return
        }
        npc.scripted()
        if (asleep) {
            tickAsleep(npc)
        } else {
            walk(npc)
            if (!isStarted) return
            flies(npc)
        }
        tickHands(npc)
        if (!asleep && --walkLeft <= 0 && sinceTurn >= AFTER_TURN) fallAsleep(npc)
    }

    private fun die(npc: Npc) {
        dying = true
        npc.routeDestination.clear()
        npc.movementLocked = true
        npc.anim(DEATH)
        later(DEATH_TICKS) {
            despawn(npc)
            bloat = null
            complete()
        }
    }

    private fun share(npc: Npc): Double = npc.hitpoints.toDouble() / maxOf(1, npc.baseHitpointsLvl)

    // ------------------------------------------------------------------------- walking

    private fun headTo(npc: Npc, static: CoordGrid) {
        npc.walk(tile(static))
    }

    private fun walk(npc: Npc) {
        val share = share(npc)
        val nowRuns = share < RUN_BELOW && (share >= RUN_TOGGLE_BELOW || running)
        sinceTurn++
        if (nowRuns != runs) {
            runs = nowRuns
            sinceTurn = 0
        }
        val speed = if (runs) MoveSpeed.Run else MoveSpeed.Walk
        npc.defaultMoveSpeed = speed
        npc.moveSpeed = speed
        if (--turnCooldown <= 0 && isStarted && deps.random.of(TURN_ODDS) == 0) {
            turnCooldown = TURN_COOLDOWN
            sinceTurn = 0
            reverse = !reverse
            corner = (corner + if (reverse) 3 else 1) % 4
            headTo(npc, CORNERS[corner])
            return
        }
        val target = tile(CORNERS[corner])
        if (npc.coords.x == target.x && npc.coords.z == target.z) {
            corner = (corner + if (reverse) 3 else 1) % 4
            headTo(npc, CORNERS[corner])
        } else if (npc.routeDestination.isEmpty()) {
            headTo(npc, CORNERS[corner])
        }
    }

    // ------------------------------------------------------------------------- flies

    private fun sees(from: PathingEntity, to: PathingEntity): Boolean =
        from.coords.level == to.coords.level &&
            rays.hasLineOfSight(from.coords, to.coords, from.size, from.size, to.size, to.size)

    private fun flies(npc: Npc) {
        val players = fighters()
        val seen = players.filter { sees(npc, it) }
        if (seen.isEmpty()) return
        for (player in seen) bite(npc, player, FLIES)
        for (other in players) {
            if (seen.any { it === other }) continue
            val from = seen.firstOrNull { sees(it, other) } ?: continue
            bite(from, other, FLIES_SPREAD)
        }
    }

    private fun bite(source: PathingEntity, player: Player, spotanim: String) {
        val ticks = FLIES_PROJECTILE.send(deps.worldRepo, spotanim, source.coords, player.coords, player)
        val damage =
            if (raid.isEntry) deps.random.of(ENTRY_FLIES_MIN, ENTRY_FLIES_MAX)
            else deps.random.of(FLIES_MIN, FLIES_MAX)
        deps.worldRepo.soundArea(player, deps.random.pick(FLIES_SOUNDS))
        later(maxOf(1, ticks - 1)) {
            if (player.hitpoints <= 0) return@later
            val dealt = if (player.isProtected(HitType.Ranged)) damage * 3 / 4 else damage
            player.typeless(dealt)
        }
    }

    // ------------------------------------------------------------------------- sleeping

    private fun fallAsleep(npc: Npc) {
        asleep = true
        sleepTicks = 0
        hitWhileAsleep = false
        npc.routeDestination.clear()
        npc.anim(ASLEEP)
    }

    private fun tickAsleep(npc: Npc) {
        sleepTicks++
        if (sleepTicks == STOMP_TICK) {
            deps.worldRepo.soundArea(npc.coords.translate(CENTRE_OFFSET, CENTRE_OFFSET), STOMP_SOUND)
            for (player in fighters()) {
                if (!sees(npc, player)) continue
                val damage =
                    if (raid.isEntry) deps.random.of(ENTRY_STOMP_MIN, ENTRY_STOMP_MAX)
                    else deps.random.of(STOMP_MIN, STOMP_MAX)
                player.typeless(damage)
            }
            npc.defenceLvl = npc.baseDefenceLvl
        }
        if (sleepTicks < SLEEP_TICKS) return
        asleep = false
        walkLeft = deps.random.of(WALK_MIN, WALK_MAX) + if (hitWhileAsleep) 0 else UNHIT_EXTRA
        handTicks = FIRST_VOLLEY
        headTo(npc, CORNERS[corner])
    }

    // ------------------------------------------------------------------------- falling hands

    private fun tickHands(npc: Npc) {
        if (!isStarted) return
        val share = share(npc)
        if (asleep || share >= HANDS_BELOW) return
        if (--handTicks > 0) return
        handTicks = if (share < HANDS_FASTER_BELOW) HANDS_EVERY_FASTER else HANDS_EVERY
        val tiles = LinkedHashSet<CoordGrid>()
        var tries = 0
        while (tiles.size < HANDS_COUNT && tries++ < HANDS_COUNT * HANDS_TRIES) {
            val static = CoordGrid(deps.random.of(FLOOR_MIN_X, FLOOR_MAX_X), deps.random.of(FLOOR_MIN_Z, FLOOR_MAX_Z), 0)
            if (inFloor(static)) tiles += tile(static)
        }
        val volley = tiles.toList()
        for (tile in volley) deps.worldRepo.spotanimAt(deps.random.pick(FLESH), tile)
        later(HANDS_LAND_AFTER) { landHands(volley) }
    }

    private fun landHands(tiles: List<CoordGrid>) {
        if (!isStarted || dying) return
        for (tile in tiles) deps.worldRepo.spotanimAt(HAND_LANDED, tile)
        for (player in fighters()) {
            val at = player.coords
            if (tiles.any { distance(it, at) <= HAND_SOUND_RADIUS }) player.soundSynth(HAND_SOUND)
            if (tiles.none { it.x == at.x && it.z == at.z }) continue
            val damage =
                if (raid.isEntry) deps.random.of(ENTRY_HAND_MIN, ENTRY_HAND_MAX)
                else deps.random.of(HAND_MIN, HAND_MAX)
            player.typeless(damage)
            player.spotanim(STUNNED, height = STUN_HEIGHT)
            player.frozen = true
            player.routeDestination.clear()
            player.timer(FREEZE_TIMER, STUN_TICKS)
        }
    }

    private fun inFloor(tile: CoordGrid): Boolean =
        tile.x in FLOOR_MIN_X..FLOOR_MAX_X &&
            tile.z in FLOOR_MIN_Z..FLOOR_MAX_Z &&
            !(tile.x in TANK_MIN_X..TANK_MAX_X && tile.z in TANK_MIN_Z..TANK_MAX_Z)

    private companion object {
        const val BLOAT = "npc.tob_bloat"
        const val ENTRY_BLOAT = "npc.tob_bloat_story"

        val CORNERS =
            listOf(
                CoordGrid(3288, 4451, 0),
                CoordGrid(3288, 4440, 0),
                CoordGrid(3299, 4440, 0),
                CoordGrid(3299, 4451, 0),
            )
        val START = CoordGrid(3299, 4445, 0)
        const val START_CORNER_FORWARD = 3
        const val START_CORNER_REVERSE = 2
        const val CENTRE_OFFSET = 2

        const val FLOOR_MIN_X = 3288
        const val FLOOR_MAX_X = 3303
        const val FLOOR_MIN_Z = 4440
        const val FLOOR_MAX_Z = 4455
        const val TANK_MIN_X = 3293
        const val TANK_MAX_X = 3298
        const val TANK_MIN_Z = 4445
        const val TANK_MAX_Z = 4450

        const val ASLEEP = "seq.tob_bloat_sleep"
        const val DEATH = "seq.tob_bloat_death"
        const val FLIES = "spotanim.tob_bloat_flies_large"
        const val FLIES_SPREAD = "spotanim.tob_bloat_flies_small"
        val FLESH =
            listOf(
                "spotanim.tob_bloat_falling_flesh1",
                "spotanim.tob_bloat_falling_flesh2",
                "spotanim.tob_bloat_falling_flesh3",
                "spotanim.tob_bloat_falling_flesh4",
            )
        const val HAND_LANDED = "spotanim.tob_bloat_blood_splat"
        const val STUNNED = "spotanim.tob_bloat_stunned"
        val FLIES_SOUNDS =
            listOf(
                "synth.tob_bloat_flies_attack_1",
                "synth.tob_bloat_flies_attack_2",
                "synth.tob_bloat_flies_attack_3",
                "synth.tob_bloat_flies_attack_4",
                "synth.tob_bloat_flies_attack_5",
                "synth.tob_bloat_flies_attack_6",
            )
        const val HAND_SOUND = "synth.barbassault_splat"
        const val STOMP_SOUND = "synth.dragonslayer_dragonstomp3"
        const val HAND_SOUND_RADIUS = 6

        val FLIES_PROJECTILE = TobProjectile(0, 0, 0, 0, 0, 12, duration = 30)

        const val FIRST_WALK_MIN = 38
        const val FIRST_WALK_MAX = 46
        const val WALK_MIN = 34
        const val WALK_MAX = 42
        const val UNHIT_EXTRA = 4
        const val AFTER_TURN = 5
        const val SLEEP_TICKS = 32
        const val STOMP_TICK = 30
        const val STOMP_MIN = 40
        const val STOMP_MAX = 80
        const val ENTRY_STOMP_MIN = 20
        const val ENTRY_STOMP_MAX = 40
        const val TURN_COOLDOWN = 32
        const val TURN_ODDS = 10
        const val FLIES_MIN = 10
        const val FLIES_MAX = 20
        const val ENTRY_FLIES_MIN = 4
        const val ENTRY_FLIES_MAX = 8
        const val RUN_BELOW = 0.6
        const val RUN_TOGGLE_BELOW = 0.4

        const val HANDS_BELOW = 0.9
        const val HANDS_COUNT = 16
        const val HANDS_TRIES = 20
        const val HANDS_EVERY = 6
        const val HANDS_FASTER_BELOW = 0.3
        const val HANDS_EVERY_FASTER = 4
        const val HANDS_LAND_AFTER = 3
        const val FIRST_VOLLEY = 2
        const val HAND_MIN = 30
        const val HAND_MAX = 50
        const val ENTRY_HAND_MIN = 15
        const val ENTRY_HAND_MAX = 25
        const val STUN_TICKS = 5
        const val STUN_HEIGHT = 124
        const val FREEZE_TIMER = "timer.combat_freeze"
        const val DEATH_TICKS = 3
    }
}

package org.rsmod.content.bosses.grotesqueguardians

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.SpotanimType
import jakarta.inject.Inject
import kotlin.math.abs
import org.rsmod.api.bosses.runtime.BossDeps
import org.rsmod.api.bosses.runtime.bossProjectile
import org.rsmod.api.bosses.runtime.encounter
import org.rsmod.api.bosses.runtime.removeOwnedLoc
import org.rsmod.api.bosses.runtime.repeatTick
import org.rsmod.api.bosses.runtime.spawnOwnedLoc
import org.rsmod.api.combat.commons.CombatEffects
import org.rsmod.api.combat.commons.player.finishNpcHit
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.npc.heal
import org.rsmod.api.npc.isValidTarget
import org.rsmod.api.player.isValidTarget
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.entity.util.EntityExactMove
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.game.hit.HitType
import org.rsmod.game.map.collision.isWalkBlocked
import org.rsmod.map.CoordGrid
import org.rsmod.map.util.Translation

/** What the guardians do to the roof itself: everything that hits a tile instead of a player. */
internal class RoofHazards
@Inject
constructor(private val deps: BossDeps, private val instances: InstanceManager) {
    /** Throws [player] off Dusk; the damage only follows once they've landed. */
    fun blast(dusk: Npc, player: Player) {
        if (dusk.edgeDistanceTo(player.coords) > 1) return
        val tiles = tilesFor(dusk) ?: return
        val from = player.coords
        val landing = tiles.blastLanding(centre(dusk), from) { !deps.collision.isWalkBlocked(it) }
        val distance = from.chebyshevDistance(landing)
        player.clearInteraction()
        player.abortRoute()
        push(player, landing, BLAST_SEQ, distance * BLAST_CYCLES_PER_TILE)
        player.delay(BLAST_DAMAGE_DELAY)
        val uid = player.uid
        deps.worldQueues.add(BLAST_GETUP_DELAY) {
            valid(dusk, uid)?.anim("seq.human_blown_end_getup_priority")
        }
        deps.worldQueues.add(BLAST_DAMAGE_DELAY) {
            valid(dusk, uid)?.let { strike(dusk, it, deps.random.of(BLAST_DAMAGE)) }
        }
    }

    /** Dawn drops debris for as long as Dusk fights alone. */
    fun startRockfall(dusk: Npc, uid: PlayerUid) = scheduleRocks(dusk, uid, FIRST_ROCKFALL)

    private fun scheduleRocks(dusk: Npc, uid: PlayerUid, delay: Int) {
        deps.worldQueues.add(delay) {
            val player = valid(dusk, uid) ?: return@add
            if (deps.encounter(dusk).currentPhaseName != DuskPhases.EXPOSED) return@add
            dropRocks(dusk, player)
            scheduleRocks(dusk, uid, deps.random.of(ROCKFALL_INTERVAL))
        }
    }

    private fun dropRocks(dusk: Npc, player: Player) {
        val tiles = tilesFor(dusk) ?: return
        val spots = tiles.scattered(deps.random.of(ROCKS), player.coords, ROCK_PLAYER_REACH)
        for (tile in spots) {
            val speed = ROCK_SPEEDS[deps.random.of(ROCK_SPEEDS.size)]
            val start = deps.random.of(ROCK_START)
            deps.worldRepo.spotanimMap(
                spot(speed.shadow),
                tile,
                delay = start - ROCK_START.first,
            )
            deps.bossProjectile(
                spotanim = "spotanim.gg_falling_projectile".asRSCM(RSCMType.SPOTANIM),
                src = tile.translate(-1, -1),
                target = tile,
                startHeight = 200,
                endHeight = 2,
                delay = start,
                travel = speed.landCycle - start,
                curve = 0,
            )
            deps.worldRepo.soundArea(
                tile,
                "synth.100_cauldron_explodes",
                delay = (speed.landCycle - ROCK_SOUND_LEAD).coerceAtMost(MAX_SOUND_DELAY),
                radius = 4,
            )
            deps.worldQueues.add(speed.landTicks) { landRock(dusk, player.uid, tile) }
        }
    }

    private fun landRock(dusk: Npc, uid: PlayerUid, tile: CoordGrid) {
        val player = valid(dusk, uid) ?: return
        val distance = player.coords.chebyshevDistance(tile)
        if (distance > 1) return
        strike(dusk, player, deps.random.of(ROCK_DAMAGE))
        if (distance == 0) {
            player.mes("You have been knocked out!")
            CombatEffects.stun(player, ROCK_STUN_TICKS)
        }
    }

    /** One vortex always opens under the player, and it takes a moment before any of them burn. */
    fun lightning(guardian: Npc, uid: PlayerUid) {
        val player = valid(guardian, uid) ?: return
        val tiles = tilesFor(guardian) ?: return
        val vortices = tiles.scattered(VORTICES_EACH * 2, player.coords, reach = 0).shuffled()
        vortices.forEachIndexed { index, tile ->
            val form =
                if (index < VORTICES_EACH) "spotanim.gg_dusk_lightning_1"
                else "spotanim.gg_dawn_lightning_1"
            deps.worldRepo.spotanimMap(spot(form), tile)
        }
        deps.worldRepo.soundArea(centre(guardian), "synth.lightning", loops = 5, radius = 15)
        deps.repeatTick(
            LIGHTNING_TICKS,
            onTick = { remaining ->
                val target = valid(guardian, uid)
                if (target != null && remaining <= LIGHTNING_TICKS - LIGHTNING_WARNING_TICKS) {
                    if (vortices.any { it.chebyshevDistance(target.coords) <= 1 }) {
                        strike(guardian, target, deps.random.of(LIGHTNING_DAMAGE))
                    }
                }
                target != null
            },
        )
    }

    /** Dawn heals from every sphere the player hasn't walked into by the time it's fully grown. */
    fun launchSpheres(dawn: Npc, uid: PlayerUid) {
        val player = valid(dawn, uid) ?: return
        val tiles = tilesFor(dawn) ?: return
        dawn.anim("seq.gg_dawn_attack_stun")
        val spots = tiles.scattered(SPHERES.size, tiles.any(), reach = 0)
        SPHERES.forEachIndexed { index, sphere ->
            val tile = spots[index]
            deps.bossProjectile(
                spotanim = "spotanim.gargboss_healing_sphere_small".asRSCM(RSCMType.SPOTANIM),
                src = centre(dawn),
                target = tile,
                startHeight = 50,
                endHeight = 31,
                delay = SPHERE_FLIGHT_START,
                travel = SPHERE_FLIGHT + index * CYCLES_PER_TICK,
                curve = 0,
            )
            deps.worldQueues.add(SPHERE_LAND_TICKS + index) {
                growSphere(dawn, player.uid, sphere, tile)
            }
        }
    }

    private fun growSphere(dawn: Npc, uid: PlayerUid, sphere: Sphere, tile: CoordGrid) {
        val player = valid(dawn, uid) ?: return
        VarPlayerIntMapSetter.set(player, sphere.varbit, SPHERE_SMALL)
        deps.spawnOwnedLoc(dawn, tile, sphere.loc, angle = 0, blockPlayersOnly = false) {
            absorbSphere(dawn, it, tile)
        }
        for (stage in SPHERE_MEDIUM..SPHERE_LARGE) {
            deps.worldQueues.add((stage - SPHERE_SMALL) * SPHERE_GROWTH_TICKS) {
                val owner = valid(dawn, uid) ?: return@add
                if (deps.encounter(dawn).ownsLocAt(tile)) {
                    VarPlayerIntMapSetter.set(owner, sphere.varbit, stage)
                }
            }
        }
        // UNVERIFIED: how long a full-grown sphere lasts, and how it travels back to her.
        deps.worldQueues.add(SPHERE_LARGE * SPHERE_GROWTH_TICKS) {
            if (!dawn.isValidTarget() || !deps.encounter(dawn).ownsLocAt(tile)) return@add
            deps.removeOwnedLoc(dawn, tile)
            deps.bossProjectile(
                spotanim = "spotanim.gargboss_healing_sphere_large".asRSCM(RSCMType.SPOTANIM),
                src = tile,
                target = centre(dawn),
                startHeight = 31,
                endHeight = 50,
                delay = 0,
                travel = CYCLES_PER_TICK,
                curve = 0,
            )
            dawn.heal(SPHERE_HEAL, showHitsplat = true)
        }
    }

    fun absorbSphere(dawn: Npc, player: Player, tile: CoordGrid) {
        if (!deps.encounter(dawn).ownsLocAt(tile)) return
        deps.removeOwnedLoc(dawn, tile)
        player.mes("You absorb the energy sphere.")
    }

    /** A ball aimed at [tile] that turns anyone within a tile of where it lands to stone. */
    fun stoneBall(dawn: Npc, uid: PlayerUid, tile: CoordGrid) {
        val origin = centre(dawn)
        val flight = BALL_FLIGHT + origin.chebyshevDistance(tile) * BALL_CYCLES_PER_TILE
        deps.bossProjectile(
            spotanim = "spotanim.gargboss_stun_ranged_projectile".asRSCM(RSCMType.SPOTANIM),
            src = origin,
            target = tile,
            startHeight = 50,
            endHeight = 31,
            delay = BALL_FLIGHT_START,
            travel = flight,
            curve = 0,
        )
        deps.worldQueues.add((BALL_FLIGHT_START + flight) / CYCLES_PER_TICK) {
            val player = valid(dawn, uid) ?: return@add
            if (player.coords.chebyshevDistance(tile) > 1) return@add
            strike(dawn, player, deps.random.of(0, BALL_MAX))
            CombatEffects.freeze(player, BALL_STONE_TICKS, notify = false)
        }
    }

    /** Drags the player into a cell of flames with a single gap, which bursts and heals Dusk. */
    fun imprison(dusk: Npc, uid: PlayerUid) {
        val player = valid(dusk, uid) ?: return
        val tiles = tilesFor(dusk) ?: return
        val cell = tiles.prisonCentre { dusk.edgeDistanceTo(it) > RoofTiles.PRISON_RADIUS }
        player.clearInteraction()
        player.abortRoute()
        push(player, cell, "seq.human_troll_flyback", DRAG_CYCLES)
        player.say("Arghhh!")
        player.soundSynth("synth.myarm_flyback")
        player.delay(DRAG_TICKS)
        dusk.faceSquare(cell)
        deps.worldQueues.add(DRAG_TICKS) {
            if (valid(dusk, uid) == null) return@add
            val flames = tiles.prisonFlames(cell)
            deps.worldRepo.soundArea(cell, "synth.lightning", loops = 5, radius = 15)
            for (flame in flames) {
                deps.worldRepo.spotanimMap(spot(FLAME), flame)
                deps.spawnOwnedLoc(dusk, flame, FLAME_BLOCK, angle = 0, blockPlayersOnly = true)
            }
            deps.worldQueues.add(PRISON_BURST_TICKS) { burstPrison(dusk, uid, cell, flames) }
        }
    }

    private fun burstPrison(dusk: Npc, uid: PlayerUid, cell: CoordGrid, flames: List<CoordGrid>) {
        if (!dusk.isSlotAssigned) return
        flames.forEach { deps.removeOwnedLoc(dusk, it) }
        RoofTiles.square(cell, 1).forEach { deps.worldRepo.spotanimMap(spot(FLAME), it) }
        val player = valid(dusk, uid) ?: return
        if (player.coords.chebyshevDistance(cell) > 1) return
        val damage = deps.random.of(PRISON_DAMAGE)
        strike(dusk, player, damage)
        dusk.heal(damage, showHitsplat = true)
    }

    fun tilesFor(npc: Npc): RoofTiles? {
        val session = instances.instanceForNpc(npc)?.let(instances::sessionForId) ?: return null
        val corner = instances.resolveCoord(session, ARENA_CORNER) ?: return null
        return RoofTiles(corner, deps.random)
    }

    private fun valid(guardian: Npc, uid: PlayerUid): Player? =
        uid.resolve(deps.playerList)?.takeIf {
            guardian.isSlotAssigned && it.isValidTarget() && it.hitpoints > 0
        }

    private fun strike(source: Npc, player: Player, damage: Int) {
        player.finishNpcHit(
            source = source,
            delay = 1,
            type = HitType.Typeless,
            damage = damage,
            modifier = deps.playerHitModifier,
            defendAnimDelay = null,
        )
    }

    private fun push(player: Player, dest: CoordGrid, seq: String, cycles: Int) {
        val lead = Translation.between(player.coords, dest)
        PathingEntityCommon.teleport(player, deps.collision, dest)
        player.anim(seq)
        player.pendingExactMove =
            EntityExactMove(
                deltaX1 = lead.x,
                deltaZ1 = lead.z,
                deltaX2 = 0,
                deltaZ2 = 0,
                clientDelay1 = 0,
                clientDelay2 = cycles.coerceAtLeast(1),
                direction = facing(lead),
            )
    }

    /** Players fly backwards, so they face whatever threw them. */
    private fun facing(lead: Translation): Int =
        when {
            abs(lead.x) > abs(lead.z) -> if (lead.x > 0) 1536 else 512
            lead.z > 0 -> 0
            else -> 1024
        }

    private fun centre(npc: Npc): CoordGrid = npc.coords.translate(npc.size / 2, npc.size / 2)

    private fun spot(symbol: String) = SpotanimType(symbol.asRSCM(RSCMType.SPOTANIM))

    private class RockSpeed(val shadow: String, val landCycle: Int, val landTicks: Int)

    private class Sphere(val loc: String, val varbit: String)

    private companion object {
        private val ARENA_CORNER = CoordGrid(1689, 4567)
        private const val CYCLES_PER_TICK = 30

        private const val BLAST_SEQ = "seq.human_blown_middle_priority"
        private const val BLAST_CYCLES_PER_TILE = 9
        private const val BLAST_GETUP_DELAY = 2
        private const val BLAST_DAMAGE_DELAY = 4

        // UNVERIFIED: the minimum; the wiki gives 33 as the maximum and "high 20s" as typical.
        private val BLAST_DAMAGE = 20..33

        private const val FIRST_ROCKFALL = 11
        private val ROCKFALL_INTERVAL = 15..29
        private val ROCKS = 9..11
        private const val ROCK_PLAYER_REACH = 2
        private const val ROCK_STUN_TICKS = 10
        private val ROCK_START = 90..106

        // UNVERIFIED: the minimum.
        private val ROCK_DAMAGE = 10..22
        private val ROCK_SPEEDS =
            listOf(
                RockSpeed("spotanim.gargboss_debris_shadow_180", landCycle = 185, landTicks = 6),
                RockSpeed("spotanim.gargboss_debris_shadow_210", landCycle = 215, landTicks = 7),
                RockSpeed("spotanim.gargboss_debris_shadow_240", landCycle = 245, landTicks = 8),
                RockSpeed("spotanim.gargboss_debris_shadow_270", landCycle = 275, landTicks = 9),
            )

        private const val ROCK_SOUND_LEAD = 15
        private const val MAX_SOUND_DELAY = 255

        private const val VORTICES_EACH = 8
        private const val LIGHTNING_TICKS = 9
        private const val LIGHTNING_WARNING_TICKS = 2
        private val LIGHTNING_DAMAGE = 5..10

        private const val SPHERE_SMALL = 1
        private const val SPHERE_MEDIUM = 2
        private const val SPHERE_LARGE = 3
        private const val SPHERE_HEAL = 90
        private const val SPHERE_GROWTH_TICKS = 10
        private const val SPHERE_LAND_TICKS = 3
        private const val SPHERE_FLIGHT_START = 30
        private const val SPHERE_FLIGHT = 35
        private val SPHERES =
            listOf(
                Sphere("loc.gargboss_healsphere_1", "varbit.gargboss_healsphere1"),
                Sphere("loc.gargboss_healsphere_2", "varbit.gargboss_healsphere2"),
                Sphere("loc.gargboss_healsphere_3", "varbit.gargboss_healsphere3"),
            )

        private const val BALL_MAX = 15
        private const val BALL_STONE_TICKS = 10
        private const val BALL_FLIGHT_START = 30
        private const val BALL_FLIGHT = 35
        private const val BALL_CYCLES_PER_TILE = 10

        private const val FLAME = "spotanim.gg_dusk_lightning_enraged"
        private const val FLAME_BLOCK = "loc.invisible_type8_blocking"
        private const val DRAG_TICKS = 2
        private const val DRAG_CYCLES = 59
        private const val PRISON_BURST_TICKS = 4

        // UNVERIFIED: the minimum.
        private val PRISON_DAMAGE = 1..65
    }
}

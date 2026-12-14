package org.rsmod.content.raids.cox.rooms

import org.rsmod.api.combat.commons.CombatEffects
import org.rsmod.api.player.output.soundSynth
import org.rsmod.content.raids.cox.layout.CoxMapRoom
import org.rsmod.content.raids.cox.raid.CoxProjectile
import org.rsmod.content.raids.cox.raid.CoxRaid
import org.rsmod.content.raids.cox.raid.CoxRaids
import org.rsmod.content.raids.cox.raid.CoxRoom
import org.rsmod.content.raids.cox.raid.CoxStat
import org.rsmod.content.raids.cox.raid.besideFootprint
import org.rsmod.content.raids.cox.raid.centre
import org.rsmod.content.raids.cox.raid.coxMaxHit
import org.rsmod.content.raids.cox.raid.distance
import org.rsmod.content.raids.cox.raid.floorFree
import org.rsmod.content.raids.cox.raid.raidMessage
import org.rsmod.content.raids.cox.raid.rollAccuracy
import org.rsmod.content.raids.cox.raid.scripted
import org.rsmod.content.raids.cox.raid.strike
import org.rsmod.content.raids.cox.raid.typeless
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.game.inv.isType
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.map.collision.add as addCollisionFlag
import org.rsmod.game.map.collision.remove as removeCollisionFlag
import org.rsmod.map.CoordGrid
import org.rsmod.routefinder.flag.CollisionFlag

/**
 * The Lizardman Shamans' room, from tsps `Shamans.ChambersOfXeric.js`.
 *
 * Wiki: the surface shamans' attacks (melee 31, ranged 21, a 20-25 jump on a 3x3, three spawns
 * exploding for 5-10 by proximity) with a poison blob up to 39 without Shayzien armour. 2 shamans
 * at scale 1-4, 3 at 5-9, 4 at 10-14, 5 at 15+. rsprox captures: spirit tendrils and two blocking
 * spawns hold the exit; the spawns burst once the last shaman dies.
 */
class ShamansRoom(raid: CoxRaid, record: CoxMapRoom, raids: CoxRaids) : CoxRoom(raid, record, raids) {
    private val shamans = mutableListOf<Npc>()
    private val blockers = mutableListOf<Npc>()
    private val tendrils = mutableListOf<LocInfo>()
    private val jumping = HashSet<Npc>()
    private val spawnsAt = HashMap<Npc, Int>()

    override fun load() {
        val room = record ?: return
        val count =
            when {
                raid.scale < 5 -> 2
                raid.scale < 10 -> 3
                raid.scale < 15 -> 4
                else -> 5
            }
        val spots = SHAMAN_TILES[room.variant].shuffled()
        repeat(count) { index ->
            val (x, z) = spots[index % spots.size]
            spawnNpc(SHAMANS.random(), tile(x, z, 3))?.let { shaman ->
                shaman.apRangeOverride = ATTACK_RANGE
                shamans += shaman
            }
        }
        for ((x, z) in TENDRIL_TILES[room.variant]) tendrils += placeLoc(TENDRIL, tile(x, z), 0)
        for ((at, face) in BLOCKER_TILES[room.variant]) {
            val blocker = spawnNpc(SPAWN, tile(at.first, at.second), scale = false) ?: continue
            blocker.scripted()
            blocker.faceSquare(tile(face.first, face.second), instant = true)
            blockers += blocker
        }
        blockerClip(true)
    }

    override fun combatPoints(): Int = (5 * shamans.sumOf { it.baseHitpointsLvl } * 105) / 100

    override fun passRefusal(player: Player): String? = null

    override fun tick() {
        val ticks = raid.ticks
        for (shaman in shamans.filter(::alive)) {
            if (shaman in jumping) continue
            if (!raids.fighting(shaman)) {
                val near = livingRaiders().any { distance(it.coords, shaman.coords) <= AGGRESSION_RANGE }
                if (near) engage(shaman)
                continue
            }
            val target = livingRaiders().minByOrNull { distance(it.coords, shaman.coords) } ?: continue
            if (deps.random.of(0, 60) == 0 && (spawnsAt[shaman] ?: 0) <= ticks) {
                spawnsAt[shaman] = ticks + SPAWN_COOLDOWN
                spawns(target)
            }
        }
    }

    /** Three spawns by the target that explode. */
    private fun spawns(player: Player) {
        val at = player.coords
        repeat(3) {
            var tile = at
            for (tries in 0 until 20) {
                val candidate = at.translate(deps.random.of(-2, 2), deps.random.of(-2, 2))
                if (deps.collision.floorFree(candidate)) {
                    tile = candidate
                    break
                }
            }
            val spawn = spawnNpc(SPAWN, tile, scale = false) ?: return@repeat
            spawn.scripted()
            spawn.faceSquare(at, instant = true)
            later(SPAWN_FUSE) { explode(spawn, harmful = true, burstAfter = 2) }
        }
    }

    /** Wiki (surface shamans): 5-10 by proximity, 2 tiles round. The exit's blockers do no harm. */
    private fun explode(spawn: Npc, harmful: Boolean, burstAfter: Int) {
        if (!spawn.isSlotAssigned) return
        spawn.anim(SPAWN_EXPLODE)
        soundAt(spawn.coords, SPAWN_SCREECH, radius = 7)
        later(burstAfter) {
            if (!spawn.isSlotAssigned) return@later
            graphicAt(spawn.coords, SPAWN_BURST)
            soundAt(spawn.coords, BURST_SOUND, radius = 5)
            if (harmful) {
                for (player in raiders()) {
                    val tiles = distance(player.coords, spawn.coords)
                    if (tiles <= BLAST_RADIUS) {
                        player.typeless(maxOf(BLAST_MIN, (BLAST_MAX - tiles * 2.5).toInt()))
                    }
                }
            }
            removeNpc(spawn)
        }
    }

    override fun attack(npc: Npc, target: Player): Boolean {
        if (npc !in shamans) return false
        if (npc in jumping) return true
        val adjacent = besideFootprint(npc, target.coords, npc.size)
        var style = deps.random.of(0, if (adjacent) 6 else 5)
        if (style == 5 && !jump(npc, target)) style = if (adjacent) 6 else 4
        if (style == 5) return true
        if (style == 6) {
            target.soundSynth(MELEE_SOUND)
            npc.anim(MELEE_ANIM)
            val landed = deps.rollAccuracy(npc, target, HitType.Melee)
            val max = npc.coxMaxHit(BASE_MELEE, CoxStat.Strength).toDouble()
            target.strike(npc, HitType.Melee, max, 1, { deps.random.of(0, it) }, 0.0, landed)
            return true
        }
        soundAt(npc.centre(), SPIT_SOUND, radius = 10)
        npc.anim(RANGED_ANIM)
        if (style == 4) {
            val tile = target.coords
            val flight = if (distance(npc.centre(), tile) <= 8) ACID_NEAR else ACID_FAR
            val ticks = flight.send(deps.worldRepo, ACID, npc.centre(), tile)
            later(ticks) {
                if (!npc.isSlotAssigned) return@later
                graphicAt(tile, ACID_SPLASH)
                soundAt(tile, ACID_SOUND, radius = 8)
                for (raider in raiders()) {
                    if (distance(raider.coords, tile) > BLOB_REACH) continue
                    val damage = (deps.random.of(BLOB_MIN, BLOB_MAX) * blobShare(raider)).toInt()
                    raider.typeless(damage)
                    if (deps.random.of(0, 3) == 0) CombatEffects.poison(raider, BLOB_POISON)
                }
            }
            return true
        }
        val ticks = SPIT.send(deps.worldRepo, SPIT_PROJECTILE, npc.centre(), target.coords, target)
        val landed = deps.rollAccuracy(npc, target, HitType.Ranged)
        val max = npc.coxMaxHit(BASE_RANGED, CoxStat.Ranged).toDouble()
        target.strike(npc, HitType.Ranged, max, ticks, { deps.random.of(0, it) }, 0.0, landed)
        return true
    }

    /** The jump: up, then down beside the target 6 ticks later, crushing those around. */
    private fun jump(npc: Npc, player: Player): Boolean {
        val at = player.coords
        val landing = at.translate(-1, -1)
        for (dx in 0 until 3) {
            for (dz in 0 until 3) {
                if (!deps.collision.floorFree(landing.translate(dx, dz))) return false
            }
        }
        jumping += npc
        npc.scripted()
        npc.anim(JUMP_ANIM)
        soundAt(npc.coords, JUMP_SOUND, radius = 8)
        later(JUMP_TICKS) {
            if (!npc.isSlotAssigned) return@later
            npc.telejump(deps.collision, landing)
            npc.anim(LAND_ANIM)
            soundAt(at, MELEE_SOUND, radius = 8)
            for (raider in raiders()) {
                if (distance(raider.coords, at) <= 1) raider.typeless(deps.random.of(20, 25))
            }
        }
        later(JUMP_TICKS + 2) {
            jumping -= npc
            if (!alive(npc)) return@later
            if (player in livingRaiders()) raids.engage(npc, player) else engage(npc)
        }
        return true
    }

    override fun onNpcDeath(npc: Npc, killer: Player?) {
        if (npc !in shamans) return
        if (killer != null) {
            val name = killer.displayName
            for (player in raid.players) {
                player.raidMessage("The Lizardman Shaman slain by $name dropped seeds for all.")
            }
        }
        if (shamans.any { it !== npc && alive(it) }) return
        if (completed) return
        complete()
        later(5) { for (blocker in blockers.toList()) explode(blocker, harmful = false, burstAfter = 3) }
        later(6) { for (tendril in tendrils.toList()) removeLoc(tendril) }
        later(8) { blockerClip(false) }
    }

    /** rsprox captures: passing the spirit tendrils is a two-tile walk through them. */
    fun tendrilCrossing(player: Player, tendril: CoordGrid): CoordGrid {
        player.soundSynth(TENDRIL_SOUND)
        val here = player.coords
        val dx = Integer.signum(tendril.x - here.x)
        val dz = if (dx == 0) Integer.signum(tendril.z - here.z) else 0
        return here.translate(dx * 2, dz * 2)
    }

    private fun blockerClip(on: Boolean) {
        for (blocker in blockers) {
            if (on) deps.collision.addCollisionFlag(blocker.coords, CollisionFlag.BLOCK_WALK)
            else deps.collision.removeCollisionFlag(blocker.coords, CollisionFlag.BLOCK_WALK)
        }
    }

    override fun cleanup() {
        blockerClip(false)
        super.cleanup()
    }

    /** The share of the blob a raider takes: less for each top-tier Shayzien piece worn. */
    private fun blobShare(player: Player): Double {
        val worn = player.worn.count { obj -> SHAYZIEN.any { obj?.isType(it) == true } }
        return if (worn >= 5) 0.0 else 1.0 - worn * 0.2
    }

    companion object {
        val SHAMANS = listOf("npc.raids_lizardshaman_a", "npc.raids_lizardshaman_b")
        const val SPAWN = "npc.raids_lizardshaman_blocker"
        const val TENDRIL = "loc.raids_shaman_tendrils_entrance"
        private const val ATTACK_RANGE = 8
        private const val AGGRESSION_RANGE = 8
        private const val BASE_RANGED = 21
        private const val BASE_MELEE = 31
        private const val BLOB_MIN = 31
        private const val BLOB_MAX = 39
        private const val BLOB_POISON = 12
        private const val BLOB_REACH = 2
        private const val BLAST_RADIUS = 2
        private const val BLAST_MIN = 5
        private const val BLAST_MAX = 10
        private const val SPAWN_FUSE = 6
        private const val SPAWN_COOLDOWN = 33
        private const val JUMP_TICKS = 6
        private const val RANGED_ANIM = "seq.shay_lizard_warrior_attack_ranged"
        private const val MELEE_ANIM = "seq.shayzien_lizard_boss_tail_swipe"
        private const val JUMP_ANIM = "seq.shayzien_lizard_boss_jump"
        private const val LAND_ANIM = "seq.shayzien_lizard_boss_land"
        private const val SPAWN_EXPLODE = "seq.shayzien_lizard_boss_hands_to_head"
        private const val SPIT_PROJECTILE = "spotanim.lizardman_spit"
        private const val ACID = "spotanim.lizardshaman_spit_acid"
        private const val ACID_SPLASH = "spotanim.lizardshaman_acid_splash"
        private const val SPAWN_BURST = "spotanim.lizardshaman_spawn_explode"
        private const val SPIT_SOUND = "synth.creeper_spit"
        private const val ACID_SOUND = "synth.dagganoth_splash"
        private const val SPAWN_SCREECH = "synth.screech2"
        private const val BURST_SOUND = "synth.100_cauldron_explodes"
        private const val MELEE_SOUND = "synth.moon_fall_land"
        private const val JUMP_SOUND = "synth.jump_no_land"
        private const val TENDRIL_SOUND = "synth.ii_push_thru_wheat"

        /** rsprox captures: from 61 client cycles to 61 + 5 a tile, angle 5, heights 105 to 36. */
        private val SPIT =
            CoxProjectile(delay = 61, perTile = 5, startHeight = 105, endHeight = 36, angle = 5, progress = 128)

        /** rsprox captures: the acid lands at 150 cycles within 8 tiles and 180 beyond. */
        private val ACID_NEAR =
            CoxProjectile(delay = 61, perTile = 0, startHeight = 105, endHeight = 1, angle = 30, progress = 128, duration = 89)
        private val ACID_FAR =
            CoxProjectile(delay = 61, perTile = 0, startHeight = 105, endHeight = 1, angle = 30, progress = 128, duration = 119)

        private val SHAYZIEN =
            listOf(
                "obj.shayzien_gloves_5",
                "obj.shayzien_boots_5",
                "obj.shayzien_helm_5",
                "obj.shayzien_legs_5",
                "obj.shayzien_body_5",
            )

        /** Cache tiles by version (tsps). */
        private val SHAMAN_TILES =
            listOf(
                listOf(3273 to 5270, 3281 to 5269, 3278 to 5262, 3273 to 5255),
                listOf(3306 to 5260, 3306 to 5267, 3315 to 5267, 3316 to 5259),
                listOf(3340 to 5258, 3346 to 5259, 3341 to 5268, 3347 to 5270),
            )
        private val TENDRIL_TILES =
            listOf(
                listOf(3279 to 5249, 3280 to 5249, 3289 to 5262, 3289 to 5261),
                listOf(3311 to 5251, 3310 to 5251),
                listOf(3342 to 5251, 3343 to 5251),
            )

        /** Each blocker's tile and the tile it faces. */
        private val BLOCKER_TILES =
            listOf(
                listOf((3268 to 5263) to (3269 to 5263), (3268 to 5264) to (3269 to 5264)),
                listOf((3311 to 5275) to (3311 to 5274), (3312 to 5275) to (3312 to 5274)),
                listOf((3353 to 5265) to (3352 to 5265), (3353 to 5264) to (3352 to 5264)),
            )
    }
}

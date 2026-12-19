package org.rsmod.content.raids.tob.raid.maiden

import kotlin.math.sign
import org.rsmod.api.player.bonus.WornBonuses
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.stat.statSub
import org.rsmod.content.raids.tob.raid.TobFight
import org.rsmod.content.raids.tob.raid.TobProjectile
import org.rsmod.content.raids.tob.raid.TobRaid
import org.rsmod.content.raids.tob.raid.TobRaids
import org.rsmod.content.raids.tob.raid.TobRoom
import org.rsmod.content.raids.tob.raid.floorFree
import org.rsmod.content.raids.tob.raid.gap
import org.rsmod.content.raids.tob.raid.heal
import org.rsmod.content.raids.tob.raid.scripted
import org.rsmod.content.raids.tob.raid.spotanimAt
import org.rsmod.content.raids.tob.raid.strike
import org.rsmod.content.raids.tob.raid.typeless
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.Hit
import org.rsmod.game.hit.HitType
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.game.map.Direction
import org.rsmod.map.CoordGrid

/**
 * The Maiden of Sugadinti (tsps `MaidenRoom`). She stands still and every 10 ticks either throws
 * Blackstorm at the nearest player or, three times in ten once her blood has cooled, blood at
 * everyone. Splats and blood-spawn trails hurt and heal her; at 70, 50 and 30% Nylocas Matomenos
 * walk at her and heal her twice what they have left.
 */
class MaidenFight(raid: TobRaid, raids: TobRaids, private val bonuses: WornBonuses) :
    TobFight(raid, TobRoom.Maiden, raids) {
    private class Volley {
        var stepped = false
        var spawned = false
    }

    private class Splat(var ticks: Int, val volley: Volley)

    private class Trail(val loc: LocInfo, var ticks: Int)

    private val forms = if (raid.isEntry) ENTRY_FORMS else NORMAL_FORMS
    private val dyingForms = if (raid.isEntry) ENTRY_DYING else NORMAL_DYING
    private val matomenosType = if (raid.isEntry) ENTRY_MATOMENOS else NORMAL_MATOMENOS
    private val bloodSpawnType = if (raid.isEntry) ENTRY_BLOOD_SPAWN else NORMAL_BLOOD_SPAWN

    private var maiden: Npc? = null
    private var waiting: LocInfo? = null
    private var dying = false
    private var lethal = false
    private var attackAt = 0
    private var form = 0
    private var nylosAbsorbed = 0
    private var bloodCooldown = 0
    private var lastTarget: Player? = null

    private val splats = HashMap<CoordGrid, Splat>()
    private val trails = HashMap<CoordGrid, Trail>()
    private val matomenos = mutableListOf<Npc>()
    private val bloodSpawns = mutableListOf<Npc>()

    private val spawnTile
        get() = tile(SPAWN)

    private val centre
        get() = spawnTile.translate(SIZE / 2, SIZE / 2)

    override fun onBuild() {
        waiting = placeLoc(WAITING, SPAWN, WAITING_ANGLE, LocShape.CentrepieceStraight)
    }

    override fun onStart() {
        waiting?.let(::removeLoc)
        waiting = null
        val npc = spawn(forms.first(), SPAWN) ?: return
        npc.noneMode()
        npc.movementLocked = true
        npc.faceDirection(Direction.East)
        maiden = npc
        attackAt = cycle + FIRST_ATTACK_TICKS
    }

    override fun healthBar(): Bar? = maiden?.let { Bar(maxOf(0, it.hitpoints), it.baseHitpointsLvl) }

    override fun hitpointsFloor(npc: Npc, hit: Hit): Int {
        if (npc !== maiden) return 0
        if (!dying && hit.damage >= npc.hitpoints) lethal = true
        return 1
    }

    override fun tick() {
        val npc = maiden ?: return
        if (dying) return
        if (lethal) {
            die(npc)
            return
        }
        npc.scripted()
        checkForms(npc)
        if (cycle >= attackAt) attack(npc)
        tickSplats(npc)
        tickMatomenos(npc)
        tickBloodSpawns()
    }

    private fun die(npc: Npc) {
        dying = true
        npc.transmog(npcType(dyingForms[0]), Int.MAX_VALUE)
        npc.anim(DEATH_A)
        later(DEATH_SECOND_FORM) {
            npc.transmog(npcType(dyingForms[1]), Int.MAX_VALUE)
            npc.anim(DEATH_B)
        }
        later(DEATH_CLEAR_FLOOR) { clearNpcs() }
        later(DEATH_GONE) {
            despawn(npc)
            maiden = null
            complete()
        }
    }

    private fun clearNpcs() {
        for (npc in matomenos + bloodSpawns) despawn(npc)
        matomenos.clear()
        bloodSpawns.clear()
    }

    override fun onComplete() {
        clearNpcs()
        clearTrails()
        splats.clear()
        placeLoc(POOL, SPAWN, WAITING_ANGLE, LocShape.CentrepieceStraight)
    }

    // ------------------------------------------------------------------------- attacks

    private fun attack(npc: Npc) {
        val targets = fighters()
        val last = lastTarget
        if (last != null && targets.none { it === last }) {
            lastTarget = null
            attackAt = cycle + ATTACK_TICKS
            return
        }
        attackAt = cycle + ATTACK_TICKS
        if (targets.isEmpty()) return
        if (bloodCooldown > 0) bloodCooldown--
        if (bloodCooldown == 0 && deps.random.of(BLOOD_CHANCE_DENOMINATOR) < BLOOD_CHANCE_NUMERATOR) {
            throwBlood(npc, targets)
        } else {
            blackstorm(npc, targets)
        }
    }

    private fun nearest(npc: Npc, targets: List<Player>): Player {
        val south = spawnTile
        fun rank(player: Player): Int {
            val outside = player.coords.x >= south.x + SIZE || player.coords.z >= south.z + SIZE
            return gap(npc.coords, npc.size, player.coords, 1) * 2 + if (outside) 0 else 1
        }
        return targets.minBy(::rank)
    }

    private fun furthest(npc: Npc, targets: List<Player>): Player =
        targets.maxBy { gap(npc.coords, npc.size, it.coords, 1) }

    private fun blackstorm(npc: Npc, targets: List<Player>) {
        val target = nearest(npc, targets)
        lastTarget = target
        npc.facePathingEntitySquare(target)
        npc.anim(BLACKSTORM_SEQ)
        val cycles = BLACKSTORM.landingCycles(centre, target.coords)
        deps.worldRepo.soundArea(npc, BLACKSTORM_SOUND, delay = cycles)
        val ticks = BLACKSTORM.send(deps.worldRepo, SHADOW, centre, target.coords, target)
        val maxHit =
            if (raid.isEntry) ENTRY_BLACKSTORM + ENTRY_BLACKSTORM_PER_NYLO * nylosAbsorbed
            else BLACKSTORM_BASE + BLACKSTORM_PER_NYLO * nylosAbsorbed
        val damage =
            target.strike(npc, HitType.Magic, maxHit, ticks, { deps.random.of(0, it) }, PRAYER_MULTIPLIER)
        if (damage > 0 && deps.random.randomBoolean()) drainStats(target, damage)
    }

    private fun drainStats(player: Player, damage: Int) {
        val amount = (damage + 1) / DRAIN_DIVISOR
        if (amount <= 0) return
        val attack =
            listOf(
                bonuses.offensiveStabBonus(player),
                bonuses.offensiveSlashBonus(player),
                bonuses.offensiveCrushBonus(player),
                bonuses.offensiveMagicBonus(player),
                bonuses.offensiveRangedBonus(player),
            )
        var best = 0
        for (i in 1 until attack.size) if (attack[i] > attack[best]) best = i
        val stats =
            when {
                best <= 2 -> MELEE_STATS
                best == 3 -> MAGIC_STATS
                else -> RANGED_STATS
            }
        for (stat in stats) player.statSub(stat, constant = amount, percent = 0)
        player.mes("Your stats are drained.")
    }

    private fun throwBlood(npc: Npc, targets: List<Player>) {
        bloodCooldown = BLOOD_COOLDOWN + 1
        npc.anim(BLOOD_SEQ)
        val tiles = targets.map { it.coords }.toMutableList()
        val around = furthest(npc, targets).coords
        repeat(EXTRA_SPLATS) {
            tiles += around.translate(deps.random.of(-2, 2), deps.random.of(-2, 2))
        }
        val volley = Volley()
        val aimed = HashSet<CoordGrid>()
        for ((index, tile) in tiles.withIndex()) {
            if (tile in aimed || tile in splats || !deps.collision.floorFree(tile)) continue
            aimed += tile
            val projectile = if (index < targets.size) BLOOD else BLOOD_EXTRA
            projectile.send(deps.worldRepo, BLOOD_PROJECTILE, centre, tile)
            val cycles = projectile.landingCycles(centre, tile)
            deps.worldRepo.spotanimAt(LINGERING, tile, cycles)
            deps.worldRepo.soundArea(tile, BLOOD_SOUND, delay = cycles)
            later(cycles / TobProjectile.CYCLES) { landSplat(tile, volley) }
        }
    }

    private fun landSplat(tile: CoordGrid, volley: Volley) {
        if (tile in splats || !isStarted || dying) return
        splats[tile] = Splat(SPLAT_TICKS, volley)
        later(SPLAT_SPAWN_ROLL) { rollBloodSpawn(tile, volley) }
    }

    private fun rollBloodSpawn(tile: CoordGrid, volley: Volley) {
        if (bloodSpawns.size >= BLOOD_SPAWN_MAX || !isStarted || dying) return
        if (!volley.stepped && volley.spawned) return
        val chance = if (volley.stepped) BLOOD_SPAWN_STEPPED_CHANCE else BLOOD_SPAWN_CHANCE
        if (deps.random.of(PERCENT) >= chance) return
        val spawn = spawn(bloodSpawnType, raids.toStatic(raid, tile), scale = false) ?: return
        val hp = raid.scaleHitpoints(if (raid.isEntry) ENTRY_BLOOD_SPAWN_HP else BLOOD_SPAWN_HP)
        spawn.baseHitpointsLvl = hp
        spawn.hitpoints = hp
        spawn.noneMode()
        volley.spawned = true
        bloodSpawns += spawn
    }

    // ------------------------------------------------------------------------- the floor

    private fun tickSplats(npc: Npc) {
        splats.entries.removeIf { --it.value.ticks <= 0 }
        val iterator = trails.entries.iterator()
        while (iterator.hasNext()) {
            val trail = iterator.next().value
            if (--trail.ticks <= 0) {
                removeLoc(trail.loc)
                iterator.remove()
            }
        }
        for (player in fighters()) {
            val splat = splats[player.coords]
            if (splat != null) {
                splat.volley.stepped = true
                val damage =
                    if (raid.isEntry) ENTRY_SPLAT + ENTRY_SPLAT_PER_NYLO * nylosAbsorbed
                    else SPLAT_BASE + SPLAT_PER_NYLO * nylosAbsorbed
                player.typeless(damage)
                npc.heal(damage)
                player.statSub(PRAYER, constant = damage / 2, percent = 0)
            } else if (player.coords in trails) {
                val damage =
                    if (raid.isEntry) deps.random.of(ENTRY_TRAIL_MIN, ENTRY_TRAIL_MAX)
                    else deps.random.of(TRAIL_MIN, TRAIL_MAX)
                player.typeless(damage)
                npc.heal(damage)
            }
        }
    }

    private fun leaveTrail(tile: CoordGrid) {
        val existing = trails[tile]
        if (existing != null) {
            existing.ticks = TRAIL_TICKS
            return
        }
        val loc =
            placeLoc(TRAIL, raids.toStatic(raid, tile), deps.random.of(0, 3), LocShape.CentrepieceStraight)
        trails[tile] = Trail(loc, TRAIL_TICKS)
    }

    private fun clearTrails() {
        for (trail in trails.values) removeLoc(trail.loc)
        trails.clear()
    }

    // ------------------------------------------------------------------------- Matomenos

    private fun checkForms(npc: Npc) {
        val share = npc.hitpoints.toDouble() / maxOf(1, npc.baseHitpointsLvl)
        while (form < THRESHOLDS.size && share <= THRESHOLDS[form]) {
            form++
            npc.transmog(npcType(forms[form]), Int.MAX_VALUE)
            spawnMatomenos()
        }
    }

    private fun spawnMatomenos() {
        val perPlayer = if (raid.isEntry) ENTRY_MATOMENOS_PER_PLAYER else MATOMENOS_PER_PLAYER
        val max = if (raid.isEntry) ENTRY_MATOMENOS_MAX else MATOMENOS_MAX
        val count = minOf(max, perPlayer * maxOf(1, fighters().size))
        val tiles = if (count >= MATOMENOS_TILES.size) MATOMENOS_TILES else MATOMENOS_TILES.shuffled().take(count)
        for (static in tiles) {
            val nylo = spawn(matomenosType, static) ?: continue
            nylo.noneMode()
            nylo.faceDirection(if (static.z > SPAWN.z) Direction.SouthWest else Direction.NorthWest)
            matomenos += nylo
        }
    }

    private fun tickMatomenos(npc: Npc) {
        val iterator = matomenos.iterator()
        while (iterator.hasNext()) {
            val nylo = iterator.next()
            if (nylo.hitpoints <= 0 || !nylo.isSlotAssigned) {
                iterator.remove()
                continue
            }
            nylo.scripted()
            if (gap(nylo, npc) <= 1) {
                npc.heal(2 * nylo.hitpoints)
                nylosAbsorbed++
                iterator.remove()
                nylo.routeDestination.clear()
                nylo.anim(MATOMENOS_REACHED)
                later(MATOMENOS_REMOVAL_TICKS) { despawn(nylo) }
                continue
            }
            if (nylo.isFrozen() || nylo.routeDestination.isNotEmpty()) continue
            nylo.walk(reachTile(nylo.coords))
        }
    }

    private fun reachTile(from: CoordGrid): CoordGrid {
        val south = spawnTile
        var x = from.x
        var z = from.z
        fun touching(): Boolean = gap(CoordGrid(x, z, from.level), MATOMENOS_SIZE, south, SIZE) <= 1
        while (!touching()) {
            x += (south.x - x).sign
            z += (south.z - z).sign
        }
        return CoordGrid(x, z, from.level)
    }

    private fun tickBloodSpawns() {
        val iterator = bloodSpawns.iterator()
        while (iterator.hasNext()) {
            val spawn = iterator.next()
            if (spawn.hitpoints <= 0 || !spawn.isSlotAssigned) {
                iterator.remove()
                continue
            }
            spawn.scripted()
            val at = spawn.coords
            leaveTrail(at)
            if (spawn.isFrozen() || spawn.routeDestination.isNotEmpty()) continue
            val next = at.translate(deps.random.of(-1, 1), deps.random.of(-1, 1))
            if (deps.collision.floorFree(next)) spawn.walk(next)
        }
    }

    private fun Npc.isFrozen(): Boolean = vars[FREEZE_END] > cycle

    private companion object {
        val SPAWN = CoordGrid(3162, 4444, 0)
        const val SIZE = 6
        const val MATOMENOS_SIZE = 2
        const val WAITING_ANGLE = 3

        const val WAITING = "loc.tob_maiden_initial"
        const val POOL = "loc.tob_maiden_dead_remains"
        const val TRAIL = "loc.tob_maiden_blood"

        val NORMAL_FORMS =
            listOf("npc.tob_maiden_100", "npc.tob_maiden_70", "npc.tob_maiden_50", "npc.tob_maiden_30")
        val ENTRY_FORMS =
            listOf(
                "npc.tob_maiden_100_story",
                "npc.tob_maiden_70_story",
                "npc.tob_maiden_50_story",
                "npc.tob_maiden_30_story",
            )
        val NORMAL_DYING = listOf("npc.tob_maiden_dying_a", "npc.tob_maiden_dying_b")
        val ENTRY_DYING = listOf("npc.tob_maiden_dying_a_story", "npc.tob_maiden_dying_b_story")
        const val NORMAL_MATOMENOS = "npc.maiden_elemental"
        const val ENTRY_MATOMENOS = "npc.maiden_elemental_story"
        const val NORMAL_BLOOD_SPAWN = "npc.maiden_blood_slug"
        const val ENTRY_BLOOD_SPAWN = "npc.maiden_blood_slug_story"

        const val BLOOD_SEQ = "seq.maiden_attack_blood"
        const val BLACKSTORM_SEQ = "seq.maiden_attack_special"
        const val DEATH_A = "seq.maiden_death_a"
        const val DEATH_B = "seq.maiden_death_b"
        const val MATOMENOS_REACHED = "seq.elemental_death"

        const val SHADOW = "spotanim.maiden_shadow_proj"
        const val BLOOD_PROJECTILE = "spotanim.maiden_blood_proj"
        const val LINGERING = "spotanim.maiden_lingering_blood"
        const val BLACKSTORM_SOUND = "synth.shadow_blitz_impact"
        const val BLOOD_SOUND = "synth.tob_maiden_blood_impact"

        val BLACKSTORM = TobProjectile(109, 10, 0, 0, 0, 11)
        val BLOOD = TobProjectile(20, 15, 40, 0, 15, 11)
        val BLOOD_EXTRA = TobProjectile(45, 15, 40, 0, 15, 11)

        const val ATTACK_TICKS = 10
        const val FIRST_ATTACK_TICKS = 9
        const val BLOOD_CHANCE_NUMERATOR = 3
        const val BLOOD_CHANCE_DENOMINATOR = 10
        const val BLOOD_COOLDOWN = 2
        const val EXTRA_SPLATS = 2
        const val BLACKSTORM_BASE = 36.5
        const val BLACKSTORM_PER_NYLO = 3.5
        const val ENTRY_BLACKSTORM = 18.25
        const val ENTRY_BLACKSTORM_PER_NYLO = 1.75
        const val PRAYER_MULTIPLIER = 0.5
        const val DRAIN_DIVISOR = 5

        const val SPLAT_BASE = 10
        const val SPLAT_PER_NYLO = 2
        const val ENTRY_SPLAT = 5
        const val ENTRY_SPLAT_PER_NYLO = 1
        const val SPLAT_TICKS = 10
        const val SPLAT_SPAWN_ROLL = 10
        const val BLOOD_SPAWN_MAX = 8
        const val PERCENT = 100
        const val BLOOD_SPAWN_CHANCE = 10
        const val BLOOD_SPAWN_STEPPED_CHANCE = 20
        const val BLOOD_SPAWN_HP = 120
        const val ENTRY_BLOOD_SPAWN_HP = 7
        const val TRAIL_TICKS = 29
        const val TRAIL_MIN = 5
        const val TRAIL_MAX = 13
        const val ENTRY_TRAIL_MIN = 2
        const val ENTRY_TRAIL_MAX = 5

        val THRESHOLDS = listOf(0.7, 0.5, 0.3)
        const val MATOMENOS_PER_PLAYER = 2
        const val MATOMENOS_MAX = 10
        const val ENTRY_MATOMENOS_PER_PLAYER = 1
        const val ENTRY_MATOMENOS_MAX = 5
        const val MATOMENOS_REMOVAL_TICKS = 2
        val MATOMENOS_TILES =
            listOf(
                CoordGrid(3173, 4456, 0),
                CoordGrid(3177, 4456, 0),
                CoordGrid(3181, 4456, 0),
                CoordGrid(3185, 4456, 0),
                CoordGrid(3185, 4454, 0),
                CoordGrid(3173, 4436, 0),
                CoordGrid(3177, 4436, 0),
                CoordGrid(3181, 4436, 0),
                CoordGrid(3185, 4436, 0),
                CoordGrid(3185, 4438, 0),
            )

        const val DEATH_SECOND_FORM = 3
        const val DEATH_CLEAR_FLOOR = 4
        const val DEATH_GONE = 7

        const val PRAYER = "stat.prayer"
        val MELEE_STATS = listOf("stat.attack", "stat.strength")
        val MAGIC_STATS = listOf("stat.magic")
        val RANGED_STATS = listOf("stat.ranged")
        const val FREEZE_END = "varn.freeze_end_clock"
    }
}

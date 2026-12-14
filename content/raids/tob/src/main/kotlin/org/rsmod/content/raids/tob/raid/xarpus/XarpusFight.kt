package org.rsmod.content.raids.tob.raid.xarpus

import kotlin.math.abs
import org.rsmod.api.combat.commons.CombatEffects
import org.rsmod.api.npc.heal
import org.rsmod.api.player.output.mes
import org.rsmod.content.raids.tob.raid.TobFight
import org.rsmod.content.raids.tob.raid.TobProjectile
import org.rsmod.content.raids.tob.raid.TobRaid
import org.rsmod.content.raids.tob.raid.TobRaids
import org.rsmod.content.raids.tob.raid.TobRoom
import org.rsmod.content.raids.tob.raid.distance
import org.rsmod.content.raids.tob.raid.gap
import org.rsmod.content.raids.tob.raid.scripted
import org.rsmod.content.raids.tob.raid.spotanimAt
import org.rsmod.content.raids.tob.raid.typeless
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitBuilder
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid

/**
 * Xarpus (tsps `XarpusRoom`). While it feeds, exhumed rise from the floor and send it healing
 * orbs unless someone stands on them; its maximum grows with each heal. Then it rises, its stats
 * raised by what it absorbed, and spits at each player in turn: the splat poisons the 3x3 round
 * it, splashes on to the next players and stays as a pool that hurts whoever stands or runs on
 * it. Below a third of its hitpoints it screeches and stares at one quadrant, turning every 8
 * ticks, and every hit from where it looks comes back as heavy poison damage.
 */
class XarpusFight(raid: TobRaid, raids: TobRaids) : TobFight(raid, TobRoom.Xarpus, raids) {
    private enum class Phase {
        Waiting,
        Recovery,
        Poison,
        Counter,
    }

    private enum class Quadrant(val face: Int, val lookX: Int, val lookZ: Int) {
        SouthEast(0, 18, -22),
        SouthWest(1, -22, -22),
        NorthWest(2, -22, 18),
        NorthEast(3, 18, 18);

        companion object {
            fun of(tile: CoordGrid): Quadrant =
                when {
                    tile.x >= CENTRE.x && tile.z < CENTRE.z -> SouthEast
                    tile.x < CENTRE.x && tile.z <= CENTRE.z -> SouthWest
                    tile.x < CENTRE.x -> NorthWest
                    else -> NorthEast
                }
        }
    }

    private class Exhumed(val loc: LocInfo, val tile: CoordGrid, var age: Int = 0)

    private class Recovery(var left: Int, val heal: Int, val every: Int, var nextAt: Int, var after: Int? = null)

    private class Aim(val target: Player, val tile: CoordGrid)

    private var xarpus: Npc? = null
    private var phase = Phase.Waiting
    private var ticks = 0
    private var hitpointCap = 0
    private var absorbed = 0
    private var uplift = 0.0
    private var stareAt = 0
    private var recovery: Recovery? = null
    private var aim: Aim? = null
    private var lastTarget: Player? = null
    private var staring: Quadrant? = null
    private var turnedAt = -1
    private var nextTurn = 0
    private val exhumed = mutableListOf<Exhumed>()
    private val pools = HashMap<CoordGrid, LocInfo>()
    private val lastTiles = HashMap<Player, CoordGrid>()

    private val size: Int
        get() = raid.players.size.coerceIn(1, MAX_TEAM)

    override fun onBuild() {
        val npc = spawn(if (raid.isEntry) ENTRY_WAITING else WAITING, SPAWN, scale = false) ?: return
        npc.noneMode()
        npc.movementLocked = true
        val hp = raid.scaleHitpoints(if (raid.isEntry) ENTRY_HP else HP)
        hitpointCap = (hp / START_SHARE).toInt()
        npc.baseHitpointsLvl = hp
        npc.hitpoints = hp
        xarpus = npc
    }

    override fun onStart() {
        val npc = xarpus ?: return
        npc.transmog(npcType(if (raid.isEntry) ENTRY_FEEDING else FEEDING), Int.MAX_VALUE)
        val heal = if (raid.isEntry) ENTRY_HEAL else HEAL[size]
        recovery = Recovery(COUNT[size], heal, EVERY[size], deps.random.of(FIRST_MIN, FIRST_MAX))
        phase = Phase.Recovery
        ticks = 0
    }

    override fun healthBar(): Bar? {
        val npc = xarpus ?: return null
        val kind = if (phase == Phase.Recovery) Bar.DISABLED else Bar.REGULAR
        return Bar(maxOf(0, npc.hitpoints), npc.baseHitpointsLvl, kind)
    }

    override fun tick() {
        val npc = xarpus ?: return
        if (!npc.isSlotAssigned || npc.hitpoints <= 0) {
            complete()
            return
        }
        npc.scripted()
        ticks++
        when (phase) {
            Phase.Recovery -> tickRecovery()
            Phase.Poison -> tickPoison(npc)
            Phase.Counter -> tickCounter(npc)
            Phase.Waiting -> {}
        }
        tickFloor(npc)
    }

    override fun onComplete() {
        for (pool in pools.values) removeLoc(pool)
        pools.clear()
        for (entry in exhumed) removeLoc(entry.loc)
        exhumed.clear()
    }

    private fun at(player: Player): CoordGrid = raids.toStatic(raid, player.coords)

    private fun centre(): CoordGrid = tile(CoordGrid(CENTRE.x, CENTRE.z, PLANE))

    private fun hurt(player: Player, amount: Int) {
        if (!isStarted || fighters().none { it === player }) return
        player.typeless(amount)
    }

    // ------------------------------------------------------------------------- recovery

    private fun tickRecovery() {
        val recovery = recovery ?: return
        if (recovery.left > 0 && ticks >= recovery.nextAt) {
            recovery.nextAt += recovery.every
            raiseExhumed(recovery)
        }
        for (entry in exhumed.toList()) tickExhumed(entry, recovery)
        if (recovery.left > 0 || exhumed.isNotEmpty()) return
        val after = recovery.after ?: (ticks + deps.random.of(RISE_AFTER_MIN, RISE_AFTER_MAX))
        recovery.after = after
        if (ticks >= after) rise()
    }

    private fun raiseExhumed(recovery: Recovery) {
        recovery.left--
        val static = randomFloor()
        val loc = placeLoc(EXHUMED, static, 0, LocShape.GroundDecor)
        deps.worldRepo.soundArea(tile(static), EXHUMED_RISE_SOUND)
        exhumed += Exhumed(loc, static)
        later(1) { deps.worldRepo.locAnim(loc, EXHUMED_SEQ) }
    }

    private fun tickExhumed(entry: Exhumed, recovery: Recovery) {
        entry.age++
        val real = tile(entry.tile)
        if (entry.age > EXHUMED_LIFESPAN) {
            removeLoc(entry.loc)
            exhumed.remove(entry)
            deps.worldRepo.spotanimAt(EXHUMED_GONE, real)
            deps.worldRepo.soundArea(real, EXHUMED_GONE_SOUND)
            return
        }
        if (entry.age <= EXHUMED_RISING) return
        if (fighters().any { at(it) == entry.tile }) return
        val npc = xarpus ?: return
        absorbed++
        val ticks = ORB.send(deps.worldRepo, ORB_GRAPHIC, real, middle(npc))
        deps.worldRepo.soundArea(real, ORB_SOUND)
        later(ticks) { absorb(recovery.heal) }
    }

    /** An orb lands: the bar stays full, so the maximum rises with it, up to its true maximum. */
    private fun absorb(amount: Int) {
        val npc = xarpus ?: return
        if (npc.hitpoints <= 0) return
        npc.baseHitpointsLvl = minOf(hitpointCap, maxOf(npc.baseHitpointsLvl, npc.hitpoints + amount))
        npc.heal(amount, showHitsplat = true)
        deps.worldRepo.soundArea(centre(), ABSORB_SOUND)
    }

    private fun rise() {
        val npc = xarpus ?: return
        npc.transmog(npcType(if (raid.isEntry) ENTRY_FIGHTING else FIGHTING), Int.MAX_VALUE)
        npc.telejump(deps.collision, tile(SPAWN.translate(-1, -1)))
        npc.anim(RISE_SEQ)
        uplift = absorbed * ABSORB_UPLIFT
        val raise = 1 + uplift
        npc.baseAttackLvl = (npc.baseAttackLvl * raise).toInt()
        npc.attackLvl = npc.baseAttackLvl
        npc.baseStrengthLvl = (npc.baseStrengthLvl * raise).toInt()
        npc.strengthLvl = npc.baseStrengthLvl
        npc.baseDefenceLvl = (npc.baseDefenceLvl * raise).toInt()
        npc.defenceLvl = npc.baseDefenceLvl
        npc.baseRangedLvl = (npc.baseRangedLvl * raise).toInt()
        npc.rangedLvl = npc.baseRangedLvl
        npc.baseMagicLvl = (npc.baseMagicLvl * raise).toInt()
        npc.magicLvl = npc.baseMagicLvl
        npc.baseHitpointsLvl = npc.hitpoints
        stareAt = Math.ceil(npc.hitpoints * COUNTER_BELOW).toInt()
        phase = Phase.Poison
        ticks = 0
        lastTarget = null
        aim = null
        raids.refreshHealthBars(raid)
    }

    // ------------------------------------------------------------------------- poison

    private fun tickPoison(npc: Npc) {
        if (ticks < FIRST_AIM) return
        when ((ticks - FIRST_AIM) % POISON_EVERY) {
            0 -> {
                if (npc.hitpoints <= stareAt) {
                    startCounter(npc)
                    return
                }
                takeAim(npc)
            }
            1 -> aim?.let { spitAtAim(npc, it) }
        }
    }

    private fun takeAim(npc: Npc) {
        val team = fighters()
        aim = null
        if (team.isEmpty()) return
        val index = team.indexOfFirst { it === lastTarget }
        val target = team[(index + 1) % team.size]
        lastTarget = target
        val tile = at(target)
        aim = Aim(target, tile)
        npc.faceSquare(tile(tile))
    }

    private fun spitAtAim(npc: Npc, aim: Aim) {
        this.aim = null
        npc.anim(SPIT_SEQ)
        spit(middle(npc), aim.tile, aim.target, first = true)
    }

    private fun spit(from: CoordGrid, static: CoordGrid, target: Player?, first: Boolean) {
        val real = tile(static)
        val ticks = (if (first) SPIT else SPLASH).send(deps.worldRepo, SPIT_GRAPHIC, from, real)
        later(ticks) {
            if (!isStarted) return@later
            placePool(static)
            deps.worldRepo.spotanimAt(SPLASH_GRAPHIC, real)
            for (player in fighters()) {
                if (distance(at(player), static) > 1) continue
                hurt(player, deps.random.of(splatMin, splatMax))
                CombatEffects.poison(player, SPLAT_POISON)
            }
            if (first && target != null) splash(static, target)
        }
    }

    private fun splash(static: CoordGrid, target: Player) {
        val team = fighters()
        if (team.size < 2) return
        val start = team.indexOfFirst { it === target }
        val twoChance = if (raid.isEntry) ENTRY_TWO_CHANCE else TWO_CHANCE
        val count = if (deps.random.of(0, CHANCE_SCALE - 1) < twoChance * CHANCE_SCALE) 2 else 1
        for (i in 1..count) {
            val next = team[(start + i + team.size) % team.size]
            spit(tile(static), at(next), null, first = false)
        }
    }

    private fun placePool(static: CoordGrid) {
        if (static in pools) return
        val pool = placeLoc(MIASMA, static, Quadrant.of(static).face, LocShape.GroundDecor)
        pools[static] = pool
        deps.worldRepo.soundArea(tile(static), POOL_SOUND)
        later(POOL_ANIMATE_DELAY) { deps.worldRepo.locAnim(pool, SPLAT_SEQ) }
    }

    /** The pools, and once it flies the pebbles under Xarpus, every tick. */
    private fun tickFloor(npc: Npc) {
        for (player in fighters()) {
            val now = at(player)
            val was = lastTiles.put(player, now)
            val crossed = was?.let { passedOver(it, now) }
            if (now in pools) {
                hurt(player, poolDamage())
            } else if (crossed != null && crossed in pools) {
                later(1) { hurt(player, poolDamage()) }
            }
            if (phase != Phase.Recovery && phase != Phase.Waiting && gap(npc, player) == 0) {
                GUANO.send(deps.worldRepo, PEBBLES, middle(npc), player.coords, player)
                later(1) { hurt(player, deps.random.of(1, UNDER_MAX)) }
            }
        }
    }

    private fun poolDamage(): Int = (deps.random.of(poolMin, poolMax) * (1 + uplift)).toInt()

    // ------------------------------------------------------------------------- counter

    private fun startCounter(npc: Npc) {
        phase = Phase.Counter
        ticks = 0
        aim = null
        staring = null
        nextTurn = FIRST_LOOK
        npc.say(SCREECH)
        deps.worldRepo.soundArea(centre(), STARE_SOUND)
        for (player in roomPlayers()) player.mes(STARE_START)
    }

    private fun tickCounter(npc: Npc) {
        if (ticks < nextTurn) return
        val choices = Quadrant.entries.filter { it != staring }
        turn(npc, deps.random.pick(choices))
    }

    private fun turn(npc: Npc, quadrant: Quadrant) {
        staring = quadrant
        turnedAt = cycle
        nextTurn = ticks + TURN_TICKS
        npc.faceSquare(tile(CoordGrid(CENTRE.x + quadrant.lookX, CENTRE.z + quadrant.lookZ, PLANE)))
    }

    override fun modifyHit(npc: Npc, hit: HitBuilder) {
        if (npc !== xarpus) return
        if (phase == Phase.Waiting || phase == Phase.Recovery) {
            hit.damage = 0
            return
        }
        if (phase != Phase.Counter) return
        val look = staring ?: return
        val attacker = if (hit.isFromPlayer) hit.sourceSlot?.let { deps.playerList[it] } else null
        if (attacker == null || fighters().none { it === attacker }) return
        if (Quadrant.of(at(attacker)) == look && turnedAt != cycle) retaliate(attacker)
    }

    private fun retaliate(attacker: Player) {
        val ticks = RETALIATION.send(deps.worldRepo, SPIT_GRAPHIC, centre(), attacker.coords, attacker)
        later(ticks) {
            attacker.mes(RETALIATION_MESSAGE)
            attacker.spotanim(SPLASH_GRAPHIC, height = RETALIATION_HEIGHT)
            val raise = 1 + RETALIATION_SHARE * uplift
            hurt(attacker, (deps.random.of(retaliateMin, retaliateMax) * raise).toInt())
        }
    }

    // ------------------------------------------------------------------------- helpers

    private val splatMin get() = if (raid.isEntry) ENTRY_SPLAT_MIN else SPLAT_MIN
    private val splatMax get() = if (raid.isEntry) ENTRY_SPLAT_MAX else SPLAT_MAX
    private val poolMin get() = if (raid.isEntry) ENTRY_POOL_MIN else POOL_MIN
    private val poolMax get() = if (raid.isEntry) ENTRY_POOL_MAX else POOL_MAX
    private val retaliateMin get() = if (raid.isEntry) ENTRY_RETALIATE_MIN else RETALIATE_MIN
    private val retaliateMax get() = if (raid.isEntry) ENTRY_RETALIATE_MAX else RETALIATE_MAX

    private fun middle(npc: Npc): CoordGrid = npc.coords.translate(npc.size / 2, npc.size / 2)

    /** Anywhere in the arena but the centre, on no pool or other exhumed. */
    private fun randomFloor(): CoordGrid {
        repeat(FLOOR_TRIES) {
            val tile =
                CoordGrid(
                    deps.random.of(ARENA_MIN_X, ARENA_MAX_X),
                    deps.random.of(ARENA_MIN_Z, ARENA_MAX_Z),
                    PLANE,
                )
            val reach = distance(tile, CENTRE)
            if (reach <= EXHUMED_CLEARANCE || reach > EXHUMED_REACH) return@repeat
            if (tile in pools || exhumed.any { it.tile == tile }) return@repeat
            return tile
        }
        return CoordGrid(CENTRE.x + EXHUMED_CLEARANCE + 1, CENTRE.z, PLANE)
    }

    /** The tile a straight two-tile run step passed over, or null. */
    private fun passedOver(from: CoordGrid, to: CoordGrid): CoordGrid? {
        val dx = to.x - from.x
        val dz = to.z - from.z
        if (maxOf(abs(dx), abs(dz)) != 2 || dx % 2 != 0 || dz % 2 != 0) return null
        return CoordGrid(from.x + dx / 2, from.z + dz / 2, from.level)
    }

    companion object {
        private const val WAITING = "npc.tob_xarpus_static"
        private const val FEEDING = "npc.tob_xarpus_feeding"
        private const val FIGHTING = "npc.tob_xarpus_combat"
        private const val ENTRY_WAITING = "npc.tob_xarpus_static_story"
        private const val ENTRY_FEEDING = "npc.tob_xarpus_feeding_story"
        private const val ENTRY_FIGHTING = "npc.tob_xarpus_combat_story"

        val HIT_TYPES =
            listOf(WAITING, FEEDING, FIGHTING, ENTRY_WAITING, ENTRY_FEEDING, ENTRY_FIGHTING)

        private const val EXHUMED = "loc.tob_xarpus_exhumed"
        private const val MIASMA = "loc.tob_xarpus_acidpool"

        private const val SPIT_SEQ = "seq.tob_xarpus_attack_ranged"
        private const val RISE_SEQ = "seq.tob_xarpus_fly_up"
        private const val EXHUMED_SEQ = "seq.tob_xarpus_exhumed_loop"
        private const val SPLAT_SEQ = "seq.tob_xarpus_acid_splat_loop"

        private const val EXHUMED_GONE = "spotanim.tob_xarpus_exhumed_end"
        private const val ORB_GRAPHIC = "spotanim.tob_xarpus_exhumed_energyorb"
        private const val SPIT_GRAPHIC = "spotanim.tob_xarpus_acidspit"
        private const val SPLASH_GRAPHIC = "spotanim.tob_xarpus_acidsplash"
        private const val PEBBLES = "spotanim.tob_xarpus_guano"

        private const val EXHUMED_RISE_SOUND = "synth.tob_xarpus_exhumes_open"
        private const val ORB_SOUND = "synth.tob_xarpus_exhume_health_shots"
        private const val ABSORB_SOUND = "synth.tob_xarpus_swollowing_health"
        private const val EXHUMED_GONE_SOUND = "synth.tob_xarpus_exhumes_close"
        private const val POOL_SOUND = "synth.tob_xarpus_acid_floor_hit"
        private const val STARE_SOUND = "synth.tob_xarpus_damaged_screech"

        private const val SCREECH = "Screeeeech!"
        private const val STARE_START = "Xarpus begins to stare intently."
        private const val RETALIATION_MESSAGE =
            "<col=bf0000>Xarpus is staring in your direction and retaliates with a powerful attack!</col>"

        private val ORB = TobProjectile(0, 10, 0, 67, 50, 0)
        private val SPIT = TobProjectile(30, 30, 100, 0, 16, 32, duration = -60, minDuration = 30)
        private val SPLASH = TobProjectile(15, 30, 0, 0, 45, 32, duration = 15)
        private val RETALIATION = TobProjectile(0, 0, 87, 20, 16, 32, duration = 25)
        private val GUANO = TobProjectile(0, 0, 40, 24, 0, 0, duration = 20)

        private const val PLANE = 1
        private val SPAWN = CoordGrid(3169, 4386, PLANE)
        private val CENTRE = CoordGrid(3170, 4387, PLANE)
        private const val ARENA_MIN_X = 3163
        private const val ARENA_MAX_X = 3177
        private const val ARENA_MIN_Z = 4380
        private const val ARENA_MAX_Z = 4394

        private const val MAX_TEAM = 5
        private const val HP = 5000
        private const val ENTRY_HP = 2550
        private const val START_SHARE = 0.75
        private val COUNT = intArrayOf(0, 7, 9, 12, 15, 18)
        private val HEAL = intArrayOf(0, 20, 16, 12, 9, 8)
        private val EVERY = intArrayOf(0, 12, 8, 8, 4, 4)
        private const val ENTRY_HEAL = 6
        private const val FIRST_MIN = 8
        private const val FIRST_MAX = 12
        private const val EXHUMED_REACH = 7
        private const val EXHUMED_CLEARANCE = 1
        private const val EXHUMED_LIFESPAN = 11
        private const val EXHUMED_RISING = 3
        private const val RISE_AFTER_MIN = 8
        private const val RISE_AFTER_MAX = 9
        private const val POOL_ANIMATE_DELAY = 2
        private const val FLOOR_TRIES = 50

        private const val POISON_EVERY = 4
        private const val FIRST_AIM = 8
        private const val UNDER_MAX = 9
        private const val SPLAT_MIN = 2
        private const val SPLAT_MAX = 6
        private const val POOL_MIN = 4
        private const val POOL_MAX = 8
        private const val RETALIATE_MIN = 50
        private const val RETALIATE_MAX = 75
        private const val ENTRY_SPLAT_MIN = 2
        private const val ENTRY_SPLAT_MAX = 4
        private const val ENTRY_POOL_MIN = 3
        private const val ENTRY_POOL_MAX = 6
        private const val ENTRY_RETALIATE_MIN = 38
        private const val ENTRY_RETALIATE_MAX = 56
        private const val SPLAT_POISON = 2
        private const val TWO_CHANCE = 0.4
        private const val ENTRY_TWO_CHANCE = 0.0
        private const val CHANCE_SCALE = 1000
        private const val ABSORB_UPLIFT = 0.014
        private const val RETALIATION_SHARE = 0.4
        private const val RETALIATION_HEIGHT = 80

        private const val COUNTER_BELOW = 1.0 / 3
        private const val FIRST_LOOK = 8
        private const val TURN_TICKS = 8
    }
}

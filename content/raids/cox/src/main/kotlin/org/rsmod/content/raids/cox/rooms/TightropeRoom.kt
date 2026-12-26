package org.rsmod.content.raids.cox.rooms

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import kotlin.math.sign
import org.rsmod.api.npc.queueDeath
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.player.stat.agilityLvl
import org.rsmod.api.player.stat.baseAgilityLvl
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.content.raids.cox.layout.CoxMapRoom
import org.rsmod.content.raids.cox.raid.CoxProjectile
import org.rsmod.content.raids.cox.raid.CoxRaid
import org.rsmod.content.raids.cox.raid.CoxRaids
import org.rsmod.content.raids.cox.raid.CoxRoom
import org.rsmod.content.raids.cox.raid.CoxStat
import org.rsmod.content.raids.cox.raid.coxMaxHit
import org.rsmod.content.raids.cox.raid.distance
import org.rsmod.content.raids.cox.raid.floorFree
import org.rsmod.content.raids.cox.raid.rollAccuracy
import org.rsmod.content.raids.cox.raid.strike
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.game.loc.LocInfo
import org.rsmod.map.CoordGrid

/**
 * The Tightrope room (the deathly room), from tsps `Tightrope.ChambersOfXeric.js`.
 *
 * Wiki: deathly rangers and mages guard a keystone across a tightrope; crossing needs an Agility
 * level between 80% and 100% of the party's average, and makes whoever crosses their target. The
 * keystone dispels the shimmering barrier, kills any guard left and pays 2,000 points. rsprox
 * captures: crossing starts 2 ticks after the click, a tile a tick, with Agility XP of a tenth of
 * the rope's level the tick after arriving; attacks loosed during a crossing all land then.
 */
class TightropeRoom(raid: CoxRaid, record: CoxMapRoom, raids: CoxRaids) : CoxRoom(raid, record, raids) {
    private val guards = mutableListOf<Npc>()
    private val arrivals = HashMap<Player, Int>()
    private var barrier: LocInfo? = null
    private var requirement = 1

    override fun load() {
        val room = record ?: return
        val (rangers, mages) = counts(raid.scale)
        val taken = HashSet<CoordGrid>()
        for (at in guardTiles(MAGE_TILES[room.variant], mages, taken)) addGuard(MAGE, at)
        for (at in guardTiles(RANGER_TILES[room.variant], rangers, taken)) addGuard(RANGER, at)
        val (x, z, face) = BARRIERS[room.variant]
        barrier = placeLoc(BARRIER, roomLoc(BARRIER, x, z, face), angle(face))
        val raiders = raid.players.toList()
        val average = raiders.sumOf { it.baseAgilityLvl }.toDouble() / maxOf(1, raiders.size)
        requirement = maxOf(1, (average * (0.8 + deps.random.of(0, 200) / 1000.0)).toInt())
    }

    private fun guardTiles(spots: List<Pair<Int, Int>>, count: Int, taken: MutableSet<CoordGrid>): List<CoordGrid> {
        val candidates = spots.map { (x, z) -> tile(x, z) }.toMutableList()
        for (spot in candidates.toList()) {
            for ((dx, dz) in AROUND) candidates += spot.translate(dx, dz)
        }
        val chosen = mutableListOf<CoordGrid>()
        for (at in candidates) {
            if (chosen.size >= count) break
            if (at in taken || !deps.collision.floorFree(at)) continue
            taken += at
            chosen += at
        }
        return chosen
    }

    private fun addGuard(type: String, at: CoordGrid) {
        val npc = spawnNpc(type, at, magicDefensive = type == RANGER) ?: return
        npc.apRangeOverride = ATTACK_RANGE
        guards += npc
    }

    override fun combatPoints(): Int = (5 * guards.sumOf { it.baseHitpointsLvl } * 105) / 100

    private fun ropeEnds(): List<CoordGrid> {
        val room = record ?: return emptyList()
        return ROPES[room.variant].map { (x, z) -> tile(x, z) }
    }

    suspend fun cross(access: ProtectedAccess, rope: CoordGrid) {
        val player = access.player
        if (player.agilityLvl < requirement) {
            access.mesbox("You need an Agility level of $requirement to cross this tightrope.")
            return
        }
        if (player in arrivals) return
        val end = ropeEnds().firstOrNull { it != rope } ?: return
        val dest = end.translate((end.x - rope.x).sign, (end.z - rope.z).sign)
        val tiles = distance(player.coords, dest)
        val now = deps.mapClock.cycle
        arrivals[player] = now + CROSS_START + tiles + 1
        val shouting = mutableListOf<Npc>()
        for (npc in guards) {
            if (!alive(npc) || raids.fighting(npc)) continue
            shouting += npc
            raids.engage(npc, player)
        }
        shouting.shuffled().take(deps.random.of(1, 4)).forEachIndexed { index, npc ->
            later(1 + index) { if (alive(npc)) npc.say(SHOUTS[deps.random.of(0, SHOUTS.lastIndex)]) }
        }
        try {
            access.faceSquare(dest)
            access.delay(CROSS_START)
            access.soundSynth(CROSS_SOUND, loops = tiles * 2)
            player.bas = ServerCacheManager.getBas(BALANCE_BAS.asRSCM(RSCMType.BAS))
            player.rebuildAppearance()
            try {
                access.forcedWalk(dest, tiles)
            } finally {
                player.bas = null
                player.rebuildAppearance()
            }
            access.delay(1)
            access.statAdvance(AGILITY, requirement / 10.0)
        } finally {
            arrivals.remove(player)
        }
    }

    override fun attack(npc: Npc, target: Player): Boolean {
        if (npc !in guards) return false
        val mage = npc.visType.isType(MAGE)
        val from = npc.coords
        val flight = if (mage) MAGE_FLIGHT else RANGER_FLIGHT
        npc.anim(if (mage) MAGE_ANIM else RANGER_ANIM)
        npc.spotanim(if (mage) MAGE_CAST else RANGER_CAST, height = if (mage) MAGE_CAST_HEIGHT else RANGER_CAST_HEIGHT)
        soundAt(from, if (mage) MAGE_SOUND else RANGER_SOUND)
        val cycles = flight.landingCycles(from, target.coords)
        var ticks = flight.send(deps.worldRepo, if (mage) MAGE_PROJECTILE else RANGER_PROJECTILE, from, target.coords, target)
        arrivals[target]?.let { arrival -> ticks = maxOf(ticks, arrival - deps.mapClock.cycle) }
        val type = if (mage) HitType.Magic else HitType.Ranged
        val landed = deps.rollAccuracy(npc, target, type)
        val max = (if (mage) npc.coxMaxHit(MAGE_MAX, CoxStat.Magic) else npc.coxMaxHit(RANGER_MAX, CoxStat.Ranged)).toDouble()
        target.strike(npc, type, max, ticks, { deps.random.of(0, it) }, PRAYER, landed)
        if (mage) {
            target.spotanim(if (landed) MAGE_HIT else SPLASH, delay = cycles, height = HIT_HEIGHT)
            soundAt(target.coords, MAGE_LANDING, delay = cycles)
        }
        return true
    }

    fun takeKeystone(access: ProtectedAccess) {
        val inv = access.player.inv
        if (inv.isFull()) {
            access.mes("You need some more free inventory space to pick it up.")
            return
        }
        if (inv.count(KEYSTONE) > 0) {
            access.mes("You already have a keystone, and see no need to take another.")
            return
        }
        access.anim(PICK_ANIM)
        access.soundSynth(PICK_SOUND)
        access.invAdd(inv, KEYSTONE)
    }

    fun dispel(access: ProtectedAccess) {
        val player = access.player
        val loc = barrier ?: return
        if (player.inv.count(KEYSTONE) <= 0) {
            access.mes("You're going to need a magical keystone to dispel this barrier.")
            return
        }
        if (access.invDel(player.inv, KEYSTONE).failure) return
        access.anim(PICK_ANIM)
        access.soundSynth(BARRIER_SOUND)
        access.mes("Your keystone glows as it is absorbed into the barrier, which disperses.")
        removeLoc(loc)
        barrier = null
        later(1) { raids.addPoints(raid, player, BARRIER_POINTS) }
        completed = true
        for (npc in guards) {
            if (!alive(npc)) continue
            npc.hitpoints = 0
            npc.queueDeath()
        }
    }

    companion object {
        const val RANGER = "npc.raids_tightrope_ranger"
        const val MAGE = "npc.raids_tightrope_mage"
        const val ROPE = "loc.raids_tightrope_end"
        const val KEYSTONE_LOC = "loc.raids_tightrope_keystone_loc"
        const val BARRIER = "loc.raids_tightrope_barrier"
        const val KEYSTONE = "obj.raids_tightrope_keystone"
        private const val AGILITY = "stat.agility"
        private const val BALANCE_BAS = "bas.cox_tightrope_balance"
        private const val CROSS_SOUND = "synth.tightrope"
        private const val CROSS_START = 2
        private const val BARRIER_POINTS = 2000
        private const val ATTACK_RANGE = 10

        /** Wiki: max hits 70 (ranged) and 22 (magic) at their base levels. */
        private const val RANGER_MAX = 70
        private const val MAGE_MAX = 22
        private const val PRAYER = 1.0 / 3
        private const val PICK_ANIM = "seq.human_pickuptable"
        private const val PICK_SOUND = "synth.pick2"
        private const val BARRIER_SOUND = "synth.magical_barrier"
        private const val MAGE_ANIM = "seq.human_caststrike_staff"
        private const val MAGE_CAST = "spotanim.fireblast_casting"
        private const val MAGE_CAST_HEIGHT = 92
        private const val MAGE_PROJECTILE = "spotanim.fireblast_travel"
        private const val MAGE_HIT = "spotanim.fireblast_impact"
        private const val SPLASH = "spotanim.failedspell_impact"
        private const val MAGE_SOUND = "synth.fireblast_cast_and_fire"
        private const val MAGE_LANDING = "synth.fireblast_hit"
        private const val HIT_HEIGHT = 124
        private const val RANGER_ANIM = "seq.human_bow"
        private const val RANGER_CAST = "spotanim.rune_arrow_launch"
        private const val RANGER_CAST_HEIGHT = 96
        private const val RANGER_PROJECTILE = "spotanim.rune_arrow_travel"
        private const val RANGER_SOUND = "synth.arrowlaunch2"
        private val SHOUTS = listOf("Intruder!", "Stop them at all costs!", "Protect the keystone!")

        /** rsprox captures: mages 51 cycles to 46 + 10 a tile; rangers 41 to 46 + 5 a tile. */
        private val MAGE_FLIGHT =
            CoxProjectile(delay = 51, perTile = 10, startHeight = 43, endHeight = 31, angle = 16, progress = 64, duration = -5)
        private val RANGER_FLIGHT =
            CoxProjectile(delay = 41, perTile = 5, startHeight = 41, endHeight = 36, angle = 15, progress = 11, duration = 5)

        private val AROUND = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1, 1 to 1, -1 to -1, 1 to -1, -1 to 1)

        /** Wiki: 2 of each, 3 from four raiders, then 4 rangers from 7 and 4 mages from 10. */
        fun counts(raiders: Int): Pair<Int, Int> {
            val rangers = if (raiders >= 7) 4 else if (raiders >= 4) 3 else 2
            val mages = if (raiders >= 10) 4 else if (raiders >= 4) 3 else 2
            return rangers to mages
        }

        /** Cache tiles by version (tsps, the ropes from the cache). */
        private val MAGE_TILES =
            listOf(listOf(3285 to 5363, 3287 to 5363), listOf(3317 to 5363, 3319 to 5363), listOf(3340 to 5365, 3340 to 5367))
        private val RANGER_TILES =
            listOf(listOf(3284 to 5370, 3286 to 5370), listOf(3316 to 5370, 3318 to 5370), listOf(3333 to 5364, 3333 to 5366))
        private val BARRIERS = listOf(Triple(3270, 5360, 0), Triple(3309, 5368, 1), Triple(3355, 5360, 2))
        private val ROPES =
            listOf(listOf(3282 to 5367, 3290 to 5367), listOf(3314 to 5367, 3322 to 5367), listOf(3336 to 5362, 3336 to 5370))
    }
}

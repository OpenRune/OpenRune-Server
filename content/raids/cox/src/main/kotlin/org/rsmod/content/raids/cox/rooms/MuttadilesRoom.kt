package org.rsmod.content.raids.cox.rooms

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import kotlin.math.max
import kotlin.math.min
import org.rsmod.api.config.refs.params
import org.rsmod.api.npc.heal
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.righthand
import org.rsmod.api.player.stat.baseWoodcuttingLvl
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.player.stat.woodcuttingLvl
import org.rsmod.content.raids.cox.layout.CoxMapRoom
import org.rsmod.content.raids.cox.raid.CoxMonsterKind
import org.rsmod.content.raids.cox.raid.CoxProjectile
import org.rsmod.content.raids.cox.raid.CoxRaid
import org.rsmod.content.raids.cox.raid.CoxRaids
import org.rsmod.content.raids.cox.raid.CoxRoom
import org.rsmod.content.raids.cox.raid.CoxStat
import org.rsmod.content.raids.cox.raid.besideFootprint
import org.rsmod.content.raids.cox.raid.centre
import org.rsmod.content.raids.cox.raid.coxMaxHit
import org.rsmod.content.raids.cox.raid.distance
import org.rsmod.content.raids.cox.raid.raidMessage
import org.rsmod.content.raids.cox.raid.rollAccuracy
import org.rsmod.content.raids.cox.raid.scripted
import org.rsmod.content.raids.cox.raid.splat
import org.rsmod.content.raids.cox.raid.strike
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.Hit
import org.rsmod.game.hit.HitType
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.type.getInvObj
import org.rsmod.map.CoordGrid

/**
 * The Muttadiles' room, from tsps `Muttadiles.ChambersOfXeric.js`.
 *
 * Wiki (Muttadile; Meat tree): the submerged large muttadile can't be hurt and fires erratic Magic
 * (each raider 1 in 3). The small one bites up close and spits at range; once it dies the large one
 * crawls out and adds Magic and a stomp (half again its melee) on everyone beside it, keeping one
 * ranged style for three attacks. Below half health they eat from the meat tree, at most three
 * times. The tree has 5 x the party's Woodcutting (at least 100); a chop lands 20% at level 1 to 78%
 * at 99 for level / 2 -7 to +3, with 45 Woodcutting XP. rsprox captures give the animations,
 * projectiles and timings.
 */
class MuttadilesRoom(raid: CoxRaid, record: CoxMapRoom, raids: CoxRaids) : CoxRoom(raid, record, raids) {
    private enum class Large {
        Submerged,
        Emerging,
        Out,
    }

    private class Meal(val since: Int, var bites: Int, var bitten: Boolean = false)

    private var small: Npc? = null
    private var large: Npc? = null
    private var tree: Npc? = null
    private var treeBase: LocInfo? = null
    private var treeTile: CoordGrid? = null
    private var tendrils: List<LocInfo> = emptyList()
    private var tendrilTiles: List<CoordGrid> = emptyList()
    private var largeState = Large.Submerged
    private var woken = false
    private val meals = HashMap<Npc, Int>()
    private val eating = HashMap<Npc, Meal>()
    private val largeStyle = HashMap<Npc, Pair<HitType, Int>>()
    private val lastChop = HashMap<Player, Int>()

    override fun load() {
        val room = record ?: return
        val (treeX, treeZ) = TREE_TILES[room.variant]
        val treeAt = tile(treeX, treeZ, 2)
        treeTile = treeAt
        treeBase = placeLoc(ROCKS, treeAt, 0)
        tree =
            spawnNpc(TREE, treeAt, scale = false)?.also {
                val health = max(MIN_TREE_HEALTH, 5 * raid.players.sumOf { player -> player.baseWoodcuttingLvl })
                it.baseHitpointsLvl = health
                it.hitpoints = health
                it.scripted()
            }
        blockExit(CRYSTAL_TILES)
        tendrilTiles = TENDRIL_TILES[room.variant].map { (x, z) -> tile(x, z) }
        tendrils = tendrilTiles.mapIndexed { index, at -> placeLoc(TENDRILS, at, index) }
        val (smallX, smallZ) = SMALL_TILES[room.variant]
        small = spawnNpc(SMALL, tile(smallX, smallZ, SMALL_SIZE))?.also { it.apRangeOverride = ATTACK_RANGE }
        val (largeX, largeZ) = LARGE_TILES[room.variant]
        large =
            spawnNpc(SUBMERGED, tile(largeX, largeZ, LARGE_SIZE), scale = false)?.also {
                raids.scale(raid, it, CoxMonsterKind.Standard, false, LARGE)
                it.scripted()
            }
    }

    override fun combatPoints(): Int = Int.MAX_VALUE

    private fun treeStanding(): Boolean = tree?.let { alive(it) } == true

    override fun tick() {
        if (!woken) {
            val near = tendrilTiles.firstOrNull()?.let { at -> raiders().any { distance(it.coords, at) <= WAKE_RANGE } }
            if (near == true) woken = true
            return
        }
        if (completed) return
        val large = large
        val small = small
        if (large != null && largeState != Large.Out) large.scripted()
        if (large != null && largeState == Large.Submerged && small != null && alive(small)) {
            if (raid.ticks % SUBMERGED_EVERY == 0) erratic(large)
        }
        for (npc in listOfNotNull(small, large)) {
            if (!alive(npc)) continue
            if (npc in eating) {
                eat(npc)
            } else if (npc === small || largeState == Large.Out) {
                considerEating(npc)
                if (npc !in eating) engage(npc)
            }
        }
    }

    /** Wiki (Mod Ash): each raider it can see has a 1 in 3 chance of being hit. */
    private fun erratic(large: Npc) {
        for (player in livingRaiders()) {
            if (deps.random.of(1, 3) != 1) continue
            val hitIn = fly(large, player, MAGIC_FLIGHT)
            soundAt(large.coords, MAGIC_SOUND, radius = 15, delay = 10)
            val max = large.coxMaxHit(SUBMERGED_MAGIC, CoxStat.Magic).toDouble()
            val landed = deps.rollAccuracy(large, player, HitType.Magic)
            player.strike(large, HitType.Magic, max, hitIn, { deps.random.of(0, it) }, PRAYER, landed)
        }
    }

    /** Wiki: below half health, up to three meals from the meat tree while it stands. */
    private fun considerEating(npc: Npc) {
        val tree = tree ?: return
        if (!treeStanding()) return
        if ((meals[npc] ?: 0) >= MEALS || npc.hitpoints >= npc.baseHitpointsLvl / 2) return
        if (deps.random.of(0, 2) != 0) return
        eating[npc] = Meal(raid.ticks, BITES)
        meals[npc] = (meals[npc] ?: 0) + 1
        npc.scripted()
        npc.faceSquare(tree.coords)
        npc.walk(tree.coords)
    }

    private fun eat(npc: Npc) {
        val meal = eating[npc] ?: return
        val at = treeTile
        if (at == null || !treeStanding() || (raid.ticks - meal.since > GIVE_UP && !meal.bitten)) {
            eating -= npc
            return
        }
        npc.scripted()
        if (distance(npc.coords, at) > npc.size + 1) {
            if (npc.routeDestination.isEmpty()) npc.walk(at)
            return
        }
        npc.abortRoute()
        meal.bitten = true
        npc.anim(BITE)
        val healed = min((npc.baseHitpointsLvl * MEAL_SHARE).toInt(), npc.baseHitpointsLvl - npc.hitpoints)
        if (healed > 0) npc.heal(healed, showHitsplat = true)
        if (--meal.bites <= 0) eating -= npc
    }

    /** The small one is gone: the large one crawls out a tile a tick, then turns and fights. */
    private fun emerge() {
        val large = large ?: return
        if (!alive(large)) return
        val room = record ?: return
        largeState = Large.Emerging
        large.anim(EMERGE)
        val (stepX, stepZ) = EMERGE_STEP[room.variant]
        val (x, z) = LARGE_TILES[room.variant]
        large.walk(tile(x + stepX * EMERGE_STEPS, z + stepZ * EMERGE_STEPS, LARGE_SIZE))
        later(EMERGE_STEPS) {
            if (!alive(large)) return@later
            val type = ServerCacheManager.getNpc(LARGE.asRSCM(RSCMType.NPC)) ?: return@later
            large.transmog(type, Int.MAX_VALUE)
            large.apRangeOverride = ATTACK_RANGE
        }
        later(EMERGE_STEPS + EMERGE_ATTACK_AFTER) { largeState = Large.Out }
    }

    override fun attack(npc: Npc, target: Player): Boolean {
        val isLarge = npc === large
        if (npc !== small && !isLarge) return false
        if (npc in eating || (isLarge && largeState != Large.Out)) return true
        if (besideFootprint(npc, target.coords)) {
            if (isLarge && deps.random.of(0, 1) == 0) {
                npc.anim(STOMP)
                soundAt(target.coords, SLAM_SOUND, radius = 6, delay = 30)
                val max = npc.coxMaxHit(LARGE_STOMP, CoxStat.Strength).toDouble()
                for (raider in livingRaiders()) {
                    if (!besideFootprint(npc, raider.coords)) continue
                    val landed = deps.rollAccuracy(npc, raider, HitType.Melee)
                    raider.strike(npc, HitType.Melee, max, 1, { deps.random.of(0, it) }, 0.0, landed)
                }
            } else {
                npc.anim(BITE)
                val max = npc.coxMaxHit(if (isLarge) LARGE_MELEE else SMALL_MELEE, CoxStat.Strength).toDouble()
                val landed = deps.rollAccuracy(npc, target, HitType.Melee)
                target.strike(npc, HitType.Melee, max, 1, { deps.random.of(0, it) }, 0.0, landed)
            }
            return true
        }
        var style = HitType.Ranged
        if (isLarge) {
            val (kept, left) = largeStyle[npc] ?: (HitType.Ranged to 0)
            val chosen = if (left <= 0) (if (deps.random.of(1, 5) <= 4) HitType.Ranged else HitType.Magic) else kept
            largeStyle[npc] = chosen to ((if (left <= 0) STYLE_KEPT else left) - 1)
            style = chosen
        }
        if (style == HitType.Ranged) {
            npc.anim(SPIT)
            val hitIn = fly(npc, target, if (isLarge) LARGE_SPIT_FLIGHT else SPIT_FLIGHT)
            soundAt(npc.coords, SPIT_SOUND, radius = 10)
            val base = if (isLarge) LARGE_RANGED else SMALL_RANGED
            val max = npc.coxMaxHit(base, CoxStat.Ranged).toDouble()
            val landed = deps.rollAccuracy(npc, target, HitType.Ranged)
            target.strike(npc, HitType.Ranged, max, hitIn, { deps.random.of(0, it) }, PRAYER, landed)
            return true
        }
        npc.anim(MAGIC)
        val hitIn = fly(npc, target, MAGIC_FLIGHT)
        soundAt(npc.coords, MAGIC_SOUND, radius = 10, delay = 10)
        val max = npc.coxMaxHit(LARGE_MAGIC, CoxStat.Magic).toDouble()
        val landed = deps.rollAccuracy(npc, target, HitType.Magic)
        target.strike(npc, HitType.Magic, max, hitIn, { deps.random.of(0, it) }, PRAYER, landed)
        return true
    }

    /** A captured flight that ends 5 client cycles a tile further out; the ticks until it lands. */
    private fun fly(npc: Npc, player: Player, flight: Flight): Int {
        val from = npc.centre()
        val distance = distance(from, player.coords)
        var end = flight.end + 5 * distance
        if (end <= flight.start + 1) end = flight.start + 5 + 10 * distance
        val projectile =
            CoxProjectile(
                delay = flight.start,
                perTile = 0,
                startHeight = flight.startHeight,
                endHeight = flight.endHeight,
                angle = flight.angle,
                progress = flight.progress,
                duration = end - flight.start,
            )
        return projectile.send(deps.worldRepo, flight.spotanim, from, player.coords, player)
    }

    /** The submerged one can't be hurt, nor can the meat tree by combat. */
    override fun hitpointsFloor(npc: Npc, hit: Hit, source: Player?): Int {
        if (npc === tree) return npc.hitpoints
        if (npc === large && largeState != Large.Out) return npc.hitpoints
        return 0
    }

    override fun onNpcDeath(npc: Npc, killer: Player?) {
        if (npc !== small && npc !== large) return
        if (killer != null) {
            val name = killer.displayName
            for (player in raid.players) {
                player.raidMessage("As the Muttadile is slain by $name, supplies are dropped for all.")
            }
        }
        eating -= npc
        if (npc === small) {
            later(DEATH_TICKS) { emerge() }
            return
        }
        later(DEATH_TICKS + SHATTER_AFTER) { complete() }
        val gone = tendrils
        later(DEATH_TICKS + TENDRILS_AFTER) { gone.forEach(::removeLoc) }
    }

    /** rsprox captures: passing the tendrils is a two-tile walk through them. */
    fun tendrilCrossing(player: Player, tendril: CoordGrid): CoordGrid {
        player.soundSynth(TENDRIL_SOUND)
        val here = player.coords
        val dx = Integer.signum(tendril.x - here.x)
        val dz = if (dx == 0) Integer.signum(tendril.z - here.z) else 0
        return here.translate(dx * 2, dz * 2)
    }

    /** One tick of chopping at the meat tree; [ProtectedAccess.opNpc1] keeps it going. */
    suspend fun chop(access: ProtectedAccess, npc: Npc) {
        val player = access.player
        if (npc !== tree) return
        val axe = usableAxe(player)
        if (axe == null) {
            access.mes("You do not have an axe which you have the woodcutting level to use.")
            return
        }
        if (!treeStanding()) {
            access.mes("The tree has died.")
            return
        }
        val ticks = raid.ticks
        val last = lastChop[player]
        if (last == null || last < ticks - 1) {
            access.mes("You swing your axe...")
            lastChop[player] = ticks
            access.anim(axeAnim(axe))
        } else if (last != ticks) {
            if ((ticks - last) % AXE_ANIM_TICKS == 0) access.anim(axeAnim(axe))
            lastChop[player] = ticks
        }
        if (ticks % CHOP_EVERY == 0 && deps.random.of(0, CHANCE_SCALE - 1) < chopChance(player.woodcuttingLvl) * CHANCE_SCALE) {
            access.statAdvance("stat.woodcutting", CHOP_XP)
            val damage = chopDamage(player.woodcuttingLvl, deps.random.of(-7, 3))
            if (npc.hitpoints - damage <= 0) {
                for (raider in raiders()) raider.soundSynth(TREE_FALL)
                access.mes("You hack away the final pieces of meat.")
                access.resetAnim()
                fell()
                return
            }
            npc.splat(damage)
            player.soundSynth(TREE_CREAK)
            access.mes("You hack away some of the meat.")
        }
        access.opNpc1(npc)
    }

    private fun fell() {
        val felled = tree ?: return
        removeNpc(felled)
        val at = treeTile ?: return
        treeBase?.let(::removeLoc)
        treeBase = placeLoc(FELLED_TREE, at, 0)
    }

    private fun usableAxe(player: Player): InvObj? {
        val held = player.righthand?.takeIf { isUsableAxe(player, it) }
        return held ?: player.inv.filterNotNull().firstOrNull { isUsableAxe(player, it) }
    }

    private fun isUsableAxe(player: Player, obj: InvObj): Boolean {
        val type = getInvObj(obj)
        if (!type.isContentType(AXE_CONTENT)) return false
        return player.woodcuttingLvl >= (type.paramOrNull(params.levelrequire) ?: 1)
    }

    private fun axeAnim(axe: InvObj): String {
        val seq = getInvObj(axe).paramOrNull(params.skill_anim) ?: return DEFAULT_CHOP
        return RSCM.getReverseMapping(RSCMType.SEQ, seq.id)
    }

    private data class Flight(
        val spotanim: String,
        val start: Int,
        val end: Int,
        val angle: Int,
        val progress: Int,
        val startHeight: Int,
        val endHeight: Int,
    )

    companion object {
        const val TREE = "npc.raids_dogodile_meat_tree"
        const val TENDRILS = "loc.raids_dogodile_tendrils_entrance"
        private const val SUBMERGED = "npc.raids_dogodile_submerged"
        private const val SMALL = "npc.raids_dogodile_junior"
        private const val LARGE = "npc.raids_dogodile"
        private const val ROCKS = "loc.raids_meat_tree_full"
        private const val FELLED_TREE = "loc.raids_meat_tree_empty"
        private const val BITE = "seq.dohgadyle_bite"
        private const val SPIT = "seq.dohgadyle_bark"
        private const val MAGIC = "seq.dohgadyle_lazor"
        private const val EMERGE = "seq.dohgadyle_emerge"
        private const val STOMP = "seq.dohgadyle_slam"
        private const val SPIT_SOUND = "synth.creeper_spit"
        private const val MAGIC_SOUND = "synth.firewave_cast_and_fire"
        private const val SLAM_SOUND = "synth.firewave_hit"
        private const val TENDRIL_SOUND = "synth.ii_push_thru_wheat"
        private const val TREE_FALL = "synth.tree_fall"
        private const val TREE_CREAK = "synth.tree_creak_1"
        private const val AXE_CONTENT = "content.woodcutting_axe"
        private const val DEFAULT_CHOP = "seq.human_woodcutting_bronze_axe"
        private const val SUBMERGED_MAGIC = 23
        private const val SMALL_MELEE = 28
        private const val SMALL_RANGED = 30
        private const val LARGE_MELEE = 48
        private const val LARGE_STOMP = 72
        private const val LARGE_RANGED = 45
        private const val LARGE_MAGIC = 23
        private const val PRAYER = 1.0 / 3
        private const val ATTACK_RANGE = 6
        private const val WAKE_RANGE = 6
        private const val SUBMERGED_EVERY = 6
        private const val MEALS = 3
        private const val BITES = 3
        private const val GIVE_UP = 25
        private const val MEAL_SHARE = 0.15
        private const val STYLE_KEPT = 3
        private const val EMERGE_STEPS = 5
        private const val EMERGE_ATTACK_AFTER = 2
        private const val DEATH_TICKS = 3
        private const val SHATTER_AFTER = 1
        private const val TENDRILS_AFTER = 5
        private const val CHOP_EVERY = 5
        private const val AXE_ANIM_TICKS = 4
        private const val CHOP_XP = 45.0
        private const val CHANCE_SCALE = 10_000
        private const val MIN_TREE_HEALTH = 100
        private const val SMALL_SIZE = 3
        private const val LARGE_SIZE = 5

        private val SPIT_FLIGHT = Flight("spotanim.lizardman_spit", 5, 61, 5, 115, 25, 36)
        private val LARGE_SPIT_FLIGHT = Flight("spotanim.lizardman_spit", 5, 56, 5, 250, 46, 36)
        private val MAGIC_FLIGHT = Flight("spotanim.dragon_ranged_fire_attack", 61, 56, 5, 128, 62, 36)

        /** Cache tiles by version (tsps; the west version's are unverified). */
        private val TREE_TILES = listOf(3269 to 5320, 3301 to 5320, 3350 to 5317)
        private val TENDRIL_TILES =
            listOf(
                listOf(3279 to 5313, 3280 to 5313),
                listOf(3311 to 5313, 3312 to 5313),
                listOf(3343 to 5313, 3344 to 5313),
            )
        private val CRYSTAL_TILES = listOf(3270 to 5328, 3308 to 5335, 3352 to 5327)
        private val LARGE_TILES = listOf(3282 to 5332, 3314 to 5330, 3337 to 5330)
        private val SMALL_TILES = listOf(3279 to 5317, 3311 to 5317, 3343 to 5318)
        private val EMERGE_STEP = listOf(-1 to 0, -1 to 0, 0 to -1)

        /** Wiki (Mod Ash): 20% at Woodcutting 1 to 78% at 99. */
        fun chopChance(level: Int): Double = 0.2 + ((level.coerceIn(1, 99) - 1) * 0.58) / 98

        /** Wiki (Mod Ash): level / 2, -7 to +3, at least 1. */
        fun chopDamage(level: Int, roll: Int): Int = max(1, level / 2 + roll)
    }
}

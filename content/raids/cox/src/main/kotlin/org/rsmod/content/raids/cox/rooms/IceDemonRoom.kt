package org.rsmod.content.raids.cox.rooms

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.combat.commons.DemonbaneChecks
import org.rsmod.api.combat.commons.magic.MagicSpellChecks
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.firemakingLvl
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.content.raids.cox.layout.CoxMapRoom
import org.rsmod.content.raids.cox.raid.CoxProjectile
import org.rsmod.content.raids.cox.raid.CoxRaid
import org.rsmod.content.raids.cox.raid.CoxRaids
import org.rsmod.content.raids.cox.raid.CoxRoom
import org.rsmod.content.raids.cox.raid.CoxStat
import org.rsmod.content.raids.cox.raid.coxMaxHit
import org.rsmod.content.raids.cox.raid.isProtected
import org.rsmod.content.raids.cox.raid.rollAccuracy
import org.rsmod.content.raids.cox.raid.scripted
import org.rsmod.content.raids.cox.raid.strike
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.headbar.Headbar
import org.rsmod.game.hit.Hit
import org.rsmod.game.hit.HitBuilder
import org.rsmod.game.hit.HitType
import org.rsmod.game.loc.LocInfo
import org.rsmod.map.CoordGrid

/**
 * The Ice Demon's room, from tsps `IceDemon.ChambersOfXeric.js`.
 *
 * Wiki (Ice demon; Brazier (Chambers of Xeric)): four braziers stand round the frozen demon, an
 * icefiend by each (one per raider, at most four). Lighting takes kindling and a tinderbox, a
 * Firemaking roll of 8% at 1 to 78% at 99; lighting pays 32 points and each kindling 36. A lit
 * brazier's icefiend tries every 3 or 4 ticks to take a kindling, 1 in 6. Thawed, the demon
 * attacks every 3 ticks with a snow boulder or Ice Burst on the 3x3 round its target, keeping to
 * whichever its target prays against. It takes a third of most damage, 250% from fire spells and
 * full from demonbane. rsprox captures give the storm's thaw rates, the timings, animations,
 * projectiles and sounds, and the fitted max hits (a prayer lets 2/3 through).
 */
class IceDemonRoom(raid: CoxRaid, record: CoxMapRoom, raids: CoxRaids) : CoxRoom(raid, record, raids) {
    private enum class Stage {
        Frozen,
        Thawing,
        Fighting,
        Dead,
    }

    private class Brazier(var loc: LocInfo, var kindling: Int, var burn: Int = BURN_TICKS)

    private class Icefiend(val npc: Npc, var wait: Int)

    private var stage = Stage.Frozen
    private var demon: Npc? = null
    private var storm: LocInfo? = null
    private var stormLeft = STORM_MAX
    private var attackWait = 0
    private var kindlingPoints = 0
    private val braziers = HashMap<Int, Brazier>()
    private val icefiends = HashMap<Int, Icefiend>()
    private var brazierTiles: List<CoordGrid> = emptyList()

    override fun load() {
        val room = record ?: return
        val variant = room.variant
        val (stormAt, faceAt) = DEMON_TILES[variant].let { it[0] to it[1] }
        val at = tile(stormAt.first, stormAt.second, DEMON_SIZE)
        storm = placeLoc(STORM, at, 0)
        demon =
            spawnNpc(FROZEN, at)?.also {
                it.scripted()
                it.faceSquare(tile(faceAt.first, faceAt.second, DEMON_SIZE).translate(1, 1))
            }
        brazierTiles = BRAZIER_TILES[variant].map { (x, z) -> tile(x, z) }
        val count = minOf(raid.teamSize, 4)
        for (index in (0 until 4).shuffledBy().take(count)) {
            val (x, z) = ICEFIEND_TILES[variant][index]
            val npc = spawnNpc(ICEFIEND, tile(x, z), scale = false) ?: continue
            npc.scripted()
            npc.faceSquare(brazierTiles[index])
            icefiends[index] = Icefiend(npc, deps.random.of(3, 4))
        }
    }

    private fun IntRange.shuffledBy(): List<Int> {
        val list = toMutableList()
        for (i in list.lastIndex downTo 1) {
            val j = deps.random.of(0, i)
            list[i] = list[j].also { list[j] = list[i] }
        }
        return list
    }

    override fun combatPoints(): Int = (5 * (demon?.baseHitpointsLvl ?: 0) * 105) / 100

    override fun tick() {
        demon?.scripted()
        for (icefiend in icefiends.values) icefiend.npc.scripted()
        when (stage) {
            Stage.Frozen -> thaw()
            Stage.Fighting -> fight()
            Stage.Thawing,
            Stage.Dead -> {}
        }
    }

    /**
     * rsprox captures (fitted): each lit brazier thaws 0.15% + 0.02% per kindling in it a tick and
     * burns a kindling every 8 ticks; with nothing lit the storm regrows 0.17% a tick.
     */
    private fun thaw() {
        if (braziers.isEmpty()) stormLeft = minOf(STORM_MAX, stormLeft + STORM_REGROW)
        for ((index, brazier) in braziers.toList()) {
            stormLeft -= STORM_THAW_BASE + STORM_THAW_PER_KINDLING * brazier.kindling
            icefiendSteals(index, brazier)
            if (--brazier.burn <= 0) {
                brazier.burn = BURN_TICKS
                brazier.kindling--
            }
            if (brazier.kindling <= 0) extinguish(index)
        }
        val fill = maxOf(0, stormLeft * STORM_BAR / STORM_MAX)
        demon?.showHeadbar(Headbar.fromNoSource(stormBar, stormBar, fill, fill, 0, 0))
        if (fill <= 0) defreeze()
    }

    private val stormBar by lazy { STORM_HEADBAR.asRSCM(RSCMType.HEADBAR) }

    private fun icefiendSteals(index: Int, brazier: Brazier) {
        val icefiend = icefiends[index] ?: return
        if (--icefiend.wait > 0) return
        icefiend.wait = deps.random.of(3, 4)
        icefiend.npc.anim(STEAL)
        soundAt(brazier.loc.coords, STEAL_SOUND, radius = 4)
        if (deps.random.of(1, 6) == 1) brazier.kindling = maxOf(0, brazier.kindling - 1)
    }

    private fun extinguish(index: Int) {
        val brazier = braziers.remove(index) ?: return
        removeLoc(brazier.loc)
        placeLoc(UNLIT, brazier.loc.coords, brazier.loc.angle.id, brazier.loc.shape)
    }

    private fun defreeze() {
        stage = Stage.Thawing
        val lit = braziers.values.firstOrNull()?.loc?.coords
        for (index in braziers.keys.toList()) extinguish(index)
        brazierTiles.forEachIndexed { index, at -> graphicAt(at, SMOKE, delay = index * 5) }
        val soundTile = lit ?: brazierTiles.firstOrNull()
        if (soundTile != null) repeat(THAW_SOUND_LOOPS) { soundAt(soundTile, THAW_SOUND, radius = 8) }
        demon?.removeHeadbar(stormBar)
        val dying = icefiends.values.map { it.npc }
        icefiends.clear()
        later(WALK_AFTER) {
            for (npc in dying) {
                npc.anim(ICEFIEND_DEATH)
                soundAt(npc.coords, ICEFIEND_DEATH_SOUND, radius = 10)
            }
            val (x, z) = DEMON_TILES[record?.variant ?: 0][2]
            demon?.takeIf(::alive)?.walk(tile(x, z, DEMON_SIZE))
        }
        later(ICEFIENDS_GONE) { dying.forEach(::removeNpc) }
        later(HOSTILE_AFTER) {
            val npc = demon?.takeIf(::alive) ?: return@later
            npc.abortRoute()
            val type = ServerCacheManager.getNpc(DEMON.asRSCM(RSCMType.NPC)) ?: return@later
            npc.transmog(type, Int.MAX_VALUE)
            stage = Stage.Fighting
            attackWait = 1
        }
    }

    private fun fight() {
        val npc = demon?.takeIf(::alive) ?: return
        if (--attackWait > 0) return
        val targets = livingRaiders()
        if (targets.isEmpty()) {
            attackWait = 1
            return
        }
        attackWait = ATTACK_SPEED
        cast(npc, targets[deps.random.of(0, targets.size - 1)])
    }

    /** It uses the style its target prays against, or either. */
    private fun cast(npc: Npc, target: Player) {
        val ranged =
            when {
                target.isProtected(HitType.Ranged) -> true
                target.isProtected(HitType.Magic) -> false
                else -> deps.random.of(0, 1) == 0
            }
        val at = target.coords
        npc.faceSquare(at)
        npc.anim(CAST)
        val edge = edgeDistance(npc, at)
        if (ranged) {
            val cycles = 60 + 30 * maxOf(0, edge / 3)
            CoxProjectile(PROJECTILE_DELAY, 0, 88, 3, PROJECTILE_ANGLE, 0, duration = cycles - PROJECTILE_DELAY)
                .send(deps.worldRepo, BOULDER, npc.coords, at)
            soundAt(npc.coords, BOULDER_SOUND, radius = 10)
            later((cycles + 29) / 30) {
                val live = demon?.takeIf(::alive) ?: return@later
                graphicAt(at, BOULDER_HIT)
                soundAt(at, BOULDER_HIT_SOUND, radius = 6)
                val max = live.coxMaxHit(BOULDER_MAX, CoxStat.Ranged).toDouble()
                for (player in inBlast(at)) {
                    val landed = deps.rollAccuracy(live, player, HitType.Ranged)
                    player.strike(live, HitType.Ranged, max, 1, { deps.random.of(0, it) }, PRAYER_SHARE, landed)
                }
            }
            return
        }
        val cycles = if (edge <= 1) 30 else 60
        CoxProjectile(PROJECTILE_DELAY.coerceAtMost(cycles - 1), 0, 81, 3, PROJECTILE_ANGLE, 0, duration = cycles - PROJECTILE_DELAY.coerceAtMost(cycles - 1))
            .send(deps.worldRepo, BURST, npc.coords, at)
        soundAt(npc.coords, BURST_SOUND, radius = 10)
        later(cycles / 30) {
            val live = demon?.takeIf(::alive) ?: return@later
            for ((dx, dz, delay) in BURST_TILES) graphicAt(at.translate(dx, dz), BURST_HIT, delay = delay)
            soundAt(at, BURST_HIT_SOUND, radius = 6)
            val max = live.coxMaxHit(BURST_MAX, CoxStat.Magic).toDouble()
            for (player in inBlast(at)) {
                val landed = deps.rollAccuracy(live, player, HitType.Magic)
                player.strike(live, HitType.Magic, max, 1, { deps.random.of(0, it) }, PRAYER_SHARE, landed)
                if (!landed) continue
                later(FREEZE_DELAY) { if (player in inBlast(at)) freeze(player) }
            }
        }
    }

    /** rsprox captures: renewed by every burst that catches the player, with its message. */
    private fun freeze(player: Player) {
        if (player.hitpoints <= 0) return
        player.frozen = true
        player.routeDestination.clear()
        player.timer("timer.combat_freeze", FREEZE_TICKS)
        player.mes(FROZEN_MESSAGE)
    }

    private fun inBlast(at: CoordGrid): List<Player> =
        livingRaiders().filter {
            it.coords.level == at.level &&
                kotlin.math.abs(it.coords.x - at.x) <= 1 &&
                kotlin.math.abs(it.coords.z - at.z) <= 1
        }

    private fun edgeDistance(npc: Npc, at: CoordGrid): Int {
        val dx = maxOf(npc.coords.x - at.x, at.x - npc.coords.x - 1, 0)
        val dz = maxOf(npc.coords.z - at.z, at.z - npc.coords.z - 1, 0)
        return maxOf(dx, dz)
    }

    override fun attack(npc: Npc, target: Player): Boolean = npc === demon || icefiends.values.any { it.npc === npc }

    override fun attackRefusal(npc: Npc): String? =
        if (npc === demon && stage != Stage.Fighting) "It's protected by the ice storm." else null

    override fun hitpointsFloor(npc: Npc, hit: Hit, source: Player?): Int =
        if (npc === demon && stage != Stage.Fighting) npc.hitpoints else 0

    /** Wiki: a third of all damage, except fire spells (250%) and demonbane weapons and spells. */
    fun modifyHit(hit: HitBuilder) {
        if (!hit.isFromPlayer || stage != Stage.Fighting) return
        val secondary = hit.secondaryType()
        hit.damage =
            when {
                hit.type == HitType.Magic && secondary != null && MagicSpellChecks.isFireSpell(secondary) ->
                    hit.damage * FIRE_PERCENT / 100
                DemonbaneChecks.isDemonbane(hit.type, hit.righthandType(), secondary) -> hit.damage
                else -> hit.damage / 3
            }
    }

    /** Lighting retries every tick until it catches; fuelling adds all the kindling held. */
    suspend fun useBrazier(access: ProtectedAccess, at: CoordGrid) {
        val player = access.player
        val index = brazierTiles.indexOf(at)
        if (index < 0) return
        if (stage != Stage.Frozen) {
            player.mes("That's not going to help now.")
            return
        }
        if (braziers.containsKey(index)) {
            val amount = access.invTotal(player.inv, KINDLING)
            if (amount <= 0) {
                access.mesbox(NEED_MESSAGE)
                return
            }
            fuel(access, index, amount)
            return
        }
        while (true) {
            if (stage != Stage.Frozen || braziers.containsKey(index)) return
            if (access.invTotal(player.inv, KINDLING) <= 0 || access.invTotal(player.inv, TINDERBOX) <= 0) {
                access.mesbox(NEED_MESSAGE)
                return
            }
            access.anim(LIGHT)
            soundAt(at, LIGHT_SOUND, radius = 4)
            if (deps.random.of(0, CHANCE_SCALE - 1) < lightChance(player.firemakingLvl)) {
                access.delay(1)
                light(access, index)
                return
            }
            access.delay(1)
        }
    }

    /** Wiki (Mod Ash): a normal skill roll, 8% at level 1 to 78% at 99. */
    private fun lightChance(level: Int): Int {
        val lvl = level.coerceIn(1, 99)
        return (CHANCE_SCALE * (8 * 98 + (lvl - 1) * 70) / (100 * 98))
    }

    private fun light(access: ProtectedAccess, index: Int) {
        val player = access.player
        if (stage != Stage.Frozen || braziers.containsKey(index)) return
        val have = minOf(KINDLING_CAP, access.invTotal(player.inv, KINDLING))
        if (have <= 0) return
        if (access.invDel(player.inv, KINDLING, have).failure) return
        val at = brazierTiles[index]
        val unlit = deps.locRepo.findExact(at, ServerCacheManager.getObject(UNLIT.asRSCM(RSCMType.LOC))!!)
        val angle = unlit?.angle?.id ?: 0
        unlit?.let { deps.locRepo.del(it, Int.MAX_VALUE) }
        braziers[index] = Brazier(placeLoc(LIT, at, angle), have)
        kindlingRewards(player, have, lighting = true)
    }

    private fun fuel(access: ProtectedAccess, index: Int, amount: Int) {
        val player = access.player
        val brazier = braziers[index] ?: return
        if (access.invDel(player.inv, KINDLING, amount).failure) return
        brazier.kindling += amount
        access.anim(FUEL)
        soundAt(brazier.loc.coords, LIGHT_SOUND, radius = 4)
        kindlingRewards(player, amount, lighting = false)
    }

    private fun kindlingRewards(player: Player, kindling: Int, lighting: Boolean) {
        val perKindling = if (raid.challenge) CM_KINDLING_POINTS else KINDLING_POINTS
        val light = if (raid.challenge) CM_LIGHT_POINTS else LIGHT_POINTS
        val cap = if (raid.challenge) CM_POINTS_CAP else POINTS_CAP
        val earned = kindling * perKindling + if (lighting) light else 0
        val points = maxOf(0, minOf(cap - kindlingPoints, earned))
        kindlingPoints += points
        raid.addPoints(player, points)
    }

    override fun onNpcDeath(npc: Npc, killer: Player?) {
        if (npc !== demon) return
        stage = Stage.Dead
        storm?.let(::removeLoc)
        storm = null
        val at = npc.coords
        for (player in raiders()) {
            if (player === killer) continue
            for ((obj, count) in SHARES) raids.objRepo.add(obj, at, SHARE_DURATION, receiver = player, count = count)
        }
        complete()
    }

    companion object {
        const val UNLIT = "loc.raids_icedemon_brazier_unlit"
        const val LIT = "loc.raids_icedemon_brazier_lit"
        const val DEMON = "npc.raids_icedemon_combat"
        private const val FROZEN = "npc.raids_icedemon_noncombat"
        private const val ICEFIEND = "npc.raids_icefiend"
        private const val STORM = "loc.raids_icedemon_snow"
        private const val KINDLING = "obj.raids_wood"
        private const val TINDERBOX = "obj.tinderbox"
        private const val STORM_HEADBAR = "headbar.cox_puzzle_timer"
        private const val LIGHT = "seq.human_light_torch"
        private const val FUEL = "seq.human_pickuptable"
        private const val STEAL = "seq.pyrefiend_attack"
        private const val ICEFIEND_DEATH = "seq.pyrefiend_death"
        private const val CAST = "seq.demon_casting"
        private const val LIGHT_SOUND = "synth.fire_crackling_med"
        private const val STEAL_SOUND = "synth.icefiend_attack"
        private const val THAW_SOUND = "synth.smokepuff"
        private const val ICEFIEND_DEATH_SOUND = "synth.icefiend_death"
        private const val BOULDER_SOUND = "synth.castlewars_catapult_fire"
        private const val BOULDER_HIT_SOUND = "synth.100_cauldron_explodes"
        private const val BURST_SOUND = "synth.ice_cast"
        private const val BURST_HIT_SOUND = "synth.ice_burst_impact"
        private const val SMOKE = "spotanim.smokepuff_large"
        private const val BOULDER = "spotanim.raids_icedemon_iceball_travel"
        private const val BOULDER_HIT = "spotanim.raids_icedemon_iceball_hit"
        private const val BURST = "spotanim.ice_burst_travel"
        private const val BURST_HIT = "spotanim.ice_blitz_impact"
        private const val NEED_MESSAGE = "You need a tinderbox and some suitable kindling to light the brazier."
        private const val FROZEN_MESSAGE = "<col=ef1020>You have been frozen!</col>"
        private const val DEMON_SIZE = 2
        private const val KINDLING_CAP = 28
        private const val STORM_MAX = 10000
        private const val STORM_THAW_BASE = 15
        private const val STORM_THAW_PER_KINDLING = 2
        private const val STORM_REGROW = 17
        private const val STORM_BAR = 100
        private const val BURN_TICKS = 8
        private const val THAW_SOUND_LOOPS = 4
        private const val WALK_AFTER = 1
        private const val ICEFIENDS_GONE = 3
        private const val HOSTILE_AFTER = 8
        private const val ATTACK_SPEED = 3
        private const val BOULDER_MAX = 30
        private const val BURST_MAX = 26
        private const val PRAYER_SHARE = 2.0 / 3
        private const val FREEZE_TICKS = 9
        private const val FREEZE_DELAY = 2
        private const val PROJECTILE_DELAY = 51
        private const val PROJECTILE_ANGLE = 8
        private const val FIRE_PERCENT = 250
        private const val CHANCE_SCALE = 10000
        private const val LIGHT_POINTS = 32
        private const val KINDLING_POINTS = 36
        private const val POINTS_CAP = 6050
        private const val CM_LIGHT_POINTS = 48
        private const val CM_KINDLING_POINTS = 48
        private const val CM_POINTS_CAP = 6480
        private const val SHARE_DURATION = 6000

        /** Wiki: fiendish ashes, 7 stinkhorn mushrooms, 7 endarkened juice and 5 cicely each. */
        private val SHARES =
            listOf(
                "obj.fiendish_ashes" to 1,
                "obj.raids_stinkhorn_mushroom" to 7,
                "obj.raids_endarkened_juice" to 7,
                "obj.raids_cicely" to 5,
            )

        /** Ice Burst's 3x3 by the client cycles each tile's graphic waits. */
        private val BURST_TILES =
            listOf(
                Triple(0, 0, 0),
                Triple(-1, 1, 3),
                Triple(1, -1, 3),
                Triple(0, 1, 6),
                Triple(0, -1, 6),
                Triple(1, 1, 9),
                Triple(-1, -1, 9),
                Triple(1, 0, 12),
                Triple(-1, 0, 12),
            )

        /** Cache tiles by version: the storm, where it faces, and where it walks out to. */
        private val DEMON_TILES =
            listOf(
                listOf(3271 to 5365, 3272 to 5365, 3278 to 5365),
                listOf(3310 to 5368, 3310 to 5367, 3310 to 5361),
                listOf(3349 to 5362, 3348 to 5362, 3342 to 5362),
            )
        private val BRAZIER_TILES =
            listOf(
                listOf(3272 to 5362, 3275 to 5364, 3275 to 5367, 3272 to 5369),
                listOf(3307 to 5368, 3309 to 5365, 3312 to 5365, 3314 to 5368),
                listOf(3349 to 5366, 3346 to 5364, 3346 to 5361, 3349 to 5359),
            )
        private val ICEFIEND_TILES =
            listOf(
                listOf(3273 to 5362, 3275 to 5365, 3275 to 5366, 3273 to 5369),
                listOf(3307 to 5367, 3310 to 5365, 3311 to 5365, 3314 to 5367),
                listOf(3348 to 5366, 3346 to 5363, 3346 to 5362, 3348 to 5359),
            )
    }
}

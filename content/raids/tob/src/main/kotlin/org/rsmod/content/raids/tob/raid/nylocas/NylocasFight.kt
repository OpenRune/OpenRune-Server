package org.rsmod.content.raids.tob.raid.nylocas

import dev.openrune.types.MoveRestrict
import java.util.IdentityHashMap
import org.rsmod.api.player.output.CamShakeAxis
import org.rsmod.api.player.output.Camera
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.route.RayCastValidator
import org.rsmod.api.route.RouteFactory
import org.rsmod.api.route.walkTo
import org.rsmod.content.raids.tob.raid.TobFight
import org.rsmod.content.raids.tob.raid.TobProjectile
import org.rsmod.content.raids.tob.raid.TobRaid
import org.rsmod.content.raids.tob.raid.TobRaids
import org.rsmod.content.raids.tob.raid.TobRoom
import org.rsmod.content.raids.tob.raid.distance
import org.rsmod.content.raids.tob.raid.gap
import org.rsmod.content.raids.tob.raid.heal
import org.rsmod.content.raids.tob.raid.rollAccuracy
import org.rsmod.content.raids.tob.raid.scripted
import org.rsmod.content.raids.tob.raid.spotanimAt
import org.rsmod.content.raids.tob.raid.strike
import org.rsmod.content.raids.tob.raid.typeless
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.PathingEntity
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitBuilder
import org.rsmod.game.hit.HitType
import org.rsmod.game.interact.InteractionNpc
import org.rsmod.game.loc.LocShape
import org.rsmod.game.map.Direction
import org.rsmod.game.movement.RouteRequestPathingEntity
import org.rsmod.map.CoordGrid

internal enum class NyloStyle(val code: String, val hitType: HitType) {
    Melee("me", HitType.Melee),
    Ranged("ra", HitType.Ranged),
    Magic("ma", HitType.Magic);

    companion object {
        fun of(code: String): NyloStyle = entries.first { it.code == code.lowercase() }

        fun of(type: HitType): NyloStyle? = entries.firstOrNull { it.hitType == type }
    }
}

/** One npc per style: a nylocas size, or Vasilias' forms. */
internal class NyloForms(val melee: String, val ranged: String, val magic: String) {
    operator fun get(style: NyloStyle): String =
        when (style) {
            NyloStyle.Melee -> melee
            NyloStyle.Ranged -> ranged
            NyloStyle.Magic -> magic
        }

    val all: List<String>
        get() = listOf(melee, ranged, magic)
}

/**
 * The Nylocas (tsps `NylocasRoom`). 31 fixed waves come out of the east, south and west lanes;
 * most go for one of four supports and strike a hitpoint off it every 3 ticks, the rest go for
 * the team. Each takes damage only from its own style, and ignores whoever hits it wrong. A
 * nylocas blows up after 52 ticks, a big one splits in two. A support that falls brings rocks
 * down on everyone, all of them on whoever is left when the last one does. Once the waves are
 * cleared Vasilias drops in and changes style every 10 ticks (Entry 15); a hit in the wrong style
 * is bounced back and heals it.
 */
class NylocasFight(
    raid: TobRaid,
    raids: TobRaids,
    private val rays: RayCastValidator,
    private val routes: RouteFactory,
) : TobFight(raid, TobRoom.Nylocas, raids) {
    private class Support(val key: String, val npc: Npc)

    private class Nylo(val def: NylocasWaves.Entry, val big: Boolean, var forms: NyloForms, var style: NyloStyle) {
        var age = 0
        var attackIn = NYLO_ATTACK_TICKS
        var previous: NyloStyle? = null
        var changedAt = 0
        var entered = false
        var mouth: CoordGrid? = null
        var mouthOnX = true
        var laneSupports: List<String> = emptyList()
        var support: String? = null
        var spot: CoordGrid? = null
        var target: Player? = null
        var expiring = false
        var shows: List<NyloStyle> = emptyList()
        val immune = mutableSetOf<Player>()
    }

    private class Boss(val npc: Npc, val forms: NyloForms, val max: Int, val formLength: Int) {
        var form: NyloStyle? = null
        var previous: NyloStyle? = null
        var changedAt = 0
        var arriving = BOSS_ARRIVAL_TICKS
        var formTicks = 1
        var attackIn = 0
        var target: Player? = null
    }

    private val supports = LinkedHashMap<String, Support>()
    private val nylos = IdentityHashMap<Npc, Nylo>()
    private var wave = 0
    private var waveTicks = 0
    private var nextGap = FIRST_WAVE_TICKS
    private var pendingSplits = 0
    private var clearedTicks = 0
    private var supportMax = 1
    private var vasilias: Boss? = null

    private val small: NyloForms
        get() = if (raid.isEntry) ENTRY_SMALL else SMALL

    private val big: NyloForms
        get() = if (raid.isEntry) ENTRY_BIG else BIG

    private val smallAggressive: NyloForms
        get() = if (raid.isEntry) ENTRY_SMALL_AGGRESSIVE else SMALL_AGGRESSIVE

    private val bigAggressive: NyloForms
        get() = if (raid.isEntry) ENTRY_BIG_AGGRESSIVE else BIG_AGGRESSIVE

    override fun onStart() {
        val (five, perMissing) = if (raid.isEntry) ENTRY_SUPPORT_HP else SUPPORT_HP
        supportMax = Math.round(five + perMissing * maxOf(0, MAX_TEAM - raid.players.size)).toInt()
        for ((key, def) in SUPPORTS) {
            val npc = spawn(if (raid.isEntry) ENTRY_SUPPORT else SUPPORT, def.tile, scale = false) ?: continue
            npc.noneMode()
            npc.baseHitpointsLvl = supportMax
            npc.hitpoints = supportMax
            supports[key] = Support(key, npc)
        }
    }

    override fun healthBar(): Bar? {
        vasilias?.let { return Bar(maxOf(0, it.npc.hitpoints), it.npc.baseHitpointsLvl) }
        val current = supports.values.sumOf { maxOf(0, it.npc.hitpoints) }
        return Bar(current, supportMax * SUPPORTS.size)
    }

    override fun tick() {
        val boss = vasilias
        if (boss != null) {
            tickVasilias(boss)
            return
        }
        tickNylos()
        tickSupports()
        if (wave < NylocasWaves.WAVES.size) {
            tickWaves()
        } else if (nylos.isEmpty() && pendingSplits == 0 && ++clearedTicks >= VASILIAS_DELAY_TICKS) {
            summonVasilias()
        }
    }

    override fun onComplete() {
        for (npc in nylos.keys.toList()) despawn(npc)
        nylos.clear()
    }

    private fun hitpointsFor(smallTable: IntArray, normal: Int): Int {
        if (!raid.isEntry) return raid.scaleHitpoints(normal)
        return smallTable[raid.players.size.coerceIn(1, MAX_TEAM) - 1]
    }

    // ------------------------------------------------------------------------- the waves

    private fun tickWaves() {
        if (++waveTicks < nextGap) return
        val cap = if (wave + 1 >= CAP_LATE_FROM) CAP_LATE else CAP_EARLY
        if (nylos.size + pendingSplits >= cap) {
            waveTicks = nextGap - WAVE_CHECK_TICKS
            return
        }
        val gaps = if (raid.isEntry) NylocasWaves.ENTRY_GAPS else NylocasWaves.GAPS
        waveTicks = 0
        nextGap = gaps.getOrNull(wave) ?: WAVE_CHECK_TICKS
        val next = NylocasWaves.WAVES[wave++]
        for (entry in next.east) spawnFromLane(entry, EAST)
        for (entry in next.south) spawnFromLane(entry, SOUTH)
        for (entry in next.west) spawnFromLane(entry, WEST)
    }

    private fun spawnFromLane(def: NylocasWaves.Entry, lane: Lane) {
        val start = if (def.big) lane.big else if (def.upper) lane.upper else lane.lower
        val npc = spawnNylo(def, start) ?: return
        val nylo = nylos[npc] ?: return
        nylo.laneSupports = lane.supports
        nylo.mouthOnX = lane.mouthX != null
        val mouth = CoordGrid(lane.mouthX ?: start.x, lane.mouthZ ?: start.z, 0)
        nylo.mouth = tile(mouth)
        npc.faceDirection(lane.face)
        npc.moveRestrict = MoveRestrict.NoClip
        npc.walk(tile(mouth))
    }

    private fun spawnNylo(def: NylocasWaves.Entry, static: CoordGrid): Npc? {
        val forms = if (def.big) big else small
        val shown = def.flickers.firstOrNull() ?: def.style
        val npc = spawn(forms[shown], static, scale = false) ?: return null
        npc.noneMode()
        val hp =
            if (def.big) hitpointsFor(ENTRY_BIG_HP, BIG_HP)
            else hitpointsFor(ENTRY_SMALL_HP, SMALL_HP)
        npc.baseHitpointsLvl = hp
        npc.hitpoints = hp
        val nylo = Nylo(def, def.big, forms, shown)
        if (def.flickers.isNotEmpty()) nylo.shows = listOf(def.flickers[1], def.style)
        nylos[npc] = nylo
        return npc
    }

    private fun setStyle(npc: Npc, nylo: Nylo, style: NyloStyle) {
        if (style == nylo.style) return
        nylo.previous = nylo.style
        nylo.changedAt = cycle
        nylo.style = style
        npc.transmog(npcType(nylo.forms[style]), Int.MAX_VALUE)
    }

    private fun tickNylos() {
        for ((npc, nylo) in nylos.entries.toList()) {
            if (nylo.expiring) continue
            if (npc.hitpoints <= 0 || !npc.isSlotAssigned) {
                nylos.remove(npc)
                npcs.removeAll { it === npc }
                if (npc.hitpoints <= 0) killed(nylo, npc.coords)
                continue
            }
            npc.scripted()
            nylo.age++
            if (nylo.age >= NYLO_LIFE_TICKS) {
                detonate(npc, nylo)
                continue
            }
            val flicker = FLICKER_TICKS.indexOf(nylo.age)
            if (flicker >= 0) nylo.shows.getOrNull(flicker)?.let { setStyle(npc, nylo, it) }
            if (nylo.age == LATE_FLICKER_TICKS) nylo.def.late?.let { setStyle(npc, nylo, it) }
            if (!nylo.entered) {
                val mouth = nylo.mouth
                if (mouth != null) {
                    val at = npc.coords
                    if (if (nylo.mouthOnX) at.x != mouth.x else at.z != mouth.z) {
                        if (npc.routeDestination.isEmpty()) npc.walk(CoordGrid(if (nylo.mouthOnX) mouth.x else at.x, if (nylo.mouthOnX) at.z else mouth.z, at.level))
                        continue
                    }
                }
                nylo.entered = true
                npc.moveRestrict = npc.type.moveRestrict
                npc.routeDestination.clear()
                engage(npc, nylo)
            }
            if (nylo.def.aggressive) tickAggressive(npc, nylo) else tickSupportAttack(npc, nylo)
        }
    }

    /** Into the arena: the aggressive ones take their fighting form, the rest pick a support. */
    private fun engage(npc: Npc, nylo: Nylo) {
        if (nylo.def.aggressive) {
            nylo.forms = if (nylo.big) bigAggressive else smallAggressive
            npc.transmog(npcType(nylo.forms[nylo.style]), Int.MAX_VALUE)
            nylo.target = fighters().takeIf { it.isNotEmpty() }?.let(deps.random::pick)
            return
        }
        val own = nylo.def.support?.takeIf { it in supports }
        val lane = nylo.laneSupports.filter { it in supports }
        val choices = if (own != null) listOf(own) else lane.ifEmpty { supports.keys.toList() }
        if (choices.isEmpty()) return
        val key = deps.random.pick(choices)
        val def = SUPPORTS.getValue(key)
        nylo.support = key
        nylo.spot = deps.random.pick(if (nylo.big) def.bigSpots else def.spots)
        walkToSpot(npc, nylo)
    }

    private fun walkToSpot(npc: Npc, nylo: Nylo) {
        val spot = nylo.spot ?: return
        npc.walkTo(routes, tile(spot))
    }

    private fun tickSupportAttack(npc: Npc, nylo: Nylo) {
        val support = nylo.support?.let(supports::get)
        if (support == null) {
            engage(npc, nylo)
            return
        }
        if (!touchesEdge(npc, support.npc)) {
            if (npc.routeDestination.isEmpty() && !npc.isFrozen()) walkToSpot(npc, nylo)
            return
        }
        if (npc.isFrozen() || --nylo.attackIn > 0) return
        nylo.attackIn = NYLO_ATTACK_TICKS
        npc.facePathingEntitySquare(support.npc)
        npc.anim(SUPPORT_STRIKE.getValue(nylo.style), delay = deps.random.of(STRIKE_DELAY_MIN, STRIKE_DELAY_MAX))
        support.npc.hitpoints = maxOf(0, support.npc.hitpoints - 1)
    }

    private fun tickAggressive(npc: Npc, nylo: Nylo) {
        val team = fighters()
        val current = nylo.target?.takeIf { target -> team.any { it === target } }
        val target = current ?: team.takeIf { it.isNotEmpty() }?.let(deps.random::pick) ?: return
        nylo.target = target
        if (nylo.attackIn > 0) nylo.attackIn--
        val range = if (nylo.style == NyloStyle.Melee) MELEE_RANGE else NYLO_RANGE
        if (!inRange(npc, target, nylo.style, range)) {
            if (!npc.isFrozen()) npc.routeRequest = RouteRequestPathingEntity(target.avatar)
            return
        }
        npc.routeDestination.clear()
        npc.facePlayer(target)
        if (nylo.attackIn > 0) return
        nylo.attackIn = NYLO_ATTACK_TICKS
        npc.anim(NYLO_ATTACK.getValue(nylo.style))
        val max = nyloHits(nylo.big).first
        attack(npc, target, nylo.style, max.toDouble(), projectileFor(nylo.style, if (nylo.big) BIG_PROJECTILE else SMALL_PROJECTILE))
    }

    private fun projectileFor(style: NyloStyle, sizes: Map<NyloStyle, String>): String? = sizes[style]

    private fun attack(npc: Npc, target: Player, style: NyloStyle, max: Double, projectile: String?, prayer: Double = 0.0): Int {
        val delay =
            if (projectile == null) 1
            else FLIGHT.getValue(style).send(deps.worldRepo, projectile, npc.coords, target.coords, target)
        val landed = deps.rollAccuracy(npc, target, style.hitType)
        return target.strike(npc, style.hitType, max, delay, deps.random::of, prayer, landed)
    }

    private fun nyloHits(isBig: Boolean): Pair<Int, Int> =
        when {
            raid.isEntry && isBig -> ENTRY_BIG_MAX to ENTRY_EXPLODE
            raid.isEntry -> ENTRY_SMALL_MAX to ENTRY_EXPLODE
            isBig -> BIG_MAX to BIG_EXPLODE
            else -> SMALL_MAX to SMALL_EXPLODE
        }

    private fun killed(nylo: Nylo, at: CoordGrid) {
        if (nylo.big) {
            pendingSplits++
            later(BIG_DEATH_TICKS) { split(at) }
            return
        }
        later(SMALL_DEATH_TICKS) {
            deps.worldRepo.spotanimAt(DEATH_GRAPHIC.getValue(nylo.style), at)
            deps.worldRepo.soundArea(at, DEATH_SOUND)
        }
    }

    /** Two small ones of any style, on two corners of the big one's tile, each to any support. */
    private fun split(at: CoordGrid) {
        pendingSplits--
        for (i in 0 until 2) {
            val style = deps.random.pick(NyloStyle.entries)
            val def = NylocasWaves.Entry(style, false, false, emptyList(), null, false, null)
            val npc = spawnNylo(def, raids.toStatic(raid, at.translate(i, i))) ?: continue
            val nylo = nylos[npc] ?: continue
            nylo.entered = true
            engage(npc, nylo)
        }
    }

    private fun detonate(npc: Npc, nylo: Nylo) {
        val at = npc.coords
        val explode = nyloHits(nylo.big).second
        for (player in fighters()) {
            if (gap(npc, player) <= EXPLODE_REACH) player.typeless(deps.random.of(1, explode))
        }
        if (!nylo.big) {
            deps.worldRepo.spotanimAt(DETONATE_GRAPHIC.getValue(nylo.style), at)
            deps.worldRepo.soundArea(at, DEATH_SOUND)
            nylos.remove(npc)
            despawn(npc)
            return
        }
        nylo.expiring = true
        npc.routeDestination.clear()
        npc.anim(DETONATE.getValue(nylo.style))
        later(EXPIRED_DEATH_TICKS) {
            nylos.remove(npc)
            despawn(npc)
            pendingSplits++
            split(at)
        }
    }

    // ------------------------------------------------------------------------- supports

    private fun tickSupports() {
        for (support in supports.values.toList()) {
            if (support.npc.hitpoints > 0) continue
            supports.remove(support.key)
            collapse(support)
        }
    }

    private fun collapse(support: Support) {
        val def = SUPPORTS.getValue(support.key)
        val centre = tile(def.tile.translate(1, 1))
        val last = supports.isEmpty()
        val breaking = placeLoc(SUPPORT_BREAKING, def.tile, def.face, LocShape.CentrepieceStraight)
        deps.worldRepo.soundArea(centre, SUPPORT_BREAKS_SOUND)
        for (viewer in roomPlayers()) {
            viewer.mes(SUPPORT_DESTROYED)
            Camera.camShake(viewer, CamShakeAxis.LEFT_RIGHT, SHAKE_RANDOM, SHAKE_AMPLITUDE, SHAKE_RATE)
        }
        later(1) {
            deps.worldRepo.locAnim(breaking, SUPPORT_COLLAPSE)
            deps.worldRepo.soundArea(centre, SUPPORT_FALLS_SOUND, delay = SUPPORT_FALLS_DELAY)
        }
        later(SHAKE_TICKS) { for (viewer in roomPlayers()) Camera.camReset(viewer) }
        later(BREAK_TICKS) {
            despawn(support.npc)
            removeLoc(breaking)
            placeLoc(SUPPORT_BROKEN, def.tile, def.face, LocShape.CentrepieceStraight)
        }
        rainRocks()
        for (tick in 1 until ROCK_TICKS) later(tick) { rainRocks() }
        fighters().forEachIndexed { index, player ->
            val delay = minOf(index, ROCK_TICKS - 1)
            if (delay == 0) rockOn(player, last) else later(delay) { rockOn(player, last) }
        }
    }

    private fun rainRocks() {
        repeat(ROCKS_PER_TICK) {
            val to =
                tile(
                    VASILIAS_TILE.translate(
                        deps.random.of(-ROCK_SPREAD, ROCK_SPREAD),
                        deps.random.of(-ROCK_SPREAD, ROCK_SPREAD),
                    )
                )
            val ticks = ROCK_FLIGHT.send(deps.worldRepo, ROCK_PROJECTILE, to.translate(0, 1), to)
            later(ticks) { deps.worldRepo.spotanimAt(ROCK_GRAPHIC, to) }
        }
    }

    private fun rockOn(player: Player, last: Boolean) {
        if (fighters().none { it === player }) return
        val at = player.coords
        val ticks = ROCK_FLIGHT.send(deps.worldRepo, ROCK_PROJECTILE, at.translate(1, 1), at, player)
        val lands = ROCK_FLIGHT.delay + ROCK_FLIGHT.duration
        player.spotanim(ROCK_GRAPHIC, delay = lands)
        deps.worldRepo.soundArea(player, ROCK_SOUND, delay = lands)
        later(ticks) {
            if (player.hitpoints <= 0) return@later
            player.typeless(if (last) player.hitpoints else deps.random.of(1, ROCK_MAX))
        }
    }

    // ------------------------------------------------------------------------- Vasilias

    private fun summonVasilias() {
        val forms = if (raid.isEntry) ENTRY_VASILIAS else VASILIAS
        val npc = spawn(if (raid.isEntry) ENTRY_VASILIAS_SPAWNING else VASILIAS_SPAWNING, VASILIAS_TILE, scale = false) ?: return
        npc.noneMode()
        val hp =
            if (raid.isEntry) ENTRY_VASILIAS_HP[raid.players.size.coerceIn(1, MAX_TEAM) - 1]
            else raid.scaleHitpoints(VASILIAS_HP)
        npc.baseHitpointsLvl = hp
        npc.hitpoints = hp
        npc.anim(ARRIVAL)
        val max = if (raid.isEntry) ENTRY_VASILIAS_MAX else VASILIAS_MAX
        val length = if (raid.isEntry) ENTRY_FORM_TICKS else FORM_TICKS
        vasilias = Boss(npc, forms, max, length)
    }

    private fun tickVasilias(boss: Boss) {
        val npc = boss.npc
        if (!npc.isSlotAssigned) {
            npcs.removeAll { it === npc }
            complete()
            return
        }
        if (npc.hitpoints <= 0) return
        npc.scripted()
        if (boss.arriving > 0) {
            if (--boss.arriving > 0) return
            changeForm(boss, NyloStyle.Melee)
            boss.target = nearestFighter(npc)
            return
        }
        if (++boss.formTicks >= boss.formLength) {
            boss.formTicks = 0
            changeForm(boss, deps.random.pick(NyloStyle.entries.filter { it != boss.form }))
            for (player in fighters()) {
                if ((player.interaction as? InteractionNpc)?.target === npc) {
                    player.clearInteraction()
                    player.resetFaceEntity()
                }
            }
        }
        val form = boss.form ?: return
        val team = fighters()
        val target = boss.target?.takeIf { t -> team.any { it === t } } ?: nearestFighter(npc) ?: return
        boss.target = target
        if (boss.attackIn > 0) boss.attackIn--
        val range = if (form == NyloStyle.Melee) MELEE_RANGE else BOSS_RANGE
        if (!inRange(npc, target, form, range)) {
            if (!npc.isFrozen()) npc.routeRequest = RouteRequestPathingEntity(target.avatar)
            return
        }
        npc.routeDestination.clear()
        npc.facePlayer(target)
        if (boss.attackIn > 0) return
        boss.attackIn = BOSS_ATTACK_TICKS
        npc.anim(NYLO_ATTACK.getValue(form))
        val prayer = if (form == NyloStyle.Melee) 0.0 else BOSS_PRAYER_MULTIPLIER
        attack(npc, target, form, boss.max.toDouble(), BOSS_PROJECTILE[form], prayer)
    }

    private fun changeForm(boss: Boss, style: NyloStyle) {
        boss.previous = boss.form
        boss.changedAt = cycle
        boss.form = style
        boss.npc.transmog(npcType(boss.forms[style]), Int.MAX_VALUE)
        boss.npc.resetAnim()
    }

    private fun nearestFighter(npc: Npc): Player? = fighters().minByOrNull { distance(npc.coords, it.coords) }

    // ------------------------------------------------------------------------- hits on the room

    /**
     * Each nylocas and Vasilias takes damage only from its own style; a hit thrown just before it
     * changed still counts. A nylocas then ignores whoever got it wrong; Vasilias bounces the hit
     * back at them and heals from it.
     */
    override fun modifyHit(npc: Npc, hit: HitBuilder) {
        val nylo = nylos[npc]
        val boss = vasilias?.takeIf { it.npc === npc }
        if (nylo == null && boss == null) return
        val player = if (hit.isFromPlayer) hit.sourceSlot?.let { deps.playerList[it] } else null
        if (nylo != null && player != null && player in nylo.immune) {
            hit.damage = 0
            return
        }
        val style = NyloStyle.of(hit.type) ?: return
        val current = nylo?.style ?: boss?.form ?: return
        if (style == current) return
        val previous = nylo?.previous ?: boss?.previous
        val changedAt = nylo?.changedAt ?: boss?.changedAt ?: 0
        if (style == previous && cycle - changedAt <= STYLE_GRACE_TICKS) return
        val damage = hit.damage
        hit.damage = 0
        if (player == null) return
        if (nylo != null) {
            nylo.immune += player
            return
        }
        player.mes(BOUNCED)
        if (damage > 0) {
            player.typeless(damage)
            npc.heal(damage)
        }
    }

    // ------------------------------------------------------------------------- geometry

    private fun Npc.isFrozen(): Boolean = vars[FREEZE_CLOCK] > cycle

    private fun inRange(npc: Npc, target: Player, style: NyloStyle, range: Int): Boolean {
        if (npc.coords.level != target.coords.level) return false
        if (style == NyloStyle.Melee) return touchesEdge(npc, target)
        if (gap(npc, target) > range) return false
        return rays.hasLineOfSight(npc.coords, target.coords, npc.size, npc.size, target.size, target.size)
    }

    /** Footprints that share an edge, not only a corner. */
    private fun touchesEdge(a: PathingEntity, b: PathingEntity): Boolean {
        val dx = maxOf(0, b.coords.x - (a.coords.x + a.size - 1), a.coords.x - (b.coords.x + b.size - 1))
        val dz = maxOf(0, b.coords.z - (a.coords.z + a.size - 1), a.coords.z - (b.coords.z + b.size - 1))
        return dx + dz == 1
    }

    private class SupportDef(val tile: CoordGrid, val face: Int, val spots: List<CoordGrid>, val bigSpots: List<CoordGrid>)

    private class Lane(
        val lower: CoordGrid,
        val upper: CoordGrid,
        val big: CoordGrid,
        val mouthX: Int?,
        val mouthZ: Int?,
        val face: Direction,
        val supports: List<String>,
    )

    internal companion object {
        private val SMALL =
            NyloForms(
                "npc.tob_nylocas_incoming_melee",
                "npc.tob_nylocas_incoming_ranged",
                "npc.tob_nylocas_incoming_magic",
            )
        val BIG =
            NyloForms(
                "npc.tob_nylocas_big_incoming_melee",
                "npc.tob_nylocas_big_incoming_ranged",
                "npc.tob_nylocas_big_incoming_magic",
            )
        val SMALL_AGGRESSIVE =
            NyloForms(
                "npc.tob_nylocas_fighting_melee",
                "npc.tob_nylocas_fighting_ranged",
                "npc.tob_nylocas_fighting_magic",
            )
        val BIG_AGGRESSIVE =
            NyloForms(
                "npc.tob_nylocas_big_fighting_melee",
                "npc.tob_nylocas_big_fighting_ranged",
                "npc.tob_nylocas_big_fighting_magic",
            )
        val VASILIAS =
            NyloForms("npc.nylocas_boss_melee", "npc.nylocas_boss_ranged", "npc.nylocas_boss_magic")
        const val VASILIAS_SPAWNING = "npc.nylocas_boss_spawning"
        const val SUPPORT = "npc.tob_nylocas_support"

        val ENTRY_SMALL =
            NyloForms(
                "npc.tob_nylocas_incoming_melee_story",
                "npc.tob_nylocas_incoming_ranged_story",
                "npc.tob_nylocas_incoming_magic_story",
            )
        val ENTRY_BIG =
            NyloForms(
                "npc.tob_nylocas_big_incoming_melee_story",
                "npc.tob_nylocas_big_incoming_ranged_story",
                "npc.tob_nylocas_big_incoming_magic_story",
            )
        val ENTRY_SMALL_AGGRESSIVE =
            NyloForms(
                "npc.tob_nylocas_fighting_melee_story",
                "npc.tob_nylocas_fighting_ranged_story",
                "npc.tob_nylocas_fighting_magic_story",
            )
        val ENTRY_BIG_AGGRESSIVE =
            NyloForms(
                "npc.tob_nylocas_big_fighting_melee_story",
                "npc.tob_nylocas_big_fighting_ranged_story",
                "npc.tob_nylocas_big_fighting_magic_story",
            )
        val ENTRY_VASILIAS =
            NyloForms(
                "npc.nylocas_boss_melee_story",
                "npc.nylocas_boss_ranged_story",
                "npc.nylocas_boss_magic_story",
            )
        const val ENTRY_VASILIAS_SPAWNING = "npc.nylocas_boss_spawning_story"
        const val ENTRY_SUPPORT = "npc.tob_nylocas_support_story"

        /** Every npc whose hits this room vets. */
        val HIT_TYPES: List<String> =
            listOf(SMALL, BIG, SMALL_AGGRESSIVE, BIG_AGGRESSIVE, VASILIAS, ENTRY_SMALL, ENTRY_BIG, ENTRY_SMALL_AGGRESSIVE, ENTRY_BIG_AGGRESSIVE, ENTRY_VASILIAS)
                .flatMap { it.all } + listOf(VASILIAS_SPAWNING, ENTRY_VASILIAS_SPAWNING)

        const val SUPPORT_BREAKING = "loc.tob_nylocas_support_collapsing"
        const val SUPPORT_BROKEN = "loc.tob_nylocas_support_dead"
        const val SUPPORT_COLLAPSE = "seq.nylocas_pillar_collapse"
        const val ARRIVAL = "seq.top_spider_melee_spawn"

        val NYLO_ATTACK =
            mapOf(
                NyloStyle.Magic to "seq.top_spider_magic_attack",
                NyloStyle.Ranged to "seq.top_spider_ranged_attack",
                NyloStyle.Melee to "seq.top_spider_melee_attack",
            )
        val SUPPORT_STRIKE =
            mapOf(
                NyloStyle.Magic to "seq.top_spider_magic_meleeattack",
                NyloStyle.Ranged to "seq.top_spider_ranged_meleeattack",
                NyloStyle.Melee to "seq.top_spider_melee_attack",
            )
        val DETONATE =
            mapOf(
                NyloStyle.Magic to "seq.top_spider_magic_death_detonate",
                NyloStyle.Ranged to "seq.top_spider_ranged_death_detonate",
                NyloStyle.Melee to "seq.top_spider_melee_death_detonate",
            )
        val DETONATE_GRAPHIC =
            mapOf(
                NyloStyle.Melee to "spotanim.tob_nylocas_death_melee_detonate",
                NyloStyle.Ranged to "spotanim.tob_nylocas_death_ranged_detonate",
                NyloStyle.Magic to "spotanim.tob_nylocas_death_magic_detonate",
            )
        val DEATH_GRAPHIC =
            mapOf(
                NyloStyle.Melee to "spotanim.tob_nylocas_death_melee_standard",
                NyloStyle.Ranged to "spotanim.tob_nylocas_death_ranged_standard",
                NyloStyle.Magic to "spotanim.tob_nylocas_death_magic_standard",
            )
        val SMALL_PROJECTILE =
            mapOf(
                NyloStyle.Ranged to "spotanim.tob_nylocas_rangedprojectile_size1",
                NyloStyle.Magic to "spotanim.inferno_babysplitter_mage_big",
            )
        val BIG_PROJECTILE =
            mapOf(
                NyloStyle.Ranged to "spotanim.tob_nylocas_rangedprojectile_sizemid",
                NyloStyle.Magic to "spotanim.inferno_babysplitter_mage_big",
            )
        val BOSS_PROJECTILE =
            mapOf(
                NyloStyle.Ranged to "spotanim.tob_nylocas_rangedprojectile_size2",
                NyloStyle.Magic to "spotanim.inferno_babysplitter_mage_biggest",
            )
        const val ROCK_PROJECTILE = "spotanim.motherlode_rockfall"
        const val ROCK_GRAPHIC = "spotanim.castlewars_catapult_splash"

        val FLIGHT =
            mapOf(
                NyloStyle.Ranged to TobProjectile(39, 10, 8, 16, 16, 48),
                NyloStyle.Magic to TobProjectile(25, 10, 12, 16, 24, 24),
            )
        val ROCK_FLIGHT = TobProjectile(5, 0, 225, 6, 0, 0, duration = 22)

        const val DEATH_SOUND = "synth.tob_nylocas_melee_death_shriek_2"
        const val SUPPORT_BREAKS_SOUND = "synth.swan_rumble"
        const val SUPPORT_FALLS_SOUND = "synth.poh_stone_shatter"
        const val SUPPORT_FALLS_DELAY = 10
        const val ROCK_SOUND = "synth.chinchompa_explode"

        const val SUPPORT_DESTROYED = "<col=ff0000>A support was destroyed!</col>"
        const val BOUNCED = "Your attack is absorbed by the nylocas and bounced right off!"
        const val FREEZE_CLOCK = "varn.freeze_end_clock"

        private val SUPPORTS =
            linkedMapOf(
                "NW" to
                    SupportDef(
                        CoordGrid(3289, 4253, 0),
                        1,
                        tiles(3290 to 4252, 3291 to 4252, 3292 to 4254, 3292 to 4253),
                        tiles(3290 to 4251, 3292 to 4253),
                    ),
                "SW" to
                    SupportDef(
                        CoordGrid(3289, 4242, 0),
                        0,
                        tiles(3290 to 4245, 3291 to 4245, 3292 to 4243, 3292 to 4244),
                        tiles(3290 to 4245, 3291 to 4245, 3292 to 4243, 3292 to 4244),
                    ),
                "NE" to
                    SupportDef(
                        CoordGrid(3300, 4253, 0),
                        2,
                        tiles(3301 to 4252, 3300 to 4252, 3299 to 4254, 3299 to 4253),
                        tiles(3300 to 4251, 3298 to 4253),
                    ),
                "SE" to
                    SupportDef(
                        CoordGrid(3300, 4242, 0),
                        3,
                        tiles(3301 to 4245, 3300 to 4245, 3299 to 4243, 3299 to 4244),
                        tiles(3300 to 4245, 3299 to 4245, 3298 to 4243),
                    ),
            )

        private val EAST =
            Lane(
                CoordGrid(3310, 4248, 0),
                CoordGrid(3310, 4249, 0),
                CoordGrid(3309, 4248, 0),
                mouthX = 3300,
                mouthZ = null,
                face = Direction.West,
                supports = listOf("NE", "SE"),
            )
        private val SOUTH =
            Lane(
                CoordGrid(3295, 4233, 0),
                CoordGrid(3296, 4233, 0),
                CoordGrid(3295, 4233, 0),
                mouthX = null,
                mouthZ = 4244,
                face = Direction.North,
                supports = listOf("SW", "SE"),
            )
        private val WEST =
            Lane(
                CoordGrid(3281, 4248, 0),
                CoordGrid(3281, 4249, 0),
                CoordGrid(3281, 4248, 0),
                mouthX = 3291,
                mouthZ = null,
                face = Direction.East,
                supports = listOf("NW", "SW"),
            )
        val VASILIAS_TILE = CoordGrid(3294, 4247, 0)

        const val MAX_TEAM = 5
        const val FIRST_WAVE_TICKS = 5
        const val WAVE_CHECK_TICKS = 4
        const val CAP_EARLY = 12
        const val CAP_LATE = 24
        const val CAP_LATE_FROM = 20

        const val SMALL_MAX = 17
        const val SMALL_EXPLODE = 18
        const val BIG_MAX = 24
        const val BIG_EXPLODE = 21
        const val ENTRY_SMALL_MAX = 5
        const val ENTRY_BIG_MAX = 10
        const val ENTRY_EXPLODE = 8

        const val NYLO_ATTACK_TICKS = 3
        const val NYLO_LIFE_TICKS = 52
        const val EXPLODE_REACH = 1
        val FLICKER_TICKS = listOf(5, 7)
        const val LATE_FLICKER_TICKS = 26
        const val SMALL_DEATH_TICKS = 2
        const val BIG_DEATH_TICKS = 5
        const val EXPIRED_DEATH_TICKS = 3
        const val STRIKE_DELAY_MIN = 5
        const val STRIKE_DELAY_MAX = 10
        const val MELEE_RANGE = 1
        const val NYLO_RANGE = 7
        const val BOSS_RANGE = 10

        const val BOSS_PRAYER_MULTIPLIER = 0.25
        const val BOSS_ATTACK_TICKS = 4
        const val BOSS_ARRIVAL_TICKS = 2
        const val VASILIAS_MAX = 70
        const val ENTRY_VASILIAS_MAX = 24
        const val FORM_TICKS = 10
        const val ENTRY_FORM_TICKS = 15
        const val VASILIAS_DELAY_TICKS = 16
        const val STYLE_GRACE_TICKS = 3

        const val ROCK_MAX = 50
        const val BREAK_TICKS = 7
        const val ROCKS_PER_TICK = 2
        const val ROCK_TICKS = 3
        const val ROCK_SPREAD = 8
        const val SHAKE_RANDOM = 5
        const val SHAKE_AMPLITUDE = 15
        const val SHAKE_RATE = 10
        const val SHAKE_TICKS = 3

        val SUPPORT_HP = 130.0 to 50.0
        val ENTRY_SUPPORT_HP = 155.0 to 59.5

        const val SMALL_HP = 11
        const val BIG_HP = 22
        const val VASILIAS_HP = 2500
        val ENTRY_SMALL_HP = intArrayOf(2, 3, 4, 5, 6)
        val ENTRY_BIG_HP = intArrayOf(3, 5, 8, 9, 10)
        val ENTRY_VASILIAS_HP = intArrayOf(360, 780, 1080, 1260, 1440)

        fun tiles(vararg xz: Pair<Int, Int>): List<CoordGrid> = xz.map { (x, z) -> CoordGrid(x, z, 0) }
    }
}

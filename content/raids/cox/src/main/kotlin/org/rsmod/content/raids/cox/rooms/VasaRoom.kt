package org.rsmod.content.raids.cox.rooms

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.npc.heal
import org.rsmod.api.player.disablePrayers
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.content.raids.cox.layout.CoxMapRoom
import org.rsmod.content.raids.cox.raid.CoxMonsterKind
import org.rsmod.content.raids.cox.raid.CoxProjectile
import org.rsmod.content.raids.cox.raid.CoxRaid
import org.rsmod.content.raids.cox.raid.CoxRaids
import org.rsmod.content.raids.cox.raid.CoxRoom
import org.rsmod.content.raids.cox.raid.CoxStat
import org.rsmod.content.raids.cox.raid.centre
import org.rsmod.content.raids.cox.raid.coxMaxHit
import org.rsmod.content.raids.cox.raid.distance
import org.rsmod.content.raids.cox.raid.floorFree
import org.rsmod.content.raids.cox.raid.isProtected
import org.rsmod.content.raids.cox.raid.raidMessage
import org.rsmod.content.raids.cox.raid.rollAccuracy
import org.rsmod.content.raids.cox.raid.scripted
import org.rsmod.content.raids.cox.raid.showSplat
import org.rsmod.content.raids.cox.raid.strike
import org.rsmod.content.raids.cox.raid.typeless
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.game.hit.Hit
import org.rsmod.game.hit.HitType
import org.rsmod.game.loc.LocInfo
import org.rsmod.map.CoordGrid

private var Player.activePrayers by intVarBit("varbit.prayer_allactive")

/**
 * Vasa Nistirio's room, from tsps `Vasa.ChambersOfXeric.js`.
 *
 * Wiki (Vasa Nistirio; Glowing crystal): he wakes when approached, raises a fire at the way in and
 * opens with his special: the party is teleported, split between beside him (always someone) and
 * the walls; those beside him are stunned and can't pray, and the blast deals the total of their
 * hitpoints (each less 5) shared among everyone then beside him, sparing those who ran in praying
 * Magic. Between specials he walks to a glowing crystal and siphons it (1% every 2 ticks, Defence
 * back 10% + 1), unhurtable there; a 66-67 tick timer brings him back healed by what he took unless
 * the crystal falls first. He throws boulders at everyone within 8 tiles and stomps those under him
 * (up to 8, Protect from Melee stops it). Crystals are immune to Ranged and take a third from Magic.
 * rsprox captures give the animations, projectiles, sounds and timings.
 */
class VasaRoom(raid: CoxRaid, record: CoxMapRoom, raids: CoxRaids) : CoxRoom(raid, record, raids) {
    private enum class State {
        Asleep,
        Waking,
        Special,
        Aiming,
        Walking,
        Siphoning,
        Returning,
        Dead,
    }

    private var vasa: Npc? = null
    private var state = State.Asleep
    private var pulse = 0
    private var stage = 0
    private var home: CoordGrid? = null
    private var crystalTiles: List<CoordGrid> = emptyList()
    private val crystals = arrayOfNulls<Npc>(4)
    private val crystalLocs = arrayOfNulls<LocInfo>(4)
    private var current = -1
    private var timer = 0
    private var siphonTicks = 0
    private var siphoned = 0
    private var boulderTicks = 0
    private var tries = 0
    private var specialNext = false
    private var fire: LocInfo? = null
    private var exits: List<LocInfo> = emptyList()
    private var near: List<Player> = emptyList()
    private var far: List<Player> = emptyList()
    private var blast = 0
    private var prayersBlockedUntil = 0

    override fun load() {
        val room = record ?: return
        crystalTiles = CRYSTAL_TILES[room.variant].map { (x, z) -> tile(x, z, CRYSTAL_SIZE) }
        crystalTiles.forEachIndexed { index, at ->
            crystalLocs[index] = placeLoc(CRYSTAL_OFF, at, angle(CRYSTAL_TURNS[index]))
        }
        val (x, z) = CENTRE_TILES[room.variant]
        val centre = tile(x, z, VASA_SIZE)
        home = centre
        vasa =
            spawnNpc(ROCKS, centre, scale = false)?.also {
                raids.scale(raid, it, CoxMonsterKind.Standard, false, WALKING)
                it.scripted()
            }
        exits = EXIT_TILES[room.variant].mapIndexed { index, (ex, ez) -> placeLoc(EXIT, tile(ex, ez), index) }
    }

    override fun combatPoints(): Int {
        val crystal = raids.scaledHitpoints(raid, CRYSTAL, CoxMonsterKind.GlowingCrystal)
        return (5 * ((vasa?.baseHitpointsLvl ?: 0) + 4 * crystal) * 105) / 100
    }

    private fun living(): Npc? = vasa?.takeIf(::alive)

    private fun under(npc: Npc, player: Player): Boolean {
        val x = player.coords.x - npc.coords.x
        val z = player.coords.z - npc.coords.z
        return x in 0 until VASA_SIZE && z in 0 until VASA_SIZE
    }

    override fun tick() {
        pulse++
        blockPrayers()
        for (crystal in crystals) crystal?.scripted()
        val npc = living() ?: return
        npc.scripted()
        if (state != State.Asleep && state != State.Waking) {
            for (player in livingRaiders()) {
                if (under(npc, player) && !player.isProtected(HitType.Melee)) {
                    player.typeless(deps.random.of(1, STOMP_MAX))
                }
            }
        }
        when (state) {
            State.Asleep -> watch(npc)
            State.Waking -> wake(npc)
            State.Aiming -> {
                boulders(npc, walking = false)
                if (pulse % PULSE == 0) chooseCrystal(npc)
            }
            State.Walking -> walking(npc)
            State.Siphoning -> siphon(npc)
            State.Returning -> returning(npc)
            State.Special,
            State.Dead -> {}
        }
    }

    /** Those beside him after a teleport can't pray: prayers they turn on go straight back off. */
    private fun blockPrayers() {
        if (raid.ticks >= prayersBlockedUntil) return
        for (player in near) {
            if (player.activePrayers == 0) continue
            player.disablePrayers()
            player.mes("Vasa Nistirio has blocked your use of prayers.")
            player.soundSynth(PRAYERS_SOUND)
        }
    }

    private fun watch(npc: Npc) {
        if (pulse % PULSE != 0) return
        if (raiders().none { distance(it.coords, npc.centre()) <= WAKE_RANGE }) return
        state = State.Waking
        stage = 0
    }

    /** 7408 and its sounds; the fire 4 ticks later; the walking form and his special the tick after. */
    private fun wake(npc: Npc) {
        when (stage++) {
            0 -> {
                npc.anim(RISE)
                soundAt(npc.centre(), WAKE_SOUND, radius = 15)
                soundAt(npc.centre(), WAKE_SOUND_2, radius = 15, delay = 15)
            }
            WAKE_FIRE -> {
                val (x, z) = FIRE_TILES[record?.variant ?: 0]
                fire = placeLoc(FIRE, tile(x, z, 2), 0)
            }
            WAKE_SWIRL -> {
                transmog(npc, WALKING)
                special(npc)
            }
        }
    }

    /** 7409; the teleport 3 ticks on, the explosion at 8, the blast at 12, then he throws. */
    private fun special(npc: Npc) {
        state = State.Special
        npc.anim(SWIRL)
        later(SPECIAL_TELEPORT) { teleport() }
        later(SPECIAL_EXPLODE) {
            val vasa = living() ?: return@later
            vasa.anim(EXPLODE)
            val middle = vasa.centre()
            soundAt(middle, EXPLODE_SOUND, radius = 15)
            ring(vasa).forEachIndexed { index, at ->
                CoxProjectile(index * 8, 0, 105, 2, 0, 30, duration = 125 - index * 8)
                    .send(deps.worldRepo, FALLING, middle, at)
            }
        }
        later(SPECIAL_BLAST) { explode() }
        later(SPECIAL_AIM) {
            if (living() == null) return@later
            state = State.Aiming
            boulderTicks = 0
        }
    }

    /** Half the party beside him, stunned and without prayers; the rest by the walls. */
    private fun teleport() {
        val npc = living() ?: return
        val raiders = livingRaiders().shuffled()
        blast = 0
        if (raiders.isEmpty()) {
            near = emptyList()
            far = emptyList()
            return
        }
        val nearList = mutableListOf(raiders.first())
        val farList = mutableListOf<Player>()
        for (player in raiders.drop(1)) (if (farList.size < nearList.size) farList else nearList) += player
        near = nearList
        far = farList
        val middle = npc.centre()
        for (player in farList) move(player, tileAround(middle, FAR_MIN, FAR_MAX))
        for (player in nearList) {
            move(player, tileAround(middle, NEAR_RANGE, NEAR_RANGE))
            player.frozen = true
            player.routeDestination.clear()
            later(STUN_TICKS) { player.frozen = false }
            player.disablePrayers()
            player.spotanim(STUNNED, height = STUNNED_HEIGHT)
            player.soundSynth(STUNNED_SOUND)
            blast += maxOf(0, minOf(MAX_HIT, player.hitpoints) - 5)
        }
        prayersBlockedUntil = raid.ticks + PRAYER_BLOCK_TICKS
    }

    private fun move(player: Player, to: CoordGrid) {
        PathingEntityCommon.telejump(player, deps.collision, to)
    }

    /** The eight tiles round him the blast falls on, in the order it lands. */
    private fun ring(npc: Npc): List<CoordGrid> = RING.map { (x, z) -> npc.coords.translate(x, z) }

    private fun explode() {
        val npc = living() ?: return
        val middle = npc.centre()
        ring(npc).forEachIndexed { index, at -> graphicAt(at, EXPLOSION, delay = index * 3) }
        soundAt(middle, BLAST_SOUND, radius = 15, delay = 5)
        val close = livingRaiders().filter { distance(it.coords, middle) <= BLAST_RANGE }
        if (close.isEmpty() || blast <= 0) return
        val damage = minOf(MAX_HIT, blast / close.size)
        for (player in close) {
            if (player in far && player.isProtected(HitType.Magic)) continue
            player.typeless(damage)
        }
    }

    private fun tileAround(middle: CoordGrid, min: Int, max: Int): CoordGrid {
        repeat(TILE_TRIES) {
            val at = middle.translate(deps.random.of(-max, max), deps.random.of(-max, max))
            if (distance(at, middle) < min || !deps.collision.floorFree(at)) return@repeat
            if (raids.roomAt(raid, at) !== this) return@repeat
            return at
        }
        return middle
    }

    private fun liveCrystal(index: Int): Boolean = crystals[index]?.let(::alive) == true

    /** A live crystal other than the last, or a new one lit when none is left. */
    private fun chooseCrystal(npc: Npc) {
        val live = (0 until 4).filter(::liveCrystal)
        if (live.isEmpty()) {
            val choices = (0 until 4).filter { it != current }
            val index = choices[deps.random.of(0, choices.size - 1)]
            lightCrystal(index)
            current = index
        } else {
            val choices = live.filter { it != current }
            current = if (choices.isNotEmpty()) choices[deps.random.of(0, choices.size - 1)] else live.first()
        }
        if (timer <= 0) timer = deps.random.of(CRYSTAL_TIMER_MIN, CRYSTAL_TIMER_MAX)
        state = State.Walking
        tries = 0
        siphoned = 0
        crystals[current]?.let { npc.walk(it.coords) }
    }

    private fun lightCrystal(index: Int) {
        val at = crystalTiles[index]
        crystalLocs[index]?.let(::removeLoc)
        crystalLocs[index] = placeLoc(CRYSTAL_ON, at, angle(CRYSTAL_TURNS[index]))
        crystals[index] =
            spawnNpc(CRYSTAL, at, CoxMonsterKind.GlowingCrystal)?.also { it.scripted() }
    }

    private fun darkenCrystal(index: Int) {
        val at = crystalTiles.getOrNull(index) ?: return
        crystalLocs[index]?.let(::removeLoc)
        crystalLocs[index] = placeLoc(CRYSTAL_OFF, at, angle(CRYSTAL_TURNS[index]))
    }

    private fun walking(npc: Npc) {
        val crystal = crystals.getOrNull(current)
        if (crystal == null || !alive(crystal)) return goHome(npc, special = false)
        boulders(npc, walking = true)
        if (npc.routeDestination.isNotEmpty()) return
        if (distance(npc.coords, crystal.coords) > SIPHON_RANGE && ++tries <= WALK_TRIES) {
            npc.walk(crystal.coords)
            return
        }
        state = State.Siphoning
        siphonTicks = 0
        npc.faceSquare(crystal.centre())
        npc.anim(SIPHON)
        transmog(npc, SIPHONING)
    }

    /**
     * Wiki (Mod Ash): 1% and Defence 10% + 1 every 2 ticks while the crystal stands. The hitpoints
     * come back only if the timer runs out; a crystal felled first loses them.
     */
    private fun siphon(npc: Npc) {
        val index = current
        val crystal = crystals.getOrNull(index)
        if (crystal == null || !alive(crystal)) {
            siphoned = 0
            npc.anim(SIPHONED)
            transmog(npc, WALKING)
            return goHome(npc, special = false)
        }
        if (++siphonTicks % 2 == 1) {
            soundAt(npc.centre(), SIPHON_SOUND, radius = 12)
            val share = maxOf(1, npc.baseHitpointsLvl / 100)
            siphoned += share
            npc.showSplat(share, SIPHON_HITMARK)
            val defence = npc.baseDefenceLvl
            npc.defenceLvl = minOf(defence, npc.defenceLvl + defence / 10 + 1)
        }
        if (--timer <= 0) {
            crystals[index] = null
            npc.anim(SIPHONED)
            transmog(npc, WALKING)
            val healed = minOf(siphoned, npc.baseHitpointsLvl - npc.hitpoints)
            if (healed > 0) npc.heal(healed, showHitsplat = true)
            siphoned = 0
            later(CRYSTAL_GONE) {
                removeNpc(crystal)
                darkenCrystal(index)
            }
            goHome(npc, special = true)
        }
    }

    private fun goHome(npc: Npc, special: Boolean) {
        state = State.Returning
        specialNext = special
        tries = 0
        home?.let(npc::walk)
    }

    private fun returning(npc: Npc) {
        val home = home ?: return
        if (npc.routeDestination.isNotEmpty()) {
            boulders(npc, walking = true)
            return
        }
        if (npc.coords != home) {
            if (++tries > WALK_TRIES) npc.telejump(deps.collision, home) else npc.walk(home)
            return
        }
        if (specialNext) {
            specialNext = false
            special(npc)
            return
        }
        if (++tries >= HOME_WAIT) chooseCrystal(npc)
    }

    /** His footsteps as he walks, and every 3 ticks a boulder at each raider within reach. */
    private fun boulders(npc: Npc, walking: Boolean) {
        if (walking) {
            soundAt(npc.coords, STEP_SOUND, radius = 12)
            soundAt(npc.coords, STEP_SOUND, radius = 12, delay = deps.random.of(5, 9))
        }
        if (boulderTicks++ % BOULDER_EVERY != 0) return
        val middle = npc.centre()
        val targets = livingRaiders().filter { !under(npc, it) && distance(it.coords, middle) <= BOULDER_RANGE }
        if (targets.isEmpty()) return
        val max = npc.coxMaxHit(BOULDER_BASE, CoxStat.Ranged).toDouble()
        repeat(targets.size) { soundAt(middle, BOULDER_SOUND, radius = 15) }
        targets.forEachIndexed { index, player ->
            val at = player.coords
            CoxProjectile(index * 5, 0, 37, 2, 5, 30, duration = 90 - index * 5)
                .send(deps.worldRepo, BOULDER, middle, at)
            later(BOULDER_LANDS) {
                val vasa = living() ?: return@later
                graphicAt(at, BOULDER_HIT)
                soundAt(at, BOULDER_HIT_SOUND, radius = 8)
                for (raider in livingRaiders()) {
                    if (distance(raider.coords, at) > 1) continue
                    val landed = deps.rollAccuracy(vasa, raider, HitType.Ranged)
                    raider.strike(vasa, HitType.Ranged, max, 1, { deps.random.of(0, it) }, PRAYER, landed)
                }
            }
        }
    }

    private fun transmog(npc: Npc, form: String) {
        val type = ServerCacheManager.getNpc(form.asRSCM(RSCMType.NPC)) ?: return
        npc.transmog(type, Int.MAX_VALUE)
    }

    override fun attack(npc: Npc, target: Player): Boolean = npc === vasa || npc in crystals

    override fun hitpointsFloor(npc: Npc, hit: Hit, source: Player?): Int {
        if (npc === vasa) {
            if (state == State.Special || state == State.Waking) {
                source?.mes("Vasa Nistirio is preparing a powerful spell and can ignore your puny attack.")
                return npc.hitpoints
            }
            return if (state == State.Siphoning) npc.hitpoints else 0
        }
        val index = crystals.indexOf(npc)
        if (index < 0) return 0
        if (index != current || state != State.Siphoning) return npc.hitpoints
        return when (hit.type) {
            HitType.Ranged -> npc.hitpoints
            HitType.Magic -> allow(npc, hit.damage / 3)
            else -> 0
        }
    }

    override fun onNpcDeath(npc: Npc, killer: Player?) {
        if (npc !== vasa) {
            val index = crystals.indexOf(npc)
            if (index >= 0) {
                crystals[index] = null
                darkenCrystal(index)
            }
            return
        }
        state = State.Dead
        prayersBlockedUntil = 0
        if (killer != null) {
            val name = killer.displayName
            for (player in raid.players) {
                player.raidMessage("As Vasa Nistirio is slain by $name, supplies are dropped for all.")
            }
        }
        later(DEATH_TICKS + CLEAR_AFTER) {
            for (crystal in crystals.filterNotNull()) removeNpc(crystal)
            fire?.let(::removeLoc)
            fire = null
            complete()
            for (exit in exits) {
                deps.worldRepo.locAnim(exit, CRYSTAL_SHATTER)
                soundAt(exit.coords, SHATTER_SOUND, radius = SOUND_RADIUS)
                soundAt(exit.coords, SMASH_SOUND, radius = SOUND_RADIUS, delay = SMASH_DELAY)
            }
            val gone = exits
            later(CRYSTAL_GONE_AFTER) { gone.forEach(::removeLoc) }
        }
    }

    /** The fire at the way in: crossing puts the raider on its other side. */
    fun fireCrossing(player: Player, at: CoordGrid): CoordGrid {
        val px = player.coords.x
        val pz = player.coords.z
        val horizontal = kotlin.math.abs(px - (at.x + 0.5)) > kotlin.math.abs(pz - (at.z + 0.5))
        return if (horizontal) {
            CoordGrid(if (px < at.x + 0.5) at.x + 2 else at.x - 1, pz, at.level)
        } else {
            CoordGrid(px, if (pz < at.z + 0.5) at.z + 2 else at.z - 1, at.level)
        }
    }

    companion object {
        const val FIRE = "loc.raids_vasanistirio_fire"
        private const val ROCKS = "npc.raids_vasanistirio_dormant"
        private const val WALKING = "npc.raids_vasanistirio_walking"
        private const val SIPHONING = "npc.raids_vasanistirio_healing"
        private const val CRYSTAL = "npc.raids_vasanistirio_crystal"
        private const val CRYSTAL_ON = "loc.raids_vasanistirio_crystal_on"
        private const val CRYSTAL_OFF = "loc.raids_vasanistirio_crystal_off"
        private const val EXIT = "loc.raids_blockage_purple_small"
        private const val RISE = "seq.vasa_spawn"
        private const val SWIRL = "seq.vasa_stun_spawn"
        private const val EXPLODE = "seq.vasa_attack"
        private const val SIPHON = "seq.vasa_heal_spawn"
        private const val SIPHONED = "seq.vasa_healed"
        private const val STUNNED = "spotanim.stunned_thieving"
        private const val FALLING = "spotanim.raids_vasanistirio_magic_travel"
        private const val EXPLOSION = "spotanim.raids_vasanistirio_magic_impact"
        private const val BOULDER = "spotanim.raids_vasanistirio_range_travel"
        private const val BOULDER_HIT = "spotanim.raids_vasanistirio_range_impact"
        private const val WAKE_SOUND = "synth.animaterock_spell"
        private const val WAKE_SOUND_2 = "synth.bigghost_appear"
        private const val STUNNED_SOUND = "synth.stunned"
        private const val PRAYERS_SOUND = "synth.prayer_off"
        private const val EXPLODE_SOUND = "synth.bane_summon_dragon"
        private const val BLAST_SOUND = "synth.tol_magic_explosions"
        private const val STEP_SOUND = "synth.godwars_avatar_footsteps"
        private const val BOULDER_SOUND = "synth.slagilith_attack"
        private const val BOULDER_HIT_SOUND = "synth.100_cauldron_explodes"
        private const val SIPHON_SOUND = "synth.lunar_energy_transfer"
        private const val SIPHON_HITMARK = "hitmark.alt_charge_tint"
        private const val STUNNED_HEIGHT = 124
        private const val PULSE = 4
        private const val WAKE_RANGE = 7
        private const val WAKE_FIRE = 4
        private const val WAKE_SWIRL = 5
        private const val SPECIAL_TELEPORT = 3
        private const val SPECIAL_EXPLODE = 8
        private const val SPECIAL_BLAST = 12
        private const val SPECIAL_AIM = 13
        private const val STUN_TICKS = 6
        private const val PRAYER_BLOCK_TICKS = 13
        private const val BOULDER_EVERY = 3
        private const val BOULDER_BASE = 18
        private const val BOULDER_RANGE = 10
        private const val BOULDER_LANDS = 2
        private const val CRYSTAL_TIMER_MIN = 66
        private const val CRYSTAL_TIMER_MAX = 67
        private const val CRYSTAL_GONE = 2
        private const val STOMP_MAX = 8
        private const val MAX_HIT = 99
        private const val BLAST_RANGE = 4
        private const val NEAR_RANGE = 3
        private const val FAR_MIN = 10
        private const val FAR_MAX = 14
        private const val TILE_TRIES = 50
        private const val SIPHON_RANGE = 6
        private const val WALK_TRIES = 5
        private const val HOME_WAIT = 3
        private const val DEATH_TICKS = 3
        private const val CLEAR_AFTER = 3
        private const val CRYSTAL_GONE_AFTER = 4
        private const val PRAYER = 1.0 / 3
        private const val VASA_SIZE = 5
        private const val CRYSTAL_SIZE = 4

        /** Each corner crystal's angle on the cache's map (SW, NW, NE, SE). */
        private val CRYSTAL_TURNS = listOf(1, 2, 0, 3)
        private val RING = listOf(-1 to -1, -1 to 2, -1 to 5, 2 to 5, 5 to 5, 5 to 2, 5 to -1, 2 to -1)

        /** Cache tiles by version (tsps; the east version's are unverified). */
        private val CRYSTAL_TILES =
            listOf(
                listOf(3270 to 5285, 3270 to 5303, 3287 to 5303, 3287 to 5285),
                listOf(3301 to 5285, 3301 to 5302, 3319 to 5302, 3319 to 5285),
                listOf(3333 to 5285, 3333 to 5303, 3350 to 5303, 3350 to 5285),
            )
        private val EXIT_TILES =
            listOf(
                listOf(3268 to 5295, 3268 to 5296),
                listOf(3311 to 5307, 3312 to 5307),
                listOf(3355 to 5295, 3355 to 5296),
            )
        private val FIRE_TILES = listOf(3279 to 5281, 3311 to 5281, 3343 to 5281)
        private val CENTRE_TILES = listOf(3278 to 5293, 3309 to 5294, 3341 to 5294)
    }
}

package org.rsmod.content.raids.cox.rooms

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.npc.heal
import org.rsmod.api.player.output.mes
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
import org.rsmod.content.raids.cox.raid.raidMessage
import org.rsmod.content.raids.cox.raid.rollAccuracy
import org.rsmod.content.raids.cox.raid.scripted
import org.rsmod.content.raids.cox.raid.strike
import org.rsmod.content.raids.cox.raid.typeless
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.Hit
import org.rsmod.game.hit.HitType
import org.rsmod.map.CoordGrid

/**
 * The Vanguards' room, from tsps `Vanguards.ChambersOfXeric.js`.
 *
 * Wiki: three vanguards (melee, ranged, magic) rise when a raider comes near and must be worn down
 * evenly: more than 40% of their health apart (33.3% with five or more) and they shuffle at once
 * and heal to full; otherwise every 20-36 ticks. In their shells they can't be hurt. Melee hits three
 * times (3 x 18); ranged and magic fire at the target and two tiles around it (22). Protection
 * prayers let a third through. rsprox captures give the animations, projectiles and timings.
 */
class VanguardsRoom(raid: CoxRaid, record: CoxMapRoom, raids: CoxRaids) : CoxRoom(raid, record, raids) {
    private enum class Stage {
        Buried,
        Rising,
        Fighting,
        Shuffling,
    }

    private val vanguards = mutableListOf<Npc>()
    private val forms = HashMap<Npc, Form>()
    private val spotOf = HashMap<Npc, Int>()
    private val attackFrom = HashMap<Npc, Int>()
    private val shelled = HashSet<Npc>()
    private var spots: List<CoordGrid> = emptyList()
    private var stage = Stage.Buried
    private var nextShuffle = 0

    override fun load() {
        val room = record ?: return
        spots = SPOTS[room.variant].map { (x, z) -> tile(x - 1, z - 1, 3) }
        spots.forEachIndexed { index, spot ->
            val vanguard = spawnNpc(DORMANT, spot) ?: return@forEachIndexed
            vanguard.scripted()
            shelled += vanguard
            spotOf[vanguard] = index
            vanguards += vanguard
        }
        blockExit(CRYSTAL_TILES, CRYSTAL)
    }

    override fun combatPoints(): Int = Int.MAX_VALUE

    private fun living(): List<Npc> = vanguards.filter(::alive)

    /** Wiki: 40% of their health apart (33.3% with five or more raiders). */
    private fun balanceLimit(): Double {
        val most = living().maxOfOrNull { it.baseHitpointsLvl } ?: 0
        return (if (raid.scale >= 5) 1.0 / 3 else 0.4) * most
    }

    private fun healthGap(): Int {
        val health = living().map { it.hitpoints }
        return if (health.size < 2) 0 else health.max() - health.min()
    }

    private fun unbalanced(): Boolean = healthGap() > balanceLimit()

    override fun tick() {
        val ticks = raid.ticks
        when (stage) {
            Stage.Buried -> {
                val near = raiders().any { player -> vanguards.any { distance(player.coords, it.coords) < 7 } }
                if (near) rise()
            }
            Stage.Shuffling -> if (ticks % TRAMPLE_TICKS == 0) trample()
            Stage.Fighting -> fight(ticks)
            Stage.Rising -> {}
        }
    }

    private fun fight(ticks: Int) {
        if (living().isEmpty()) return
        for (npc in living()) {
            if (ticks < (attackFrom[npc] ?: Int.MAX_VALUE)) continue
            if (forms[npc] == Form.Melee) {
                engage(npc)
                continue
            }
            npc.scripted()
            val target =
                livingRaiders()
                    .filter { distance(it.coords, npc.coords) <= RANGE }
                    .minByOrNull { distance(it.coords, npc.coords) } ?: continue
            attackFrom[npc] = ticks + ATTACK_SPEED
            npc.facePlayer(target)
            volley(npc, target)
        }
        if (ticks % BALANCE_TICKS == 0) swirl()
        if (ticks >= nextShuffle || (ticks % BALANCE_TICKS == 0 && unbalanced())) shuffle()
    }

    /** They stir and 5 ticks later take their roles. */
    private fun rise() {
        stage = Stage.Rising
        val roles = Form.entries.shuffled()
        vanguards.forEachIndexed { index, npc ->
            npc.anim(RISE_ANIM)
            val form = roles[index]
            forms[npc] = form
            raids.scale(raid, npc, CoxMonsterKind.Standard, false, form.npc, keepHitpoints = true)
        }
        later(RISE_TICKS) {
            for (npc in living()) {
                val form = forms[npc] ?: continue
                transmog(npc, form.npc)
                npc.anim(form.rise)
            }
            standUp()
        }
    }

    private fun standUp() {
        for (npc in living()) {
            shelled -= npc
            attackFrom[npc] = raid.ticks + FIRST_ATTACK
        }
        stage = Stage.Fighting
        nextShuffle = raid.ticks + deps.random.of(20, 36)
    }

    /** Near the limit, a swirl on the healthiest and on the lowest. */
    private fun swirl() {
        if (healthGap() < balanceLimit() * SWIRL_FROM) return
        val living = living()
        val highest = living.maxOf { it.hitpoints }
        living.filter { it.hitpoints == highest }.forEach { it.spotanim(SWIRL_HIGH) }
        living.minByOrNull { it.hitpoints }?.spotanim(SWIRL_LOW)
    }

    /** Into their shells on one tick, drains restored; each walks to the next spot; out of balance, heal. */
    private fun shuffle() {
        val heal = unbalanced()
        stage = Stage.Shuffling
        val clockwise = deps.random.of(0, 1) == 0
        for (npc in living()) {
            val form = forms[npc] ?: continue
            shelled += npc
            npc.scripted()
            npc.anim(form.fall)
            transmog(npc, SHELL)
            restoreDrains(npc)
            val spot = ((spotOf[npc] ?: 0) + if (clockwise) 1 else 2) % 3
            spotOf[npc] = spot
            npc.walk(spots[spot])
        }
        if (heal) {
            later(HEAL_TICKS) {
                for (npc in living()) {
                    npc.anim(HEAL_ANIM)
                    npc.heal(npc.baseHitpointsLvl - npc.hitpoints, showHitsplat = true)
                }
            }
        }
        later(deps.random.of(STAND_UP_MIN, STAND_UP_MAX)) {
            for (npc in living()) {
                val form = forms[npc] ?: continue
                transmog(npc, form.npc)
                npc.anim(form.rise)
            }
            standUp()
        }
    }

    private fun transmog(npc: Npc, form: String) {
        val type = ServerCacheManager.getNpc(form.asRSCM(RSCMType.NPC)) ?: return
        npc.transmog(type, Int.MAX_VALUE)
    }

    private fun restoreDrains(npc: Npc) {
        npc.attackLvl = npc.baseAttackLvl
        npc.strengthLvl = npc.baseStrengthLvl
        npc.defenceLvl = npc.baseDefenceLvl
        npc.rangedLvl = npc.baseRangedLvl
        npc.magicLvl = npc.baseMagicLvl
    }

    /** Strategies: 3-6 every few ticks to those in the shells' path. */
    private fun trample() {
        for (npc in living()) {
            if (npc !in shelled || npc.routeDestination.isEmpty()) continue
            for (player in raiders()) {
                val x = player.coords.x - npc.coords.x
                val z = player.coords.z - npc.coords.z
                if (x in 0 until npc.size && z in 0 until npc.size) player.typeless(deps.random.of(3, 6))
            }
        }
    }

    /** In their shells they can't be hurt, and a fatal hit there leaves 1. */
    override fun hitpointsFloor(npc: Npc, hit: Hit, source: Player?): Int {
        if (npc !in vanguards || npc !in shelled) return 0
        source?.mes("The Vanguard is protected by its shell.")
        return npc.hitpoints
    }

    override fun onNpcDeath(npc: Npc, killer: Player?) {
        if (npc !in vanguards) return
        if (killer != null) {
            val name = killer.displayName
            for (player in raid.players) {
                player.raidMessage("As the Vanguard is slain by $name, supplies are dropped for all.")
            }
        }
        if (living().any { it !== npc }) return
        complete()
    }

    override fun attack(npc: Npc, target: Player): Boolean {
        val form = forms[npc] ?: return npc in vanguards
        if (npc in shelled || raid.ticks < (attackFrom[npc] ?: Int.MAX_VALUE)) return true
        if (form != Form.Melee) return true
        val max = npc.coxMaxHit(form.base, form.stat).toDouble()
        npc.anim(form.attack)
        soundAt(npc.coords, form.sound, radius = 10)
        repeat(3) {
            val landed = deps.rollAccuracy(npc, target, HitType.Melee)
            target.strike(npc, HitType.Melee, max, 1, { deps.random.of(0, it) }, PRAYER, landed)
        }
        return true
    }

    /** Three tiles: the target's and two free ones within 4 of it, not under the vanguard. */
    private fun volleyTiles(npc: Npc, target: Player): List<CoordGrid> {
        val at = target.coords
        val tiles = mutableListOf(at)
        var tries = 0
        while (tries++ < 50 && tiles.size < 3) {
            val tile = at.translate(deps.random.of(-4, 4), deps.random.of(-4, 4))
            if (tile in tiles || !deps.collision.floorFree(tile)) continue
            val inside =
                tile.x in npc.coords.x until npc.coords.x + npc.size &&
                    tile.z in npc.coords.z until npc.coords.z + npc.size
            if (!inside) tiles += tile
        }
        return tiles
    }

    private fun volley(npc: Npc, target: Player) {
        val form = forms[npc] ?: return
        val type = if (form == Form.Ranged) HitType.Ranged else HitType.Magic
        val max = npc.coxMaxHit(form.base, form.stat).toDouble()
        npc.anim(form.attack)
        soundAt(npc.coords, form.sound, radius = 10)
        val from = npc.centre()
        val tiles = volleyTiles(npc, target)
        val distance = distance(from, target.coords)
        val end = form.end + form.endPerTile * distance
        tiles.forEachIndexed { index, tile ->
            val (spotanim, start, angle) = form.flights[index % form.flights.size]
            val flightEnd = if (end > start + 1) end else start + 5 + 10 * distance(from, tile)
            val flight =
                CoxProjectile(
                    delay = start,
                    perTile = 0,
                    startHeight = form.startHeight,
                    endHeight = 1,
                    angle = angle,
                    progress = form.progress,
                    duration = flightEnd - start,
                )
            val hitIn = flight.send(deps.worldRepo, spotanim, from, tile, if (index == 0) target else null)
            for (player in raiders()) {
                if (player.coords != tile) continue
                val landed = deps.rollAccuracy(npc, player, type)
                player.strike(npc, type, max, hitIn, { deps.random.of(0, it) }, PRAYER, landed)
            }
        }
        later((end + CoxProjectile.CYCLES - 1) / CoxProjectile.CYCLES) {
            tiles.forEachIndexed { index, tile ->
                graphicAt(tile, form.impact, delay = form.impactDelay)
                soundAt(tile, form.impactSound, radius = 8, delay = index * 3)
            }
        }
    }

    private enum class Form(
        val npc: String,
        val rise: String,
        val fall: String,
        val attack: String,
        val base: Int,
        val stat: CoxStat,
        val sound: String,
        val impact: String = "",
        val impactDelay: Int = 0,
        val impactSound: String = "",
        val flights: List<Triple<String, Int, Int>> = emptyList(),
        val end: Int = 0,
        val endPerTile: Int = 0,
        val progress: Int = 0,
        val startHeight: Int = 0,
    ) {
        Melee(
            "npc.raids_vanguard_melee",
            "seq.vanguard_idle_basic_idle_melee_transition",
            "seq.vanguard_idle_melee_idle_basic_transition",
            "seq.vanguard_attack_melee",
            18,
            CoxStat.Strength,
            "synth.barbassault_splat",
        ),
        Ranged(
            "npc.raids_vanguard_ranged",
            "seq.vanguard_idle_basic_idle_ranged_transition",
            "seq.vanguard_idle_ranged_idle_basic_transition",
            "seq.vanguard_attack_ranged",
            22,
            CoxStat.Ranged,
            "synth.fourface_ranged",
            impact = "spotanim.castlewars_catapult_splash",
            impactSound = "synth.chinchompa_explode",
            flights =
                listOf(
                    Triple("spotanim.raids_vanguard_range_2", 23, 10),
                    Triple("spotanim.raids_vanguard_range_1", 25, 16),
                    Triple("spotanim.raids_vanguard_range_0", 26, 19),
                ),
            end = 40,
            endPerTile = 6,
            progress = 96,
            startHeight = 25,
        ),
        Magic(
            "npc.raids_vanguard_magic",
            "seq.vanguard_idle_basic_idle_magic_transition",
            "seq.vanguard_idle_magic_idle_basic_transition",
            "seq.vanguard_attack_magic",
            22,
            CoxStat.Magic,
            "synth.surok_mindcontrol_spell",
            impact = "spotanim.wild_falloff_meteor_blast",
            impactDelay = 10,
            impactSound = "synth.fireblast_hit",
            flights =
                listOf(
                    Triple("spotanim.raids_vanguard_magic", 45, 60),
                    Triple("spotanim.raids_vanguard_magic", 30, 61),
                    Triple("spotanim.raids_vanguard_magic", 30, 62),
                ),
            end = 21,
            endPerTile = 25,
            progress = 64,
            startHeight = 37,
        ),
    }

    companion object {
        const val DORMANT = "npc.raids_vanguard_dormant"
        private const val SHELL = "npc.raids_vanguard_walking"
        private const val CRYSTAL = "loc.raids_blockage_orange"
        private const val RISE_ANIM = "seq.vanguard_spawn"
        private const val HEAL_ANIM = "seq.vanguard_heal"
        private const val SWIRL_HIGH = "spotanim.raids_vanguard_swirl_high_health_spotanim"
        private const val SWIRL_LOW = "spotanim.raids_vanguard_swirl_low_health_spotanim"
        private const val SWIRL_FROM = 0.5
        private const val PRAYER = 1.0 / 3
        private const val RANGE = 10
        private const val ATTACK_SPEED = 4
        private const val BALANCE_TICKS = 2
        private const val RISE_TICKS = 5
        private const val FIRST_ATTACK = 5
        private const val HEAL_TICKS = 4
        private const val STAND_UP_MIN = 9
        private const val STAND_UP_MAX = 13
        private const val TRAMPLE_TICKS = 3

        /** Cache tiles by version: the three spots' centres (tsps). */
        private val SPOTS =
            listOf(
                listOf(3282 to 5325, 3277 to 5333, 3273 to 5326),
                listOf(3317 to 5330, 3309 to 5334, 3309 to 5324),
                listOf(3348 to 5325, 3342 to 5332, 3338 to 5325),
            )
        private val CRYSTAL_TILES = listOf(3267 to 5327, 3311 to 5339, 3350 to 5328)
    }
}

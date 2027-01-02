package org.rsmod.content.raids.cox.rooms

import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.stat.hitpoints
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
import org.rsmod.content.raids.cox.raid.isProtected
import org.rsmod.content.raids.cox.raid.raidMessage
import org.rsmod.content.raids.cox.raid.rollAccuracy
import org.rsmod.content.raids.cox.raid.strike
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.game.loc.LocInfo
import org.rsmod.map.CoordGrid

/**
 * The Skeletal Mystics' room (the dark altar), from tsps `Mystics.ChambersOfXeric.js`.
 *
 * Wiki: two Magic attacks (fire and a damaging Vulnerability) and Melee; one beside a raider who
 * prays against Magic melees. 3 at scale 1-2, then one more each 3 up to 12. Protect from Magic
 * about halves them. rsprox captures: they leave raiders alone until attacked or within 6 tiles;
 * the Mark of Power blocks the way on until all are dead, then the start, middle and end portals
 * appear.
 */
class MysticsRoom(raid: CoxRaid, record: CoxMapRoom, raids: CoxRaids) : CoxRoom(raid, record, raids) {
    private val mystics = mutableListOf<Npc>()
    private var mark: LocInfo? = null
    private var portals: List<CoordGrid> = emptyList()

    override fun load() {
        val room = record ?: return
        val spots = SPAWNS[room.variant].shuffled()
        repeat(minOf(MAX_MYSTICS, 3 + raid.scale / 3)) { index ->
            val (x, z) = spots[index % spots.size]
            spawnNpc(MYSTICS.random(), tile(x, z, 2))?.let { mystic ->
                mystic.apRangeOverride = ATTACK_RANGE
                mystics += mystic
            }
        }
        portals = PORTAL_TILES[room.variant].map { (x, z) -> tile(x, z) }
        val (markX, markZ) = MARK_TILES[room.variant]
        mark = placeLoc(MARK, tile(markX, markZ, 2), 0)
    }

    override fun combatPoints(): Int = (5 * mystics.sumOf { it.baseHitpointsLvl } * 105) / 100

    override fun tick() {
        val raiders = raiders().filter { it.hitpoints > 0 }
        for (mystic in mystics) {
            if (!mystic.isSlotAssigned || mystic.hitpoints <= 0 || raids.fighting(mystic)) continue
            if (raiders.any { distance(it.coords, mystic.coords) <= AGGRESSION_RANGE }) engage(mystic)
        }
    }

    override fun onNpcDeath(npc: Npc, killer: Player?) {
        if (npc !in mystics) return
        if (killer != null) {
            val name = killer.displayName
            for (player in raid.players) {
                player.raidMessage("The Skeletal Mystic slain by $name dropped seeds for all.")
            }
        }
        if (mystics.any { it !== npc && it.isSlotAssigned && it.hitpoints > 0 }) return
        openPortals()
    }

    private fun openPortals() {
        if (completed) return
        complete()
        mark?.let(::removeLoc)
        mark = null
        PORTALS.zip(portals).forEach { (type, at) -> placeLoc(type, at, 0) }
    }

    override fun attack(npc: Npc, target: Player): Boolean {
        if (npc !in mystics) return false
        val deps = deps
        val adjacent = besideFootprint(npc, target.coords, npc.size)
        if (adjacent && (target.isProtected(HitType.Magic) || deps.random.of(0, 1) == 0)) {
            npc.anim(MELEE_ANIM)
            target.soundSynth(BLOCK_SOUND)
            val landed = deps.rollAccuracy(npc, target, HitType.Melee)
            val max = npc.coxMaxHit(BASE_MELEE, CoxStat.Strength).toDouble()
            target.strike(npc, HitType.Melee, max, 1, { deps.random.of(0, it) }, PRAYER, landed)
            return true
        }
        val spell = if (deps.random.of(0, 2) == 0) VULNERABILITY else FIRE
        npc.anim(CAST_ANIM)
        npc.spotanim(spell.cast, height = CAST_HEIGHT)
        val from = npc.centre()
        val cycles = SPELL_FLIGHT.landingCycles(from, target.coords)
        val ticks = SPELL_FLIGHT.send(deps.worldRepo, spell.projectile, from, target.coords, target)
        val landed = deps.rollAccuracy(npc, target, HitType.Magic)
        val max = npc.coxMaxHit(BASE_FIRE + raid.scale / 4, CoxStat.Magic).toDouble()
        target.strike(npc, HitType.Magic, max, ticks, { deps.random.of(0, it) }, PRAYER, landed)
        target.soundSynth(spell.sound)
        target.soundSynth(spell.landing, delay = cycles)
        target.spotanim(if (landed) spell.hit else SPLASH, delay = cycles, height = HIT_HEIGHT)
        return true
    }

    /** The portals: Travel-End, Travel-Start, or from the middle either way. */
    fun travel(player: Player, toEnd: Boolean) {
        val at = (if (toEnd) portals.getOrNull(2) else portals.getOrNull(0)) ?: return
        raids.portalTravel(player, raid, at)
    }

    private data class Spell(
        val cast: String,
        val projectile: String,
        val hit: String,
        val sound: String,
        val landing: String,
    )

    companion object {
        val MYSTICS =
            listOf("npc.raids_skeletonmystic_a", "npc.raids_skeletonmystic_b", "npc.raids_skeletonmystic_c")
        const val MARK = "loc.raids_skeletalmystics_symbol"
        const val PORTAL_START = "loc.raids_mystics_portal_start"
        const val PORTAL_MIDDLE = "loc.raids_mystics_portal_middle"
        const val PORTAL_END = "loc.raids_mystics_portal_end"
        private val PORTALS = listOf(PORTAL_START, PORTAL_MIDDLE, PORTAL_END)
        private const val MAX_MYSTICS = 12
        private const val AGGRESSION_RANGE = 6
        private const val ATTACK_RANGE = 10
        private const val CAST_ANIM = "seq.skeleton_update_mage_casting_swansong"
        private const val MELEE_ANIM = "seq.skeleton_update_attack_sword"
        private const val BLOCK_SOUND = "synth.human_block_1"
        private const val SPLASH = "spotanim.failedspell_impact"
        private const val CAST_HEIGHT = 164
        private const val HIT_HEIGHT = 124
        private const val BASE_MELEE = 25
        private const val BASE_FIRE = 25
        private const val PRAYER = 0.5

        /** rsprox captures: from 30 client cycles, landing at 46 + 10 a tile, heights 85 to 31. */
        private val SPELL_FLIGHT =
            CoxProjectile(delay = 30, perTile = 10, startHeight = 85, endHeight = 31, angle = 0, progress = 96, duration = 16)

        private val FIRE =
            Spell(
                "spotanim.skeleton_big_casting_red",
                "spotanim.fireblast_travel",
                "spotanim.fireblast_impact",
                "synth.fireblast_cast_and_fire",
                "synth.fireblast_hit",
            )
        private val VULNERABILITY =
            Spell(
                "spotanim.skeleton_big_casting_purple",
                "spotanim.curse_travel",
                "spotanim.curse_impact",
                "synth.curse_cast_and_fire",
                "synth.zap_impact",
            )

        /** Cache tiles by version (tsps). */
        private val SPAWNS =
            listOf(
                listOf(3278 to 5261, 3286 to 5265, 3284 to 5271, 3277 to 5273, 3273 to 5265, 3278 to 5270),
                listOf(3315 to 5262, 3318 to 5259, 3309 to 5258, 3301 to 5256, 3306 to 5264, 3312 to 5259),
                listOf(3342 to 5262, 3342 to 5266, 3340 to 5268, 3338 to 5274, 3337 to 5268, 3338 to 5260),
            )
        private val MARK_TILES = listOf(3270 to 5264, 3309 to 5272, 3348 to 5268)

        /** Start, middle, end. */
        private val PORTAL_TILES =
            listOf(
                listOf(3278 to 5250, 3284 to 5266, 3271 to 5266),
                listOf(3311 to 5250, 3308 to 5260, 3307 to 5270),
                listOf(3341 to 5255, 3342 to 5268, 3348 to 5271),
            )
    }
}

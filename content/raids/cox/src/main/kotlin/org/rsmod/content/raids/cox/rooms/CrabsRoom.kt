package org.rsmod.content.raids.cox.rooms

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcServerType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.righthand
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.content.raids.cox.layout.CoxMapRoom
import org.rsmod.content.raids.cox.raid.CoxRaid
import org.rsmod.content.raids.cox.raid.CoxRaids
import org.rsmod.content.raids.cox.raid.CoxRoom
import org.rsmod.content.raids.cox.raid.distance
import org.rsmod.content.raids.cox.raid.floorFree
import org.rsmod.content.raids.cox.raid.rollAccuracy
import org.rsmod.content.raids.cox.raid.scripted
import org.rsmod.content.raids.cox.raid.strike
import org.rsmod.content.raids.cox.raid.typeless
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitBuilder
import org.rsmod.game.hit.HitType
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.game.type.getOrNull
import org.rsmod.map.CoordGrid

/**
 * The Crabs room, from tsps `Crabs.ChambersOfXeric.js`.
 *
 * Wiki: an energy focus travels the room, turning at each jewelled crab and taking its colour;
 * brought to the small crystal of its colour it lights it, and four lit crystals shatter the dark
 * crystal on the way on. A strike turns a crab red (melee), blue (magic) or green (ranged); Smash
 * with a hammer turns it red and holds it (50-60 ticks solo, 30-40 for 2-3, 20-30 for 4-5, 10-20
 * beyond). Each crystal lit pays 400 points to whoever sent the orb there. rsprox captures: the
 * orb moves a tile a tick, turning clockwise at each crab; it fizzles at walls and lit crystals,
 * bursts on a wrong crystal, and hits a player in its way for 23% of their hitpoints.
 */
class CrabsRoom(raid: CoxRaid, record: CoxMapRoom, raids: CoxRaids) : CoxRoom(raid, record, raids) {
    private val crabs = mutableListOf<Npc>()
    private val lit = BooleanArray(4)
    private var crystals: List<CoordGrid> = emptyList()
    private var dark: LocInfo? = null
    private var focus: Npc? = null
    private var colour = WHITE
    private var direction = 0
    private var sender: Player? = null
    private var fizzling = false
    private var nextFocus = 0
    private val crabTargets = HashMap<Npc, Player>()

    override fun load() {
        val room = record ?: return
        for ((x, z) in CRAB_TILES[room.variant]) {
            spawnNpc(CRABS[WHITE], tile(x, z), scale = false)?.let(crabs::add)
        }
        crystals = SMALL_CRYSTALS[room.variant].map { (x, z) -> tile(x, z) }
        val (x, z) = DARK_TILES[room.variant]
        dark = placeLoc(DARK[0], tile(x, z, 2), angle(0))
        nextFocus = deps.mapClock.cycle + FOCUS_DELAY
    }

    override fun combatPoints(): Int = 0

    override fun tick() {
        if (completed) return
        for (crab in crabs) {
            if (!crab.isSlotAssigned || raids.fighting(crab) || crab.isDelayed) continue
            val near = livingRaiders().firstOrNull { distance(it.coords, crab.coords) <= AGGRESSION } ?: continue
            raids.engage(crab, near)
        }
        if (focus == null && deps.mapClock.cycle >= nextFocus) sendFocus() else if (focus != null) moveFocus()
    }

    override fun attack(npc: Npc, target: Player): Boolean {
        if (npc !in crabs) return false
        npc.anim(BITE_ANIM)
        val landed = deps.rollAccuracy(npc, target, HitType.Melee)
        target.strike(npc, HitType.Melee, BITE_MAX, 1, { deps.random.of(0, it) }, 0.0, landed)
        return true
    }

    private fun sendFocus() {
        val room = record ?: return
        val (x, z) = FOCUS_TILES[room.variant]
        val orb = spawnNpc(FOCI[WHITE], tile(x, z), scale = false) ?: return
        orb.scripted()
        focus = orb
        colour = WHITE
        fizzling = false
        direction = (room.variant + room.rotation) and 3
        sender = null
    }

    private enum class End {
        Fizzle,
        Bolt,
        Wave,
        Used,
    }

    private fun endFocus(how: End, at: CoordGrid? = null) {
        val orb = focus ?: return
        focus = null
        nextFocus = deps.mapClock.cycle + 1
        val tile = at ?: orb.coords
        when (how) {
            End.Fizzle -> {
                orb.spotanim(BOLTS[colour], height = BURST_HEIGHT)
                soundAt(tile, FIZZLE_SOUND, radius = 6)
            }
            End.Bolt -> {
                graphicAt(tile, BOLTS[colour], delay = BURST_DELAY)
                soundAt(tile, BOLT_SOUND, radius = 6, delay = BURST_DELAY)
            }
            End.Wave -> {
                graphicAt(tile, WAVES[colour], delay = BURST_DELAY)
                soundAt(tile, WAVE_SOUND, radius = 6, delay = BURST_DELAY)
            }
            End.Used -> {}
        }
        later(1) { removeNpc(orb) }
    }

    private fun crabAt(at: CoordGrid): Npc? = crabs.firstOrNull { it.isSlotAssigned && it.coords == at }

    private fun crabColour(crab: Npc): Int = CRABS.indexOfFirst { crab.visType.isType(it) }.coerceAtLeast(WHITE)

    private fun moveFocus() {
        val orb = focus ?: return
        if (fizzling) {
            endFocus(End.Fizzle)
            return
        }
        val here = orb.coords
        if (burstOn(here)) return
        var turns = 0
        while (true) {
            val (dx, dz) = DIRECTIONS[direction]
            val next = here.translate(dx, dz)
            val crab = crabAt(next)
            if (crab != null) {
                val crabColour = crabColour(crab)
                if (colour != WHITE && colour != crabColour) {
                    endFocus(End.Fizzle)
                    return
                }
                if (crabColour != WHITE && colour != crabColour) {
                    colour = crabColour
                    orb.transmog(npcType(FOCI[colour]), Int.MAX_VALUE)
                    soundAt(here, COLOUR_SOUND, radius = 6)
                }
                crabTargets[crab]?.let { sender = it }
                if (++turns >= 2) {
                    endFocus(End.Fizzle)
                    return
                }
                direction = (direction + 1) and 3
                continue
            }
            val crystal = crystals.indexOf(next)
            if (crystal < 0 && !deps.collision.floorFree(next)) {
                endFocus(End.Fizzle)
                return
            }
            orb.walk(next)
            if (crystal >= 0) reachCrystal(crystal) else burstOn(next, next)
            return
        }
    }

    /** rsprox captures: a player in the orb's way loses 23% of their hitpoints, with anyone beside. */
    private fun burstOn(at: CoordGrid, tile: CoordGrid? = null): Boolean {
        val player = livingRaiders().firstOrNull { it.coords == at } ?: return false
        val damage = minOf(MAX_HP, player.hitpoints) * WAVE_PERCENT / 100
        for (raider in livingRaiders()) {
            if (distance(raider.coords, player.coords) <= 1) raider.typeless(damage)
        }
        endFocus(End.Wave, tile)
        return true
    }

    private fun reachCrystal(index: Int) {
        val tile = crystals[index]
        if (lit[index]) {
            fizzling = true
            return
        }
        if (colour != NEEDS[index]) {
            endFocus(End.Bolt, tile)
            return
        }
        lit[index] = true
        deps.locRepo.findExact(tile, LocShape.CentrepieceStraight)?.let { small ->
            deps.locRepo.change(small, npcLoc(SMALL_LIT), Int.MAX_VALUE)
        }
        graphicAt(tile, BOLTS[colour], delay = BURST_DELAY)
        soundAt(tile, LIT_SOUND, radius = 6, delay = BURST_DELAY)
        sender?.let { if (raid.has(it)) raids.addPoints(raid, it, POINTS_PER_CRYSTAL) }
        endFocus(End.Used, tile)
        val count = lit.count { it }
        val last = count >= lit.size
        later(if (last) 1 else BRIGHTEN_DELAY) {
            val old = dark ?: return@later
            removeLoc(old)
            dark = placeLoc(DARK[count], old.coords, old.angle.id)
            if (last) soundAt(old.coords, BRIGHTEN_SOUND)
        }
        if (!last) return
        completed = true
        later(CRABS_GONE) { for (crab in crabs.toList()) removeNpc(crab) }
        later(SHATTER) {
            val crystal = dark ?: return@later
            dark = null
            val at = crystal.coords
            for ((offset, delay) in SHATTER_TILES) graphicAt(at.translate(offset.first, offset.second), SHATTER_GFX, delay)
            soundAt(at, SHATTER_SOUND)
            soundAt(at, SHATTER_AFTER_SOUND, delay = 5)
            removeLoc(crystal)
        }
    }

    /** The crabs take no damage; a strike turns them by its style, and the attack stops. */
    fun modifyHit(npc: Npc, hit: HitBuilder) {
        if (npc !in crabs) return
        hit.damage = 0
        val colour =
            when (hit.type) {
                HitType.Magic -> BLUE
                HitType.Ranged -> GREEN
                else -> RED
            }
        npc.transmog(npcType(CRABS[colour]), deps.random.of(STRUCK_MIN, STRUCK_MAX))
        npc.anim(BLOCK_ANIM)
        val slot = hit.sourceSlot ?: return
        val attacker = if (hit.isFromPlayer) deps.playerList[slot] else null
        if (attacker != null) {
            crabTargets[npc] = attacker
            attacker.clearInteraction()
        }
    }

    fun smash(access: ProtectedAccess, crab: Npc) {
        if (crab !in crabs) return
        val player = access.player
        val weapon = getOrNull(player.righthand)?.name?.lowercase().orEmpty()
        if (!HAMMERS.any { it in weapon } && player.inv.count(HAMMER) <= 0) {
            access.mes("You don't have a suitable weapon equipped for hammering the crab.")
            return
        }
        access.anim(SMASH_ANIM)
        soundAt(crab.coords, SMASH_SOUND, radius = 5, delay = 20)
        soundAt(crab.coords, STUN_SOUND, radius = 5, delay = 30)
        crab.transmog(npcType(CRABS[RED]), deps.random.of(SMASH_MIN, SMASH_MAX))
        crab.spotanim(STUN_GFX, delay = 30, height = 100)
        crabTargets[crab] = player
        crab.scripted()
        crab.delay(stunTicks(raid.scale))
    }

    private fun stunTicks(raiders: Int): Int =
        when {
            raiders <= 1 -> deps.random.of(50, 60)
            raiders <= 3 -> deps.random.of(30, 40)
            raiders <= 5 -> deps.random.of(20, 30)
            else -> deps.random.of(10, 20)
        }

    private fun npcType(type: String): NpcServerType = checkNotNull(ServerCacheManager.getNpc(type.asRSCM(RSCMType.NPC)))

    private fun npcLoc(type: String) = checkNotNull(ServerCacheManager.getObject(type.asRSCM(RSCMType.LOC)))

    companion object {
        private const val WHITE = 0
        private const val RED = 1
        private const val GREEN = 2
        private const val BLUE = 3

        /** By colour: white, red, green, blue. */
        val CRABS =
            listOf(
                "npc.raids_lasercrabs_crab_grey",
                "npc.raids_lasercrabs_crab_red",
                "npc.raids_lasercrabs_crab_green",
                "npc.raids_lasercrabs_crab_blue",
            )
        private val FOCI =
            listOf(
                "npc.raids_lasercrabs_energy_white",
                "npc.raids_lasercrabs_energy_red",
                "npc.raids_lasercrabs_energy_green",
                "npc.raids_lasercrabs_energy_blue",
            )
        private val BOLTS =
            listOf("spotanim.windbolt_impact", "spotanim.firebolt_impact", "spotanim.earthbolt_impact", "spotanim.waterbolt_impact")
        private val WAVES =
            listOf("spotanim.windwave_impact", "spotanim.firewave_impact", "spotanim.earthwave_impact", "spotanim.waterwave_impact")
        private val DARK =
            listOf(
                "loc.raids_lasercrabs_bigcrystal_1",
                "loc.raids_lasercrabs_bigcrystal_2",
                "loc.raids_lasercrabs_bigcrystal_3",
                "loc.raids_lasercrabs_bigcrystal_4",
                "loc.raids_lasercrabs_bigcrystal_5",
            )
        private const val SMALL_LIT = "loc.raids_lasercrabs_smallcrystal_white"
        private const val HAMMER = "obj.hammer"
        private val HAMMERS = listOf("hammer", "maul", "bludgeon", "frying pan", "meat tenderiser")

        /** Wiki: black takes white, yellow blue, magenta green, cyan red (the crystals in order). */
        private val NEEDS = listOf(WHITE, BLUE, GREEN, RED)
        private val DIRECTIONS = listOf(1 to 0, 0 to -1, -1 to 0, 0 to 1)
        private const val FOCUS_DELAY = 5
        private const val AGGRESSION = 3
        private const val BITE_MAX = 9.0
        private const val MAX_HP = 99
        private const val WAVE_PERCENT = 23
        private const val POINTS_PER_CRYSTAL = 400
        private const val BURST_HEIGHT = 80
        private const val BURST_DELAY = 10
        private const val BRIGHTEN_DELAY = 3
        private const val CRABS_GONE = 4
        private const val SHATTER = 5
        private const val STRUCK_MIN = 11
        private const val STRUCK_MAX = 13
        private const val SMASH_MIN = 7
        private const val SMASH_MAX = 9
        private const val BITE_ANIM = "seq.horror_crab_pincer_attack"
        private const val BLOCK_ANIM = "seq.horror_crab_defend"
        private const val SMASH_ANIM = "seq.human_hammer_hit"
        private const val STUN_GFX = "spotanim.stunned_thieving"
        private const val SHATTER_GFX = "spotanim.raids_lasercrabs_shattercrystal"
        private const val FIZZLE_SOUND = "synth.windbolt_hit"
        private const val WAVE_SOUND = "synth.windwave_hit"
        private const val BOLT_SOUND = "synth.tl_place_fractured"
        private const val COLOUR_SOUND = "synth.anma_axe_bounce"
        private const val LIT_SOUND = "synth.place_crystal"
        private const val SMASH_SOUND = "synth.kalthite_egg_crack"
        private const val STUN_SOUND = "synth.stunned"
        private const val BRIGHTEN_SOUND = "synth.whiteout"
        private const val SHATTER_SOUND = "synth.100_cauldron_explodes"
        private const val SHATTER_AFTER_SOUND = "synth.kr_smash_window"
        private val SHATTER_TILES = listOf((0 to 0) to 0, (-1 to 1) to 5, (-1 to 0) to 10)

        /** Cache tiles by version (tsps). */
        private val FOCUS_TILES = listOf(3277 to 5353, 3318 to 5363, 3346 to 5358)
        private val CRAB_TILES =
            listOf(
                listOf(3286 to 5354, 3280 to 5358, 3281 to 5365, 3287 to 5361),
                listOf(3306 to 5358, 3311 to 5353, 3313 to 5361, 3318 to 5356),
                listOf(3333 to 5364, 3335 to 5364, 3337 to 5364, 3339 to 5364),
            )
        private val DARK_TILES = listOf(3272 to 5365, 3308 to 5366, 3349 to 5366)
        private val SMALL_CRYSTALS =
            listOf(
                listOf(3283 to 5356, 3279 to 5366, 3282 to 5362, 3287 to 5359),
                listOf(3311 to 5356, 3320 to 5360, 3306 to 5361, 3305 to 5356),
                listOf(3341 to 5355, 3337 to 5354, 3340 to 5363, 3340 to 5367),
            )
    }
}

package org.rsmod.content.skills.sailing.seacombat

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcMode
import dev.openrune.types.aconverted.SpotanimType
import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import jakarta.inject.Singleton
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sign
import kotlin.math.sin
import org.rsmod.api.combat.formulas.accuracy.ranged.RangedAccuracyOperations
import org.rsmod.api.combat.formulas.maxhit.ranged.RangedMaxHitOperations
import org.rsmod.api.config.refs.params
import org.rsmod.api.npc.hit.modifier.NpcHitModifier
import org.rsmod.api.npc.hit.queueHit
import org.rsmod.api.npc.isValidTarget
import org.rsmod.api.player.ironman.shouldBlockNpcCombatXp
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.output.spam
import org.rsmod.api.player.stat.stat
import org.rsmod.api.player.stat.statAdvance
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.content.skills.sailing.Boat
import org.rsmod.content.skills.sailing.BoatDeck
import org.rsmod.content.skills.sailing.BoatFacilities
import org.rsmod.content.skills.sailing.BoatHitpoints
import org.rsmod.content.skills.sailing.BoatHotspot
import org.rsmod.content.skills.sailing.BoatParts
import org.rsmod.content.skills.sailing.CargoHold
import org.rsmod.content.skills.sailing.DeckTile
import org.rsmod.content.skills.sailing.KegBonuses
import org.rsmod.content.skills.sailing.SailingBoats
import org.rsmod.content.skills.sailing.setVarbit
import org.rsmod.content.skills.sailing.varbit
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.game.proj.ProjAnim
import org.rsmod.game.type.getInvObj
import org.rsmod.game.worldentity.DeckEvent
import org.rsmod.game.worldentity.DeckLoc
import org.rsmod.map.CoordGrid

/**
 * Cannon (facility):
 * - Operate on a cannon of the player's own boat mans it: the facility lock (4), the cannon's loc
 *   and combat row in varps 5042/5043, the hotspot, the combat tab as a cannon (category 33,
 *   com_mode 5), "You man the cannon and take aim...", the man's engage animation then idle and
 *   the cannon's. Operate again, moving or leaving the boat disengages it.
 * - Attack on a creature while manning a cannon makes it the cannon's target. A cannon fires every
 *   7 ticks at a creature within 15 tiles on the side it faces ("I can't reach that!" otherwise):
 *   the flash on the deck, the cannonball's projectile, the impact, and the hit when it lands. It
 *   fires the preferred cannonball (a cannonball used on any cannon) if there is one it can, else
 *   the best it can, from the inventory first and then the cargo hold.
 * - A shot rolls the player's Ranged attack with the worn ranged accuracy (not the weapon, shield
 *   or ammo slots), the cannon's and the ball's, against the creature's heavy ranged defence; its
 *   max hit is their Ranged max hit with the cannon's and the ball's strength. Each point of
 *   damage rolled gives 1 Sailing and 4 Ranged XP.
 * - A creature hit by a player on their boat, or an aggressive one (krakens and every shark but
 *   the bull shark) a boat comes within 8 tiles of, fights the boat, never the player: it comes
 *   over the water to its reach of the hull and attacks every attack speed ticks, the hit landing
 *   a tick after its animation, rolled against the hull's defence and less 1 per 100 of the keel's
 *   armour. Under the hull it can't attack and moves out; 20 tiles behind, it gives up.
 * - It dies to its death animation, then lies on the water as its corpse (op Harvest) for two
 *   minutes, and respawns 49 ticks after the corpse appears. Harvest is the killer's: beside the
 *   hull they pick it up, further out (10 tiles) they throw a net; the loot is the creature's drop
 *   table, rolled then, into the inventory (under the player when it doesn't fit). The loot comes
 *   at once (Jagex took the net's delay out); the net still drags the corpse in and takes it.
 *   Telekinetic Grab loots a corpse from range too.
 * Ours: creatures wander a tile at a time over open water within their spawn's range, since the
 * engine's wander would take them anywhere a step allows.
 */
@Singleton
public class SeaCombat
@Inject
constructor(
    public val boats: SailingBoats,
    private val hitpoints: BoatHitpoints,
    private val npcRepo: NpcRepository,
    private val world: WorldRepository,
    private val clock: MapClock,
    private val random: GameRandom,
    private val hitModifier: NpcHitModifier,
) {
    /** A creature spawned from the spawn list: where it lives and how far it wanders. */
    internal class Spawned(val creature: SeaCreature, val home: CoordGrid, val wander: Int)

    internal class Fight(val boat: Boat, var nextAttack: Int)

    internal class Gunner(
        val boat: Boat,
        val hotspot: BoatHotspot,
        val loc: DeckLoc,
        val stats: CannonStats,
        val stance: CoordGrid,
        val previousCategory: Int,
        val previousComMode: Int,
    ) {
        var target: Npc? = null
        var nextAttack: Int = 0
    }

    /** [damageShare] is how much of the damage its [owner] dealt, from 0 to 1. */
    public class Corpse(
        val owner: Player,
        val creature: SeaCreature,
        val body: Npc,
        val damageShare: Double = 1.0,
    ) {
        var harvesting: Boolean = false
    }

    private class Later(val at: Int, val action: () -> Unit)

    internal val spawned = HashMap<Npc, Spawned>()
    internal val fights = HashMap<Npc, Fight>()
    internal val gunners = HashMap<Player, Gunner>()
    public val corpses: HashMap<Npc, Corpse> = HashMap<Npc, Corpse>()
    private val later = ArrayList<Later>()

    private fun schedule(ticks: Int, action: () -> Unit) {
        later += Later(clock.cycle + max(1, ticks), action)
    }

    /* Spawns */

    /** Adds a creature at [coords], set up to be moved by this rather than the engine. */
    public fun spawn(creature: SeaCreature, coords: CoordGrid, wander: Int): Npc {
        val npc = Npc(npcType(creature.npcName), coords)
        setUp(npc)
        npcRepo.add(npc, Int.MAX_VALUE)
        spawned[npc] = Spawned(creature, coords, wander)
        return npc
    }

    private fun setUp(npc: Npc) {
        // Its walk and its fights are this class's: no engine wander, hunt or retaliation.
        npc.ignoreCombatInteractions = true
        npc.mode = NpcMode.None
    }

    public fun creatureOf(npc: Npc): SeaCreature? = SeaCreature.of(npcName(npc))

    /** Whether a creature's footprint of [size] can lie on these sea tiles. */
    public fun sailable(x: Int, z: Int, size: Int, level: Int): Boolean {
        for (dx in 0 until size) {
            for (dz in 0 until size) {
                if (!boats.sailable.isSailable(x + dx, z + dz, level)) return false
            }
        }
        return true
    }

    /* Geometry */

    /** The boat's centre tile on the sea. */
    public fun centreOf(boat: Boat): CoordGrid =
        CoordGrid(floorDiv(boat.entity.fineX, FINE_PER_TILE), floorDiv(boat.entity.fineZ, FINE_PER_TILE), boat.entity.level)

    /** The sea tiles under the boat's deck as it now lies. */
    public fun hullTiles(boat: Boat): List<CoordGrid> = boat.type.walkable.map { boat.rootOf(it) }

    /** How far [npc] is from [boat]'s hull: 0 under it, 1 beside it. */
    public fun distanceToBoat(npc: Npc, boat: Boat): Int {
        val tiles = hullTiles(boat).ifEmpty { listOf(centreOf(boat)) }
        return tiles.minOf { distanceTo(it, npc) }
    }

    /** Chebyshev distance from a tile to an NPC's footprint. */
    public fun distanceTo(from: CoordGrid, npc: Npc): Int {
        val size = max(1, npc.size)
        val dx = max(0, max(npc.coords.x - from.x, from.x - (npc.coords.x + size - 1)))
        val dz = max(0, max(npc.coords.z - from.z, from.z - (npc.coords.z + size - 1)))
        return max(dx, dz)
    }

    /** The side a cannon faces: -1 to deck west (starboard hotspots), 1 to deck east, 0 neither. */
    private fun outboardOf(gunner: Gunner): Int = outboard(gunner.hotspot)

    private fun outboard(hotspot: BoatHotspot): Int =
        when (hotspot.side) {
            1 -> -1
            3 -> 1
            else -> 0
        }

    private fun cannonTile(gunner: Gunner): CoordGrid = gunner.boat.rootOf(DeckTile(gunner.loc.x, gunner.loc.z))

    private fun muzzleTile(gunner: Gunner): CoordGrid =
        gunner.boat.rootOf(DeckTile(gunner.loc.x + outboardOf(gunner), gunner.loc.z))

    /** Whether [npc] is in the cannon's reach: within its range and on the side it faces. */
    public fun inReach(player: Player, npc: Npc): Boolean = gunners[player]?.let { inReach(it, npc) } ?: false

    private fun inReach(gunner: Gunner, npc: Npc): Boolean {
        val from = cannonTile(gunner)
        if (distanceTo(from, npc) > gunner.stats.range) return false
        val outward = outboardOf(gunner)
        if (outward == 0) return true
        val radians = gunner.boat.entity.angle * PI / 1024.0
        val ox = outward * cos(radians)
        val oz = -outward * sin(radians)
        val size = max(1, npc.size)
        val tx = npc.coords.x + (size - 1) / 2.0 - from.x
        val tz = npc.coords.z + (size - 1) / 2.0 - from.z
        return tx * ox + tz * oz >= 0
    }

    /* Cannons */

    /** The gunner [player] is, if they man a cannon. */
    public fun manning(player: Player): Boolean = gunners.containsKey(player)

    /** The cannon on [tile] of the player's own boat they stand on, or why there isn't one. */
    public fun cannonAt(player: Player, tile: DeckTile): Pair<Boat, DeckLoc>? {
        val boat = boats.boatAboard(player) ?: return null
        if (boat.owner !== player || boat.dockedAt != null || boat.inShipyard) return null
        val loc =
            boat.entity.deckLocs.firstOrNull { it.x == tile.x && it.z == tile.z && Cannons.of(it.id) != null }
                ?: return null
        return boat to loc
    }

    /** Operate: mans the cannon, or leaves it when already manning it. */
    public fun operate(player: Player, tile: DeckTile) {
        val (boat, loc) =
            cannonAt(player, tile)
                ?: run {
                    player.mes("You can only operate the cannon on your own boat.")
                    return
                }
        val stats = Cannons.of(loc.id) ?: return
        val current = gunners[player]
        if (current != null && current.boat === boat && current.loc.x == loc.x && current.loc.z == loc.z) {
            disengage(player, message = true)
            return
        }
        if (current != null) disengage(player)
        if (player.statBase(SAILING) < stats.sailingLevel) {
            player.mes("You need a Sailing level of ${stats.sailingLevel} to operate this cannon.")
            return
        }
        if (player.stat(RANGED) < stats.rangedLevel) {
            player.mes("You need a Ranged level of ${stats.rangedLevel} to operate this cannon.")
            return
        }
        val hotspot = BoatFacilities.hotspotAt(boat.type, tile) ?: return
        man(player, boat, hotspot, loc, stats)
    }

    private fun man(player: Player, boat: Boat, hotspot: BoatHotspot, loc: DeckLoc, stats: CannonStats) {
        val gunner =
            Gunner(
                boat = boat,
                hotspot = hotspot,
                loc = loc,
                stats = stats,
                stance = player.coords,
                previousCategory = player.varbit(WEAPON_CATEGORY),
                previousComMode = player.vars[COM_MODE],
            )
        gunners[player] = gunner
        player.setVarbit(LOCKED_IN, LOCKED_IN_CANNON)
        VarPlayerIntMapSetter.set(player, FACILITY_IN_USE, loc.id)
        VarPlayerIntMapSetter.set(player, FACILITY_DATA, stats.dataRow)
        player.setVarbit(HOTSPOT_NUMBER, hotspot.id + 1)
        player.setVarbit(WEAPON_CATEGORY, CANNON_CATEGORY)
        VarPlayerIntMapSetter.set(player, COM_MODE, CANNON_COM_MODE)
        player.spam("You man the cannon and take aim...")
        sendAmmo(player, gunner)
        player.setVarbit(atFacility(hotspot.id), 1)
        player.abortRoute()
        player.faceSquare(boat.deck(DeckTile(loc.x, loc.z)))
        player.anim(SEQ_ENGAGE)
        animateCannon(gunner, LOC_SEQ_ENGAGE)
        schedule(1) {
            if (gunners[player] !== gunner) return@schedule
            player.anim(SEQ_IDLE)
            animateCannon(gunner, LOC_SEQ_ENGAGED)
        }
    }

    /** Leaves the cannon: everything manning set goes back. */
    public fun disengage(player: Player, message: Boolean = false) {
        val gunner = gunners.remove(player) ?: return
        VarPlayerIntMapSetter.set(player, FACILITY_DATA, -1)
        VarPlayerIntMapSetter.set(player, FACILITY_IN_USE, -1)
        player.setVarbit(atFacility(gunner.hotspot.id), 0)
        player.setVarbit(HOTSPOT_NUMBER, 0)
        player.setVarbit(LOCKED_IN, 0)
        sendAmmo(player, gunner, clear = true)
        setHasTarget(player, gunner, false)
        player.setVarbit(WEAPON_CATEGORY, gunner.previousCategory)
        VarPlayerIntMapSetter.set(player, COM_MODE, gunner.previousComMode)
        if (message) player.spam("You disengage from the cannon.")
        if (boats.boatAboard(player) === gunner.boat) {
            player.resetAnim()
            animateCannon(gunner, LOC_SEQ_DISENGAGED)
        }
    }

    /** Attack on a creature while manning a cannon: it becomes the cannon's target. */
    public fun target(player: Player, npc: Npc) {
        val gunner = gunners[player] ?: return
        player.abortRoute()
        if (!npc.isValidTarget() || creatureOf(npc) == null || !inReach(gunner, npc)) {
            player.mes(CANT_REACH)
            return
        }
        gunner.target = npc
    }

    /** "Check-ammunition". */
    public fun checkAmmunition(player: Player) {
        val ball = Cannonball.ofType(player.varbit(PREFERRED))
        player.mes(
            if (ball != null) "Your preferred ammunition is set to ${red(ball.displayName + "s")}."
            else "You have no preferred ammunition type set. Set it by using a cannonball on any cannon."
        )
    }

    /** "Reset-ammunition". */
    public fun resetAmmunition(player: Player) {
        player.setVarbit(PREFERRED, 0)
        player.mes("Your preferred ammunition type has been reset.")
        refreshAmmo(player)
    }

    /** A cannonball used on a cannon becomes the preferred one. */
    public fun prefer(player: Player, ball: Cannonball) {
        player.setVarbit(PREFERRED, ball.type)
        player.mes("Your preferred ammunition has been set to ${red(ball.displayName + "s")}.")
        refreshAmmo(player)
    }

    private fun refreshAmmo(player: Player) {
        gunners[player]?.let { sendAmmo(player, it) }
    }

    private fun countOf(player: Player, boat: Boat, ball: Cannonball): Int =
        player.inv.count(ball.obj) + CargoHold.inventory(boat.owner, boat.slot).count(ball.obj)

    /** The cannonball the gunner fires next and how many of it they can draw on. */
    internal fun ammoFor(player: Player, gunner: Gunner): Pair<Cannonball, Int>? {
        fun usable(ball: Cannonball?): Boolean =
            ball != null && ball.type <= gunner.stats.maxTier && countOf(player, gunner.boat, ball) > 0
        val preferred = Cannonball.ofType(player.varbit(PREFERRED))
        val ball =
            if (usable(preferred)) preferred else Cannonball.entries.sortedByDescending { it.type }.firstOrNull { usable(it) }
        return ball?.let { it to countOf(player, gunner.boat, it) }
    }

    /** Takes one cannonball: from the inventory first, then the boat's hold. */
    private fun takeOne(player: Player, boat: Boat, ball: Cannonball): Boolean {
        val objId = ball.obj.asRSCM(RSCMType.OBJ)
        for (inv in listOf(player.inv, CargoHold.inventory(boat.owner, boat.slot))) {
            val slot = inv.indices.firstOrNull { inv[it]?.id == objId } ?: continue
            val obj = inv[slot] ?: continue
            inv[slot] = if (obj.count > 1) obj.copy(count = obj.count - 1) else null
            return true
        }
        return false
    }

    private fun sendAmmo(player: Player, gunner: Gunner, clear: Boolean = false) {
        val ammo = if (clear) null else ammoFor(player, gunner)
        val hotspot = gunner.hotspot.id
        player.setVarbit(AMMO_NEEDS_UPDATE, 1)
        player.setVarbit(VARBIT_SIDEPANEL_AMMO_FLAGS.getValue("$hotspot"), if (ammo != null) AMMO_LOADED else 0)
        VarPlayerIntMapSetter.set(player, VARP_SIDEPANEL_AMMUNITION_COUNT.getValue("$hotspot"), ammo?.second ?: 0)
        player.setVarbit(VARBIT_SIDEPANEL_AMMUNITION_TYPE.getValue("$hotspot"), ammo?.first?.type ?: 0)
        player.setVarbit(AMMO_NEEDS_UPDATE, 0)
    }

    private fun setHasTarget(player: Player, gunner: Gunner, has: Boolean) {
        player.setVarbit(VARBIT_SIDEPANEL_WEAPON_HAS_TARGET.getValue("${gunner.hotspot.id}"), if (has) 1 else 0)
    }

    private fun animateCannon(gunner: Gunner, seq: String) {
        BoatDeck.animate(gunner.boat, seq) { it.x == gunner.loc.x && it.z == gunner.loc.z && it.level == gunner.loc.level }
    }

    /** Fires one shot at [npc]; the rolled damage, or null with no ammunition. */
    internal fun fire(player: Player, gunner: Gunner, npc: Npc): Int? {
        val (ball, _) =
            ammoFor(player, gunner)
                ?: run {
                    gunner.target = null
                    setHasTarget(player, gunner, false)
                    sendAmmo(player, gunner)
                    return null
                }
        if (!takeOne(player, gunner.boat, ball)) return null
        val creature = creatureOf(npc)
        val from = muzzleTile(gunner)
        val distance = max(1, distanceTo(from, npc))
        val cycles = PROJ_BASE_CYCLES + PROJ_CYCLES_PER_TILE * distance
        val impactHeight = creature?.impactHeight ?: DEFAULT_IMPACT_HEIGHT
        player.anim(SEQ_ATTACK)
        animateCannon(gunner, LOC_SEQ_ATTACK)
        val flash = CANNON_FLASHES[gunner.loc.angle and 3]
        gunner.boat.entity.addDeckEvent(DeckEvent.MapAnim(gunner.loc.x, gunner.loc.z, gunner.loc.level, BoatDeck.spotanimId(flash)))
        world.projAnim(
            ProjAnim(
                spotanim = ball.projectile.asRSCM(RSCMType.SPOTANIM),
                startHeight = PROJ_START_HEIGHT,
                endHeight = impactHeight / PROJ_HEIGHT_SCALE,
                startTime = 0,
                endTime = cycles,
                angle = PROJ_ANGLE,
                progress = 0,
                sourceIndex = 0,
                targetIndex = npc.slotId + 1,
                startCoord = from,
                endCoord = npc.coords,
            )
        )
        npc.spotanim(SPOT_IMPACT, delay = cycles, height = impactHeight)
        val hitTicks = max(1, cycles / 30)
        val damage = rollDamage(player, gunner, ball, npc)
        sendAmmo(player, gunner)
        setHasTarget(player, gunner, true)
        player.setVarbit(LAST_FIRED, ball.type)
        npc.queueHit(player, hitTicks, HitType.Ranged, damage, hitModifier)
        schedule(hitTicks) { player.soundSynth(SOUND_IMPACT) }
        engage(npc, gunner.boat)
        if (damage > 0 && !player.shouldBlockNpcCombatXp(npc)) {
            player.statAdvance(SAILING, KegBonuses.sailingXp(player, damage.toDouble()))
            player.statAdvance(RANGED, damage * RANGED_XP_PER_DAMAGE)
        }
        return damage
    }

    /** The worn ranged accuracy and strength a cannon counts: not the weapon, shield or ammo. */
    private fun countedGear(player: Player): Pair<Int, Int> {
        var accuracy = 0
        var strength = 0
        for (wearpos in Wearpos.entries) {
            if (wearpos == Wearpos.RightHand || wearpos == Wearpos.LeftHand || wearpos == Wearpos.Quiver) continue
            val obj = player.worn[wearpos.slot] ?: continue
            val type = getInvObj(obj)
            accuracy += type.param(params.attack_ranged)
            strength += type.param(params.ranged_strength)
        }
        return accuracy to strength
    }

    /** A shot's max hit (Wiki: their Ranged max hit with the cannon's and the ball's strength). */
    public fun maxHit(player: Player, stats: CannonStats, ball: Cannonball): Int {
        val effective = RangedMaxHitOperations.calculateEffectiveRanged(player, null)
        val bonus = countedGear(player).second + stats.strength + ball.strength
        return floor(0.5 + effective * (bonus + 64) / 640.0).toInt()
    }

    public fun attackRoll(player: Player, stats: CannonStats, ball: Cannonball): Int {
        val effective = RangedAccuracyOperations.calculateEffectiveRanged(player, null)
        return effective * (countedGear(player).first + stats.accuracy + ball.accuracy + 64)
    }

    public fun defenceRoll(npc: Npc): Int = (npc.defenceLvl + 9) * ((creatureOf(npc)?.heavyDefence ?: 0) + 64)

    private fun rollDamage(player: Player, gunner: Gunner, ball: Cannonball, npc: Npc): Int {
        val chance = hitChance(attackRoll(player, gunner.stats, ball), defenceRoll(npc))
        if (random.randomDouble() >= chance) return 0
        // Wiki: the veiled kraken's flat armour comes off every hit.
        val armour = creatureOf(npc)?.armour ?: 0
        val maxHit = maxHit(player, gunner.stats, ball) + KegBonuses.cannonMaxHit(gunner.boat)
        return max(0, random.of(0, maxHit) - armour)
    }

    /* Creatures against boats */

    /** A creature takes [boat] as its target, or keeps the one it has. */
    public fun engage(npc: Npc, boat: Boat) {
        if (creatureOf(npc) == null || npc.hitpoints <= 0) return
        if (fights[npc]?.boat === boat) return
        fights[npc] = Fight(boat, clock.cycle + 1)
    }

    private fun release(npc: Npc) {
        if (fights.remove(npc) != null) npc.abortRoute()
    }

    /** One step over the water toward (or [away] from) a tile: diagonal first, then straight. */
    internal fun step(npc: Npc, target: CoordGrid, away: Boolean = false): Boolean {
        val at = npc.coords
        val size = max(1, npc.size)
        fun towards(t: Int, low: Int): Int = if (t < low) -1 else if (t > low + size - 1) 1 else 0
        var sx = towards(target.x, at.x) * (if (away) -1 else 1)
        var sz = towards(target.z, at.z) * (if (away) -1 else 1)
        if (away && sx == 0) sx = (at.x - target.x).sign.takeIf { it != 0 } ?: 1
        if (away && sz == 0) sz = (at.z - target.z).sign.takeIf { it != 0 } ?: 1
        val candidates = listOf(sx to sz, sx to 0, 0 to sz).filter { it.first != 0 || it.second != 0 }
        for ((dx, dz) in candidates) {
            if (!sailable(at.x + dx, at.z + dz, size, at.level)) continue
            npc.walk(at.translate(dx, dz))
            return true
        }
        return false
    }

    /** The hit a creature lands on a boat: 0 on a miss, else its roll less the keel's armour. */
    public fun rollHit(npc: Npc, boat: Boat): Int {
        val creature = creatureOf(npc) ?: return 0
        val look = BoatParts.look(boat.owner, boat.slot, boat.type)
        val hull = BoatDefence.of(boat.type, look.hullTier)
        val level = if (creature.style == SeaAttackStyle.Magic) npc.magicLvl else npc.attackLvl
        val attack = (level + 9) * 64
        val defence = (hull.level + 9) * (hull.against(creature.style) + 64)
        if (random.randomDouble() >= hitChance(attack, defence)) return 0
        val armour = look.stats.armour
        return max(0, random.of(0, creature.maxHit) - armour / 100)
    }

    private fun attack(npc: Npc, fight: Fight) {
        val creature = creatureOf(npc) ?: return
        val boat = fight.boat
        npc.faceSquare(centreOf(boat))
        npc.anim(creature.attackSeq)
        creature.attackSound?.let { world.soundArea(npc, it, radius = ATTACK_SOUND_RADIUS) }
        val hitDelay = if (creature in KRAKEN_CASTERS) castKrakenMagic(npc, boat) else 1
        schedule(hitDelay) {
            if (fights[npc] !== fight || npc.hitpoints <= 0) return@schedule
            if (boats.boatOf(boat.owner) !== boat || boat.dockedAt != null) return@schedule
            hitpoints.damage(boat, rollHit(npc, boat))
        }
    }

    /** The kraken's cast and its two magic projectiles at the boat (rsprox); the ticks to impact. */
    private fun castKrakenMagic(npc: Npc, boat: Boat): Int {
        val target = centreOf(boat)
        val distance = max(1, distanceToBoat(npc, boat))
        val endTime = KRAKEN_PROJ_START + max(KRAKEN_PROJ_MIN_FLIGHT, KRAKEN_PROJ_FLIGHT_PER_TILE * distance)
        npc.spotanim(SPOT_KRAKEN_CAST)
        npc.spotanim(SPOT_KRAKEN_CAST_SECOND, slot = 1)
        for (spotanim in KRAKEN_PROJECTILES) {
            world.projAnim(
                ProjAnim(
                    spotanim = spotanim.asRSCM(RSCMType.SPOTANIM),
                    startHeight = KRAKEN_PROJ_START_HEIGHT,
                    endHeight = KRAKEN_PROJ_END_HEIGHT,
                    startTime = KRAKEN_PROJ_START,
                    endTime = endTime,
                    angle = KRAKEN_PROJ_ANGLE,
                    progress = KRAKEN_PROJ_PROGRESS,
                    sourceIndex = npc.slotId + 1,
                    targetIndex = 0,
                    startCoord = npc.coords,
                    endCoord = target,
                )
            )
        }
        return max(1, endTime / CLIENT_CYCLES_PER_TICK)
    }

    private fun tickFights() {
        for ((npc, fight) in fights.entries.toList()) {
            val boat = fight.boat
            val ownerAboard = boats.boatAboard(boat.owner) === boat
            if (!npc.isValidTarget() || boats.boatOf(boat.owner) !== boat || !ownerAboard || boat.dockedAt != null) {
                release(npc)
                continue
            }
            val distance = distanceToBoat(npc, boat)
            if (distance > GIVE_UP_DISTANCE) {
                release(npc)
                continue
            }
            val creature = creatureOf(npc) ?: continue
            val centre = centreOf(boat)
            if (distance == 0) {
                step(npc, centre, away = true)
                continue
            }
            if (distance > creature.reach) {
                step(npc, centre)
                continue
            }
            if (clock.cycle < fight.nextAttack) continue
            fight.nextAttack = clock.cycle + max(1, creature.attackSpeed)
            attack(npc, fight)
        }
    }

    /** Aggressive creatures near a player's boat take it on; a creature hurt by one fights back. */
    private fun tickAggression() {
        val atSea = boats.all.filter { it.dockedAt == null && !it.inShipyard && boats.boatAboard(it.owner) === it }
        if (atSea.isEmpty()) return
        for ((npc, spawn) in spawned) {
            if (fights.containsKey(npc) || !npc.isValidTarget()) continue
            val hurt = npc.hitpoints < npc.baseHitpointsLvl
            if (!spawn.creature.aggressive && !hurt) continue
            for (boat in atSea) {
                if (npc.coords.level != boat.entity.level) continue
                val centre = centreOf(boat)
                if (abs(centre.x - npc.coords.x) > SCAN_RANGE || abs(centre.z - npc.coords.z) > SCAN_RANGE) continue
                val range = if (hurt) GIVE_UP_DISTANCE else AGGRESSION_RANGE
                if (distanceToBoat(npc, boat) <= range) {
                    engage(npc, boat)
                    break
                }
            }
        }
    }

    /** Idle creatures drift a tile at a time over open water near their spawn. */
    private fun tickWander() {
        for ((npc, spawn) in spawned) {
            if (fights.containsKey(npc) || !npc.isValidTarget() || spawn.wander <= 0) continue
            if (npc.mode != NpcMode.None) setUp(npc)
            if (random.of(0, WANDER_CHANCE - 1) != 0) continue
            val dx = random.of(-1, 1)
            val dz = random.of(-1, 1)
            if (dx == 0 && dz == 0) continue
            val to = npc.coords.translate(dx, dz)
            if (abs(to.x - spawn.home.x) > spawn.wander || abs(to.z - spawn.home.z) > spawn.wander) continue
            if (!sailable(to.x, to.z, max(1, npc.size), to.level)) continue
            npc.walk(to)
        }
    }

    private fun tickGunners() {
        for ((player, gunner) in gunners.entries.toList()) {
            val stayed = boats.boatAboard(player) === gunner.boat && player.coords == gunner.stance
            val cannonThere = gunner.boat.entity.deckLocs.any { it.x == gunner.loc.x && it.z == gunner.loc.z && it.id == gunner.loc.id }
            if (!stayed || !cannonThere || gunner.boat.dockedAt != null) {
                disengage(player)
                continue
            }
            val target = gunner.target ?: continue
            if (!target.isValidTarget() || !inReach(gunner, target)) {
                if (target.isValidTarget()) player.mes(CANT_REACH)
                gunner.target = null
                setHasTarget(player, gunner, false)
                continue
            }
            if (clock.cycle < gunner.nextAttack) continue
            gunner.nextAttack = clock.cycle + gunner.stats.attackRate
            fire(player, gunner, target)
        }
    }

    /** The per-tick work: delayed hits and animations, gunners, fights, aggression and wander. */
    public fun tick() {
        if (later.isNotEmpty()) {
            val due = later.filter { it.at <= clock.cycle }
            later.removeAll(due.toSet())
            due.forEach { it.action() }
        }
        tickGunners()
        tickFights()
        tickAggression()
        tickWander()
        corpses.keys.removeAll { !it.isSlotAssigned }
    }

    /* Death and harvest */

    /** A creature has died: its fight ends, and whoever damaged it most may harvest its corpse. */
    public fun died(npc: Npc, killer: Player?): Npc? {
        release(npc)
        for ((player, gunner) in gunners) {
            if (gunner.target === npc) {
                gunner.target = null
                setHasTarget(player, gunner, false)
            }
        }
        val creature = creatureOf(npc) ?: return null
        val corpse = Npc(npcType(creature.deadName), npc.coords)
        corpse.ignoreCombatInteractions = true
        corpse.mode = NpcMode.None
        npcRepo.add(corpse, CORPSE_TICKS)
        if (killer != null) corpses[corpse] = Corpse(killer, creature, npc, damageShare(npc, killer))
        return corpse
    }

    private fun damageShare(npc: Npc, killer: Player): Double {
        val total = npc.damageContributions.totalDamage()
        return if (total <= 0) 1.0 else npc.damageContributions.damageBy(killer).toDouble() / total
    }

    public fun corpseOf(npc: Npc): Corpse? = corpses[npc]

    public fun removeCorpse(corpse: Npc) {
        corpses.remove(corpse)
        if (corpse.isSlotAssigned) npcRepo.del(corpse, Int.MAX_VALUE)
    }

    /** The corpse can't be harvested again; it stays on the water until the net takes it. */
    public fun claimCorpse(corpse: Npc) {
        corpses.remove(corpse)
    }

    /**
     * Throws a net from [player] to a corpse: the cast, its projectile, the drag spotanims and
     * their sounds. The net takes the corpse away once it has dragged it in.
     */
    internal fun castNet(player: Player, boat: Boat, from: CoordGrid, corpse: Npc) {
        player.anim(SEQ_NET)
        player.spotanim(SPOT_NET_CAST, slot = 1)
        player.soundSynth(SOUND_NET_THROW)
        player.soundSynth(SOUND_NET_SPLASH, delay = NET_IMPACT_DELAY)
        schedule(NET_DRAG_START) { if (corpse.isSlotAssigned) player.soundSynth(SOUND_NET_MOVE) }
        world.projAnim(
            ProjAnim(
                spotanim = SPOT_NET_PROJ.asRSCM(RSCMType.SPOTANIM),
                startHeight = NET_START_HEIGHT,
                endHeight = 0,
                startTime = NET_DELAY,
                endTime = NET_DELAY + NET_CYCLES,
                angle = NET_ANGLE,
                progress = NET_PROGRESS,
                sourceIndex = 0,
                targetIndex = corpse.slotId + 1,
                startCoord = from,
                endCoord = corpse.coords,
            )
        )
        player.spotanim(SPOT_NET_IMPACT, delay = NET_IMPACT_DELAY, slot = 5)
        for (tick in 0 until NET_DRAG_TICKS) {
            schedule(NET_DRAG_START + tick) { if (corpse.isSlotAssigned) corpse.spotanim(SPOT_NET_DRAG) }
        }
        // The net pulls the corpse in a tile a tick, over the water, until it lies beside the hull.
        for (tick in 1..NET_PULL_TICKS) {
            schedule(tick) {
                if (corpse.isSlotAssigned && distanceToBoat(corpse, boat) > PICK_UP_DISTANCE) {
                    step(corpse, boat.entity.deckToRoot(player.coords))
                }
            }
        }
        schedule(NET_DRAG_START + NET_DRAG_TICKS) {
            if (corpse.isSlotAssigned) {
                world.spotanimMap(SpotanimType(SPOT_NET_DESPAWN.asRSCM(RSCMType.SPOTANIM)), corpse.coords)
                removeCorpse(corpse)
            }
        }
    }

    private fun npcName(npc: Npc): String = npc.type.internalName.let { if (it.startsWith("npc.")) it else "npc.$it" }

    private fun npcType(name: String) = checkNotNull(ServerCacheManager.getNpc(name.asRSCM(RSCMType.NPC)))

    public companion object {
        internal const val SAILING = "stat.sailing"
        internal const val RANGED = "stat.ranged"
        private const val FINE_PER_TILE = 128
        public const val AGGRESSION_RANGE: Int = 8
        public const val GIVE_UP_DISTANCE: Int = 20
        private const val SCAN_RANGE = 40
        private const val WANDER_CHANCE = 8
        public const val CORPSE_TICKS: Int = 200
        public const val RESPAWN_TICKS: Int = 49
        public const val PICK_UP_DISTANCE: Int = 1
        public const val NET_RANGE: Int = 10
        private const val RANGED_XP_PER_DAMAGE = 4.0
        public const val CANT_REACH: String = "I can't reach that!"

        private const val PREFERRED = "varbit.sailing_combat_preferred_ammunition"
        private const val LAST_FIRED = "varbit.sailing_combat_last_fired_ammunition_player"
        private const val HOTSPOT_NUMBER = "varbit.sailing_facility_hotspot_number"
        private const val LOCKED_IN = "varbit.sailing_boat_facility_lockedin"
        private const val LOCKED_IN_CANNON = 4
        private const val AMMO_NEEDS_UPDATE = "varbit.sailing_sidepanel_ammo_needs_update"
        private const val AMMO_LOADED = 4
        private const val WEAPON_CATEGORY = "varbit.combat_weapon_category"
        private const val CANNON_CATEGORY = 33
        private const val COM_MODE = "varp.com_mode"
        private const val CANNON_COM_MODE = 5
        private const val FACILITY_IN_USE = "varp.sailing_combat_facility_in_use"
        private const val FACILITY_DATA = "varp.sailing_combat_facility_data"

        private fun atFacility(hotspot: Int) = VARBIT_SIDEPANEL_PLAYER_AT_FACILITY.getValue("$hotspot")

        private const val SEQ_ENGAGE = "seq.human_sailing_cannon01_small01_engage01"
        private const val SEQ_ATTACK = "seq.human_sailing_cannon01_small01_attack01"
        private const val SEQ_IDLE = "seq.human_sailing_cannon01_small01_idle01"
        private const val LOC_SEQ_DISENGAGED = "seq.sailing_cannon01_small01_idle01"
        private const val LOC_SEQ_ENGAGE = "seq.sailing_cannon01_small01_idle02"
        private const val LOC_SEQ_ATTACK = "seq.sailing_cannon01_small01_attack01"
        private const val LOC_SEQ_ENGAGED = "seq.sailing_cannon01_small01_idle03"
        private const val SPOT_IMPACT = "spotanim.vfx_sailing_cannon01_small01_impact01"
        private const val SOUND_IMPACT = "synth.osprey_defend_01"

        private const val PROJ_BASE_CYCLES = 46
        private const val PROJ_CYCLES_PER_TILE = 5
        private const val PROJ_START_HEIGHT = 30
        private const val PROJ_ANGLE = 15
        private const val PROJ_HEIGHT_SCALE = 4
        private const val DEFAULT_IMPACT_HEIGHT = 20

        public const val SEQ_PICK_UP = "seq.human_pickupfloor"
        private const val SEQ_NET = "seq.sailing_human_loot_net_cast_01"
        private const val SPOT_NET_CAST = "spotanim.sailing_human_loot_net_cast_spotanim_01"
        private const val SPOT_NET_PROJ = "spotanim.sailing_human_loot_net_cast_projanim_01"
        private const val SPOT_NET_IMPACT = "spotanim.sailing_human_loot_net_cast_impactanim_01"
        private const val SPOT_NET_DRAG = "spotanim.sailing_npc_loot_net_spotanim_01"
        private const val SPOT_NET_DESPAWN = "spotanim.sailing_npc_loot_net_spotanim_despawn_01"
        private const val NET_DELAY = 30
        private const val NET_CYCLES = 90
        private const val NET_ANGLE = 255
        private const val NET_PROGRESS = 112
        private const val NET_START_HEIGHT = 32
        private const val NET_IMPACT_DELAY = 60
        private const val NET_DRAG_START = 3
        private const val NET_DRAG_TICKS = 4
        private const val NET_PULL_TICKS = 6
        private const val SOUND_NET_THROW = "synth.sailing_loot_net_throw_01"
        private const val SOUND_NET_SPLASH = "synth.sailing_loot_net_splash_01"
        private const val SOUND_NET_MOVE = "synth.sailing_loot_net_move_01"

        private const val ATTACK_SOUND_RADIUS = 8
        private const val CLIENT_CYCLES_PER_TICK = 30
        private val KRAKEN_CASTERS =
            setOf(SeaCreature.PygmyKraken, SeaCreature.SpinedKraken, SeaCreature.ArmouredKraken, SeaCreature.VampyreKraken)
        private const val SPOT_KRAKEN_CAST = "spotanim.spotanim_kraken_magic02"
        private const val SPOT_KRAKEN_CAST_SECOND = "spotanim.spotanim_kraken_magic01"
        private val KRAKEN_PROJECTILES = listOf("spotanim.projanim_kraken_magic02", "spotanim.projanim_kraken_magic01")
        private const val KRAKEN_PROJ_START = 41
        private const val KRAKEN_PROJ_MIN_FLIGHT = 19
        private const val KRAKEN_PROJ_FLIGHT_PER_TILE = 10
        private const val KRAKEN_PROJ_START_HEIGHT = 59
        private const val KRAKEN_PROJ_END_HEIGHT = 146
        private const val KRAKEN_PROJ_ANGLE = 15
        private const val KRAKEN_PROJ_PROGRESS = 11

        /** The chance an attack roll beats a defence roll. */
        public fun hitChance(attack: Int, defence: Int): Double =
            if (attack > defence) 1.0 - (defence + 2.0) / (2.0 * (attack + 1))
            else attack / (2.0 * (defence + 1))

        private fun red(text: String): String = "<col=ef1020>$text</col>"

        private fun floorDiv(a: Int, b: Int): Int = Math.floorDiv(a, b)
    }
}

private val CANNON_FLASHES: List<String> =
    listOf(
        "spotanim.vfx_sailing_cannon01_small01_attack01",
        "spotanim.vfx_sailing_cannon01_small01_attack02",
        "spotanim.vfx_sailing_cannon01_small01_attack03",
        "spotanim.vfx_sailing_cannon01_small01_attack04",
    )

private val VARBIT_SIDEPANEL_AMMO_FLAGS: Map<String, String> =
    mapOf(
        "0" to "varbit.sailing_sidepanel_ammo_flags_0",
        "1" to "varbit.sailing_sidepanel_ammo_flags_1",
        "2" to "varbit.sailing_sidepanel_ammo_flags_2",
        "3" to "varbit.sailing_sidepanel_ammo_flags_3",
        "4" to "varbit.sailing_sidepanel_ammo_flags_4",
        "5" to "varbit.sailing_sidepanel_ammo_flags_5",
        "6" to "varbit.sailing_sidepanel_ammo_flags_6",
        "7" to "varbit.sailing_sidepanel_ammo_flags_7",
        "8" to "varbit.sailing_sidepanel_ammo_flags_8",
        "9" to "varbit.sailing_sidepanel_ammo_flags_9",
        "10" to "varbit.sailing_sidepanel_ammo_flags_10",
        "11" to "varbit.sailing_sidepanel_ammo_flags_11",
        "12" to "varbit.sailing_sidepanel_ammo_flags_12",
    )

private val VARP_SIDEPANEL_AMMUNITION_COUNT: Map<String, String> =
    mapOf(
        "0" to "varp.sailing_sidepanel_ammunition_count_0",
        "1" to "varp.sailing_sidepanel_ammunition_count_1",
        "2" to "varp.sailing_sidepanel_ammunition_count_2",
        "3" to "varp.sailing_sidepanel_ammunition_count_3",
        "4" to "varp.sailing_sidepanel_ammunition_count_4",
        "5" to "varp.sailing_sidepanel_ammunition_count_5",
        "6" to "varp.sailing_sidepanel_ammunition_count_6",
        "7" to "varp.sailing_sidepanel_ammunition_count_7",
        "8" to "varp.sailing_sidepanel_ammunition_count_8",
        "9" to "varp.sailing_sidepanel_ammunition_count_9",
        "10" to "varp.sailing_sidepanel_ammunition_count_10",
        "11" to "varp.sailing_sidepanel_ammunition_count_11",
        "12" to "varp.sailing_sidepanel_ammunition_count_12",
    )

private val VARBIT_SIDEPANEL_AMMUNITION_TYPE: Map<String, String> =
    mapOf(
        "0" to "varbit.sailing_sidepanel_ammunition_type_0",
        "1" to "varbit.sailing_sidepanel_ammunition_type_1",
        "2" to "varbit.sailing_sidepanel_ammunition_type_2",
        "3" to "varbit.sailing_sidepanel_ammunition_type_3",
        "4" to "varbit.sailing_sidepanel_ammunition_type_4",
        "5" to "varbit.sailing_sidepanel_ammunition_type_5",
        "6" to "varbit.sailing_sidepanel_ammunition_type_6",
        "7" to "varbit.sailing_sidepanel_ammunition_type_7",
        "8" to "varbit.sailing_sidepanel_ammunition_type_8",
        "9" to "varbit.sailing_sidepanel_ammunition_type_9",
        "10" to "varbit.sailing_sidepanel_ammunition_type_10",
        "11" to "varbit.sailing_sidepanel_ammunition_type_11",
        "12" to "varbit.sailing_sidepanel_ammunition_type_12",
    )

private val VARBIT_SIDEPANEL_WEAPON_HAS_TARGET: Map<String, String> =
    mapOf(
        "0" to "varbit.sailing_sidepanel_weapon_0_has_target",
        "1" to "varbit.sailing_sidepanel_weapon_1_has_target",
        "2" to "varbit.sailing_sidepanel_weapon_2_has_target",
        "3" to "varbit.sailing_sidepanel_weapon_3_has_target",
        "4" to "varbit.sailing_sidepanel_weapon_4_has_target",
        "5" to "varbit.sailing_sidepanel_weapon_5_has_target",
        "6" to "varbit.sailing_sidepanel_weapon_6_has_target",
        "7" to "varbit.sailing_sidepanel_weapon_7_has_target",
        "8" to "varbit.sailing_sidepanel_weapon_8_has_target",
        "9" to "varbit.sailing_sidepanel_weapon_9_has_target",
        "10" to "varbit.sailing_sidepanel_weapon_10_has_target",
        "11" to "varbit.sailing_sidepanel_weapon_11_has_target",
        "12" to "varbit.sailing_sidepanel_weapon_12_has_target",
    )

private val VARBIT_SIDEPANEL_PLAYER_AT_FACILITY: Map<String, String> =
    mapOf(
        "0" to "varbit.sailing_sidepanel_player_at_facility_0",
        "1" to "varbit.sailing_sidepanel_player_at_facility_1",
        "2" to "varbit.sailing_sidepanel_player_at_facility_2",
        "3" to "varbit.sailing_sidepanel_player_at_facility_3",
        "4" to "varbit.sailing_sidepanel_player_at_facility_4",
        "5" to "varbit.sailing_sidepanel_player_at_facility_5",
        "6" to "varbit.sailing_sidepanel_player_at_facility_6",
        "7" to "varbit.sailing_sidepanel_player_at_facility_7",
        "8" to "varbit.sailing_sidepanel_player_at_facility_8",
        "9" to "varbit.sailing_sidepanel_player_at_facility_9",
        "10" to "varbit.sailing_sidepanel_player_at_facility_10",
        "11" to "varbit.sailing_sidepanel_player_at_facility_11",
        "12" to "varbit.sailing_sidepanel_player_at_facility_12",
    )

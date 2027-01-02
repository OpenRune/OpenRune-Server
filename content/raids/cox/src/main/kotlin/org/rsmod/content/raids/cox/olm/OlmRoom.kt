package org.rsmod.content.raids.cox.olm

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.NpcServerType
import dev.openrune.types.aconverted.SpotanimType
import kotlin.math.ceil
import org.rsmod.api.combat.commons.CombatEffects
import org.rsmod.api.player.disablePrayers
import org.rsmod.api.player.lockOverheads
import org.rsmod.api.player.midiJingle
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.player.stat.hitpoints
import org.rsmod.api.player.stat.prayerLvl
import org.rsmod.api.player.stat.stat
import org.rsmod.api.player.stat.statSub
import org.rsmod.content.raids.cox.raid.CoxMonsterKind
import org.rsmod.content.raids.cox.raid.CoxProjectile
import org.rsmod.content.raids.cox.raid.CoxRaid
import org.rsmod.content.raids.cox.raid.CoxRaids
import org.rsmod.content.raids.cox.raid.CoxRoom
import org.rsmod.content.raids.cox.raid.CoxStat
import org.rsmod.content.raids.cox.raid.coxMaxHit
import org.rsmod.content.raids.cox.raid.distance
import org.rsmod.content.raids.cox.raid.floorFree
import org.rsmod.content.raids.cox.raid.heal
import org.rsmod.content.raids.cox.raid.isProtected
import org.rsmod.content.raids.cox.raid.rollAccuracy
import org.rsmod.content.raids.cox.raid.scripted
import org.rsmod.content.raids.cox.raid.strike
import org.rsmod.content.raids.cox.raid.typeless
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.game.hit.Hit
import org.rsmod.game.hit.HitBuilder
import org.rsmod.game.hit.HitType
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid

/**
 * The Great Olm, from tsps `Olm.ChambersOfXeric.js`.
 *
 * Wiki (Great Olm): it rises on one side of the chamber with a power (acid, flame or crystal, each
 * before any repeats) and a phase more for every 8 in the party, 3 at least. Its head can't be
 * hurt for good until the final stand: it heals and holds at 1 hitpoint. Kill both claws and it
 * sinks, crystals fall and it rises across the chamber; in the last phase a claw that falls comes
 * back unless the other falls first, and with both down the head gives its final stand. It turns to
 * the third of the chamber with the most raiders and attacks every 4 ticks: magic or ranged at
 * everyone there (1 in 5 to switch), a sphere now and then, its power's attacks, and the left
 * claw's specials (crystal burst, lightning, swapping places; in the last phase, the infinity sign).
 * The head takes a third from magic, the left claw from magic and ranged, the right from ranged;
 * a hit of a twentieth of the left claw's health makes it clench. rsprox captures give the tiles,
 * animations, projectiles, sounds and timings.
 */
class OlmRoom(raid: CoxRaid, raids: CoxRaids) : CoxRoom(raid, null, raids) {
    private enum class Side { West, East }

    private enum class Zone { South, Middle, North, All }

    private enum class Part { Head, Left, Right }

    private class Pool(val loc: LocInfo, var ticks: Int)

    private class Cluster(var loc: LocInfo, var ticks: Int)

    private class Bolt(var tile: CoordGrid, val north: Boolean)

    private class Fall(val npc: Npc, val left: Boolean) {
        var rising = false
    }

    private class Volleys {
        var stopped = false
    }

    private class Pair2(val primary: Player, val secondary: Player?, val tile: CoordGrid?, val colour: String)

    private var side = if (raids.deps.random.of(0, 1) == 0) Side.West else Side.East
    private var phase = 1
    private var totalPhases = 3
    private var power = -1
    private var powers = mutableListOf<Int>()
    private var started = false
    private var roseBefore = false
    private var rising = false
    private var transitioning = false
    private var finalStandStarted = false
    private var dead = false
    private var rightGone = false
    private var direction = Zone.Middle
    private var counter = 0
    private var skippedBasic = false
    private var ranging = false
    private var lastAttack = ""
    private var usedCycleScript = false
    private var cycleScriptAt = 0
    private var attackWait = 0
    private var siphonWait = 0
    private val usedThisPhase = HashSet<String>()
    private val busy = HashSet<String>()

    private var head: Npc? = null
    private var leftClaw: Npc? = null
    private var rightClaw: Npc? = null
    private val partLocs = HashMap<Part, LocInfo>()
    private val down = HashSet<Npc>()
    private var fallen: Fall? = null
    private var leftClench = 0
    private var leftClenched = false
    private var unclenching = false
    private var leftHitAt = Int.MIN_VALUE
    private var rightHitAt = Int.MIN_VALUE

    private val pools = HashMap<CoordGrid, Pool>()
    private val acidUntil = HashMap<Player, Int>()
    private val clusters = HashMap<CoordGrid, Cluster>()
    private val bombTiles = HashSet<CoordGrid>()
    private val fires = HashMap<Npc, LocInfo>()
    private var finalCrystals: Volleys? = null

    private val low = t(LEFT_CORNER_X, LEFT_CORNER_Z)
    private val high = t(RIGHT_CORNER_X, RIGHT_CORNER_Z)

    private fun t(x: Int, z: Int): CoordGrid = raids.world(raid, raid.map.olmTile(x, z, 0))

    private fun x(cacheX: Int): Int = cacheX + low.x - LEFT_CORNER_X

    private fun z(cacheZ: Int): Int = cacheZ + low.z - LEFT_CORNER_Z

    private fun at(x: Int, z: Int): CoordGrid = CoordGrid(x, z, low.level)

    override fun load() {
        totalPhases = 3 + raid.scale / 8
    }

    override fun combatPoints(): Int = Int.MAX_VALUE

    override fun givesPoints(npc: Npc): Boolean = npc !== head || finalStand()

    private val isLastPhase: Boolean
        get() = phase >= totalPhases

    private fun finalStand(): Boolean = isLastPhase && leftClaw == null && rightClaw == null

    fun inChamber(tile: CoordGrid): Boolean =
        tile.level == low.level && tile.x in low.x..high.x && tile.z in low.z..high.z

    private fun inZone(tile: CoordGrid, zone: Zone): Boolean {
        if (!inChamber(tile)) return false
        return when (zone) {
            Zone.South -> tile.z <= z(SEPARATING_Z)
            Zone.North -> tile.z >= z(SEPARATING_Z)
            Zone.Middle -> tile.z > z(SOUTH_MIDDLE_Z) && tile.z < z(NORTH_MIDDLE_Z)
            Zone.All -> true
        }
    }

    /** The raiders up and inside the chamber, past the barrier. */
    private fun inside(): List<Player> = raid.players.filter { it.hitpoints > 0 && inChamber(it.coords) }

    private fun everyone(zone: Zone): List<Player> = inside().filter { inZone(it.coords, zone) }

    private fun <T> pick(list: List<T>): T? = if (list.isEmpty()) null else list[deps.random.of(0, list.size - 1)]

    private fun roll(min: Int, max: Int): Int = deps.random.of(min, max)

    private fun randomTile(zone: Zone): CoordGrid? {
        repeat(50) {
            val tile = at(roll(low.x, high.x), roll(low.z, high.z))
            if (deps.collision.floorFree(tile) && inZone(tile, zone)) return tile
        }
        return null
    }

    private fun repeatEvery(interval: Int, action: () -> Boolean) {
        later(interval) { if (action()) repeatEvery(interval, action) }
    }

    private fun graphic(tile: CoordGrid, spotanim: String, height: Int = 0, delay: Int = 0) {
        deps.worldRepo.spotanimMap(SpotanimType(spotanim.asRSCM(RSCMType.SPOTANIM)), tile, height, delay)
    }

    private fun moveTo(player: Player, tile: CoordGrid) {
        PathingEntityCommon.telejump(player, deps.collision, tile)
    }

    // ---------------------------------------------------------------- locs and animations

    private val sideTiles: SideTiles
        get() = SIDES[side.ordinal]

    private fun cacheTile(part: Part): Triple<Int, Int, Int> =
        when (part) {
            Part.Head -> sideTiles.head
            Part.Left -> sideTiles.left
            Part.Right -> sideTiles.right
        }

    private fun placePart(part: Part, type: String): LocInfo {
        val (x, z, angle) = cacheTile(part)
        partLocs.remove(part)?.let { removeLoc(it) }
        val loc = deps.locRepo.add(t(x, z), type, Int.MAX_VALUE, LocAngle[angle], LocShape.CentrepieceStraight)
        partLocs[part] = loc
        return loc
    }

    /** The head's pairs are [normal, last phase]; the left claw's [normal, gripping without the right]. */
    private fun animate(part: Part, anim: List<String>) {
        val loc = partLocs[part] ?: return
        val second = if (part == Part.Left) rightGone else isLastPhase
        deps.worldRepo.locAnim(loc, if (second && anim.size > 1) anim[1] else anim[0])
    }

    private fun animate(part: Part, anim: String) = animate(part, listOf(anim))

    private fun npcAt(part: Part): CoordGrid {
        val (x, z, _) = cacheTile(part)
        val shift =
            when (part) {
                Part.Head -> sideTiles.headShift
                Part.Left -> sideTiles.leftShift
                Part.Right -> sideTiles.rightShift
            }
        return t(x + shift, z)
    }

    private fun soundTile(part: Part, dz: Int): CoordGrid {
        val (x, z, _) = cacheTile(part)
        return t(x + sideTiles.soundShift, z + dz)
    }

    // ---------------------------------------------------------------- the barrier and rising

    /** Wiki: there's no going back through the barrier until the Olm is dead. */
    suspend fun passBarrier(access: ProtectedAccess, barrier: CoordGrid, confirm: Boolean) {
        val player = access.player
        val inside = player.coords.z > barrier.z
        if (inside && !raid.completed) {
            access.mesbox("A strange magic prevents you from passing through.<br><br>There's no way back now.")
            return
        }
        if (confirm && !raid.completed) {
            access.mesbox(
                "You sense that strange magic will prevent you from coming back through. " +
                    "Make sure you are prepared for what is ahead."
            )
            if (!access.choice2("Yes", true, "No", false, title = "Go through?")) return
        }
        if (!raid.completed) player.mes("As you pass through the barrier, a sense of dread washes over you.")
        val at = player.coords
        access.forcedWalk(CoordGrid(at.x, at.z + if (inside) -2 else 2, at.level), BARRIER_CROSS)
        if (!started && !raid.completed) {
            started = true
            later(RISE_AFTER_BARRIER) { rise() }
        }
    }

    private fun rise() {
        rising = true
        rightGone = false
        power = drawPower()
        if (!isLastPhase) {
            for (player in inside()) {
                player.mes("The Great Olm rises with the power of ${POWER_NAMES[power]}</col>.")
            }
        }
        placePart(Part.Head, HEAD_RISING)
        placePart(Part.Left, LEFT_RISING)
        placePart(Part.Right, RIGHT_RISING)
        head = spawnPart(HEAD_NPC, HEAD_DORMANT, npcAt(Part.Head), CoxMonsterKind.OlmHead)
        leftClaw = spawnPart(LEFT_NPC, LEFT_DORMANT, npcAt(Part.Left), CoxMonsterKind.OlmClaw)
        rightClaw = spawnPart(RIGHT_NPC, RIGHT_DORMANT, npcAt(Part.Right), CoxMonsterKind.OlmMageClaw)
        later(RISE_ANIM) {
            soundAt(soundTile(Part.Head, 2), ROAR, radius = 15, delay = 15)
            animate(Part.Head, HEAD_RISE)
            animate(Part.Left, LEFT_CLAW_RISE)
            animate(Part.Right, RIGHT_CLAW_RISE)
        }
        later(RISEN) { risenUp() }
    }

    /** Wiki (Strategies): every power goes before any comes again. */
    private fun drawPower(): Int {
        if (powers.isEmpty()) powers = mutableListOf(ACID, FLAME, CRYSTAL)
        val fresh = powers.filter { it != power }
        val drawn = pick(fresh.ifEmpty { powers })!!
        powers.remove(drawn)
        return drawn
    }

    private fun risenUp() {
        placePart(Part.Head, HEAD_RISEN)
        placePart(Part.Left, LEFT_RISEN)
        placePart(Part.Right, RIGHT_RISEN)
        for (part in listOfNotNull(head, leftClaw, rightClaw)) part.resetTransmog()
        rising = false
        usedThisPhase.clear()
        counter = 0
        attackWait = if (roseBefore) NEXT_ATTACK else FIRST_ATTACK
        roseBefore = true
        direction = Zone.Middle
        animate(Part.Head, HEAD_MIDDLE)
        animate(Part.Left, LEFT_CLAW_DEFAULT)
        animate(Part.Right, RIGHT_CLAW_DEFAULT)
    }

    /**
     * rsprox captures: the parts come dormant with the rising locs and turn risen 6 ticks later.
     * Each is spawned risen, so its stats and hit events are the risen form's, and shown dormant.
     */
    private fun spawnPart(type: String, dormant: String, at: CoordGrid, kind: CoxMonsterKind): Npc? {
        val npc = spawnNpc(type, at, kind, magicDefensive = kind != CoxMonsterKind.OlmHead) ?: return null
        npc.scripted()
        npc.transmog(npcType(dormant), Int.MAX_VALUE)
        return npc
    }

    // ---------------------------------------------------------------- every tick

    override fun tick() {
        tickPools()
        tickClusters()
        for (part in listOfNotNull(head, leftClaw, rightClaw)) part.scripted()
        for (fire in fires.keys) fire.scripted()
        val head = head
        if (rising || dead || head == null || !alive(head)) return
        if (!finalStand() && head.hitpoints < head.baseHitpointsLvl && raid.ticks % HEAD_HEAL == 0) {
            head.hitpoints = head.baseHitpointsLvl
        }
        tickClaws()
        if (transitioning) return
        if (--attackWait > 0) return
        attackWait = NEXT_ATTACK
        if (inside().isEmpty()) return
        attack()
    }

    private fun tickClaws() {
        val left = leftClaw ?: return
        if (!alive(left)) return
        if (leftClench > 0 && --leftClench == 0) {
            leftClenched = false
            unclenching = false
            animate(Part.Left, if (isLastPhase) LEFT_CLAW_DEFAULT else listOf(LEFT_CLAW_UNCLENCH))
            if (!isLastPhase) later(UNCLENCHED) { animate(Part.Left, LEFT_CLAW_DEFAULT) }
        }
    }

    override fun attack(npc: Npc, target: Player): Boolean = npc in npcs || npc in fires

    override fun attackRefusal(player: Player, npc: Npc, melee: Boolean): String? {
        if (!inChamber(player.coords)) return UNREACHABLE
        if (melee && (npc === head || npc === rightClaw)) return UNREACHABLE
        return null
    }

    // ---------------------------------------------------------------- the head's attack rotation

    private fun zoneWithMostPlayers(): Zone {
        var south = 0
        var middle = 0
        var north = 0
        val separating = z(SEPARATING_Z)
        for (player in inside()) {
            if (inZone(player.coords, Zone.Middle)) middle++
            if (player.coords.z > separating) north++
            if (player.coords.z < separating) south++
        }
        val count = mapOf(Zone.South to south, Zone.Middle to middle, Zone.North to north)
        val most =
            when {
                middle >= south && middle >= north -> Zone.Middle
                north >= south -> Zone.North
                else -> Zone.South
            }
        val west = side == Side.West
        val claws =
            listOf(
                rightHitAt to if (west) Zone.South else Zone.North,
                leftHitAt to if (west) Zone.North else Zone.South,
            )
        for ((hitAt, zone) in claws) {
            if (raid.ticks - hitAt <= CLAW_DRAW && count.getValue(zone) >= count.getValue(most)) return zone
        }
        return most
    }

    private fun attack() {
        val sequence = if (isLastPhase) LAST_SEQUENCE else SEQUENCE
        val step = sequence[counter]
        counter = (counter + 1) % sequence.size
        val zoneEmpty = everyone(direction).isEmpty()
        if (zoneEmpty || (step != AUTO && !skippedBasic)) {
            if (step == AUTO) skippedBasic = true
            val wanted = zoneWithMostPlayers()
            if (wanted != direction) {
                if (step in SPECIALS && !zoneEmpty) {
                    val caughtUp = skippedBasic
                    skippedBasic = false
                    special(step, caughtUp)
                }
                turnHead(wanted)
                return
            }
            if (step == SKIP) return
        }
        val caughtUp = skippedBasic
        skippedBasic = false
        if (step == AUTO) autoAttack() else special(step, caughtUp)
    }

    private fun turnHead(zone: Zone) {
        val west = side == Side.West
        val from = direction
        val anim =
            when (zone) {
                Zone.South ->
                    if (from == Zone.North) (if (west) LEFT_TO_RIGHT else RIGHT_TO_LEFT)
                    else (if (west) MIDDLE_TO_RIGHT else MIDDLE_TO_LEFT)
                Zone.Middle ->
                    if (from == Zone.South) (if (west) RIGHT_TO_MIDDLE else LEFT_TO_MIDDLE)
                    else (if (west) LEFT_TO_MIDDLE else RIGHT_TO_MIDDLE)
                else ->
                    if (from == Zone.South) (if (west) RIGHT_TO_LEFT else LEFT_TO_RIGHT)
                    else (if (west) MIDDLE_TO_LEFT else MIDDLE_TO_RIGHT)
            }
        animate(Part.Head, anim)
        direction = zone
        later(HEAD_REST) { animate(Part.Head, restingAnim()) }
    }

    private fun restingAnim(): List<String> {
        val west = side == Side.West
        return when (direction) {
            Zone.South -> if (west) HEAD_RIGHT else HEAD_LEFT
            Zone.North -> if (west) HEAD_LEFT else HEAD_RIGHT
            else -> HEAD_MIDDLE
        }
    }

    private fun headAttackAnim() {
        val west = side == Side.West
        val anim =
            when (direction) {
                Zone.South -> if (west) ATTACK_RIGHT else ATTACK_LEFT
                Zone.North -> if (west) ATTACK_LEFT else ATTACK_RIGHT
                else -> ATTACK_MIDDLE
            }
        animate(Part.Head, anim)
        later(HEAD_REST) { animate(Part.Head, restingAnim()) }
    }

    /** Where its attacks leave its mouth. */
    private fun face(): CoordGrid {
        val (x, z) = if (side == Side.West) LEFT_HEAD_FACE else RIGHT_HEAD_FACE
        val shift =
            when (direction) {
                Zone.South -> -2
                Zone.North -> 2
                else -> 0
            }
        return at(x(x), z(z) + shift)
    }

    /** The height its shots leave from: the head's own right is south on the west side. */
    private fun headHeight(): Int {
        if (direction == Zone.Middle || direction == Zone.All) return HEIGHT_AHEAD
        return if ((direction == Zone.South) == (side == Side.West)) HEIGHT_RIGHT else HEIGHT_LEFT
    }

    /**
     * rsprox captures: a shot from the head leaves 32 client cycles in, angle 5, progress 0, and
     * lands at [end], by default 46 + 5 a tile at a player and 46 + 10 on a tile. Returns the ticks
     * until it lands.
     */
    private fun headShot(
        tile: CoordGrid,
        spotanim: String,
        target: Player? = null,
        end: Int? = null,
        angle: Int = 5,
    ): Int {
        val from = face()
        val finish = end ?: (SHOT_BASE + (if (target != null) 5 else 10) * distance(from, tile))
        val shot =
            CoxProjectile(
                delay = SHOT_DELAY,
                perTile = 0,
                startHeight = headHeight(),
                endHeight = if (target != null) 40 else 0,
                angle = angle,
                progress = 0,
                duration = finish - SHOT_DELAY,
            )
        return shot.send(deps.worldRepo, spotanim, from, tile, target)
    }

    private fun headSound(synth: String, delay: Int = 12, range: Int = 15) {
        soundAt(face(), synth, radius = range, delay = delay)
    }

    private fun leftClawUnavailable(): Boolean {
        val left = leftClaw ?: return true
        return !alive(left) || leftClenched || left in down
    }

    private fun autoAttack() {
        if (lastAttack != SPHERE && roll(0, 19) == 0) return run(SPHERE) { sphere() }
        if (--siphonWait <= 0 && finalStand() && roll(0, 15) == 0) return run(SIPHON) { lifeSiphon() }
        val chance = if (isLastPhase) 2 else 3
        if (!usedCycleScript && raid.ticks >= cycleScriptAt && roll(0, chance - 1) == 0) {
            usedCycleScript = true
            cycleScriptAt = raid.ticks + CYCLE_SCRIPT
            return phaseAttack()
        }
        run(STANDARD) { standard() }
    }

    private fun run(name: String, action: () -> Unit) {
        action()
        lastAttack = name
    }

    private fun special(step: String, caughtUp: Boolean) {
        usedCycleScript = false
        if (caughtUp) autoAttack()
        if (leftClawUnavailable()) return
        when (step) {
            BURST -> crystalBurst()
            LIGHTNING -> lightning()
            SWAP -> swap()
            PROTECT -> protectLeftClaw()
        }
    }

    /** Wiki: a phase attack not used yet this phase, if there is one. */
    private fun phaseAttack() {
        val power = if (isLastPhase) roll(0, 2) else power
        val pair = PHASE_ATTACKS[power]
        val fresh = pair.filter { it !in usedThisPhase && it !in busy }
        val name = pick(fresh) ?: pick(pair.filter { it !in busy }) ?: pair[1]
        usedThisPhase += name
        run(name) {
            when (name) {
                ACID_DRIP -> acidDrip()
                ACID_SPRAY -> acidSpray()
                DEEP_BURN -> deepBurn()
                FIRE_WALL -> fireWall()
                FALLING_CRYSTALS -> fallingCrystals()
                else -> crystalBombs()
            }
        }
    }

    // ---------------------------------------------------------------- standard attacks

    private fun maxHit(head: Npc): Int {
        val base =
            when {
                finalStand() -> BASE_MAX + 2
                isLastPhase -> BASE_MAX + 1
                else -> BASE_MAX
            }
        return head.coxMaxHit(base, CoxStat.Magic)
    }

    /** Wiki (Mod Ash): 1 in 5 to switch style; protection prayers take 80% off. */
    private fun standard() {
        val head = head ?: return
        if (roll(0, 4) == 0) ranging = !ranging
        val targets = everyone(direction)
        if (targets.isEmpty()) return
        headAttackAnim()
        val ranged = ranging
        headSound(if (ranged) RANGED_SOUND else MAGIC_SOUND, range = if (ranged) 15 else 13)
        val type = if (ranged) HitType.Ranged else HitType.Magic
        for (player in targets) {
            val delay = headShot(player.coords, if (ranged) RANGED_SHOT else MAGIC_SHOT, player)
            val landed = deps.rollAccuracy(head, player, type)
            player.strike(head, type, maxHit(head).toDouble(), delay, { roll(0, it) }, PRAYER_MULTIPLIER, landed)
        }
    }

    /**
     * Wiki: up to three spheres of shuffled styles; anyone praying has their prayers turned off and
     * prayer halved, and a sphere not prayed against halves their hitpoints.
     */
    private fun sphere() {
        val targets = everyone(direction).shuffled().take(3)
        if (targets.isEmpty()) return
        headAttackAnim()
        val types = listOf(0, 1, 2).shuffled()
        headSound(RANGED_SOUND, delay = 10)
        targets.forEachIndexed { index, player ->
            val type = types[index]
            val styles = listOf(HitType.Melee, HitType.Ranged, HitType.Magic)
            val praying = styles.any { player.isProtected(it) }
            if (praying) {
                player.disablePrayers()
                player.statSub(PRAYER, player.prayerLvl - player.prayerLvl / 2, 0)
            }
            player.mes(SPHERE_TEXT[type] + if (praying) " Your prayers have been sapped." else "")
            val lands = headShot(player.coords, SPHERE_SHOTS[type], player, SPHERE_END)
            later(lands) {
                if (player.hitpoints <= 0) return@later
                player.spotanim(SPHERE_IMPACTS[type], height = 64)
                if (player.isProtected(styles[type])) return@later
                player.typeless(minOf(99, player.hitpoints / 2))
            }
        }
    }

    /** Wiki (Life siphon): two tiles are safe; everyone else loses 15-25, which heals the head fivefold. */
    private fun lifeSiphon() {
        val first = randomTile(direction) ?: return
        var second: CoordGrid? = null
        repeat(20) { if (second == null || second == first) second = randomTile(direction) }
        val other = second ?: return
        if (other == first) return
        headAttackAnim()
        siphonWait = SIPHON_COOLDOWN
        headSound(RANGED_SOUND)
        for (player in inside()) player.mes("The Great Olm prepares to absorb energy from anyone unprotected...")
        for (tile in listOf(first, other)) {
            val end = SHOT_BASE + 10 * distance(face(), tile)
            headShot(tile, SIPHON_SHOT, end = end)
            graphic(tile, SIPHON_SPOT, delay = end)
        }
        for (delay in listOf(2, 5)) {
            later(delay) {
                graphic(first, SIPHON_SPOT)
                graphic(other, SIPHON_SPOT)
            }
        }
        later(8) {
            val head = head ?: return@later
            if (!alive(head)) return@later
            var total = 0
            for (player in inside()) {
                if (player.coords == first || player.coords == other) continue
                val damage = roll(15, 25)
                total += damage
                player.typeless(damage)
                player.mes("Your health is sapped!")
                player.spotanim(SIPHON_HIT, height = 124)
                player.anim(SIPHON_ANIM)
            }
            soundAt(head.coords, SIPHON_SOUND)
            if (total > 0) head.heal(total * 5)
        }
    }

    // ---------------------------------------------------------------- acid

    private fun addPool(tile: CoordGrid) {
        if (tile in pools) return
        pools[tile] = Pool(placeLoc(ACID_POOL, tile, 0), ACID_POOL_TICKS)
    }

    /** Wiki: a pool burns 3-6 a tick and poisons (from 2). */
    private fun tickPools() {
        val iterator = pools.entries.iterator()
        while (iterator.hasNext()) {
            val pool = iterator.next().value
            if (--pool.ticks <= 0) {
                removeLoc(pool.loc)
                iterator.remove()
            }
        }
        for (player in raid.players) {
            if ((acidUntil[player] ?: 0) > raid.ticks && inChamber(player.coords)) addPool(player.coords)
        }
        if (pools.isEmpty()) return
        for (player in inside()) {
            val pool = pools[player.coords] ?: continue
            if (pool.ticks >= ACID_POOL_TICKS) continue
            player.typeless(roll(3, 6))
            CombatEffects.poison(player, ACID_POISON)
        }
    }

    private fun acidDrip() {
        val target = pick(everyone(direction)) ?: return
        busy += ACID_DRIP
        headAttackAnim()
        headSound(RANGED_SOUND)
        val delay = headShot(target.coords, ACID_SHOT, target)
        target.mes("<col=ff0000>The Great Olm has smothered you in acid. It starts to drip off slowly.")
        later(delay) {
            acidUntil[target] = raid.ticks + ACID_DRIP_TICKS
            addPool(target.coords)
        }
        later(delay + ACID_DRIP_TICKS) { busy -= ACID_DRIP }
    }

    private fun acidSpray() {
        headAttackAnim()
        headSound(RANGED_SOUND)
        var count = roll(7, if (raid.scale >= 8) 15 else 10)
        var tries = 100
        val chosen = HashSet<CoordGrid>()
        while (count > 0 && tries-- > 0) {
            val tile = randomTile(direction) ?: continue
            if (tile in pools || tile in chosen) continue
            chosen += tile
            count--
            val delay = headShot(tile, ACID_SHOT)
            later(delay) {
                addPool(tile)
                soundAt(tile, SPLAT_SOUND, radius = 3)
            }
        }
    }

    // ---------------------------------------------------------------- flame

    /**
     * Wiki: 5 damage and -2 to all combat stats, six times, on landing and every 8 ticks. Whoever
     * stands beside takes a fresh burn and resets the host's (Strategies).
     */
    private fun deepBurn() {
        val target = pick(everyone(direction)) ?: return
        busy += DEEP_BURN
        headAttackAnim()
        headSound(BURN_SOUND, delay = 0, range = 13)
        val burning = linkedMapOf(target to BURNS)
        val delay = headShot(target.coords, BURN_SHOT, target, angle = 0)
        fun burn(player: Player, text: String) {
            player.say(text)
            player.spotanim(BURN_SPOT, height = 110)
            player.soundSynth(SCORCH_SOUND)
            for (stat in COMBAT_STATS) {
                val drop = minOf(BURN_DRAIN, player.stat(stat) - 1)
                if (drop > 0) player.statSub(stat, drop, 0)
            }
            player.typeless(BURN_DAMAGE, delay = 2)
        }
        fun pulse(): Boolean {
            if (dead) {
                for (player in burning.keys) player.mes(BURN_GONE)
                busy -= DEEP_BURN
                return false
            }
            val chamber = inside()
            val next = linkedMapOf<Player, Int>()
            for ((player, left) in burning) {
                if (player !in chamber) continue
                burn(player, "Burn with me!")
                var spread = false
                for (other in chamber) {
                    if (other in burning || other in next || distance(other.coords, player.coords) > 1) continue
                    next[other] = BURNS
                    burn(other, "I will burn with you.")
                    spread = true
                }
                when {
                    spread -> next[player] = BURNS
                    left > 1 -> next[player] = left - 1
                    else -> player.mes(BURN_GONE)
                }
            }
            burning.clear()
            burning.putAll(next)
            if (burning.isEmpty()) {
                busy -= DEEP_BURN
                return false
            }
            return true
        }
        later(delay) {
            target.mes("The Great Olm infects you with a burning overwhelming power.")
            if (pulse()) repeatEvery(BURN_INTERVAL) { pulse() }
        }
    }

    /**
     * Wiki: two walls of fire either side of the target; 50-65 for those still between them. rsprox
     * captures: the walls run from the far side to the head; blocking locs and the leap at 2 ticks,
     * the fires players douse at 4, everything gone at 10.
     */
    private fun fireWall() {
        val target = pick(everyone(direction)) ?: return
        headAttackAnim()
        val row = target.coords.z
        if (!(row > z(FIRE_SOUTH_Z) + 1 && row < z(FIRE_NORTH_Z) - 1)) return
        busy += FIRE_WALL
        val west = side == Side.West
        val fromX = x(if (west) FIRE_EAST_X else FIRE_WEST_X)
        val step = if (west) -1 else 1
        val walls = listOf(at(fromX, row + 1) to 1, at(fromX, row - 1) to -1)
        for ((wall, _) in walls) {
            headShot(wall, FIRE_SHOT, end = FIRE_SHOT_END)
            FIRE_WALL_ANGLES.forEachIndexed { index, angle ->
                val tile = at(wall.x + step * (index + 1), wall.z)
                CoxProjectile(FIRE_SHOT_END, 0, 0, 0, angle, 0, duration = FIRE_SPREAD_END - FIRE_SHOT_END)
                    .send(deps.worldRepo, FIRE_SPREAD, wall, tile)
            }
        }
        headSound(FIRE_SOUND, range = 13)
        val locs = HashMap<CoordGrid, LocInfo>()
        val wallFires = mutableListOf<Npc>()
        later(2) {
            if (dead) return@later
            for ((wall, dz) in walls) {
                for (i in 0 until LIGHTNING_COLUMNS) {
                    val tile = at(wall.x + step * i, wall.z)
                    if (!inChamber(tile)) continue
                    for (player in inside()) {
                        if (player.coords != tile) continue
                        player.typeless(roll(8, 10))
                        player.mes("You leap away from the flame, getting slightly scorched in the process.")
                        player.anim(LEAP_ANIM)
                        moveTo(player, at(tile.x, tile.z + dz))
                    }
                    locs[tile] = placeLoc(FIRE_LOC, tile, 0)
                }
            }
        }
        later(4) {
            if (dead) return@later
            for ((tile, loc) in locs) {
                val fire = raids.spawnNpc(raid, FIRE_NPC, tile) ?: continue
                fire.scripted()
                fires[fire] = loc
                wallFires += fire
            }
        }
        later(10) {
            for (fire in wallFires) {
                fires.remove(fire)
                raids.removeNpc(fire)
            }
            for (loc in locs.values) removeLoc(loc)
            locs.clear()
            for (player in inside()) if (player.coords.z == row) player.typeless(roll(50, 65))
            busy -= FIRE_WALL
        }
    }

    fun isBurning(npc: Npc): Boolean = npc in fires

    /** rsprox captures: the message at once, the fire's loc a tick later, the fire a tick after that. */
    fun extinguish(player: Player, fire: Npc) {
        val loc = fires.remove(fire) ?: return
        player.mes("You douse the flame.")
        soundAt(fire.coords, DOUSE_SOUND, delay = 60)
        later(1) { removeLoc(loc) }
        later(2) { raids.removeNpc(fire) }
    }

    // ---------------------------------------------------------------- crystal

    /** Wiki: crystals fall on the target, one every 2 ticks, 11 in all, 15-20 each. */
    private fun fallingCrystals() {
        val target = pick(everyone(direction)) ?: return
        busy += FALLING_CRYSTALS
        headSound(CRY_SOUND)
        for (player in inside()) player.mes("The Great Olm sounds a cry...")
        target.mes("<col=ff0000>The Great Olm has chosen you as its target - watch out!</col>")
        target.spotanim(TARGET_GLOW)
        headAttackAnim()
        var left = FALLING_COUNT
        fun drop(): Boolean {
            if (dead || left-- <= 0 || target.hitpoints <= 0 || !inChamber(target.coords)) {
                busy -= FALLING_CRYSTALS
                return false
            }
            val tile = target.coords
            val from = at(tile.x + roll(-1, 1), tile.z + (if (roll(0, 1) == 0) -1 else 1))
            target.spotanim(TARGET_GLOW)
            CoxProjectile(0, 0, 250, 0, 10, 64, duration = 60).send(deps.worldRepo, FALLING_SHOT, from, tile)
            later(2) {
                graphic(tile, FALLING_SHATTER, height = 10)
                soundAt(tile, SMASH_SOUND, radius = 3)
                for (player in inside()) {
                    if (player.coords != tile) continue
                    player.typeless(roll(15, 20))
                    player.mes("The falling crystal shatters into you.")
                }
            }
            return true
        }
        later(2) { if (drop()) repeatEvery(2) { drop() } }
    }

    /**
     * rsprox captures: one a raider, sometimes one more, never within 2 tiles of another; all go
     * off 11 ticks after the throw. Wiki: 15 at 4 tiles, 15 more each tile closer.
     */
    private fun crystalBombs() {
        busy += CRYSTAL_BOMBS
        headAttackAnim()
        val count = maxOf(1, inside().size) + roll(0, 1)
        val bombs = mutableListOf<CoordGrid>()
        var tries = 0
        while (bombs.size < count && tries++ < 50) {
            val tile = randomTile(Zone.All) ?: continue
            if (bombs.any { distance(it, tile) <= 2 }) continue
            bombs += tile
        }
        headSound(RANGED_SOUND)
        val placed = mutableListOf<LocInfo>()
        for (tile in bombs) {
            val end = SHOT_BASE + 10 * distance(face(), tile)
            headShot(tile, BOMB_SHOT, end = end)
            soundAt(tile, TICK_SOUND, delay = end)
            later(ceil(end / 30.0).toInt()) {
                placed += placeLoc(BOMB, tile, 0)
                bombTiles += tile
            }
        }
        later(BOMB_FUSE) {
            for (loc in placed) {
                graphic(loc.coords, BOMB_EXPLODE, height = 40)
                soundAt(loc.coords, EXPLODE_SOUND)
                removeLoc(loc)
                bombTiles -= loc.coords
            }
            for (tile in bombs) {
                for (player in inside()) {
                    val distance = distance(player.coords, tile)
                    if (distance <= 4) player.typeless(minOf(60, 15 * (5 - distance)))
                }
            }
            busy -= CRYSTAL_BOMBS
        }
    }

    // ---------------------------------------------------------------- claw specials

    private fun leftSign(anim: List<String>) {
        soundAt(soundTile(Part.Left, 1), SIGN_SOUND, radius = 15)
        animate(Part.Left, anim)
        if (anim != LEFT_CLAW_INFINITY) later(3) { animate(Part.Left, LEFT_CLAW_DEFAULT) }
    }

    /** rsprox captures: a crystal under each raider grows and shunts 4 ticks later. Wiki: none on a bomb. */
    private fun crystalBurst() {
        leftSign(LEFT_CLAW_CRYSTAL)
        for (player in inside()) {
            val tile = player.coords
            if (tile in clusters || tile in bombTiles) continue
            clusters[tile] = Cluster(placeLoc(CLUSTER, tile, 0), CLUSTER_TICKS)
        }
    }

    private fun tickClusters() {
        if (clusters.isEmpty()) return
        val iterator = clusters.entries.iterator()
        while (iterator.hasNext()) {
            val (tile, cluster) = iterator.next()
            val tick = --cluster.ticks
            if (tick == 1) {
                removeLoc(cluster.loc)
                cluster.loc = placeLoc(CLUSTER_GROWN, tile, 0)
                for (player in inside()) {
                    if (player.coords != tile) continue
                    val around = mutableListOf<CoordGrid>()
                    for (dx in -1..1) {
                        for (dz in -1..1) {
                            val next = at(tile.x + dx, tile.z + dz)
                            if ((dx != 0 || dz != 0) && deps.collision.floorFree(next)) around += next
                        }
                    }
                    player.typeless(roll(17, 34))
                    player.mes("The crystal beneath your feet grows rapidly and shunts you to the side.")
                    player.anim(LEAP_ANIM)
                    pick(around)?.let { moveTo(player, it) }
                }
            } else if (tick <= 0) {
                graphic(tile, CLUSTER_SHATTER)
                soundAt(tile, SMASH_SOUND, radius = 2)
                removeLoc(cluster.loc)
                iterator.remove()
            }
        }
    }

    /**
     * rsprox captures: bolts run north or south, wall to wall, a tile a tick; 4, 6 with four
     * raiders, one more in the last phase. Wiki: 5-13, prayers off and blocked, frozen 5 ticks.
     */
    private fun lightning() {
        leftSign(LEFT_CLAW_LIGHTNING)
        val count = 4 + 2 * (inside().size / 4) + if (isLastPhase) 1 else 0
        val columns = (0 until LIGHTNING_COLUMNS).shuffled().take(count)
        val bolts =
            columns
                .map { column ->
                    val north = roll(0, 1) == 0
                    val tile = if (north) at(x(LIGHTNING_X) + column, z(LIGHTNING_LOW_Z)) else at(x(LIGHTNING_X) + column, z(LIGHTNING_HIGH_Z))
                    Bolt(if (deps.collision.floorFree(tile)) tile else at(tile.x, tile.z + 1), north)
                }
                .toMutableList()
        fun strike(): Boolean {
            if (bolts.isEmpty()) return false
            for (bolt in bolts.toList()) {
                val local = raids.local(raid, bolt.tile)
                if (!deps.collision.floorFree(bolt.tile) || local == null || !raid.map.inOlmChamber(local)) {
                    bolts.remove(bolt)
                    continue
                }
                graphic(bolt.tile, LIGHTNING_SPOT)
                soundAt(bolt.tile, LIGHTNING_SOUND, radius = 3)
                for (player in inside()) {
                    if (player.coords != bolt.tile) continue
                    player.typeless(roll(5, 13))
                    player.mes("<col=ff0000>You've been electrocuted to the spot!</col>")
                    player.mes("<col=ff3045>You've been injured and can't use protection prayers!</col>")
                    player.lockOverheads(LIGHTNING_LOCK)
                    player.anim(SHOCK_ANIM)
                    CombatEffects.freeze(player, LIGHTNING_LOCK)
                }
                bolt.tile = at(bolt.tile.x, bolt.tile.z + if (bolt.north) 1 else -1)
            }
            return true
        }
        if (strike()) repeatEvery(1) { strike() }
    }

    /**
     * Pairs swap places 8 ticks later; alone, a player goes to a tile within 10 (Wiki, 2023). 5 a
     * tile apart, at most 50 (Strategies), landing a tick after.
     */
    private fun swap() {
        val everyone = inside().shuffled().toMutableList()
        if (everyone.isEmpty()) return
        val pairs = mutableListOf<Pair2>()
        var count = minOf(SWAP_COLOURS.size, maxOf(1, everyone.size / 2))
        while (count-- > 0 && everyone.isNotEmpty()) {
            val primary = everyone.removeAt(0)
            val secondary = everyone.removeFirstOrNull()
            var tile: CoordGrid? = null
            if (secondary == null) {
                repeat(50) {
                    if (tile == null) {
                        val candidate = randomTile(Zone.All)
                        if (candidate != null && distance(candidate, primary.coords) <= 10) tile = candidate
                    }
                }
                if (tile == null) continue
                primary.mes("The Great Olm had no one to pair you with! The magical power will enact soon...")
            } else {
                primary.mes("You have been paired with <col=ff0000>${secondary.displayName}</col>! The magical power will enact soon...")
                secondary.mes("You have been paired with <col=ff0000>${primary.displayName}</col>! The magical power will enact soon...")
            }
            pairs += Pair2(primary, secondary, tile, SWAP_COLOURS[pairs.size])
        }
        if (pairs.isEmpty()) return
        leftSign(LEFT_CLAW_SWIRL)
        for (delay in listOf(0, 2, 4, 6, 8)) {
            val show = {
                for (pair in pairs) {
                    pair.primary.spotanim(pair.colour)
                    val tile = pair.tile
                    if (pair.secondary != null) pair.secondary.spotanim(pair.colour)
                    else if (delay > 0 && tile != null) graphic(tile, pair.colour)
                }
            }
            if (delay == 0) show() else later(delay) { show() }
        }
        later(8) {
            for (pair in pairs) {
                val primary = pair.primary
                val secondary = pair.secondary
                if (primary.hitpoints <= 0 || !inChamber(primary.coords)) continue
                if (secondary != null && (secondary.hitpoints <= 0 || !inChamber(secondary.coords))) continue
                val destination = secondary?.coords ?: pair.tile ?: continue
                val distance = distance(primary.coords, destination)
                if (distance == 0) {
                    primary.mes("The teleport attack has no effect!")
                    secondary?.mes("The teleport attack has no effect!")
                    continue
                }
                val damage = minOf(50, 5 * distance)
                val from = primary.coords
                soundAt(from, SWAP_SOUND, radius = 3)
                moveTo(primary, destination)
                primary.typeless(damage, delay = 2)
                if (secondary != null) {
                    soundAt(destination, SWAP_SOUND, radius = 3)
                    moveTo(secondary, from)
                    primary.spotanim(SWAP_ARRIVE)
                    secondary.spotanim(SWAP_ARRIVE)
                    secondary.typeless(damage, delay = 2)
                    primary.mes("Yourself and ${secondary.displayName} have swapped places!")
                    secondary.mes("Yourself and ${primary.displayName} have swapped places!")
                } else {
                    primary.mes("As you had no pairing... you are taken to a random spot.")
                }
            }
        }
    }

    /** The last phase's infinity sign: the left claw heals from damage for 16 ticks. */
    private fun protectLeftClaw() {
        val left = leftClaw ?: return
        val right = rightClaw
        if (!alive(left) || leftClench > 0 || right == null || !alive(right) || right in down) return
        leftClenched = true
        leftClench = INFINITY_TICKS
        leftSign(LEFT_CLAW_INFINITY)
    }

    // ---------------------------------------------------------------- damage and the claws

    /** A third from magic on the head, magic and ranged on the left claw, ranged on the right; the clench. */
    fun modifyHit(npc: Npc, hit: HitBuilder, attacker: Player?) {
        if (npc in down) {
            hit.damage = 0
            return
        }
        val magic = hit.type == HitType.Magic
        val ranged = hit.type == HitType.Ranged
        var third =
            when {
                npc === head -> magic
                npc === leftClaw -> magic || ranged
                npc === rightClaw -> ranged
                else -> return
            }
        if (npc === leftClaw && leftClenched) {
            if (isLastPhase) {
                val healed = hit.damage
                hit.damage = 0
                npc.heal(healed)
                return
            }
            hit.damage = 0
            third = false
            attacker?.mes(
                "The Great Olm is currently protecting its left claw! You cannot see a way to attack it successfully."
            )
        }
        if (third) hit.damage /= 3
        if (hit.damage > 0) {
            if (npc === leftClaw) leftHitAt = raid.ticks
            if (npc === rightClaw) rightHitAt = raid.ticks
        }
        if (npc === leftClaw && !leftClenched) checkClench(npc, hit.damage)
    }

    /** Wiki (Mod Ash): a hit of at least a twentieth of its health makes the left claw clench. */
    private fun checkClench(claw: Npc, damage: Int) {
        val right = rightClaw
        if (isLastPhase || right == null || !alive(right)) return
        if (damage < ceil(claw.baseHitpointsLvl / 20.0).toInt()) return
        leftClenched = true
        leftClench = CLENCH
        for (player in inside()) player.mes("The Great Olm's left claw clenches to protect itself temporarily.")
        animate(Part.Left, LEFT_CLAW_CLENCH)
        later(TWITCH) { if (leftClenched) animate(Part.Left, LEFT_CLAW_TWITCHING) }
    }

    override fun hitpointsFloor(npc: Npc, hit: Hit, source: Player?): Int {
        if (npc in down) return npc.hitpoints
        if (npc === head) return if (finalStand()) 0 else 1
        val left = npc === leftClaw
        if (!left && npc !== rightClaw) return 0
        val other = if (left) rightClaw else leftClaw
        if (isLastPhase && other != null && alive(other) && other !in down && hit.damage >= npc.hitpoints) {
            fallClaw(npc, left)
            return 1
        }
        return 0
    }

    /**
     * rsprox captures (last phase, the other claw up): the claw falls and its cave shows; 3 ticks on
     * it shows as fallen. Not in any capture: 33 ticks on it rises again at full health, unless the
     * other falls first.
     */
    private fun fallClaw(npc: Npc, left: Boolean) {
        down += npc
        npc.hitpoints = 1
        fallen = Fall(npc, left)
        val part = if (left) Part.Left else Part.Right
        animate(part, if (left) LEFT_CLAW_FALL else RIGHT_CLAW_FALL)
        later(CLAW_CAVE) { placePart(part, if (left) LEFT_GONE else RIGHT_GONE) }
        if (!left) {
            rightGone = true
            later(CLAW_DOWN) { gripLeftClaw() }
        }
        later(CLAW_DOWN) { if (fallen?.npc === npc) npc.transmog(npcType(if (left) LEFT_DYING else RIGHT_DYING), Int.MAX_VALUE) }
        later(CLAW_BACK) { regrowClaw(npc) }
    }

    private fun regrowClaw(npc: Npc) {
        val fall = fallen ?: return
        if (fall.npc !== npc || dead || !npc.isSlotAssigned) return
        fall.rising = true
        val part = if (fall.left) Part.Left else Part.Right
        placePart(part, if (fall.left) LEFT_RISING else RIGHT_RISING)
        if (!fall.left) rightGone = false
        npc.transmog(npcType(if (fall.left) LEFT_DORMANT else RIGHT_DORMANT), Int.MAX_VALUE)
        npc.hitpoints = npc.baseHitpointsLvl
        later(RISE_ANIM) {
            if (fallen !== fall) return@later
            animate(part, if (fall.left) LEFT_CLAW_RISE else RIGHT_CLAW_RISE)
        }
        later(RISEN) {
            if (dead || !npc.isSlotAssigned || fallen !== fall) return@later
            fallen = null
            npc.resetTransmog()
            down -= npc
            placePart(part, if (fall.left) LEFT_RISEN else RIGHT_RISEN)
            animate(part, if (fall.left) LEFT_CLAW_DEFAULT else listOf(RIGHT_CLAW_DEFAULT))
        }
    }

    /** rsprox captures: with the right claw gone the left takes a grip and idles gripping. */
    private fun gripLeftClaw() {
        val left = leftClaw ?: return
        if (!alive(left)) return
        animate(Part.Left, if (leftClench > 0 || unclenching) LEFT_CLAW_GRIP_CLENCHED else LEFT_CLAW_GRIP)
        later(2) { if (leftClaw?.let { alive(it) } == true) animate(Part.Left, LEFT_CLAW_DEFAULT) }
    }

    override fun onNpcDeath(npc: Npc, killer: Player?) {
        if (npc === head) return defeated()
        val left = npc === leftClaw
        if (!left && npc !== rightClaw) return
        val part = if (left) Part.Left else Part.Right
        animate(part, if (left) LEFT_CLAW_FALL else RIGHT_CLAW_FALL)
        later(CLAW_CAVE) { placePart(part, if (left) LEFT_GONE else RIGHT_GONE) }
        if (left) {
            leftClaw = null
        } else {
            rightClaw = null
            rightGone = true
            if (leftClench > 2) {
                leftClench = 2
                unclenching = true
            }
            later(4) { gripLeftClaw() }
        }
        val other = if (left) rightClaw else leftClaw
        if (other != null && alive(other) && other !in down) return
        fallen?.let { fall ->
            removeNpc(fall.npc)
            down -= fall.npc
            fallen = null
            if (fall.rising) {
                placePart(if (fall.left) Part.Left else Part.Right, if (fall.left) LEFT_GONE else RIGHT_GONE)
            }
            if (fall.left) leftClaw = null else rightClaw = null
            if (!fall.left) rightGone = true
        }
        if (isLastPhase) beginFinalStand() else switchSides()
    }

    /** rsprox captures: the message and the crystals 4 ticks after the second claw falls. */
    private fun beginFinalStand() {
        if (finalStandStarted) return
        finalStandStarted = true
        later(FINAL_STAND) {
            if (dead) return@later
            for (player in inside()) player.mes("The Great Olm is giving its all. This is its final stand.")
            finalCrystals = transitionCrystals(Int.MAX_VALUE, finalStand = true)
        }
    }

    /** The last claw down: the head falls 4 ticks later, goes at 6, crystals from 10, and it rises across at 38. */
    private fun switchSides() {
        if (transitioning) return
        transitioning = true
        later(HEAD_FALL) {
            animate(Part.Head, HEAD_FALL_ANIM)
            soundAt(soundTile(Part.Head, 2), ROAR, radius = 15)
        }
        later(HEAD_GONE) {
            head?.let { removeNpc(it) }
            head = null
            placePart(Part.Head, HEAD_GONE_LOC)
            partLocs.clear()
            side = if (side == Side.West) Side.East else Side.West
        }
        later(CRYSTALS) { transitionCrystals(NEXT_RISE - CRYSTALS, finalStand = false) }
        later(NEXT_RISE) {
            phase++
            transitioning = false
            rise()
        }
    }

    /**
     * Wiki: crystals fall around the chamber, 16-25 under, 10-16 beside. rsprox captures: every 2
     * ticks, one at a raider then one in each third of the chamber (two each with four raiders),
     * landing 3 ticks later.
     */
    private fun transitionCrystals(duration: Int, finalStand: Boolean): Volleys {
        val each = if (inside().size >= 4) 2 else 1
        val volleys = Volleys()
        val centre = at(x(CENTRE_X), z(CENTRE_Z))
        fun fall(tile: CoordGrid) {
            val from = at(tile.x + roll(-1, 1), tile.z + if (roll(0, 1) == 0) -1 else 1)
            CoxProjectile(0, 0, 250, 0, 10, 64, duration = 120).send(deps.worldRepo, BOMB_SHOT, from, tile)
            graphic(tile, CRYSTAL_SHADOW)
            later(3) {
                if (dead) return@later
                graphic(tile, CRYSTAL_LAND, height = 20)
                soundAt(tile, EXPLODE_SOUND, radius = 4)
                for (player in inside()) {
                    when (distance(player.coords, tile)) {
                        0 -> player.typeless(roll(16, 25))
                        1 -> player.typeless(roll(10, 16))
                    }
                }
            }
        }
        fun inThird(third: Int): CoordGrid? {
            val floor = z(FIRE_SOUTH_Z)
            repeat(20) {
                val tile = at(roll(x(FIRE_WEST_X), x(FIRE_EAST_X)), floor + third * 6 + roll(0, 5))
                if (deps.collision.floorFree(tile)) return tile
            }
            return null
        }
        var ticks = 0
        var atRaider = finalStand
        fun volley(): Boolean {
            if (volleys.stopped || dead || ticks > duration) return false
            ticks += 2
            if (!finalStand) soundAt(centre, RUMBLE_SOUND, radius = 15)
            if (atRaider) {
                pick(inside())?.let { fall(it.coords) }
            } else {
                for (third in 0 until 3) repeat(each) { inThird(third)?.let { fall(it) } }
            }
            atRaider = !atRaider
            return true
        }
        if (volley()) repeatEvery(2) { volley() }
        return volleys
    }

    /** rsprox captures: it falls at once; at 2 the exit's crystal shatters, at 3 the raid completes, at 6 the chest and the open exit. */
    private fun defeated() {
        if (dead) return
        dead = true
        finalCrystals?.stopped = true
        animate(Part.Head, HEAD_FALL_ANIM)
        soundAt(soundTile(Part.Head, 2), ROAR, radius = 15)
        val exitAt = t(EXIT_X, EXIT_Z)
        val exit = deps.locRepo.findExact(exitAt, LocShape.CentrepieceStraight)?.takeIf { it.isType(EXIT_CRYSTAL) }
        later(2) {
            placePart(Part.Head, HEAD_GONE_LOC)
            for (player in raid.players) {
                player.mes("As the Great Olm collapses, the crystal blocking your exit has been shattered.")
            }
            if (exit == null) return@later
            deps.worldRepo.locAnim(exit, CRYSTAL_SHATTER)
            soundAt(exitAt, EXPLODE_SOUND)
            soundAt(exitAt, SMASH_SOUND, delay = 5)
            graphic(at(exitAt.x + 1, exitAt.z + 2), EXIT_SHATTER, delay = 5)
        }
        later(3) {
            for (player in raid.players) player.midiJingle(JINGLE)
            raids.complete(raid)
        }
        later(6) {
            val chestAt = t(CHEST_X, CHEST_Z)
            val chest = deps.locRepo.findExact(chestAt, LocShape.CentrepieceStraight)
            val open = ServerCacheManager.getObject(CHEST.asRSCM(RSCMType.LOC))
            if (chest != null && chest.isType(CHEST_CRYSTAL) && open != null) {
                deps.locRepo.change(chest, open, Int.MAX_VALUE)
            }
            if (exit == null) return@later
            deps.locRepo.del(exit, Int.MAX_VALUE)
            for (dx in 0 until 2) for (dz in 0 until 2) placeLoc(EXIT_OPEN, at(exitAt.x + dx, exitAt.z + dz), 0)
        }
    }

    override fun cleanup() {
        for (fire in fires.keys.toList()) raids.removeNpc(fire)
        fires.clear()
        for (loc in partLocs.values.toList()) removeLoc(loc)
        partLocs.clear()
        super.cleanup()
    }

    private fun LocInfo.isType(type: String): Boolean = id == type.asRSCM(RSCMType.LOC)

    private class SideTiles(
        val head: Triple<Int, Int, Int>,
        val left: Triple<Int, Int, Int>,
        val right: Triple<Int, Int, Int>,
        val headShift: Int,
        val leftShift: Int,
        val rightShift: Int,
        val soundShift: Int,
    )

    companion object {
        const val BARRIER = "loc.raids_olm_barrier"
        const val FIRE_NPC = "npc.olm_firewall_npc"
        const val HEAD_NPC = "npc.olm_head"
        const val LEFT_NPC = "npc.olm_hand_left"
        const val RIGHT_NPC = "npc.olm_hand_right"
        const val UNREACHABLE = "I can't reach that!"

        private const val HEAD_DORMANT = "npc.olm_head_spawning"
        private const val LEFT_DORMANT = "npc.olm_hand_left_spawning"
        private const val RIGHT_DORMANT = "npc.olm_hand_right_spawning"
        private const val LEFT_DYING = "npc.olm_hand_left_dying"
        private const val RIGHT_DYING = "npc.olm_hand_right_dying"

        private const val HEAD_RISING = "loc.olm_head_spawning"
        private const val HEAD_RISEN = "loc.olm_head"
        private const val HEAD_GONE_LOC = "loc.olm_head_cave"
        private const val LEFT_RISING = "loc.olm_hand_left_spawning"
        private const val LEFT_RISEN = "loc.olm_hand_left"
        private const val LEFT_GONE = "loc.olm_hand_left_cave"
        private const val RIGHT_RISING = "loc.olm_hand_right_spawning"
        private const val RIGHT_RISEN = "loc.olm_hand_right"
        private const val RIGHT_GONE = "loc.olm_hand_right_cave"
        private const val ACID_POOL = "loc.olm_acid_pool"
        private const val CLUSTER = "loc.olm_crystal_attack_small"
        private const val CLUSTER_GROWN = "loc.olm_crystal_attack_large"
        private const val BOMB = "loc.olm_crystal_bomb"
        private const val EXIT_CRYSTAL = "loc.raids_blockage_green"
        private const val EXIT_OPEN = "loc.invisible_type8_nonblocking"
        private const val CHEST_CRYSTAL = "loc.raids_reward_crystal"
        private const val CHEST = "loc.raids_reward_chest"
        private const val FIRE_LOC = "loc.invisible_type8_blocking"

        private const val ACID = 0
        private const val FLAME = 1
        private const val CRYSTAL = 2
        private val POWER_NAMES = listOf("<col=00ff00>acid", "<col=ff0000>flame", "<col=ff00ff>crystal")

        private const val RISE_AFTER_BARRIER = 7
        private const val RISE_ANIM = 1
        private const val RISEN = 6
        private const val FIRST_ATTACK = 1
        private const val NEXT_ATTACK = 4
        private const val HEAD_REST = 2
        private const val HEAD_FALL = 4
        private const val HEAD_GONE = 6
        private const val CRYSTALS = 10
        private const val NEXT_RISE = 38
        private const val CLAW_CAVE = 2
        private const val CLAW_DOWN = 3
        private const val CLAW_BACK = 33
        private const val FINAL_STAND = 4
        private const val CLENCH = 44
        private const val TWITCH = 3
        private const val UNCLENCHED = 3
        private const val INFINITY_TICKS = 16
        private const val HEAD_HEAL = 5
        private const val CLAW_DRAW = 4
        private const val CYCLE_SCRIPT = 17
        private const val BARRIER_CROSS = 2

        private val HEAD_RISE = listOf("seq.olm_head_spawn", "seq.olm_head_spawn_enraged")
        private val HEAD_FALL_ANIM = listOf("seq.olm_head_death_front")
        private val HEAD_MIDDLE = listOf("seq.olm_head_idle_front", "seq.olm_head_idle_front_enraged")
        private val HEAD_LEFT = listOf("seq.olm_head_idle_left", "seq.olm_head_idle_left_enraged")
        private val HEAD_RIGHT = listOf("seq.olm_head_idle_right", "seq.olm_head_idle_right_enraged")
        private val MIDDLE_TO_LEFT = listOf("seq.olm_head_turn_left", "seq.olm_head_rotate_left_enraged")
        private val LEFT_TO_MIDDLE = listOf("seq.olm_head_turn_left_reverse", "seq.olm_head_rotate_left_reversed_enraged")
        private val MIDDLE_TO_RIGHT = listOf("seq.olm_head_turn_right", "seq.olm_head_rotate_right_enraged")
        private val RIGHT_TO_MIDDLE = listOf("seq.olm_head_turn_right_reverse", "seq.olm_head_rotate_right_reversed_enraged")
        private val LEFT_TO_RIGHT = listOf("seq.olm_head_turn_left_right", "seq.olm_head_rotate_left_right_enraged")
        private val RIGHT_TO_LEFT = listOf("seq.olm_head_turn_right_left", "seq.olm_head_rotate_right_left_enraged")
        private val ATTACK_MIDDLE = listOf("seq.olm_head_attack_acid_front", "seq.olm_head_attack_front_enraged")
        private val ATTACK_LEFT = listOf("seq.olm_head_attack_acid_left", "seq.olm_head_attack_left_enraged")
        private val ATTACK_RIGHT = listOf("seq.olm_head_attack_acid_right", "seq.olm_head_attack_right_enraged")
        private const val RIGHT_CLAW_RISE = "seq.olm_hand_right_spawn"
        private const val RIGHT_CLAW_DEFAULT = "seq.olm_hand_right_idle"
        private const val RIGHT_CLAW_FALL = "seq.olm_hand_right_death"
        private const val LEFT_CLAW_RISE = "seq.olm_hand_left_spawn"
        private val LEFT_CLAW_DEFAULT = listOf("seq.olm_hand_left_idle", "seq.olm_hand_left_gripping_idle")
        private const val LEFT_CLAW_FALL = "seq.olm_hand_left_death"
        private val LEFT_CLAW_CRYSTAL = listOf("seq.olm_hand_left_cast_stun", "seq.olm_hand_left_gripping_attack_stun")
        private val LEFT_CLAW_LIGHTNING =
            listOf("seq.olm_hand_left_cast_earthshock", "seq.olm_hand_left_gripping_attack_earthshock")
        private val LEFT_CLAW_SWIRL =
            listOf("seq.olm_hand_left_cast_earthquake", "seq.olm_hand_left_gripping_attack_earthquake")
        private val LEFT_CLAW_INFINITY = listOf("seq.olm_hand_left_cast_heal")
        private val LEFT_CLAW_CLENCH = listOf("seq.olm_hand_left_stunned")
        private val LEFT_CLAW_TWITCHING = listOf("seq.olm_hand_left_stunned_idle")
        private const val LEFT_CLAW_UNCLENCH = "seq.olm_hand_left_unstunned"
        private val LEFT_CLAW_GRIP = listOf("seq.olm_hand_left_gripping_spawn1")
        private val LEFT_CLAW_GRIP_CLENCHED = listOf("seq.olm_hand_left_gripping_spawn2")
        private const val CRYSTAL_SHATTER = "seq.raids_crystal_smashing"
        private const val LEAP_ANIM = "seq.agilityarena_player_spikedback"
        private const val SHOCK_ANIM = "seq.human_killerwatt_electricshock"
        private const val SIPHON_ANIM = "seq.human_unarmedblock"

        private const val AUTO = "auto"
        private const val SKIP = "skip"
        private const val BURST = "burst"
        private const val LIGHTNING = "lightning"
        private const val SWAP = "swap"
        private const val PROTECT = "protect"
        private val SEQUENCE = listOf(AUTO, SKIP, AUTO, BURST, AUTO, SKIP, AUTO, LIGHTNING, AUTO, SKIP, AUTO, SWAP)
        private val LAST_SEQUENCE = SEQUENCE + listOf(AUTO, SKIP, AUTO, PROTECT)
        private val SPECIALS = setOf(BURST, LIGHTNING, SWAP, PROTECT)

        private const val SPHERE = "sphere"
        private const val SIPHON = "siphon"
        private const val STANDARD = "standard"
        private const val ACID_DRIP = "acidDrip"
        private const val ACID_SPRAY = "acidSpray"
        private const val DEEP_BURN = "deepBurn"
        private const val FIRE_WALL = "fireWall"
        private const val FALLING_CRYSTALS = "fallingCrystals"
        private const val CRYSTAL_BOMBS = "crystalBombs"
        private val PHASE_ATTACKS =
            listOf(listOf(ACID_DRIP, ACID_SPRAY), listOf(DEEP_BURN, FIRE_WALL), listOf(FALLING_CRYSTALS, CRYSTAL_BOMBS))

        private const val BASE_MAX = 27
        private const val PRAYER_MULTIPLIER = 0.2
        private const val SHOT_DELAY = 32
        private const val SHOT_BASE = 46
        private const val HEIGHT_AHEAD = 85
        private const val HEIGHT_RIGHT = 90
        private const val HEIGHT_LEFT = 89
        private const val SPHERE_END = 180
        private const val SIPHON_COOLDOWN = 10
        private const val ACID_POOL_TICKS = 14
        private const val ACID_DRIP_TICKS = 21
        private const val ACID_POISON = 2
        private const val BURNS = 6
        private const val BURN_DRAIN = 2
        private const val BURN_DAMAGE = 5
        private const val BURN_INTERVAL = 8
        private const val BURN_GONE = "You feel the deep burning inside dissipate."
        private const val FIRE_SHOT_END = 60
        private const val FIRE_SPREAD_END = 90
        private val FIRE_WALL_ANGLES = listOf(50, 44, 38, 33, 27, 22, 16, 11, 5)
        private const val FALLING_COUNT = 11
        private const val BOMB_FUSE = 11
        private const val CLUSTER_TICKS = 5
        private const val LIGHTNING_COLUMNS = 10
        private const val LIGHTNING_LOCK = 5
        private const val PRAYER = "stat.prayer"
        private val COMBAT_STATS = listOf("stat.attack", "stat.defence", "stat.strength", "stat.ranged", "stat.magic")

        private const val MAGIC_SHOT = "spotanim.olm_firebreath_travel"
        private const val RANGED_SHOT = "spotanim.olm_generic_range_proj"
        private val SPHERE_SHOTS =
            listOf("spotanim.olm_weak_melee_proj", "spotanim.olm_weak_range_proj", "spotanim.olm_weak_mage_proj")
        private val SPHERE_IMPACTS =
            listOf("spotanim.olm_weak_melee_impact", "spotanim.olm_weak_range_impact", "spotanim.olm_weak_mage_impact")
        private val SPHERE_TEXT =
            listOf(
                "<col=ff3045>The Great Olm fires a sphere of aggression your way.</col>",
                "<col=229628>The Great Olm fires a sphere of accuracy and dexterity your way.</col>",
                "<col=3366ff>The Great Olm fires a sphere of magical power your way.</col>",
            )
        private const val ACID_SHOT = "spotanim.olm_acid_spit"
        private const val BURN_SHOT = "spotanim.olm_burnwithme_travel"
        private const val BURN_SPOT = "spotanim.olm_burnwithme_pl_spot"
        private const val FIRE_SHOT = "spotanim.olm_firewall_travel"
        private const val FIRE_SPREAD = "spotanim.olm_firewall_travel_2"
        private const val TARGET_GLOW = "spotanim.sp_attackglow_red"
        private const val FALLING_SHOT = "spotanim.olm_crystal_bomb_travel"
        private const val FALLING_SHATTER = "spotanim.olm_crystalwave_shatter"
        private const val BOMB_SHOT = "spotanim.olm_crystalrock_falling"
        private const val BOMB_EXPLODE = "spotanim.olm_crystal_bomb_explode"
        private const val CLUSTER_SHATTER = "spotanim.raids_olm_central_shattercrystal"
        private const val LIGHTNING_SPOT = "spotanim.olm_shockwave"
        private val SWAP_COLOURS = listOf("spotanim.olm_playerswap_0", "spotanim.olm_playerswap_1", "spotanim.olm_playerswap_2")
        private const val SWAP_ARRIVE = "spotanim.telescroll_teleport"
        private const val SIPHON_SHOT = "spotanim.olm_healme_spit"
        private const val SIPHON_SPOT = "spotanim.olm_healme_spotanim"
        private const val SIPHON_HIT = "spotanim.crumbleundead_impact"
        private const val CRYSTAL_SHADOW = "spotanim.gargboss_debris_shadow_120"
        private const val CRYSTAL_LAND = "spotanim.olm_crystal_explode"
        private const val EXIT_SHATTER = "spotanim.raids_olm_shattercrystal"

        private const val ROAR = "synth.fi_trollking_roar"
        private const val MAGIC_SOUND = "synth.dragonslayer_dragonball"
        private const val RANGED_SOUND = "synth.bane_tolna_spit"
        private const val BURN_SOUND = "synth.dragonbreath"
        private const val FIRE_SOUND = "synth.dragonslayer_dragonbreath"
        private const val SPLAT_SOUND = "synth.barbassault_splat"
        private const val SCORCH_SOUND = "synth.salamander_scorch"
        private const val DOUSE_SOUND = "synth.brew_douse_flames"
        private const val CRY_SOUND = "synth.brawler_cry"
        private const val SMASH_SOUND = "synth.kr_smash_window"
        private const val TICK_SOUND = "synth.clock_tick_1"
        private const val EXPLODE_SOUND = "synth.100_cauldron_explodes"
        private const val SIGN_SOUND = "synth.enak_barrier"
        private const val LIGHTNING_SOUND = "synth.godwars_saradomin_magic_impact"
        private const val SWAP_SOUND = "synth.teleport_all"
        private const val SIPHON_SOUND = "synth.crumble_hit"
        private const val RUMBLE_SOUND = "synth.godwars_avatar_footsteps"
        private const val JINGLE = "jingle.quest_complete_1"

        private const val LEFT_CORNER_X = 3227
        private const val LEFT_CORNER_Z = 5730
        private const val RIGHT_CORNER_X = 3237
        private const val RIGHT_CORNER_Z = 5748
        private const val SEPARATING_Z = 5740
        private const val SOUTH_MIDDLE_Z = 5734
        private const val NORTH_MIDDLE_Z = 5746
        private val LEFT_HEAD_FACE = 3227 to 5740
        private val RIGHT_HEAD_FACE = 3238 to 5740
        private const val FIRE_WEST_X = 3228
        private const val FIRE_EAST_X = 3237
        private const val FIRE_SOUTH_Z = 5731
        private const val FIRE_NORTH_Z = 5748
        private const val LIGHTNING_X = 3228
        private const val LIGHTNING_LOW_Z = 5730
        private const val LIGHTNING_HIGH_Z = 5748
        private const val CENTRE_X = 3233
        private const val CENTRE_Z = 5739
        private const val EXIT_X = 3232
        private const val EXIT_Z = 5749
        private const val CHEST_X = 3233
        private const val CHEST_Z = 5751

        /** Cache: the parts' locs on each side (x, z, angle), where their npcs sit, and the head's sound. */
        private val SIDES =
            listOf(
                SideTiles(Triple(3220, 5738, 3), Triple(3220, 5743, 3), Triple(3220, 5733, 3), 2, 3, 2, 5),
                SideTiles(Triple(3238, 5738, 1), Triple(3238, 5733, 1), Triple(3238, 5743, 1), 1, 0, 1, 0),
            )

        private fun npcType(type: String): NpcServerType =
            checkNotNull(ServerCacheManager.getNpc(type.asRSCM(RSCMType.NPC)))
    }
}

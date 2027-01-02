package org.rsmod.content.skills.hunter

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.aconverted.SynthType
import dev.openrune.types.dbcol.DbColumnCodec
import dev.openrune.types.dbcol.DbHelper
import dev.openrune.types.dbcol.list
import dev.openrune.types.dbcol.slotsOptional
import dev.openrune.types.enums.EnumTypeMap
import dev.openrune.types.enums.enum
import jakarta.inject.Inject
import jakarta.inject.Singleton
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sign
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.ClientScripts
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.stat
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.repo.player.PlayerRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.route.RouteFactory
import org.rsmod.api.route.walkTo
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onOpObj4
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.api.table.hunter.HunterTrapCreaturesRow
import org.rsmod.api.table.hunter.HunterTrapRulesRow
import org.rsmod.api.table.hunter.HunterTrapsRow
import org.rsmod.api.utils.skills.SkillingSuccessRate
import org.rsmod.content.other.pets.PetRewards
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.npc.NpcUid
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.game.map.Direction
import org.rsmod.game.map.collision.firstStepDestination
import org.rsmod.game.map.collision.isWalkBlocked
import org.rsmod.game.obj.Obj
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap

internal suspend fun ProtectedAccess.walkOnto(dest: CoordGrid): Boolean {
    walk(dest)
    while (coords != dest && player.routeDestination.isNotEmpty()) delay(1)
    return coords == dest
}

@Singleton
class HunterTrapScript
@Inject
constructor(
    private val locRepo: LocRepository,
    private val npcRepo: NpcRepository,
    private val objRepo: ObjRepository,
    private val worldRepo: WorldRepository,
    private val routes: RouteFactory,
    private val collision: CollisionFlagMap,
    private val areas: AreaChecker,
    private val random: GameRandom,
    private val clock: MapClock,
    private val rumours: HunterRumours,
    private val pets: PetRewards,
    private val limits: HunterTrapLimits,
    private val places: HunterTrapPlaces,
    private val playerRepo: PlayerRepository,
    private val npcList: NpcList,
    private val lootTracker: HunterLootTracker,
) : PluginScript() {
    private val traps = HashMap<CoordGrid, Trap>()
    private val outfit = GuildHunterOutfit
    private val kinds: List<TrapKind> = loadKinds()

    override fun ScriptContext.startup() {
        limits.register { player -> trapsOf(player).size }
        for (kind in kinds) {
            onOpHeld1(kind.item) { lay(kind, null) }
            // UNVERIFIED: a bird snare laid from the ground (Leagues captures only), and a rabbit snare (guess)
            onOpObj4(kind.itemType) { if (it.obj.coords == player.coords) lay(kind, it.obj) }
            onOpLoc1(kind.setLoc) { dismantle(it.loc.coords) }
            onOpLoc2(kind.setLoc) { investigate(it.loc.coords) }
            onOpLoc1(kind.brokenLoc) { dismantle(it.loc.coords) }
            onOpLoc2(kind.brokenLoc) { reset(it.loc.coords) }
            for (torch in TORCHES) onOpLocU(kind.setLoc, torch) { smoke(it.loc.coords) }
            for (loc in kind.creatures.flatMap { it.checkLocs }.distinct()) {
                onOpLoc1(loc) { check(it.loc.coords) }
                onOpLoc2(loc) { reset(it.loc.coords) }
            }
            for ((bait, leftover) in kind.creatures.flatMap { c -> c.baits.map { it to c.baitLeftover } }.distinct()) {
                onOpLocU(kind.setLoc, bait) { bait(it.loc.coords, bait, leftover) }
            }
        }
        onPlayerSoftTimer(TIMER) { player.trapTick() }
        // UNVERIFIED: a logout drops the traps on their tiles (guess)
        onPlayerLogout { player.returnTraps() }
    }

    internal fun trapsOf(player: Player): List<Trap> = traps.values.filter { it.owner == player.uid }

    internal fun trapAt(coords: CoordGrid): Trap? = traps[coords]

    internal fun kinds(): List<TrapKind> = kinds

    internal suspend fun ProtectedAccess.lay(kind: TrapKind, ground: Obj?) {
        val level = stat(HUNTER)
        if (level < kind.level) {
            // UNVERIFIED: refusal wording (guess)
            mes("You need a Hunter level of ${kind.level} to set up a ${kind.name}.")
            return
        }
        if (kind.quest.isNotEmpty() && !QuestRequirements.hasReached(player, kind.quest, EAGLES_PEAK_PROGRESS, kind.questStage)) {
            // UNVERIFIED: refusal wording (guess)
            mes("You need to have completed Eagles' Peak to use a ${kind.name}.")
            return
        }
        if (!limits.canLay(player, areas)) return
        val tile = player.coords
        val refusal = places.refusal(tile)
        if (refusal != null) {
            mes(refusal)
            return
        }
        // UNVERIFIED: the line for a box trap or a rabbit snare, and where other scenery is in the way (guess: a bird snare's on a trap)
        if (
            traps.containsKey(tile) ||
                locRepo.findAll(tile).any { it.shape != LocShape.GroundDecor }
        ) {
            mes(HunterTrapPlaces.NO_TRAP)
            return
        }
        // UNVERIFIED: the clock is the one other skills use (recorded only from one trap to the next)
        val wait = actionDelay - mapClock
        // UNVERIFIED: a lay 1 (guess), 2 or 4 ticks after the last trap stood, and a bird snare's 3 after (Leagues captures only)
        val ready = wait in 0..LAY_TICKS
        mes("You begin setting up the trap.", ChatType.Spam)
        val laid =
            ground
                ?: run {
                    if (invDel(inv, kind.item).failure) return
                    objRepo.add(kind.item, tile, LAID_OBJ_DURATION, receiver = player, reveal = LAID_OBJ_REVEAL)
                }
        if (!ready) {
            anim(LAY_SEQ)
            soundSynth(SynthType(kind.laySynth))
        }
        if (wait != 0) delay(if (ready) wait else LAY_TICKS)
        if (traps.containsKey(tile) || !takeLaid(kind, laid)) return
        anim(LAY_SEQ)
        val loc = placeLoc(tile, kind.setLoc)
        // UNVERIFIED: one salt a trap, taken as it stands (guess)
        val salted = kind.smokeRefusal.isEmpty() && invDel(inv, ANTI_ODOUR_SALT).success
        val trap = Trap(player.uid, kind, tile, loc, TrapState.Set, null, clock.cycle, smoked = salted)
        traps[tile] = trap
        actionDelay = max(actionDelay, mapClock + NEXT_TRAP_TICKS)
        player.overlay(trap, SET_COLOUR)
        player.softTimer(TIMER, 1)
    }

    private fun ProtectedAccess.takeLaid(kind: TrapKind, laid: Obj): Boolean {
        val dropped = objRepo.findAll(laid.coords).toList()
        val stack =
            dropped.firstOrNull { it === laid }
                ?: dropped.firstOrNull {
                    kind.itemType.isStackable && it.type == laid.type && it.isVisibleTo(player) && it.isOriginalOwner(player)
                }
                ?: return false
        val left = stack.count - 1
        if (!objRepo.del(stack, Int.MAX_VALUE)) return false
        if (left > 0) objRepo.add(kind.item, stack.coords, OBJ_DURATION, player, left, OBJ_DURATION)
        return true
    }

    // UNVERIFIED: a box trap that is still set (Leagues captures only)
    private suspend fun ProtectedAccess.dismantle(coords: CoordGrid): Boolean {
        val trap = ownTrap(coords) ?: return false
        if (trap.state != TrapState.Set && trap.state != TrapState.Broken) return false
        if (!inv.hasFreeSpace() && inv.count(trap.kind.item) == 0) {
            // UNVERIFIED: refusal wording (guess: that of other full inventories)
            mes("You don't have enough inventory space.")
            return false
        }
        anim(trap.kind.checkSeq)
        delay(CHECK_TICKS)
        if (traps[coords] !== trap || trap.state == TrapState.Trapping || trap.state == TrapState.Full) return false
        if (invAdd(inv, trap.kind.item).failure) return false
        removeTrap(trap)
        mes("You dismantle the trap.", ChatType.Spam)
        soundSynth(DISMANTLE_SYNTH)
        return true
    }

    private fun ProtectedAccess.investigate(coords: CoordGrid) {
        val trap = ownTrap(coords) ?: return
        // UNVERIFIED: the wording (guess)
        mes("This ${trap.kind.name} hasn't caught anything yet.")
    }

    // UNVERIFIED: the wording and animation of smoking a trap (guess)
    private fun ProtectedAccess.smoke(coords: CoordGrid) {
        val trap = ownTrap(coords) ?: return
        if (trap.kind.smokeRefusal.isNotEmpty()) {
            mes(trap.kind.smokeRefusal)
            return
        }
        if (stat(HUNTER) < SMOKE_LEVEL) {
            mes("You need a Hunter level of $SMOKE_LEVEL to smoke a trap.")
            return
        }
        if (trap.smoked) {
            mes("This trap has already been smoked.")
            return
        }
        anim(BAIT_SEQ)
        trap.smoked = true
        mes("You use the smoke from the torch to remove your scent from the trap.", ChatType.Spam)
    }

    // UNVERIFIED: the wording and animation of baiting a trap, and the bowl given back (guess)
    private fun ProtectedAccess.bait(coords: CoordGrid, bait: String, leftover: String?) {
        val trap = ownTrap(coords) ?: return
        if (trap.state != TrapState.Set) return
        if (trap.baited) {
            mes("This trap has already been baited.")
            return
        }
        val used = if (leftover != null) invReplace(inv, bait, 1, leftover) else invDel(inv, bait)
        if (used.failure) return
        anim(BAIT_SEQ)
        trap.baited = true
        mes("You bait the trap.", ChatType.Spam)
    }

    internal suspend fun ProtectedAccess.check(coords: CoordGrid): Boolean {
        val trap = ownTrap(coords) ?: return false
        val creature = trap.creature
        if (trap.state != TrapState.Full || creature == null) return false
        val loot = creature.loot.map { it.obj to random.of(it.min, it.max) }
        val items = (if (trap.kind.consumed) emptyList() else listOf(trap.kind.item to 1)) + loot
        if (!canAdd(items)) {
            // UNVERIFIED: refusal wording (guess: that of other full inventories)
            mes("You don't have enough inventory space.")
            return false
        }
        anim(trap.kind.checkSeq)
        delay(CHECK_TICKS)
        if (traps[coords] !== trap || !canAdd(items)) return false
        removeTrap(trap)
        for ((obj, count) in items) invAdd(inv, obj, count)
        noteHunterXp(creature.npcs.first())
        statAdvance(HUNTER, creature.xp)
        rumours.onCatch(player, creature.npcs.first())
        mes("You dismantle the trap.", ChatType.Spam)
        mes(creature.caughtText, ChatType.Spam)
        lootTracker.track(player, trap.kind.lootSource, loot)
        if (trap.kind.snare) soundSynth(DISMANTLE_SYNTH) else worldRepo.soundArea(coords, DISMANTLE_SYNTH)
        val pet = creature.pet
        if (pet != null) pets.rollSkillingPet(player, pet, HUNTER, creature.petBase)
        return true
    }

    private fun ProtectedAccess.canAdd(items: List<Pair<String, Int>>): Boolean {
        val into = inv
        return player
            .invTransaction(into, autoCommit = false) {
                val target = select(into)
                for ((obj, count) in items) add(target, obj.asRSCM(RSCMType.OBJ), count)
            }
            .success
    }

    // UNVERIFIED: a full bird snare and any rabbit snare (guess: as a broken bird snare)
    private suspend fun ProtectedAccess.reset(coords: CoordGrid) {
        val trap = ownTrap(coords) ?: return
        if (trap.state != TrapState.Full && trap.state != TrapState.Broken) return
        if (!trap.kind.snare && !walkOnto(coords)) return
        if (!(if (trap.state == TrapState.Full) check(coords) else dismantle(coords))) return
        delay(RESET_TICKS)
        if (!walkOnto(coords)) return
        if (trap.kind.item !in inv) return
        lay(trap.kind, null)
    }

    private fun ProtectedAccess.ownTrap(coords: CoordGrid): Trap? {
        val trap = traps[coords] ?: return null
        if (trap.owner != player.uid) {
            // UNVERIFIED: refusal wording (guess)
            mes("This isn't your trap.")
            return null
        }
        return trap
    }

    private fun Player.trapTick() {
        val own = trapsOf(this)
        if (own.isEmpty()) {
            clearSoftTimer(TIMER)
            return
        }
        val now = clock.cycle
        for (trap in own) {
            val age = now - trap.stateCycle
            if (trap.state == TrapState.Set && age == STEP_OFF_TICKS && coords == trap.coords && !isBusy && !isBusy2) {
                stepOffTile(trap.coords)?.let { walk(it) }
            }
            when (trap.state) {
                TrapState.Set -> {
                    val approach = trap.approach
                    when {
                        approach != null -> approachTick(trap, approach)
                        age > COLLAPSE_TICKS -> collapse(trap)
                        age >= FIRST_ATTEMPT_TICKS && (age - FIRST_ATTEMPT_TICKS) % ATTEMPT_TICKS == 0 -> attempt(trap)
                    }
                }
                TrapState.Trapping -> if (age >= SETTLE_TICKS) settle(trap)
                TrapState.Failing -> if (age >= trap.kind.failTicks) breakTrap(trap)
                TrapState.Full -> if (age >= COLLAPSE_TICKS) collapse(trap)
                TrapState.Broken -> if (age >= trap.kind.brokenTicks) collapse(trap)
            }
        }
    }

    private fun attempt(trap: Trap) {
        val npc = nearbyCreature(trap) ?: return
        val creature = trap.kind.creatureFor(npc.id) ?: return
        val now = clock.cycle
        if (trap.kind.snare) {
            val step = stepBeforeLanding(trap.coords, npc.coords)
            npc.noneMode()
            if (step != null) npc.walk(step)
            trap.approach = Approach(npc.uid, creature, if (step != null) now + 2 else now + 1)
        } else {
            val side = sideTile(trap.coords, npc.coords) ?: return
            npc.noneMode()
            npc.walkTo(routes, side)
            trap.approach = Approach(npc.uid, creature, now)
        }
    }

    private fun stepBeforeLanding(trap: CoordGrid, bird: CoordGrid): CoordGrid? {
        val dx = bird.x - trap.x
        val dz = bird.z - trap.z
        return when {
            dx == 0 && dz == 0 -> trap.translate(random.of(0, 1) * 2 - 1, random.of(0, 1) * 2 - 1)
            abs(dx) == RANGE && abs(dz) == RANGE -> trap.translate(dx / RANGE, dz / RANGE)
            else -> null
        }
    }

    private fun Player.approachTick(trap: Trap, approach: Approach) {
        val npc = approach.npc.resolve(npcList)
        if (npc == null || !npc.isSlotAssigned || !npc.isVisible) {
            trap.approach = null
            return
        }
        if (trap.kind.snare) landTick(trap, approach, npc) else enterTick(trap, approach, npc)
    }

    private fun Player.landTick(trap: Trap, approach: Approach, npc: Npc) {
        when (clock.cycle - approach.started) {
            0 -> {
                approach.landedFrom = npc.coords
                npc.teleport(collision, trap.coords)
            }
            FACE_TICKS -> npc.faceSquare(trap.coords.translate(0, 1))
            LAND_TICKS -> npc.anim(approach.creature.approachSeq)
            LAND_TICKS + 1 ->
                if (rollCatch(trap, approach.creature)) {
                    trapCreature(trap, npc, approach.creature)
                } else {
                    npc.anim(BIRD_LEAVE_SEQ)
                    failTrap(trap)
                }
        }
    }

    private fun Player.enterTick(trap: Trap, approach: Approach, npc: Npc) {
        val now = clock.cycle
        if (approach.caught) {
            trapCreature(trap, npc, approach.creature)
            return
        }
        if (approach.ready == 0) {
            if (npc.coords !in cardinal(trap.coords)) {
                if (now - approach.started > APPROACH_TIMEOUT) release(trap)
                return
            }
            npc.noneMode()
            approach.ready = if (npc.hasMovedThisCycle) now + PAUSE_TICKS else max(now, npc.lastMovement + STILL_TICKS)
        }
        if (now < approach.ready) return
        npc.faceSquare(trap.coords)
        if (rollCatch(trap, approach.creature)) {
            npc.anim(approach.creature.approachSeq)
            approach.caught = true
        } else {
            approach.creature.backoffSeq?.let { npc.anim(it) }
            failTrap(trap)
        }
    }

    private fun Player.rollCatch(trap: Trap, creature: Creature): Boolean {
        // UNVERIFIED: the chance follows the boosted level (the wiki on skilling, not on Hunter)
        val level = stat(HUNTER)
        val chance =
            outfit.applyTo(catchChance256(creature.low, creature.high, level), this) +
                (if (trap.baited) BAIT_BONUS else 0) +
                (if (trap.smoked) SMOKE_BONUS else 0)
        return playerRepo.findAll(trap.coords).none() && level >= creature.level &&
            (creature.quest.isEmpty() || QuestRequirements.hasCompleted(this, creature.quest)) &&
            random.of(256) < chance
    }

    private fun Player.trapCreature(trap: Trap, npc: Npc, creature: Creature) {
        val from = npc.coords
        trap.approach = null
        npcRepo.despawn(npc, creature.respawnTicks)
        trap.creature = creature
        trap.trappingLoc = creature.trappingLocFor(trap.coords, from)
        setState(trap, TrapState.Trapping)
        worldRepo.soundArea(trap.coords, trap.kind.trappingSynth)
    }

    private fun Player.failTrap(trap: Trap) {
        setState(trap, if (trap.kind.failingLoc != null) TrapState.Failing else TrapState.Broken)
        worldRepo.soundArea(trap.coords, trap.kind.trappingSynth)
        if (!trap.kind.snare) release(trap)
    }

    private fun Player.breakTrap(trap: Trap) {
        setState(trap, TrapState.Broken)
        release(trap)
    }

    private fun release(trap: Trap) {
        val approach = trap.approach ?: return
        trap.approach = null
        val npc = approach.npc.resolve(npcList)
        if (npc == null || !npc.isSlotAssigned || !npc.isVisible) return
        npc.defaultMode()
        val from = approach.landedFrom
        if (from != null && npc.coords == trap.coords) leaveSnare(npc, from)
    }

    private fun leaveSnare(npc: Npc, from: CoordGrid) {
        val dx = from.x - npc.coords.x
        val dz = from.z - npc.coords.z
        val (x, z) = if (abs(dx) > abs(dz)) dx.sign to 0 else 0 to if (dz < 0) -1 else 1
        // UNVERIFIED: a blocked tile sends the bird to the opposite one (guess)
        val tile = listOf(npc.coords.translate(x, z), npc.coords.translate(-x, -z)).firstOrNull { !collision.isWalkBlocked(it) }
        if (tile != null) npc.teleport(collision, tile)
    }

    internal fun catchWithoutLure(trap: Trap, creature: Creature, loc: String): Boolean {
        if (traps[trap.coords] !== trap || trap.state != TrapState.Set) return false
        release(trap)
        trap.creature = creature
        locRepo.del(trap.loc, Int.MAX_VALUE)
        trap.loc = placeLoc(trap.coords, loc)
        trap.state = TrapState.Full
        trap.stateCycle = clock.cycle
        return true
    }

    private fun Player.settle(trap: Trap) {
        setState(trap, TrapState.Full)
        worldRepo.soundArea(trap.coords, if (trap.kind.snare) SNARE_FULL_SYNTH else BOX_FULL_SYNTH)
    }

    private fun nearbyCreature(trap: Trap): Npc? {
        val center = trap.coords
        val busy = traps.values.mapNotNull { it.approach?.npc }.toSet()
        val near =
            npcRepo
                .findAll(ZoneKey.from(center), zoneRadius = 1)
                .filter { trap.kind.creatureFor(it.id) != null && it.isSlotAssigned && it.isVisible && it.uid !in busy }
                .filter { it.coords.level == center.level && distance(it.coords, center) <= RANGE }
        return random.pickOrNull(near.toList())
    }

    private fun sideTile(trap: CoordGrid, from: CoordGrid): CoordGrid? =
        cardinal(trap)
            .filter { !collision.isWalkBlocked(it) && !traps.containsKey(it) }
            .minByOrNull { distance(it, from) }

    private fun Player.setState(trap: Trap, state: TrapState) {
        val internal =
            when (state) {
                TrapState.Set -> trap.kind.setLoc
                TrapState.Trapping -> trap.trappingLoc!!
                TrapState.Full -> trap.creature!!.fullLoc
                TrapState.Failing -> trap.kind.failingLoc!!
                TrapState.Broken -> trap.kind.brokenLoc
            }
        locRepo.del(trap.loc, Int.MAX_VALUE)
        trap.loc = placeLoc(trap.coords, internal)
        trap.state = state
        trap.stateCycle = clock.cycle
        when (state) {
            TrapState.Full -> overlay(trap, FULL_COLOUR)
            TrapState.Broken -> overlay(trap, BROKEN_COLOUR)
            else -> Unit
        }
    }

    private fun Player.overlay(trap: Trap, colour: Int) {
        if (trap.kind.overlay) overlayTimer(this, trap.loc, colour)
    }

    // UNVERIFIED: a box trap's item on the ground, its owner's alone for 100 ticks (Leagues captures only)
    private fun Player.collapse(trap: Trap) {
        removeTrap(trap)
        objRepo.add(trap.kind.item, trap.coords, OBJ_DURATION, receiver = this, reveal = OBJ_DURATION)
        mes(trap.kind.collapseText, if (trap.kind.snare) ChatType.GameMessage else ChatType.Spam)
    }

    private fun Player.returnTraps() {
        for (trap in trapsOf(this)) {
            removeTrap(trap)
            objRepo.add(trap.kind.item, trap.coords, OBJ_DURATION, receiver = this, reveal = OBJ_DURATION)
        }
    }

    private fun removeTrap(trap: Trap) {
        traps.remove(trap.coords)
        release(trap)
        locRepo.del(trap.loc, Int.MAX_VALUE)
    }

    private fun placeLoc(coords: CoordGrid, internal: String): LocInfo =
        locRepo.add(coords, internal, Int.MAX_VALUE, LocAngle.East, LocShape.CentrepieceStraight)

    // UNVERIFIED: a box trap's step east, and any trap's south, then north, where the tiles before are blocked (guess)
    private fun stepOffTile(from: CoordGrid): CoordGrid? =
        collision.firstStepDestination(from, listOf(Direction.West, Direction.East, Direction.South, Direction.North))

    private fun loadKinds(): List<TrapKind> {
        val creatures = HunterTrapCreaturesRow.all().groupBy { it.trap.rowId }
        return HunterTrapsRow.all().map { row ->
            TrapKind(
                name = row.name,
                itemType = row.item,
                level = row.level,
                setLoc = row.setLocGameval,
                failingLoc = row.failingLocGameval.takeIf { it != row.brokenLocGameval },
                brokenLoc = row.brokenLocGameval,
                checkSeq = row.checkSeqGameval,
                laySynth = row.laySynth,
                collapseText = row.collapseText,
                quest = row.quest,
                questStage = row.questStage,
                consumed = row.consumed,
                smokeRefusal = row.smokeRefusal,
                overlay = row.overlayTimer,
                snare = row.snare,
                lootSource = row.lootSource,
                creatures =
                    creatures[row.rowId].orEmpty().map { c ->
                        Creature(
                            name = c.name,
                            npcs = npcsOf(c),
                            level = c.level,
                            xp = c.xpTenths / 10.0,
                            trappingLocs = c.trappingLocsGamevals,
                            fullLoc = c.fullLocGameval,
                            loot = c.loot.map { Drop(it.t0.internalName, it.t1, it.t2) },
                            low = c.low,
                            high = c.high,
                            respawnTicks = c.respawnTicks,
                            approachSeq = c.approachSeqGameval,
                            backoffSeq = c.backoffSeqGameval,
                            caughtText = c.caughtText,
                            baits = baitsOf(c),
                            baitLeftover = c.baitLeftover?.internalName,
                            pet = c.pet?.internalName,
                            petBase = c.petBase,
                            quest = c.quest,
                        )
                    },
            )
        }
    }

    private fun npcsOf(creature: HunterTrapCreaturesRow): List<String> =
        DbHelper.row(creature.rowId)
            .list("dbcol.hunter_trap_creatures:npc", DbColumnCodec.NpcTypeCodec)
            .map { it.gameval }

    private fun baitsOf(creature: HunterTrapCreaturesRow): List<String> =
        DbHelper.row(creature.rowId)
            .slotsOptional("dbcol.hunter_trap_creatures:bait", DbColumnCodec.ItemServerTypeCodec)
            .map { it.internalName }

    internal enum class TrapState {
        Set,
        Trapping,
        Full,
        Failing,
        Broken,
    }

    internal class Approach(val npc: NpcUid, val creature: Creature, val started: Int) {
        var landedFrom: CoordGrid? = null
        var ready: Int = 0
        var caught: Boolean = false
    }

    internal class Trap(
        val owner: PlayerUid,
        val kind: TrapKind,
        val coords: CoordGrid,
        var loc: LocInfo,
        var state: TrapState,
        var creature: Creature?,
        var stateCycle: Int,
        var smoked: Boolean = false,
        var baited: Boolean = false,
        var approach: Approach? = null,
        var trappingLoc: String? = null,
    )

    internal class Drop(val obj: String, val min: Int, val max: Int = min)

    internal class Creature(
        val name: String,
        val npcs: List<String>,
        val level: Int,
        val xp: Double,
        val trappingLocs: List<String>,
        val fullLoc: String,
        val loot: List<Drop>,
        val low: Int,
        val high: Int,
        val respawnTicks: Int,
        val approachSeq: String,
        val backoffSeq: String?,
        val caughtText: String,
        val baits: List<String>,
        val baitLeftover: String?,
        val pet: String?,
        val petBase: Int,
        val quest: String,
    ) {
        val npcIds: Set<Int> = npcs.map { it.asRSCM(RSCMType.NPC) }.toSet()

        val checkLocs: List<String>
            get() = if (fullLoc in trappingLocs) trappingLocs else listOf(fullLoc)

        fun trappingLocFor(trap: CoordGrid, from: CoordGrid): String {
            if (trappingLocs.size < 4) return trappingLocs.first()
            val index =
                when {
                    from.z < trap.z -> NORTH
                    from.x < trap.x -> EAST
                    from.z > trap.z -> SOUTH
                    else -> WEST
                }
            return trappingLocs[index]
        }
    }

    internal class TrapKind(
        val name: String,
        val itemType: ItemServerType,
        val level: Int,
        val setLoc: String,
        val failingLoc: String?,
        val brokenLoc: String,
        val checkSeq: String,
        val laySynth: Int,
        val collapseText: String,
        val quest: String,
        val questStage: Int,
        val consumed: Boolean,
        val smokeRefusal: String,
        val overlay: Boolean,
        val snare: Boolean,
        val lootSource: Int,
        val creatures: List<Creature>,
    ) {
        val item: String = itemType.internalName
        val failTicks: Int = if (snare) 1 else SETTLE_TICKS

        // UNVERIFIED: a box trap's 100 ticks once broken or full (Leagues captures only)
        val brokenTicks: Int = if (snare) COLLAPSE_TICKS - failTicks else COLLAPSE_TICKS
        val trappingSynth: String = if (snare) SNARE_TRAPPING_SYNTH else BOX_TRAPPING_SYNTH

        fun creatureFor(npc: Int): Creature? = creatures.firstOrNull { npc in it.npcIds }
    }

    internal companion object {
        const val HUNTER = "stat.hunter"
        const val TIMER = "timer.hunter_traps"
        const val EAGLES_PEAK_PROGRESS = "varbit.eaglepeak_quest"
        const val LAY_SEQ = "seq.human_laytrap"
        const val BAIT_SEQ = "seq.hunting_baiting_small_traps"
        const val BIRD_LEAVE_SEQ = "seq.bird_leavetrap"
        const val ANTI_ODOUR_SALT = "obj.anti_odour_salt"
        const val DISMANTLE_SYNTH = "synth.hunting_dismantle"
        const val BOX_TRAPPING_SYNTH = "synth.hunting_boxtrap"
        const val BOX_FULL_SYNTH = "synth.chinchompa_trapped"
        const val SNARE_TRAPPING_SYNTH = "synth.hunting_noose"
        const val SNARE_FULL_SYNTH = "synth.hunting_birdcaught"
        val TORCHES = listOf("obj.torch_lit", "obj.wint_torch")
        const val LAY_TICKS = 3
        const val NEXT_TRAP_TICKS = 4
        const val STEP_OFF_TICKS = 2
        const val CHECK_TICKS = 2
        const val RESET_TICKS = 3
        const val FIRST_ATTEMPT_TICKS = 19
        const val ATTEMPT_TICKS = 3

        // UNVERIFIED: how long a creature may take to reach a box trap (guess)
        const val APPROACH_TIMEOUT = 6
        const val SETTLE_TICKS = 2
        const val FACE_TICKS = 1
        const val LAND_TICKS = 3
        const val PAUSE_TICKS = 2
        const val STILL_TICKS = 3
        const val RANGE = 2
        val COLLAPSE_TICKS: Int get() = RULES.collapseTicks
        val OBJ_DURATION: Int get() = RULES.objDuration
        val LAID_OBJ_DURATION: Int get() = RULES.laidObjDuration
        val LAID_OBJ_REVEAL: Int get() = RULES.laidObjReveal
        private val RULES = HunterTrapRulesRow.getRow("dbrow.hunter_trap_rules")
        val SMOKE_LEVEL: Int get() = RULES.smokeLevel
        val BAIT_BONUS: Int get() = RULES.baitBonus
        val SMOKE_BONUS: Int get() = RULES.smokeBonus
        const val OVERLAY_TIMER = 4
        const val OVERLAY_TICKS = 101
        const val SET_COLOUR = 0xffd100
        const val FULL_COLOUR = 0x1eff43
        const val BROKEN_COLOUR = 0xff0010

        private const val NORTH = 0
        private const val EAST = 1
        private const val SOUTH = 2
        private const val WEST = 3

        fun overlayTimer(player: Player, loc: LocInfo, colour: Int, ticks: Int = OVERLAY_TICKS) {
            val type = ServerCacheManager.getObject(loc.id) ?: return
            ClientScripts.addOverlayTimerLoc(
                player = player,
                coords = loc.coords,
                loc = type,
                shape = loc.shape,
                timer = OVERLAY_TIMER,
                ticks = ticks,
                colour = colour,
                isDespawnTimer = true,
            )
        }

        fun cardinal(c: CoordGrid): List<CoordGrid> =
            listOf(c.translate(0, 1), c.translate(1, 0), c.translate(0, -1), c.translate(-1, 0))

        fun distance(a: CoordGrid, b: CoordGrid): Int = max(abs(a.x - b.x), abs(a.z - b.z))

        private val TRAP_LIMITS = enum<Int, Int>("hunter_trap_limits")

        fun maxTraps(level: Int): Int = byLevel(TRAP_LIMITS, level)

        fun byLevel(limits: EnumTypeMap<Int, Int>, level: Int): Int =
            limits.getValue(limits.keys.filter { it <= level }.maxOrNull() ?: limits.keys.min())

        fun catchChance256(low: Int, high: Int, level: Int): Int =
            (SkillingSuccessRate.successRate(low, high, level.coerceIn(1, 99), 99) * 256).roundToInt()
    }
}

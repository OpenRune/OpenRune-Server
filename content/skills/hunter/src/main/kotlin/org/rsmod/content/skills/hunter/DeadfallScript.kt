package org.rsmod.content.skills.hunter

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import kotlin.math.max
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.stat
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.route.RayCastValidator
import org.rsmod.api.route.RouteFactory
import org.rsmod.api.route.walkTo
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.api.table.FiremakingLogsRow
import org.rsmod.api.table.hunter.HunterDeadfallRulesRow
import org.rsmod.api.table.hunter.HunterDeadfallsRow
import org.rsmod.content.skills.hunter.HunterPouch.Companion.hasRoomForHunted
import org.rsmod.content.skills.hunter.HunterPouch.Companion.pouchHunted
import org.rsmod.content.skills.hunter.HunterTrapScript.Companion.catchChance256
import org.rsmod.content.skills.hunter.HunterTrapScript.Companion.distance
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.npc.NpcUid
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.map.collision.isWalkBlocked
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap

@Singleton
class DeadfallScript
@Inject
constructor(
    private val locRepo: LocRepository,
    private val npcRepo: NpcRepository,
    private val worldRepo: WorldRepository,
    private val routes: RouteFactory,
    private val rayCast: RayCastValidator,
    private val collision: CollisionFlagMap,
    private val random: GameRandom,
    private val clock: MapClock,
    private val npcList: NpcList,
    private val rumours: HunterRumours,
    private val lootTracker: HunterLootTracker,
) : PluginScript() {
    private val traps = HashMap<CoordGrid, Deadfall>()
    private val creatures: List<Creature> = HunterDeadfallsRow.all().map(::Creature)

    override fun ScriptContext.startup() {
        onOpLoc1(BOULDER) { set(it.loc) }
        onOpLoc1(TRAP) { own(it.loc.coords)?.let { trap -> dismantle(trap) } }
        // UNVERIFIED: the line of a deadfall that caught nothing yet (guess)
        onOpLoc2(TRAP) { own(it.loc.coords)?.let { mes("This deadfall hasn't caught anything yet.") } }
        for (torch in HunterTrapScript.TORCHES) onOpLocU(TRAP, torch) { own(it.loc.coords)?.let { trap -> smoke(trap) } }
        // UNVERIFIED: the bait of any of the creatures counts for each (guess)
        for (bait in creatures.map { it.bait }.distinct()) {
            onOpLocU(TRAP, bait) { own(it.loc.coords)?.let { trap -> bait(trap, bait) } }
        }
        for (creature in creatures) onOpLoc1(creature.full) { own(it.loc.coords)?.let { trap -> check(trap) } }
        onPlayerSoftTimer(TIMER) { player.tick() }
        // UNVERIFIED: a deadfall goes when its owner logs out, and its logs with it (guess)
        onPlayerLogout { player.clearTraps() }
    }

    private fun ProtectedAccess.own(coords: CoordGrid): Deadfall? {
        val trap = traps[coords] ?: return null
        if (trap.owner != player.uid) {
            // UNVERIFIED: the line at the trap of another player (guess)
            mes("This isn't your trap.")
            return null
        }
        return trap
    }

    private suspend fun ProtectedAccess.set(bound: BoundLocInfo) {
        val boulder = LocInfo(bound.layer, bound.coords, bound.entity)
        if (traps.containsKey(boulder.coords)) return
        if (traps.values.count { it.owner == player.uid } >= LIMIT) {
            // UNVERIFIED: the wording (the recorded line for one trap, reworded)
            mes("You can only have two deadfall traps set up at a time.")
            return
        }
        // UNVERIFIED: the logs of the lowest level go first (the wiki says so of the pitfall alone)
        val log = LOGS.firstOrNull { it in inv }
        val knife = KNIVES.any { it in inv || it in player.worn }
        if (log == null || !knife) {
            mes("You need some logs and a knife to set a deadfall trap.")
            return
        }
        val trap = Deadfall(player.uid, boulder, bound.adjustedWidth, bound.adjustedLength)
        traps[boulder.coords] = trap
        replace(trap, SETTING)
        arriveDelay()
        // UNVERIFIED: the line (Leagues captures only)
        mes("You begin setting up a trap.", ChatType.Spam)
        anim(SET_SEQ)
        delay(1)
        if (traps[boulder.coords] !== trap) return
        if (log !in inv) {
            clear(trap)
            return
        }
        if (random.of(LOG_KEEP_DENOMINATOR) == 0) invDel(inv, log)
        // UNVERIFIED: the timer over a set deadfall (Leagues captures only)
        HunterTrapScript.overlayTimer(player, replace(trap, TRAP), HunterTrapScript.SET_COLOUR)
        // UNVERIFIED: the sound (Leagues captures only)
        soundSynth(SET_SYNTH)
        trap.state = State.Set
        trap.stateCycle = clock.cycle
        player.softTimer(TIMER, 1)
    }

    private suspend fun ProtectedAccess.dismantle(trap: Deadfall) {
        if (trap.state != State.Set) return
        // UNVERIFIED: a set deadfall is dismantled with the animation of a full one (guess)
        anim(SET_SEQ)
        // UNVERIFIED: and in the ticks of a full one (guess)
        delay(CHECK_TICKS)
        if (traps[trap.boulder.coords] !== trap || trap.state != State.Set) return
        clear(trap)
        // UNVERIFIED: the line for a deadfall that caught nothing (guess)
        mes("You dismantle the trap.", ChatType.Spam)
    }

    private fun ProtectedAccess.bait(trap: Deadfall, bait: String) {
        // UNVERIFIED: a second bait is refused with no word (guess)
        if (trap.state != State.Set || trap.baited || invDel(inv, bait).failure) return
        // UNVERIFIED: the animation of a baited deadfall (guess)
        anim(HunterTrapScript.BAIT_SEQ)
        trap.baited = true
        // UNVERIFIED: the line (guess)
        mes("You bait the trap.", ChatType.Spam)
    }

    private fun ProtectedAccess.smoke(trap: Deadfall) {
        if (trap.state != State.Set) return
        if (stat(HUNTER) < HunterTrapScript.SMOKE_LEVEL) {
            // UNVERIFIED: the wording (guess)
            mes("You need a Hunter level of ${HunterTrapScript.SMOKE_LEVEL} to smoke a trap.")
            return
        }
        if (trap.smoked) {
            // UNVERIFIED: the line (guess)
            mes("This trap has already been smoked.")
            return
        }
        // UNVERIFIED: the animation of a smoked deadfall (guess)
        anim(HunterTrapScript.BAIT_SEQ)
        trap.smoked = true
        // UNVERIFIED: the line (guess)
        mes("You use the smoke from the torch to remove your scent from the trap.", ChatType.Spam)
    }

    private suspend fun ProtectedAccess.check(trap: Deadfall) {
        val creature = trap.caught ?: return
        if (trap.state != State.Full) return
        if (!hasRoomForHunted(creature.loot.map { it to 1 })) {
            // UNVERIFIED: the line, and that the catch stays under the boulder (guess)
            mes("You don't have enough inventory space.")
            return
        }
        anim(SET_SEQ)
        delay(CHECK_TICKS)
        if (traps[trap.boulder.coords] !== trap || trap.state != State.Full || !hasRoomForHunted(creature.loot.map { it to 1 })) return
        clear(trap)
        for (obj in creature.loot) if (!pouchHunted(obj)) invAdd(inv, obj)
        // UNVERIFIED: a deadfall sends the loot tracker its catch (inferred from the recorded snares and falconry)
        lootTracker.track(player, LOOT_SOURCE, creature.loot.map { it to 1 })
        noteHunterXp(creature.npc)
        statAdvance(HUNTER, creature.xp)
        // UNVERIFIED: the two lines (Leagues captures only, normal worlds have the first for a snare; a guess for the wild, barb-tailed and prickly kebbits)
        mes("You dismantle the trap.", ChatType.Spam)
        // UNVERIFIED: the sound (Leagues captures only; normal worlds have it for a snare)
        soundSynth(CHECK_SYNTH)
        rumours.onCatch(player, creature.npc)
        mes("You've caught ${creature.article} ${creature.name}.", ChatType.Spam)
    }

    private fun Player.tick() {
        val own = traps.values.filter { it.owner == uid }
        if (own.isEmpty()) {
            clearSoftTimer(TIMER)
            return
        }
        val now = clock.cycle
        for (trap in own) {
            val age = now - trap.stateCycle
            when (trap.state) {
                State.Setting -> {}
                State.Set -> {
                    val lured = trap.lured
                    when {
                        lured != null -> approach(trap, lured)
                        // UNVERIFIED: the ticks until a set deadfall collapses (Leagues captures only)
                        age > HunterTrapScript.COLLAPSE_TICKS -> collapse(trap)
                        // UNVERIFIED: a deadfall tries every third tick (the rule of the net trap)
                        age >= FIRST_LURE_TICKS && (age - FIRST_LURE_TICKS) % HunterTrapScript.ATTEMPT_TICKS == 0 -> lure(trap)
                    }
                }
                State.Trapping -> if (age >= SETTLE_TICKS) {
                    val creature = trap.caught!!
                    // UNVERIFIED: the timer over a full deadfall (Leagues captures only)
                    HunterTrapScript.overlayTimer(this, replace(trap, creature.full), HunterTrapScript.FULL_COLOUR)
                    worldRepo.soundArea(trap.boulder.coords, creature.fullSynth)
                    trap.state = State.Full
                    trap.stateCycle = now
                }
                State.Failing -> if (age >= FAILING_TICKS) clear(trap)
                // UNVERIFIED: the ticks until a full deadfall collapses (Leagues captures only)
                State.Full -> if (age >= HunterTrapScript.COLLAPSE_TICKS) collapse(trap)
            }
        }
    }

    private fun Player.lure(trap: Deadfall) {
        val busy = traps.values.mapNotNull { it.lured?.npc }.toSet()
        val center = trap.boulder.coords
        val npc =
            npcRepo
                .findAll(ZoneKey.from(center), zoneRadius = 1)
                .filter { n -> creatures.any { it.npcId == n.id } && n.isSlotAssigned && n.isVisible && n.uid !in busy }
                .filter { it.coords.level == center.level && distance(it.coords, center) <= LURE_RANGE }
                // UNVERIFIED: the nearest creature is the one lured (guess)
                .minByOrNull { distance(it.coords, center) } ?: return
        val side = sideTiles(trap).filter { !collision.isWalkBlocked(it) }.minByOrNull { distance(it, npc.coords) } ?: return
        val lure = Lure(npc.uid, creatures.first { it.npcId == npc.id }, side, clock.cycle)
        trap.lured = lure
        npc.noneMode()
        if (npc.coords == side) {
            decide(trap, lure, max(clock.cycle + 1, npc.lastMovement + STILL_TICKS))
        } else {
            come(trap, lure, npc)
        }
    }

    private fun Player.come(trap: Deadfall, lure: Lure, npc: Npc) {
        val now = clock.cycle
        if (npc.coords == lure.side) {
            decide(trap, lure, now + ARRIVE_TICKS)
        } else if (distance(npc.coords, lure.side) <= BLOCKED_RANGE && !hasClearLine(npc.coords, lure.side)) {
            npc.noneMode()
            decide(trap, lure, max(now + 1, npc.lastMovement + ARRIVE_TICKS))
            if (lure.caught) {
                lure.moveAt = now + 1
                lure.ready = max(now + 2, npc.lastMovement + MOVED_TICKS)
            }
        } else {
            npc.walkTo(routes, lure.side)
        }
    }

    private fun hasClearLine(from: CoordGrid, to: CoordGrid): Boolean =
        rayCast.hasLineOfWalk(from, to) && rayCast.hasLineOfWalk(to, from)

    private fun Player.decide(trap: Deadfall, lure: Lure, ready: Int) {
        val creature = lure.creature
        // UNVERIFIED: the chance follows the boosted level (the wiki on skilling, not on Hunter)
        val level = stat(HUNTER)
        val chance =
            GuildHunterOutfit.applyTo(catchChance256(creature.low, creature.high, level), this) +
                // UNVERIFIED: 8 and 5 of 256 for the 3% and 2% of bait and smoke (rounded)
                (if (trap.baited) HunterTrapScript.BAIT_BONUS else 0) +
                (if (trap.smoked) HunterTrapScript.SMOKE_BONUS else 0)
        lure.caught = level >= creature.level && random.of(256) < chance
        lure.ready = ready
    }

    private fun Player.approach(trap: Deadfall, lure: Lure) {
        val npc = lure.npc.resolve(npcList)
        val now = clock.cycle
        if (npc == null || !npc.isSlotAssigned || !npc.isVisible || (lure.ready == 0 && now - lure.started > APPROACH_TIMEOUT)) {
            release(trap)
            return
        }
        if (lure.ready == 0) return come(trap, lure, npc)
        if (now == lure.moveAt) npc.teleport(collision, lure.side)
        if (now == lure.ready) {
            npc.faceSquare(trap.boulder.coords, trap.width, trap.length)
            npc.anim(if (lure.caught) lure.creature.approachSeq else lure.creature.backoffSeq)
            if (!lure.caught) spring(trap, FAILING, State.Failing)
        } else if (now > lure.ready) {
            val creature = lure.creature
            trap.caught = creature
            spring(trap, if (mirrored(trap, lure.side)) creature.trappingMirrored else creature.trapping, State.Trapping)
            npcRepo.despawn(npc, creature.respawnTicks)
        }
    }

    private fun spring(trap: Deadfall, loc: String, state: State) {
        release(trap)
        replace(trap, loc)
        worldRepo.soundArea(trap.boulder.coords, DEADFALL_SYNTH)
        trap.state = state
        trap.stateCycle = clock.cycle
    }

    private fun release(trap: Deadfall) {
        val npc = trap.lured?.npc?.resolve(npcList)
        trap.lured = null
        if (npc != null && npc.isSlotAssigned) npc.defaultMode()
    }

    private fun Player.collapse(trap: Deadfall) {
        clear(trap)
        // UNVERIFIED: the line (Leagues captures only)
        mes("The deadfall trap that you constructed has collapsed.")
    }

    private fun Player.clearTraps() {
        for (trap in traps.values.filter { it.owner == uid }) clear(trap)
    }

    private fun sideTiles(trap: Deadfall): List<CoordGrid> {
        val c = trap.boulder.coords
        val far = trap.boulder.angleId == 0 || trap.boulder.angleId == 3
        return if (trap.width >= trap.length) {
            val x = if (far) trap.width - 1 else 0
            listOf(c.translate(x, trap.length), c.translate(x, -1))
        } else {
            val z = if (far) trap.length - 1 else 0
            listOf(c.translate(trap.width, z), c.translate(-1, z))
        }
    }

    private fun mirrored(trap: Deadfall, side: CoordGrid): Boolean =
        if (trap.width >= trap.length) side.z < trap.boulder.coords.z else side.x < trap.boulder.coords.x

    private fun replace(trap: Deadfall, internal: String): LocInfo {
        val b = trap.boulder
        val loc = LocInfo(b.layer, b.coords, LocEntity(internal.asRSCM(RSCMType.LOC), b.shapeId, b.angleId))
        locRepo.add(loc, Int.MAX_VALUE)
        return loc
    }

    private fun clear(trap: Deadfall) {
        traps.remove(trap.boulder.coords)
        release(trap)
        locRepo.add(trap.boulder, Int.MAX_VALUE)
    }

    internal enum class State {
        Setting,
        Set,
        Trapping,
        Full,
        Failing,
    }

    internal class Lure(val npc: NpcUid, val creature: Creature, val side: CoordGrid, val started: Int) {
        var ready: Int = 0
        var moveAt: Int = 0
        var caught: Boolean = false
    }

    internal class Deadfall(val owner: PlayerUid, val boulder: LocInfo, val width: Int, val length: Int) {
        var state: State = State.Setting
        var stateCycle: Int = 0
        var lured: Lure? = null
        var caught: Creature? = null
        var baited: Boolean = false
        var smoked: Boolean = false
    }

    internal class Creature(row: HunterDeadfallsRow) {
        val name: String = row.name
        val npc: String = row.npcGameval
        val npcId: Int = row.npc.id
        val level: Int = row.level
        val xp: Double = row.xpTenths / 10.0
        val trapping: String = row.trappingLocsGamevals[0]
        val trappingMirrored: String = row.trappingLocsGamevals[1]
        val full: String = row.fullLocGameval
        val loot: List<String> = row.loot.map { it.internalName }
        val low: Int = row.low
        val high: Int = row.high
        val bait: String = row.bait.internalName
        val approachSeq: String = row.approachSeqGameval
        val backoffSeq: String = row.backoffSeqGameval
        val respawnTicks: Int = row.respawnTicks
        val fullSynth: String = row.fullSynth
        val article: String = if (name.first() in "aeiou") "an" else "a"
    }

    internal companion object {
        const val HUNTER = "stat.hunter"
        const val TIMER = "timer.hunter_deadfalls"
        const val BOULDER = "loc.hunting_deadfall_boulder"
        const val SETTING = "loc.hunting_deadfall_setting"
        const val TRAP = "loc.hunting_deadfall_trap"
        const val FAILING = "loc.hunting_deadfall_failing"
        const val SET_SEQ = "seq.hunting_setting_trap_small"
        const val SET_SYNTH = "synth.hunting_setdeadfall"
        const val DEADFALL_SYNTH = "synth.hunting_deadfall"
        const val CHECK_SYNTH = "synth.hunting_dismantle"
        val KNIVES = listOf("obj.knife", "obj.fletching_knife")
        private val RULES = HunterDeadfallRulesRow.getRow("dbrow.hunter_deadfall_rules")
        val LOGS: List<String> =
            FiremakingLogsRow.all()
                .sortedBy { row -> row.statReq.firstOrNull()?.t1 ?: 0 }
                .map { it.input.internalName }
                .filter { log -> RULES.refusedLogs.none { it.internalName == log } }
                .distinct()
        val LIMIT: Int = RULES.limit
        val LOG_KEEP_DENOMINATOR: Int = RULES.logKeepRate

        // UNVERIFIED: 49 is the deadfall (the names in enum 4976)
        const val LOOT_SOURCE = 49

        // UNVERIFIED: 12 ticks for each creature (normal worlds have them for the sabre-toothed kebbit)
        const val FIRST_LURE_TICKS = 12

        // UNVERIFIED: the range (guess)
        const val LURE_RANGE = 5

        // UNVERIFIED: none farther off is moved to the side (normal worlds have one moved from two tiles)
        const val BLOCKED_RANGE = 2
        const val STILL_TICKS = 3
        const val ARRIVE_TICKS = 2
        const val MOVED_TICKS = 4

        // UNVERIFIED: when a creature that cannot reach the side is let go (guess)
        const val APPROACH_TIMEOUT = 8
        const val SETTLE_TICKS = 2
        const val FAILING_TICKS = 3

        // UNVERIFIED: 2 ticks for each creature, and the animation (normal worlds have them for the wild and the prickly kebbit)
        const val CHECK_TICKS = 2
    }
}

package org.rsmod.content.skills.hunter

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dtx.core.ArgMap
import jakarta.inject.Inject
import jakarta.inject.Singleton
import kotlin.math.max
import org.rsmod.api.droptable.toDropList
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.stat
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.route.RouteFactory
import org.rsmod.api.route.walkTo
import org.rsmod.api.script.onAreaExit
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.api.script.onPlayerSoftTimer
import org.rsmod.api.table.QuestRow
import org.rsmod.api.table.hunter.HunterMonkeyTrapRow
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.skills.hunter.DeadfallScript.Companion.FIRST_LURE_TICKS
import org.rsmod.content.skills.hunter.HunterTrapScript.Companion.ATTEMPT_TICKS
import org.rsmod.content.skills.hunter.HunterTrapScript.Companion.COLLAPSE_TICKS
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
class MonkeyTrapScript
@Inject
constructor(
    private val locRepo: LocRepository,
    private val lootTracker: HunterLootTracker,
    private val npcRepo: NpcRepository,
    private val worldRepo: WorldRepository,
    private val routes: RouteFactory,
    private val collision: CollisionFlagMap,
    private val random: GameRandom,
    private val clock: MapClock,
    private val npcList: NpcList,
) : PluginScript() {
    private val traps = HashMap<CoordGrid, MonkeyTrap>()
    private val mounted = HashSet<PlayerUid>()
    private val regrowing = ArrayList<Regrowth>()

    override fun ScriptContext.startup() {
        onOpNpc1(GORILLA) { mount() }
        onOpLoc1(DISMOUNT) { dismount() }
        onOpLoc1(UNSET) { set(it.loc) }
        onOpLoc1(SET) { own(it.loc.coords)?.let { trap -> dismantle(trap) } }
        // UNVERIFIED: wording of Investigate (guess)
        onOpLoc2(SET) { own(it.loc.coords)?.let { mes("This monkey trap hasn't caught anything yet.") } }
        onOpLoc1(FULL) { own(it.loc.coords)?.let { trap -> check(trap) } }
        onOpLoc1(FULL_MIRRORED) { own(it.loc.coords)?.let { trap -> check(trap) } }
        // UNVERIFIED: who leaves the laboratory or logs out is off the gorilla (guess)
        onAreaExit(LABORATORY) { dismount() }
        onPlayerSoftTimer(TIMER) { player.tick() }
        onPlayerLogout {
            mounted.remove(player.uid)
            traps.values.filter { it.owner == player.uid }.forEach { clear(it) }
        }
    }

    private fun ProtectedAccess.mount() {
        if (GREEGREE !in player.worn) {
            // UNVERIFIED: refusal wording (guess)
            mes("You need to be disguised as one of Kruk's monkeys to ride the gorilla.")
            return
        }
        // UNVERIFIED: the rider is the gorilla at once, with no animation or sound (guess)
        transmog(PLAYER_GORILLA)
        mounted += player.uid
    }

    private fun ProtectedAccess.dismount() {
        if (!mounted.remove(player.uid)) return
        resetTransmog()
    }

    private fun ProtectedAccess.own(coords: CoordGrid): MonkeyTrap? {
        val trap = traps[coords] ?: return null
        if (trap.owner != player.uid) {
            // UNVERIFIED: refusal wording (the other traps' line)
            mes("This isn't your trap.")
            return null
        }
        return trap
    }

    private suspend fun ProtectedAccess.set(bound: BoundLocInfo) {
        val boulder = LocInfo(bound.layer, bound.coords, bound.entity)
        if (traps.containsKey(boulder.coords)) return
        if (!QuestRequirements.hasReached(player, MM2, MM2_PROGRESS, MM2_COMPLETE)) {
            // UNVERIFIED: refusal wording (guess)
            mes("You need to have completed Monkey Madness II to set a trap for the monkeys.")
            return
        }
        if (stat(HUNTER) < LEVEL) {
            // UNVERIFIED: refusal wording (guess)
            mes("You need a Hunter level of $LEVEL to set a trap for the monkeys.")
            return
        }
        if (GREEGREE !in player.worn || player.uid !in mounted) {
            // UNVERIFIED: refusal wording (guess)
            mes("You'll need to be riding one of the gorillas to set this trap.")
            return
        }
        if (traps.values.any { it.owner == player.uid }) {
            // UNVERIFIED: refusal wording (guess)
            mes("You can only have one monkey trap set up at a time.")
            return
        }
        if (BANANA !in inv) {
            // UNVERIFIED: refusal wording (guess)
            mes("You need a banana to bait the monkey trap.")
            return
        }
        val trap = MonkeyTrap(player.uid, boulder, clock.cycle, bound.adjustedWidth, bound.adjustedLength)
        traps[boulder.coords] = trap
        replace(trap, SETTING)
        player.softTimer(TIMER, 1)
        // UNVERIFIED: the ticks, the line, the timer and the sound of setting the trap (those of a deadfall)
        arriveDelay()
        mes("You begin setting up a trap.", ChatType.Spam)
        anim(SET_SEQ)
        delay(SET_TICKS)
        if (traps[boulder.coords] !== trap) return
        if (invDel(inv, BANANA).failure) {
            clear(trap)
            return
        }
        HunterTrapScript.overlayTimer(player, replace(trap, SET), HunterTrapScript.SET_COLOUR)
        soundSynth(DeadfallScript.SET_SYNTH)
        trap.state = State.Set
        trap.stateCycle = clock.cycle
    }

    private suspend fun ProtectedAccess.dismantle(trap: MonkeyTrap) {
        if (trap.state != State.Set) return
        hold(trap)
        replace(trap, UNSETTING)
        anim(DISMANTLE_SEQ)
        // UNVERIFIED: the ticks of taking the trap down (those of a deadfall)
        delay(DeadfallScript.CHECK_TICKS)
        if (traps[trap.boulder.coords] !== trap) return
        clear(trap)
        // UNVERIFIED: message wording (the deadfall's line)
        mes("You dismantle the trap.", ChatType.Spam)
    }

    private suspend fun ProtectedAccess.check(trap: MonkeyTrap) {
        if (trap.state != State.Full) return
        val tail = MonkeyTrapDropTables.tail.roll(player, ArgMap()).toDropList().single().obj
        if (inv.freeSpace() == 0) {
            // UNVERIFIED: refusal wording (the line of other activities)
            mes("You don't have enough inventory space.")
            return
        }
        hold(trap)
        replace(trap, if (trap.mirrored) CHECKING_MIRRORED else CHECKING)
        anim(CHECK_SEQ)
        // UNVERIFIED: the ticks and the sound of a check (those of a deadfall)
        delay(DeadfallScript.CHECK_TICKS)
        if (traps[trap.boulder.coords] !== trap) return
        if (invAdd(inv, tail).failure) {
            // UNVERIFIED: refusal wording (the line of other activities)
            mes("You don't have enough inventory space.")
            settle(trap, State.Full, if (trap.mirrored) FULL_MIRRORED else FULL)
            return
        }
        clear(trap)
        noteHunterXp(MONKEY)
        statAdvance(HUNTER, XP)
        soundSynth(DeadfallScript.CHECK_SYNTH)
        // UNVERIFIED: message wording (the deadfall's line)
        mes("You dismantle the trap.", ChatType.Spam)
        if (tail == PERFECT) {
            mes("You've caught a monkey's tail. Other than the missing monkey, it's in perfect condition!", ChatType.Spam)
        } else {
            // UNVERIFIED: message wording (the wiki has only the perfect tail's)
            mes("You've caught a monkey's tail.", ChatType.Spam)
        }
        // UNVERIFIED: the loot tracker's source (Deadfall Trapping in enum 4976; the wiki calls it a deadfall trap)
        lootTracker.track(player, DeadfallScript.LOOT_SOURCE, listOf(tail to 1))
    }

    private fun hold(trap: MonkeyTrap) {
        release(trap)
        trap.state = State.Held
        trap.stateCycle = clock.cycle
    }

    private fun settle(trap: MonkeyTrap, state: State, loc: String) {
        replace(trap, loc)
        trap.state = state
        trap.stateCycle = clock.cycle
    }

    private fun Player.tick() {
        val now = clock.cycle
        for (growth in regrowing.toList()) {
            if (now < growth.next) continue
            val npc = growth.npc.resolve(npcList)
            growth.stage++
            if (npc?.transmog == null || growth.stage >= ROW.shedTails.size) {
                regrowing.remove(growth)
            } else {
                shedTail(npc, growth.stage)
                growth.next = now + REGROW_TICKS
            }
        }
        val own = traps.values.filter { it.owner == uid }
        if (own.isEmpty() && regrowing.isEmpty()) {
            clearSoftTimer(TIMER)
            return
        }
        for (trap in own) {
            val age = now - trap.stateCycle
            when (trap.state) {
                State.Setting, State.Held -> if (age > COLLAPSE_TICKS) clear(trap)
                State.Set -> {
                    val lure = trap.lure
                    when {
                        lure != null -> approach(trap, lure, now)
                        // UNVERIFIED: how long the trap stands (that of a deadfall, from Leagues captures only)
                        age > COLLAPSE_TICKS -> collapse(trap)
                        // UNVERIFIED: the first try and every third tick after it (those of a deadfall)
                        age >= FIRST_LURE_TICKS && (age - FIRST_LURE_TICKS) % ATTEMPT_TICKS == 0 -> lure(trap)
                    }
                }
                // UNVERIFIED: the ticks to a full trap and to a boulder again (those of a deadfall), and no sound as it is full (guess)
                State.Trapping -> if (age >= DeadfallScript.SETTLE_TICKS) settle(trap, State.Full, if (trap.mirrored) FULL_MIRRORED else FULL)
                // UNVERIFIED: the banana of a failed trap is gone (guess)
                State.Failing -> if (age >= DeadfallScript.FAILING_TICKS) clear(trap)
                // UNVERIFIED: a tail left in the trap is lost when it collapses, after the ticks of a deadfall (Leagues captures only)
                State.Full -> if (age >= COLLAPSE_TICKS) collapse(trap)
            }
        }
    }

    private fun lure(trap: MonkeyTrap) {
        val center = trap.boulder.coords
        val monkey = MONKEY.asRSCM(RSCMType.NPC)
        // UNVERIFIED: the nearest monkey is lured, from as far as a deadfall lures (guess)
        val npc =
            npcRepo
                .findAll(ZoneKey.from(center), zoneRadius = 1)
                .filter { it.id == monkey && it.transmog == null && it.isSlotAssigned && it.isVisible }
                .filter { distance(it.coords, center) <= DeadfallScript.LURE_RANGE && traps.values.none { t -> t.lure?.npc == it.uid } }
                .minByOrNull { distance(it.coords, center) } ?: return
        // UNVERIFIED: the monkey comes to the nearest tile along the boulder (guess)
        val side = sideTiles(trap).filter { !collision.isWalkBlocked(it) }.minByOrNull { distance(it, npc.coords) } ?: return
        val lure = Lure(npc.uid, side, clock.cycle)
        trap.lure = lure
        npc.noneMode()
        // UNVERIFIED: the ticks a monkey stands at the trap before it is caught or missed (those of a deadfall)
        if (npc.coords == side) lure.ready = max(clock.cycle + 1, npc.lastMovement + DeadfallScript.STILL_TICKS) else npc.walkTo(routes, side)
    }

    private fun Player.approach(trap: MonkeyTrap, lure: Lure, now: Int) {
        val npc = lure.npc.resolve(npcList)
        if (npc == null || !npc.isVisible || (lure.ready == 0 && now - lure.started > DeadfallScript.APPROACH_TIMEOUT)) {
            release(trap)
            return
        }
        when {
            lure.ready == 0 -> if (npc.coords == lure.side) lure.ready = now + DeadfallScript.ARRIVE_TICKS else npc.walkTo(routes, lure.side)
            now < lure.ready -> return
            lure.caught -> {
                trap.mirrored = if (trap.width >= trap.length) lure.side.z < trap.boulder.coords.z else lure.side.x < trap.boulder.coords.x
                spring(trap, if (trap.mirrored) TRAPPING_MIRRORED else TRAPPING, State.Trapping)
                shedTail(npc, 0)
                regrowing += Regrowth(npc.uid, now + REGROW_TICKS)
            }
            else -> {
                npc.faceSquare(trap.boulder.coords, trap.width, trap.length)
                lure.caught = random.of(256) < catchChance(this)
                npc.anim(if (lure.caught) EAT_AND_PANIC_SEQ else PANIC_SEQ)
                if (!lure.caught) spring(trap, FAILING, State.Failing)
            }
        }
    }

    private fun spring(trap: MonkeyTrap, loc: String, state: State) {
        release(trap)
        settle(trap, state, loc)
        // UNVERIFIED: the sound of the falling boulder (that of a deadfall)
        worldRepo.soundArea(trap.boulder.coords, DeadfallScript.DEADFALL_SYNTH)
    }

    private fun release(trap: MonkeyTrap) {
        val npc = trap.lure?.npc?.resolve(npcList)
        trap.lure = null
        if (npc != null && npc.isSlotAssigned) npc.defaultMode()
    }

    private fun Player.collapse(trap: MonkeyTrap) {
        clear(trap)
        // UNVERIFIED: message wording (the deadfall's line)
        mes("The monkey trap that you constructed has collapsed.")
    }

    private fun sideTiles(trap: MonkeyTrap): List<CoordGrid> {
        val c = trap.boulder.coords
        return if (trap.width >= trap.length) {
            (0 until trap.width).flatMap { listOf(c.translate(it, trap.length), c.translate(it, -1)) }
        } else {
            (0 until trap.length).flatMap { listOf(c.translate(trap.width, it), c.translate(-1, it)) }
        }
    }

    private fun shedTail(npc: Npc, stage: Int) {
        npc.transmog(ROW.shedTails[stage], REGROW_TICKS * (ROW.shedTails.size - stage))
    }

    private fun replace(trap: MonkeyTrap, internal: String): LocInfo {
        val b = trap.boulder
        val loc = LocInfo(b.layer, b.coords, LocEntity(internal.asRSCM(RSCMType.LOC), b.shapeId, b.angleId))
        locRepo.add(loc, Int.MAX_VALUE)
        return loc
    }

    private fun clear(trap: MonkeyTrap) {
        traps.remove(trap.boulder.coords)
        release(trap)
        locRepo.add(trap.boulder, Int.MAX_VALUE)
    }

    internal enum class State {
        Setting,
        Set,
        Held,
        Trapping,
        Full,
        Failing,
    }

    internal class Lure(val npc: NpcUid, val side: CoordGrid, val started: Int) {
        var ready: Int = 0
        var caught: Boolean = false
    }

    internal class Regrowth(val npc: NpcUid, var next: Int) {
        var stage: Int = 0
    }

    internal class MonkeyTrap(
        val owner: PlayerUid,
        val boulder: LocInfo,
        var stateCycle: Int,
        val width: Int,
        val length: Int,
    ) {
        var state: State = State.Setting
        var lure: Lure? = null
        var mirrored: Boolean = false
    }

    internal companion object {
        private val ROW = HunterMonkeyTrapRow.getRow("dbrow.hunter_monkey_trap")
        const val HUNTER = "stat.hunter"
        const val TIMER = "timer.hunter_monkey_traps"
        const val MM2 = "quest_monkeymadness2"
        const val MM2_PROGRESS = "varbit.mm2_progress"
        val MM2_COMPLETE: Int = QuestRow.getRow("dbrow.quest_monkeymadness2").endstate
        const val LABORATORY = "area.kruks_dungeon_laboratory"
        const val GORILLA = "npc.mm2_tortured_gorilla_small"
        const val PLAYER_GORILLA = "npc.mm2_player_gorilla"
        const val DISMOUNT = "loc.mm2_lab_dismount"
        const val GREEGREE = "obj.mm2_kruk_greegree"
        const val BANANA = "obj.banana"
        const val MONKEY = "npc.hunting_monkey"
        const val UNSET = "loc.hunting_monkeytrap_unset"
        const val SETTING = "loc.hunting_monkeytrap_setting"
        const val UNSETTING = "loc.hunting_monkeytrap_unsetting"
        const val SET = "loc.hunting_monkeytrap_set"
        const val FAILING = "loc.hunting_monkeytrap_failing"
        const val TRAPPING = "loc.hunting_monkeytrap_trapping_0"
        const val TRAPPING_MIRRORED = "loc.hunting_monkeytrap_trapping_1"
        const val FULL = "loc.hunting_monkeytrap_full_0"
        const val FULL_MIRRORED = "loc.hunting_monkeytrap_full_1"
        const val CHECKING = "loc.hunting_monkeytrap_checking_0"
        const val CHECKING_MIRRORED = "loc.hunting_monkeytrap_checking_1"

        // UNVERIFIED: the animations of the rider and the monkey, and when each plays (their names in the cache)
        const val SET_SEQ = "seq.kruk_tortured_ape_deadfall"
        const val DISMANTLE_SEQ = "seq.kruk_tortured_ape_deadfall_reverse"
        const val CHECK_SEQ = "seq.kruk_tortured_ape_deadfall_check"
        const val PANIC_SEQ = "seq.mm2_hunter_maniacal_monkey_panic"
        const val EAT_AND_PANIC_SEQ = "seq.mm2_hunter_maniacal_monkey_eat_and_panic"
        const val PERFECT = "obj.ballista_rope"
        const val DAMAGED = "obj.damaged_ballista_rope"
        val XP: Double get() = ROW.xpTenths / 10.0
        val LEVEL: Int get() = ROW.level
        val LOW: Int get() = ROW.low
        val HIGH: Int get() = ROW.high

        const val SET_TICKS = 1
        val REGROW_TICKS: Int get() = ROW.regrowTicks

        fun catchChance(player: Player): Int =
            GuildHunterOutfit.applyTo(catchChance256(LOW, HIGH, player.stat(HUNTER)), player)
    }
}

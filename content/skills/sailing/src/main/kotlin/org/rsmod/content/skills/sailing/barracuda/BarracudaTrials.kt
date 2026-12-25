package org.rsmod.content.skills.sailing.barracuda

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import kotlin.math.abs
import kotlin.math.floor
import kotlin.random.Random
import net.rsprot.protocol.game.outgoing.misc.client.HintArrow
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.player.cinematic.Cinematic
import org.rsmod.api.player.midiSong
import org.rsmod.api.player.music.MusicPlayer
import org.rsmod.api.player.output.MiscOutput
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.projAnimSpecific
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.output.spam
import org.rsmod.api.player.stat.statAdvance
import org.rsmod.api.player.ui.ifCloseModals
import org.rsmod.api.player.ui.ifCloseOverlay
import org.rsmod.api.player.ui.ifOpenOverlay
import org.rsmod.api.player.ui.ifSetEvents
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.table.MusicRow
import org.rsmod.content.interfaces.bank.bankAdd
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.content.skills.sailing.Boat
import org.rsmod.content.skills.sailing.BoatDeck
import org.rsmod.content.skills.sailing.BoatMotion
import org.rsmod.content.skills.sailing.BoatMoveMode
import org.rsmod.content.skills.sailing.BoatPlacement
import org.rsmod.content.skills.sailing.KegBonuses
import org.rsmod.content.skills.sailing.SailingBoats
import org.rsmod.content.skills.sailing.WindCatcher
import org.rsmod.content.skills.sailing.scripts.SailingScript
import org.rsmod.content.skills.sailing.scripts.TrimScript
import org.rsmod.content.skills.sailing.setVarbit
import org.rsmod.content.skills.sailing.varbit
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Player
import org.rsmod.game.proj.ProjAnim
import org.rsmod.game.worldentity.DeckLoc
import org.rsmod.map.CoordGrid

/** A Barracuda Trial in progress: its course, rank and clock, and the trial's own state. */
public class TrialRun(
    public val player: Player,
    public val rank: TrialRank,
    public val boat: Boat,
    public val restart: Boolean,
    public val course: TrialCourse = TemporTantrum.COURSE,
) {
    public var generated: Int = 0
    public var started: Boolean = false
    public var timing: Boolean = false
    public var timerStart: Int = 0
    public var crates: Int = 0
    public val remaining: MutableSet<Int> = sortedSetOf()
    public var finishing: Boolean = false
    public var outOfBounds: Int = 0
    internal var hudAt: Int = -1
    internal var lastFineX: Int = 0
    internal var lastFineZ: Int = 0

    /* The Tempor Tantrum's rum. */
    public var collected: Int = 0
    public var delivered: Int = 0
    public var holding: Boolean = false

    /** The trial's own state (the Jubbly Jive's toads and jubblies, the Gwenith Glide's portals). */
    public var state: Any? = null
}

/**
 * and `Supplies.BarracudaTrials.js`, which follow rsprox
 * recordings of all three trials:
 * - The start, at the tick T a rank is chosen: T the screen fades out; T+1 the timer's varps, the
 *   rank, the lost supplies, the master's form, "Barracuda Trials" unlocked and played, "You prepare
 *   to begin the Tempor Tantrum..." and "The timer will start as soon as your boat begins to move.",
 *   the boat moored at the start (its wind motes gone), the hint arrow, the fade back in and the
 *   first HUD update; T+2 the HUD (931) and its reset button. The timer starts on the tick the
 *   boat gets moving.
 * - Every tick: the HUD (script 8605), the lost supplies the boat sails past (within 4 tiles of its
 *   centre on this tick's path; the crate thrown aboard, its sound and 15 XP, and now and then an
 *   oak sawmill coupon), and out of bounds: a warning, and after 17 ticks (ours) the run is lost.
 * - With all the rum delivered and every crate collected (at F): F+2 the HUD closes and the screen
 *   fades; F+3 the completion. The XP is paid whatever the time, the rank only within its limit
 *   (ticks from the timer's start); a rank's first time pays its bonus XP and its reward. The boat
 *   goes back to the start moored; F+4 it's stopped.
 * - The reset button: op1 a menu (restart, exit, stay), op2 an instant restart, op3 an exit menu.
 *   An exit: the HUD closes and the screen fades a tick on, the run clears the tick after.
 * - The Tempor Tantrum's rum: one shipment at a time, collected from the rum boat south of
 *   Tempoross Cove and delivered to Rum-dashed Ralph's boat, from the player's own deck.
 */
@Singleton
public class BarracudaTrials
@Inject
constructor(
    private val boats: SailingBoats,
    private val ships: BarracudaShips,
    private val eventBus: EventBus,
    private val clock: MapClock,
    private val music: MusicPlayer,
    private val scoreboards: TrialScoreboards,
) {
    private val runs = HashMap<Player, TrialRun>()
    private val scheduled = ArrayList<Scheduled>()
    private val mechanics = HashMap<String, TrialMechanic>()

    public var random: Random = Random

    private class Scheduled(
        val due: Int,
        val player: Player,
        val cleanup: Boolean,
        val action: () -> Unit,
    )

    public fun runOf(player: Player): TrialRun? = runs[player]

    /** The Tempor Tantrum's ranks. */
    public val ranks: List<TrialRank>
        get() = TemporTantrum.RANKS

    /** A trial's own mechanic registers itself here (the Tempor Tantrum's rum is built in). */
    public fun register(key: String, mechanic: TrialMechanic) {
        mechanics[key] = mechanic
    }

    private fun mechanicOf(run: TrialRun): TrialMechanic = mechanics[run.course.key] ?: rum

    public fun later(player: Player, ticks: Int, action: () -> Unit) {
        scheduled += Scheduled(clock.cycle + ticks, player, cleanup = false, action)
    }

    /** Like [later], but runs even if [player] logs out first: at once on logout. */
    public fun cleanupLater(player: Player, ticks: Int, action: () -> Unit) {
        scheduled += Scheduled(clock.cycle + ticks, player, cleanup = true, action)
    }

    /* Saved progress */

    public fun completions(player: Player, course: TrialCourse = TemporTantrum.COURSE): Int =
        player.vars[course.completedVarp]

    /** Whether [rank] (1 Swordfish to 3 Marlin) has been beaten; unranked always counts as beaten. */
    public fun rankBeaten(player: Player, rank: Int, course: TrialCourse = TemporTantrum.COURSE): Boolean =
        rank <= 0 || player.varbit(course.firstVarbit(rank)) == 1

    public fun personalBest(player: Player, rank: Int, course: TrialCourse = TemporTantrum.COURSE): Int =
        if (rank <= 0) 0 else player.varbit(course.pbVarbit(rank))

    /** The rank last tried, plus one (0 when never tried). */
    public fun previousAttempt(player: Player, course: TrialCourse = TemporTantrum.COURSE): Int =
        player.varbit(course.previousVarbit)

    /** The master has given their introduction: their Start-trial options show from then on. */
    public fun introDone(player: Player, course: TrialCourse = TemporTantrum.COURSE): Boolean =
        player.varbit(course.masterStateVarbit) != 0

    public fun finishIntro(player: Player, course: TrialCourse = TemporTantrum.COURSE) {
        if (player.varbit(course.masterStateVarbit) == 0) {
            player.setVarbit(course.masterStateVarbit, MASTER_READY)
        }
        player.setVarbit(VARBIT_BARRACUDA_INTRO, 1)
    }

    /**
     * At login no run is going on: a run's variables still set (the server stopped mid-run) are
     * cleared, and the trial data goes to -1 as live sends it.
     */
    public fun login(player: Player) {
        if (runs[player] != null) {
            return
        }
        if (player.varbit(VARBIT_IN_TRIAL) != 0) {
            player.setVarbit(VARBIT_IN_TRIAL, 0)
            for (k in 0 until MAX_OBJECTIVES) {
                player.setVarbit(objectiveVarbit(k), 0)
            }
        }
        VarPlayerIntMapSetter.set(player, VARP_TIME_START, 0)
        VarPlayerIntMapSetter.set(player, VARP_TIME_GENERATED, 0)
        for (course in TrialCourses.all) {
            if (player.varbit(course.masterStateVarbit) == MASTER_IN_TRIAL) {
                player.setVarbit(course.masterStateVarbit, MASTER_READY)
            }
        }
        for (n in JubblyJive.PILLARS.indices) {
            if (player.varbit(JubblyJive.pillarVarbit(n)) != 0) player.setVarbit(JubblyJive.pillarVarbit(n), 0)
        }
        VarPlayerIntMapSetter.set(player, VARP_TRIAL_DATA, -1)
    }

    /* Starting */

    /**
     * Starts a run at [rank] (0 unranked to 3 Marlin) on the boat the player owns and stands on:
     * the fade, then the boat at the start a tick later and the HUD the tick after.
     */
    public fun start(player: Player, rank: Int, restart: Boolean = false, course: TrialCourse = TemporTantrum.COURSE): TrialRun? {
        val boat = boats.boatOf(player)?.takeIf { boats.boatAboard(player) === it } ?: return null
        runs[player]?.let { clear(it) }
        val run = TrialRun(player, course.ranks[rank], boat, restart, course)
        run.remaining += 0 until run.rank.supplies
        runs[player] = run
        player.ifCloseModals(eventBus)
        fade(player, out = true)
        later(player, 1) { if (runs[player] === run) begin(run) }
        later(player, 2) {
            if (runs[player] === run) {
                Cinematic.closeFadeOverlay(player, eventBus)
                openHud(player)
            }
        }
        return run
    }

    private fun begin(run: TrialRun) {
        val player = run.player
        run.generated = clock.cycle
        VarPlayerIntMapSetter.set(player, VARP_TIME_GENERATED, run.generated)
        player.setVarbit(VARBIT_IN_TRIAL, run.rank.rank + 1)
        for (k in 0 until run.rank.supplies) {
            player.setVarbit(objectiveVarbit(k), 1)
        }
        player.setVarbit(run.course.masterStateVarbit, MASTER_IN_TRIAL)
        player.setVarbit(run.course.previousVarbit, run.rank.rank + 1)
        runCatching { music.unlockAndPlay(player, MusicRow.getRow(MUSIC_ROW)) }
        if (run.restart) {
            player.mes("You reset your progress in the ${blue(run.course.name)}.")
        } else {
            player.mes("You prepare to begin the ${blue(run.course.name)}...")
            player.mes("The timer will start as soon as your boat begins to move.")
        }
        placeBoat(run)
        mechanicOf(run).start(run)
        sendHint(run)
        player.midiSong(MIDI)
        fade(player, out = false)
        run.started = true
        sendHud(run)
    }

    /**
     * The boat waits moored at the start (move mode 4): the sails come down with their sound only if
     * they were up; its wind motes go, and whatever the course put on its speed.
     */
    private fun placeBoat(run: TrialRun) {
        val boat = run.boat
        val player = run.player
        if (boat.motion.moveMode != BoatMoveMode.Stopped) {
            SailingScript.setMoveMode(player, boat, BoatMoveMode.Stopped)
        }
        player.setVarbit(SailingScript.MOVE_MODE, SailingScript.MOVE_MODE_MOORED)
        WindCatcher.empty(player, boat.slot)
        TrimScript.resetWind(boat)
        boats.moor(boat, run.course.start)
        clearSpeed(boat.motion)
        run.lastFineX = boat.motion.fineX
        run.lastFineZ = boat.motion.fineZ
    }

    /* Every tick */

    public fun tick() {
        if (scheduled.isNotEmpty()) {
            val due = scheduled.filter { it.due <= clock.cycle }
            scheduled.removeAll(due.toSet())
            for (entry in due) {
                if (entry.cleanup || entry.player.isSlotAssigned) {
                    entry.action()
                }
            }
        }
        for (run in runs.values.toList()) {
            val player = run.player
            if (boats.boatOf(player) !== run.boat || boats.boatAboard(player) !== run.boat) {
                clear(run, packets = player.isSlotAssigned)
                continue
            }
            if (run.finishing) {
                mechanicOf(run).finishing(run)
                sendHud(run)
                continue
            }
            startTimer(run)
            if (run.timing) {
                collectSupplies(run)
                mechanicOf(run).tick(run)
                if (runs[player] !== run) {
                    continue
                }
                if (!checkBounds(run)) {
                    continue
                }
            }
            run.lastFineX = run.boat.motion.fineX
            run.lastFineZ = run.boat.motion.fineZ
            if (runs[player] !== run) {
                continue
            }
            if (run.remaining.isEmpty() && mechanicOf(run).done(run)) {
                finish(run)
            }
            sendHud(run)
        }
    }

    private fun startTimer(run: TrialRun) {
        if (run.timing || !run.started || run.boat.motion.moveMode == BoatMoveMode.Stopped) {
            return
        }
        run.timing = true
        run.timerStart = clock.cycle
        VarPlayerIntMapSetter.set(run.player, VARP_TIME_START, run.timerStart)
    }

    private fun sendHud(run: TrialRun) {
        if (!run.started || run.hudAt == clock.cycle) {
            return
        }
        run.hudAt = clock.cycle
        val rank = run.rank
        val hud = mechanicOf(run).hud(run)
        run.player.runClientScript(
            SCRIPT_HUD_UPDATE,
            run.course.dbrow,
            hud.first,
            hud.second,
            run.crates,
            hud.flag,
            rank.rank,
            rank.limitTicks,
            rank.objectives,
            rank.supplies,
            hud.text,
            clock.cycle,
        )
    }

    /** Out of bounds: the warning once, then back within 10 seconds or the run is lost (ours). */
    private fun checkBounds(run: TrialRun): Boolean {
        val motion = run.boat.motion
        if (run.course.inBounds(motion.tileX, motion.tileZ)) {
            run.outOfBounds = 0
            return true
        }
        run.outOfBounds++
        if (run.outOfBounds == 1) {
            run.player.mes(
                "<col=ff3045>You are out of bounds for the ${run.course.name}. Return within 10 seconds or your " +
                    "progress will be lost."
            )
            run.player.midiSong(MIDI)
        }
        if (run.outOfBounds < OUT_OF_BOUNDS_TICKS) {
            return true
        }
        exit(run, "<col=ff3045>You didn't return in time, so your progress in the ${run.course.name} has been lost.")
        return false
    }

    /* Lost supplies */

    private fun collectSupplies(run: TrialRun) {
        if (run.remaining.isEmpty()) {
            return
        }
        val motion = run.boat.motion
        val tiles = pathTiles(run.lastFineX, run.lastFineZ, motion.fineX, motion.fineZ)
        for (k in run.remaining.toList()) {
            val crate = run.course.crates[k]
            if (tiles.any { maxOf(abs(it.x - crate.x), abs(it.z - crate.z)) <= PICKUP_RANGE }) {
                takeCrate(run, k, crate)
            }
        }
    }

    private fun takeCrate(run: TrialRun, k: Int, crate: CoordGrid) {
        val player = run.player
        run.remaining -= k
        run.crates++
        player.setVarbit(objectiveVarbit(k), 0)
        throwTo(player, PROJ_CRATE, crate, rootOf(run))
        player.soundSynth(SOUND_CRATE)
        player.statAdvance(SAILING, KegBonuses.sailingXp(player, run.course.crateXp))
        val coupon = run.course.coupon
        if (coupon != null && random.nextDouble() < run.course.couponChance) {
            giveCoupon(player, coupon)
        }
    }

    /**
     * A coupon found in a crate: into the pack, or the bank when the pack is full. With neither
     * room, the trial master keeps it until it is claimed.
     */
    public fun giveCoupon(player: Player, coupon: String) {
        val type = checkNotNull(ServerCacheManager.getItem(coupon.asRSCM(RSCMType.OBJ)))
        when {
            player.invAdd(player.inv, type.id, 1).success -> player.spam("You find something inside the crate: ${type.name}!")
            player.bankAdd(type, 1) == 1 ->
                // UNVERIFIED: no live capture of a coupon found with a full pack.
                player.spam("You find something inside the crate: ${type.name}! It has been sent to your bank.")
            else -> {
                VarPlayerIntMapSetter.set(player, VARP_COUPON_OWED, player.vars[VARP_COUPON_OWED] + 1)
                // UNVERIFIED: no live capture of a coupon found with a full pack and bank.
                player.spam("You find something inside the crate: ${type.name}! Claim it from the trial master.")
            }
        }
    }

    /** One coupon the trial master kept into [player]'s pack, if it has room: true when one was handed over. */
    public fun takeOwedCoupon(player: Player, coupon: String): Boolean {
        if (player.vars[VARP_COUPON_OWED] <= 0) {
            return false
        }
        if (!player.invAdd(player.inv, coupon.asRSCM(RSCMType.OBJ), 1).success) {
            return false
        }
        VarPlayerIntMapSetter.set(player, VARP_COUPON_OWED, player.vars[VARP_COUPON_OWED] - 1)
        return true
    }

    /* The rum */

    /** Collect-rum on the rum boat. */
    public fun collectRum(player: Player) {
        val run = runs[player]?.takeIf { !it.finishing && it.course === TemporTantrum.COURSE } ?: return
        if (run.holding) {
            player.mes("<col=ff3045>You already have some rum to deliver.")
            return
        }
        if (run.delivered >= run.rank.objectives) {
            return
        }
        run.holding = true
        run.collected++
        player.mes("<col=3366ff>You collect the rum shipment. Now you need to deliver it to Rum-dashed Ralph!</col>")
        player.soundSynth(SOUND_COLLECT)
        ships.ship(TemporTantrum.RUM_BOAT.key)?.let { throwTo(player, PROJ_RUM, it.root, rootOf(run)) }
        sendHint(run)
        later(player, CRATE_DELAY) {
            if (runs[player] === run && run.holding) {
                run.boat.entity.setDeckLoc(rumCrate())
            }
        }
    }

    /** Deliver-rum on Ralph's boat. */
    public fun deliverRum(player: Player) {
        val run = runs[player]?.takeIf { !it.finishing && it.course === TemporTantrum.COURSE } ?: return
        if (!run.holding) {
            player.mes("<col=ff3045>You don't have any rum to deliver.")
            return
        }
        run.holding = false
        run.delivered++
        val required = run.rank.objectives
        player.mes(
            if (required > 1) {
                "<col=3366ff>You deliver the rum shipment to Rum-dashed Ralph (${run.delivered}/$required)!</col>"
            } else {
                "<col=3366ff>You deliver the rum shipment to Rum-dashed Ralph!</col>"
            }
        )
        player.soundSynth(SOUND_DELIVER)
        ships.ship(TemporTantrum.RALPH.key)?.let { throwTo(player, PROJ_RUM, rootOf(run), it.root) }
        removeRumCrate(run.boat)
        if (run.delivered < required) sendHint(run) else clearHint(player)
    }

    private fun rumCrate(): DeckLoc =
        DeckLoc(RUM_CRATE.asRSCM(RSCMType.LOC), RUM_CRATE_X, RUM_CRATE_Z, RUM_CRATE_LEVEL, RUM_CRATE_SHAPE, RUM_CRATE_ANGLE)

    private fun removeRumCrate(boat: Boat) {
        boat.entity.removeDeckLoc(RUM_CRATE_X, RUM_CRATE_Z, RUM_CRATE_LEVEL, DeckLoc.layerOf(RUM_CRATE_SHAPE))
    }

    /** Whether the boat carries the rum crate on its deck. */
    public fun crateOnDeck(boat: Boat): Boolean =
        boat.entity.deckLocs.any { it.x == RUM_CRATE_X && it.z == RUM_CRATE_Z && it.level == RUM_CRATE_LEVEL && it.id == RUM_CRATE.asRSCM(RSCMType.LOC) }

    /* Finishing */

    /** Everything is done: the HUD closes 2 ticks later, the completion comes on the 3rd. */
    public fun finish(run: TrialRun) {
        if (run.finishing) {
            return
        }
        run.finishing = true
        val player = run.player
        later(player, 2) {
            if (runs[player] === run) {
                closeHud(player)
                fade(player, out = true)
            }
        }
        later(player, 3) { if (runs[player] === run) complete(run, clock.cycle - run.timerStart) }
    }

    public fun complete(run: TrialRun, ticks: Int) {
        val player = run.player
        val rank = run.rank
        val course = run.course
        val achieved = rank.rank > 0 && ticks <= rank.limitTicks
        val firstTime = achieved && !rankBeaten(player, rank.rank, course)
        val best = achieved && (personalBest(player, rank.rank, course) == 0 || ticks < personalBest(player, rank.rank, course))
        val count = completions(player, course) + 1
        scoreboards.record(course, rank.rank, ticks, achieved)
        VarPlayerIntMapSetter.set(player, course.completedVarp, count)
        if (firstTime) {
            player.setVarbit(course.firstVarbit(rank.rank), 1)
        }
        if (best) {
            player.setVarbit(course.pbVarbit(rank.rank), ticks)
        }
        val name = blue(course.name)
        player.mes(
            if (achieved) "You have completed the $name and achieved the ${blue("${rank.name} rank")}." else "You have completed the $name."
        )
        player.mes("Time: ${blue(formatTicks(ticks))}${if (best) " (new personal best)" else ""}.")
        player.mes("Your ${course.name} completion count is: ${blue(count.toString())}")
        var xp = rank.xp
        if (firstTime) {
            xp += rank.bonusXp
            player.mes("You receive an additional ${blue("${"%,d".format(rank.bonusXp)} XP")} for reaching a new Barracuda rank!")
        }
        if (firstTime && rank.reward > 0) {
            CollectionLog.grant(player, rank.reward)
            val reward = ServerCacheManager.getItem(rank.reward)?.name ?: "a reward"
            player.mes("You receive a reward for reaching a new Barracuda rank: ${blue(reward)}!")
            // With no room it waits with Ralph ("Do I have any rewards to claim?").
            if (player.inv.freeSpace() > 0) {
                player.invAdd(player.inv, rank.reward, 1)
            }
        }
        if (achieved && rank.rank == MARLIN && course.paintChance > 0 && random.nextInt(course.paintChance) == 0) {
            givePaint(player)
        }
        clear(run)
        val boat = run.boat
        if (boats.boatOf(player) === boat) {
            val previous = boat.motion.moveMode
            boat.motion.moveMode = BoatMoveMode.Stopped
            if (previous != BoatMoveMode.Stopped) {
                BoatDeck.setClothOps(boat, set = false, TrimScript.canTrim(boat))
                BoatDeck.animateSails(boat, BoatDeck.sailState(previous), BoatDeck.sailState(BoatMoveMode.Stopped))
            }
            player.setVarbit(SailingScript.MOVE_MODE, SailingScript.MOVE_MODE_MOORED)
            player.setVarbit(SAIL_BUTTON_TOGGLED, 0)
            val start = course.start
            boats.moor(boat, BoatPlacement(start.fineX, start.fineZ, start.level, boat.motion.angle))
        }
        for (sound in SOUNDS_COMPLETE) {
            player.soundSynth(sound)
        }
        player.midiSong(MIDI)
        fade(player, out = false)
        player.statAdvance(SAILING, KegBonuses.sailingXp(player, xp))
        later(player, 1) {
            if (runs[player] == null) {
                player.setVarbit(SailingScript.MOVE_MODE, BoatMoveMode.Stopped.varValue)
                player.soundSynth(SOUND_UNMOOR)
                Cinematic.closeFadeOverlay(player, eventBus)
            }
        }
    }

    /** Into the pack, else the bank, else the trial masters keep it for "rewards to claim". */
    public fun givePaint(player: Player) {
        val paint = PAINT.asRSCM(RSCMType.OBJ)
        val name = ServerCacheManager.getItem(paint)?.name ?: "Barracuda paint"
        when {
            player.invAdd(player.inv, paint, 1).success -> {
                CollectionLog.grant(player, paint)
                player.mes("You receive a reward: ${blue(name)}!")
            }
            player.bankAdd(checkNotNull(ServerCacheManager.getItem(paint)), 1) == 1 -> {
                CollectionLog.grant(player, paint)
                player.mes("You receive a reward: ${blue(name)}! It has been sent to your bank.")
            }
            else -> {
                VarPlayerIntMapSetter.set(player, VARP_PAINT_OWED, player.vars[VARP_PAINT_OWED] + 1)
                // UNVERIFIED: no live capture of a paint reward with a full pack and bank.
                player.mes("You've earned ${blue(name)}, but have no room for it. Ask a trial master for your rewards.")
            }
        }
    }

    /** One paint the trial masters kept into [player]'s pack, if it has room: true when one was handed over. */
    public fun takeOwedPaint(player: Player): Boolean {
        if (player.vars[VARP_PAINT_OWED] <= 0) {
            return false
        }
        val paint = PAINT.asRSCM(RSCMType.OBJ)
        if (!player.invAdd(player.inv, paint, 1).success) {
            return false
        }
        VarPlayerIntMapSetter.set(player, VARP_PAINT_OWED, player.vars[VARP_PAINT_OWED] - 1)
        CollectionLog.grant(player, paint)
        return true
    }

    /* Leaving */

    /** Leaves the trial where the boat is: the reset menu's exit, or out of bounds too long. */
    public fun exit(run: TrialRun, text: String? = null) {
        run.finishing = true
        val player = run.player
        later(player, 1) {
            if (runs[player] === run) {
                closeHud(player)
                fade(player, out = true)
            }
        }
        later(player, 2) {
            if (runs[player] === run) {
                clear(run)
                text?.let(player::mes)
                player.midiSong(MIDI)
                fade(player, out = false)
            }
        }
        later(player, 4) { if (runs[player] == null) Cinematic.closeFadeOverlay(player, eventBus) }
    }

    /** An instant restart from the start (the reset button's op2, or the menu's yes). */
    public fun restart(run: TrialRun) {
        clear(run)
        start(run.player, run.rank.rank, restart = true, course = run.course)
    }

    /** The player left their boat (or it sank): the run ends where they are. */
    public fun left(player: Player) {
        runs[player]?.let { clear(it) }
    }

    public fun logout(player: Player) {
        runs[player]?.let { clear(it, packets = false) }
        val pending = scheduled.filter { it.player === player }
        scheduled.removeAll(pending.toSet())
        pending.filter { it.cleanup }.forEach { it.action() }
    }

    /** Clears the run's variables and HUD: on completion, an exit, leaving the boat or logging out. */
    public fun clear(run: TrialRun, packets: Boolean = true) {
        val player = run.player
        if (runs[player] === run) {
            runs.remove(player)
        }
        mechanicOf(run).end(run, packets)
        clearSpeed(run.boat.motion)
        if (!packets) {
            return
        }
        VarPlayerIntMapSetter.set(player, VARP_TIME_START, 0)
        VarPlayerIntMapSetter.set(player, VARP_TIME_GENERATED, 0)
        player.setVarbit(VARBIT_IN_TRIAL, 0)
        for (k in 0 until run.rank.supplies) {
            player.setVarbit(objectiveVarbit(k), 0)
        }
        player.setVarbit(run.course.masterStateVarbit, MASTER_READY)
        clearHint(player)
        closeHud(player)
    }

    /* The HUD, the hint arrow and the fades */

    public fun openHud(player: Player) {
        player.ifOpenOverlay(HUD, HUD_TARGET, eventBus)
        player.ifSetEvents(HUD_RESET, 0..1, IfEvent.Op1, IfEvent.Op2, IfEvent.Op3)
    }

    public fun closeHud(player: Player) {
        player.ifCloseOverlay(HUD, eventBus)
    }

    /**
     * The arrow over the trial's supply boat (the rum or toad boat), unless All Settings' "Barracuda
     * trials hint arrow" is off; the Gwenith Glide has none.
     */
    public fun sendHint(run: TrialRun) {
        val player = run.player
        val (key, height) = run.course.hint ?: return
        val ship = ships.ship(key) ?: return
        if (player.varbit(HINT_DISABLED) == 1) {
            return
        }
        player.setVarbit(CURRENT_HINT_ARROW, HINT_SLOT)
        player.client.write(HintArrow(HintArrow.WorldEntityHintArrow(ship.entity.index, height)))
    }

    public fun clearHint(player: Player) {
        player.setVarbit(CURRENT_HINT_ARROW, 0)
        MiscOutput.hintArrowReset(player)
    }

    /** A run's fade over 15 client cycles: out to black, or back in. */
    public fun fade(player: Player, out: Boolean) {
        if (out) {
            Cinematic.fadeOverlay(player, 0, FADE_OPAQUE, 0, 0, FADE_CYCLES, eventBus)
        } else {
            Cinematic.fadeOverlay(player, 0, 0, 0, FADE_OPAQUE, FADE_CYCLES, eventBus)
        }
    }

    public fun rootOf(run: TrialRun): CoordGrid = run.boat.entity.deckToRoot(run.player.coords)

    public fun throwTo(
        player: Player,
        spotanim: String,
        from: CoordGrid,
        to: CoordGrid,
        startHeight: Int = PROJ_START_HEIGHT,
        endHeight: Int = PROJ_END_HEIGHT,
        progress: Int = PROJ_PROGRESS,
    ) {
        player.projAnimSpecific(
            ProjAnim(
                spotanim = spotanim.asRSCM(RSCMType.SPOTANIM),
                startHeight = startHeight,
                endHeight = endHeight,
                startTime = 0,
                endTime = PROJ_CYCLES,
                angle = PROJ_ANGLE,
                progress = progress,
                sourceIndex = 0,
                targetIndex = 0,
                startCoord = from,
                endCoord = to,
            )
        )
    }

    /** The Tempor Tantrum's rum: one shipment at a time from the rum boat to Ralph's. */
    private val rum =
        object : TrialMechanic {
            override fun end(run: TrialRun, packets: Boolean) {
                if (run.holding) {
                    removeRumCrate(run.boat)
                    run.holding = false
                }
            }

            override fun hud(run: TrialRun): TrialHud = TrialHud(run.delivered, run.collected, if (run.holding) 1 else 0)

            override fun done(run: TrialRun): Boolean = run.delivered >= run.rank.objectives
        }

    public companion object {
        public const val SAILING: String = "stat.sailing"
        public const val PAINT: String = "obj.sailing_paint_barracuda"
        public const val VARP_PAINT_OWED: String = "varp.sailing_bt_paint_owed"
        public const val VARP_COUPON_OWED: String = "varp.sailing_bt_coupon_owed"
        private const val MARLIN = 3

        public const val VARP_TRIAL_DATA: String = "varp.sailing_bt_trial_data_if"
        public const val VARP_TIME_GENERATED: String = "varp.sailing_bt_time_generated"
        public const val VARP_TIME_START: String = "varp.sailing_bt_time_start"
        public const val VARP_COMPLETED: String = "varp.sailing_bt_trial_tempor_tantrum_completed"
        public const val VARBIT_IN_TRIAL: String = "varbit.sailing_bt_in_trial"
        public const val VARBIT_MASTER_STATE: String = "varbit.sailing_bt_tempor_tantrum_master_state"
        public const val VARBIT_PREVIOUS: String = "varbit.sailing_bt_tempor_tantrum_previous_attempt"
        public const val VARBIT_BARRACUDA_INTRO: String = "varbit.sailing_bt_barracuda_intro"
        public const val VARBIT_WHIRLPOOL: String = "varbit.sailing_bt_tempor_tantrum_collected_whirlpool_surprise"
        public const val VARBIT_KEY_USED: String = "varbit.sailing_bt_stormy_key_used"
        public const val HINT_DISABLED: String = "varbit.sailing_barracuda_trials_hintarrow_disabled"
        public const val CURRENT_HINT_ARROW: String = "varbit.current_hint_arrow"
        public const val SAIL_BUTTON_TOGGLED: String = "varbit.sailing_sidepanel_sail_button_toggled"

        /** master_state: before the intro (Talk-to only), ready (its trial ops), during a run (no ops). */
        public const val MASTER_READY: Int = 1
        public const val MASTER_IN_TRIAL: Int = 2

        public fun objectiveVarbit(k: Int): String = VARBIT_BT_OBJECTIVE.getValue("$k")

        /** The most lost supplies any trial has (the Gwenith Glide's 96). */
        public const val MAX_OBJECTIVES: Int = 96

        public fun firstVarbit(rank: Int): String = TemporTantrum.COURSE.firstVarbit(rank)

        public fun pbVarbit(rank: Int): String = TemporTantrum.COURSE.pbVarbit(rank)

        /** Each trial's Swordfish key's "used" varbit, set once it has opened its chest. */
        public val KEY_USED: Map<String, String> =
            mapOf(
                TemporTantrum.KEY to "varbit.sailing_bt_stormy_key_used",
                JubblyJive.KEY to "varbit.sailing_bt_fetid_key_used",
                GwenithGlide.KEY to "varbit.sailing_bt_serrated_key_used",
            )

        public const val HUD: String = "interface.sailing_bt_hud"
        public const val HUD_TARGET: String = "component.toplevel_osrs_stretch:overlay_hud"
        public const val HUD_RESET: String = "component.sailing_bt_hud:bt_btn_reset_click"
        public const val SCRIPT_HUD_UPDATE: Int = 8605

        public const val MIDI: String = "midi.barracuda_trials"
        public const val MUSIC_ROW: String = "dbrow.music_barracuda_trials"

        public const val RUM_CRATE: String = "loc.sailing_bt_tempor_tantrum_rum_shipment"
        public const val RUM_CRATE_X: Int = 4
        public const val RUM_CRATE_Z: Int = 4
        public const val RUM_CRATE_LEVEL: Int = 1
        public const val RUM_CRATE_SHAPE: Int = 22
        public const val RUM_CRATE_ANGLE: Int = 2
        public const val CRATE_DELAY: Int = 2

        public const val SOUND_COLLECT: String = "synth.barracuda_collect_rum_03"
        public const val SOUND_DELIVER: String = "synth.barracuda_deliver_rum_01"
        public const val SOUND_CRATE: String = "synth.barracuda_trials_collect_crate_03"
        public const val SOUND_UNMOOR: String = "synth.sailing_sail_luffing_01"
        public val SOUNDS_COMPLETE: List<String> = listOf("synth.sailing_sail_full_to_down_01", "synth.found_gem")

        public const val PROJ_RUM: String = "spotanim.sailing_bt_rum_proj"
        public const val PROJ_CRATE: String = "spotanim.sailing_bt_crate_spot"
        private const val PROJ_START_HEIGHT = 5
        private const val PROJ_END_HEIGHT = 32
        private const val PROJ_CYCLES = 60
        private const val PROJ_ANGLE = 30
        private const val PROJ_PROGRESS = 10

        /** current_hint_arrow is 6 while the trial's arrow is up (rsprox). */
        public const val HINT_SLOT: Int = 6
        public const val OUT_OF_BOUNDS_TICKS: Int = 17
        public const val PICKUP_RANGE: Int = 4
        private const val PATH_SAMPLES = 4

        /** Farther than any boat sails in a tick (8 tiles). */
        private const val MAX_STEP = 8 * 128
        private const val FADE_CYCLES = 15
        private const val FADE_OPAQUE = 255

        /** The tiles the boat's centre passed this tick. */
        public fun pathTiles(fromX: Int, fromZ: Int, toX: Int, toZ: Int): List<CoordGrid> {
            // A teleport (a Gwenith Glide portal, a mooring) passes nothing on its way.
            if (maxOf(abs(toX - fromX), abs(toZ - fromZ)) > MAX_STEP) {
                return listOf(CoordGrid(Math.floorDiv(toX, BoatMotion.FINE_PER_TILE), Math.floorDiv(toZ, BoatMotion.FINE_PER_TILE), 0))
            }
            return (0..PATH_SAMPLES).map { i ->
                val x = fromX + (toX - fromX).toDouble() * i / PATH_SAMPLES
                val z = fromZ + (toZ - fromZ).toDouble() * i / PATH_SAMPLES
                CoordGrid(floor(x / BoatMotion.FINE_PER_TILE).toInt(), floor(z / BoatMotion.FINE_PER_TILE).toInt(), 0)
            }
        }

        public fun blue(text: String): String = "<col=0090bc>$text</col>"

        /** "4:28.80": ticks as the completion message shows them, at 0.6 seconds a tick. */
        public fun formatTicks(ticks: Int): String {
            val hundredths = ticks * 60
            val minutes = hundredths / 6000
            val seconds = (hundredths % 6000) / 100
            val fraction = hundredths % 100
            return "$minutes:${seconds.toString().padStart(2, '0')}.${fraction.toString().padStart(2, '0')}"
        }

        /** Whatever a course put on the boat's speed goes at a run's start and end. */
        public fun clearSpeed(motion: BoatMotion) {
            motion.speedBonuses.clear()
            motion.speedLimits.clear()
            motion.bursts.clear()
        }
    }
}

private val VARBIT_BT_OBJECTIVE: Map<String, String> =
    mapOf(
        "0" to "varbit.sailing_bt_objective0",
        "1" to "varbit.sailing_bt_objective1",
        "2" to "varbit.sailing_bt_objective2",
        "3" to "varbit.sailing_bt_objective3",
        "4" to "varbit.sailing_bt_objective4",
        "5" to "varbit.sailing_bt_objective5",
        "6" to "varbit.sailing_bt_objective6",
        "7" to "varbit.sailing_bt_objective7",
        "8" to "varbit.sailing_bt_objective8",
        "9" to "varbit.sailing_bt_objective9",
        "10" to "varbit.sailing_bt_objective10",
        "11" to "varbit.sailing_bt_objective11",
        "12" to "varbit.sailing_bt_objective12",
        "13" to "varbit.sailing_bt_objective13",
        "14" to "varbit.sailing_bt_objective14",
        "15" to "varbit.sailing_bt_objective15",
        "16" to "varbit.sailing_bt_objective16",
        "17" to "varbit.sailing_bt_objective17",
        "18" to "varbit.sailing_bt_objective18",
        "19" to "varbit.sailing_bt_objective19",
        "20" to "varbit.sailing_bt_objective20",
        "21" to "varbit.sailing_bt_objective21",
        "22" to "varbit.sailing_bt_objective22",
        "23" to "varbit.sailing_bt_objective23",
        "24" to "varbit.sailing_bt_objective24",
        "25" to "varbit.sailing_bt_objective25",
        "26" to "varbit.sailing_bt_objective26",
        "27" to "varbit.sailing_bt_objective27",
        "28" to "varbit.sailing_bt_objective28",
        "29" to "varbit.sailing_bt_objective29",
        "30" to "varbit.sailing_bt_objective30",
        "31" to "varbit.sailing_bt_objective31",
        "32" to "varbit.sailing_bt_objective32",
        "33" to "varbit.sailing_bt_objective33",
        "34" to "varbit.sailing_bt_objective34",
        "35" to "varbit.sailing_bt_objective35",
        "36" to "varbit.sailing_bt_objective36",
        "37" to "varbit.sailing_bt_objective37",
        "38" to "varbit.sailing_bt_objective38",
        "39" to "varbit.sailing_bt_objective39",
        "40" to "varbit.sailing_bt_objective40",
        "41" to "varbit.sailing_bt_objective41",
        "42" to "varbit.sailing_bt_objective42",
        "43" to "varbit.sailing_bt_objective43",
        "44" to "varbit.sailing_bt_objective44",
        "45" to "varbit.sailing_bt_objective45",
        "46" to "varbit.sailing_bt_objective46",
        "47" to "varbit.sailing_bt_objective47",
        "48" to "varbit.sailing_bt_objective48",
        "49" to "varbit.sailing_bt_objective49",
        "50" to "varbit.sailing_bt_objective50",
        "51" to "varbit.sailing_bt_objective51",
        "52" to "varbit.sailing_bt_objective52",
        "53" to "varbit.sailing_bt_objective53",
        "54" to "varbit.sailing_bt_objective54",
        "55" to "varbit.sailing_bt_objective55",
        "56" to "varbit.sailing_bt_objective56",
        "57" to "varbit.sailing_bt_objective57",
        "58" to "varbit.sailing_bt_objective58",
        "59" to "varbit.sailing_bt_objective59",
        "60" to "varbit.sailing_bt_objective60",
        "61" to "varbit.sailing_bt_objective61",
        "62" to "varbit.sailing_bt_objective62",
        "63" to "varbit.sailing_bt_objective63",
        "64" to "varbit.sailing_bt_objective64",
        "65" to "varbit.sailing_bt_objective65",
        "66" to "varbit.sailing_bt_objective66",
        "67" to "varbit.sailing_bt_objective67",
        "68" to "varbit.sailing_bt_objective68",
        "69" to "varbit.sailing_bt_objective69",
        "70" to "varbit.sailing_bt_objective70",
        "71" to "varbit.sailing_bt_objective71",
        "72" to "varbit.sailing_bt_objective72",
        "73" to "varbit.sailing_bt_objective73",
        "74" to "varbit.sailing_bt_objective74",
        "75" to "varbit.sailing_bt_objective75",
        "76" to "varbit.sailing_bt_objective76",
        "77" to "varbit.sailing_bt_objective77",
        "78" to "varbit.sailing_bt_objective78",
        "79" to "varbit.sailing_bt_objective79",
        "80" to "varbit.sailing_bt_objective80",
        "81" to "varbit.sailing_bt_objective81",
        "82" to "varbit.sailing_bt_objective82",
        "83" to "varbit.sailing_bt_objective83",
        "84" to "varbit.sailing_bt_objective84",
        "85" to "varbit.sailing_bt_objective85",
        "86" to "varbit.sailing_bt_objective86",
        "87" to "varbit.sailing_bt_objective87",
        "88" to "varbit.sailing_bt_objective88",
        "89" to "varbit.sailing_bt_objective89",
        "90" to "varbit.sailing_bt_objective90",
        "91" to "varbit.sailing_bt_objective91",
        "92" to "varbit.sailing_bt_objective92",
        "93" to "varbit.sailing_bt_objective93",
        "94" to "varbit.sailing_bt_objective94",
        "95" to "varbit.sailing_bt_objective95",
    )

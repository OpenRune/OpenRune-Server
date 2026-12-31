package org.rsmod.content.skills.sailing.barracuda

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.MoveRestrict
import dev.openrune.types.NpcMode
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.content.skills.sailing.Boat
import org.rsmod.content.skills.sailing.setVarbit
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.worldentity.DeckLoc

/** A Jubbly Jive run's toads, outcrops and jubblies. */
public class JubblyState(swordfish: Boolean) {
    /** Toads in hand. */
    public var toads: Int = 0

    /** Each outcrop's state: 0 unused, 1 free, 2 toad waiting, 3 jubbly. */
    public val pillars: IntArray = IntArray(PILLAR_COUNT) { if (swordfish && it < SWORDFISH_UNUSED) 0 else 1 }

    /** Outcrops a toad is flying to. */
    public val pending: MutableSet<Int> = HashSet()

    /** The outcrop the jubbly is on, and since when. */
    public var at: Int = FIRST_JUBBLY
    public var since: Int = 0
    public var lured: Int = 0

    /** When the toad on each outcrop landed. */
    public val landed: IntArray = IntArray(PILLAR_COUNT)

    internal val timers = ArrayList<Pair<Int, () -> Unit>>()
    internal val birdOn = HashMap<Int, Npc>()
    internal val birds = HashSet<Npc>()

    /** The HUD's outcrop string: each outcrop's state and a `|`, a toad in flight shown as waiting. */
    public fun pillarString(): String = pillars.indices.joinToString("") { n -> "${if (n in pending) 2 else pillars[n]}|" }

    public companion object {
        public const val PILLAR_COUNT: Int = 8
        public const val SWORDFISH_UNUSED: Int = 3
        public const val FIRST_JUBBLY: Int = 3
    }
}

/**
 * - Balloon toads come from the pile on the toad boat (Collect-from): 4 at Unranked and Swordfish,
 *   12 at Shark, 9 at Marlin. "You collect four balloon toads. Time to lure some jubblies!" (a
 *   refill: "You collect five balloon toads. You now have nine in total. ..."), the toads thrown to
 *   the player and onto the deck 2 ticks later; full: "You already have enough balloon toads!"
 * - Launch-toad-at on a free outcrop up to 18 tiles from the boat: "You throw a balloon toad onto
 *   the outcrop in an attempt to lure a jubbly.", landing 2 ticks later. Again before it lands:
 *   "There is already a balloon toad on that outcrop!"; none left: "You don't have any balloon
 *   toads to throw!" The last one thrown, the arrow points back at the toad boat.
 * - The jubbly starts on outcrop 3 and hops to the next outcrop once a toad has waited there 2
 *   ticks, after at least 11 ticks where it is (checked every 2 ticks). Reaching outcrop 7, beside
 *   Gurtob, is a lure: "You successfully lure a jubbly to Gurtob (k/N)!"; the next jubbly appears on
 *   outcrop 0 at once, and outcrop 7 is free again 7 ticks later.
 * - The bird, a tick after a hop: the old one turns to the next outcrop, flies up with "Rawk!" and
 *   is gone 3 ticks later; the new one lands with "Sqwark!" and gobbles 3 ticks later. Ours: the
 *   birds are seen by everyone, not only the player luring them.
 */
@Singleton
public class JubblyMechanic
@Inject
constructor(
    private val trials: BarracudaTrials,
    private val ships: BarracudaShips,
    private val npcRepo: NpcRepository,
    private val clock: MapClock,
) : TrialMechanic {
    init {
        trials.register(JubblyJive.KEY, this)
    }

    public fun stateOf(run: TrialRun): JubblyState? = run.state as? JubblyState

    override fun start(run: TrialRun) {
        end(run, packets = false)
        val state = JubblyState(swordfish = run.rank.rank == SWORDFISH)
        state.since = clock.cycle
        run.state = state
        for (n in state.pillars.indices) {
            setPillar(run, state, n, state.pillars[n])
        }
        setPillar(run, state, JubblyState.FIRST_JUBBLY, JUBBLY)
        spawnBird(state, JubblyState.FIRST_JUBBLY, flyDown = false)
    }

    override fun tick(run: TrialRun) {
        val state = stateOf(run) ?: return
        runTimers(state)
        if (trials.runOf(run.player) === run) {
            hop(run, state)
        }
    }

    override fun finishing(run: TrialRun) {
        stateOf(run)?.let { runTimers(it) }
    }

    override fun end(run: TrialRun, packets: Boolean) {
        val state = stateOf(run) ?: return
        run.state = null
        state.timers.clear()
        val birds = state.birds.toList()
        state.birds.clear()
        state.birdOn.clear()
        if (packets) {
            // The birds go a few ticks on (rsprox: the last lure's bird at the completion's +4).
            trials.cleanupLater(run.player, LAST_BIRD_TICKS) { birds.forEach { removeBird(it) } }
        } else {
            birds.forEach { removeBird(it) }
        }
        if (state.toads > 0) {
            deckToads(run.boat, place = false)
        }
        if (packets) {
            for (n in 0 until JubblyState.PILLAR_COUNT) {
                run.player.setVarbit(JubblyJive.pillarVarbit(n), 0)
            }
        }
    }

    override fun hud(run: TrialRun): TrialHud {
        val state = stateOf(run) ?: return TrialHud()
        return TrialHud(state.lured, state.toads, if (state.toads > 0) 1 else 0, state.pillarString())
    }

    override fun done(run: TrialRun): Boolean = (stateOf(run)?.lured ?: 0) >= run.rank.objectives

    /* The toads */

    /** Collect-from on the toad pile. */
    public fun collect(player: Player) {
        val run = trials.runOf(player)?.takeIf { it.course === JubblyJive.COURSE && !it.finishing } ?: return
        val state = stateOf(run) ?: return
        val full = JubblyJive.TOADS_BY_RANK[run.rank.rank]
        if (state.toads >= full) {
            player.mes(FULL)
            return
        }
        val added = full - state.toads
        val refill = state.toads > 0
        state.toads = full
        player.mes(
            if (refill) {
                "<col=3366ff>You collect ${word(added)} balloon toads. You now have ${word(full)} in total. Time to lure " +
                    "some jubblies!</col>"
            } else {
                "<col=3366ff>You collect ${word(added)} balloon toads. Time to lure some jubblies!</col>"
            }
        )
        player.soundSynth(SOUND_COLLECT)
        trials.clearHint(player)
        ships.ship(JubblyJive.TOAD_BOAT.key)?.let { trials.throwTo(player, PROJ_TOAD, it.root, trials.rootOf(run)) }
        if (!refill) {
            later(state, LAND_TICKS) {
                if (trials.runOf(player) === run && state.toads > 0) deckToads(run.boat, place = true)
            }
        }
    }

    /** Launch-toad-at on outcrop [n]. */
    public fun throwToad(player: Player, n: Int) {
        val run = trials.runOf(player)?.takeIf { it.course === JubblyJive.COURSE && !it.finishing } ?: return
        val state = stateOf(run) ?: return
        if (state.toads <= 0) {
            player.mes(NO_TOADS)
            return
        }
        if (state.pillars[n] != FREE || n in state.pending) {
            player.mes(TOAD_WAITING)
            return
        }
        state.toads--
        state.pending += n
        player.mes(THROWN)
        player.soundSynth(SOUND_THROW)
        val pillar = JubblyJive.PILLARS[n]
        trials.throwTo(
            player,
            PROJ_TOAD,
            trials.rootOf(run),
            pillar.landing,
            startHeight = pillar.startHeight / 4,
            endHeight = pillar.endHeight / 4,
            progress = pillar.progress,
        )
        later(state, LAND_TICKS) {
            state.pending -= n
            if (trials.runOf(player) !== run || state.pillars[n] != FREE) return@later
            setPillar(run, state, n, TOAD)
            state.landed[n] = clock.cycle
        }
        if (state.toads == 0) {
            deckToads(run.boat, place = false)
            trials.sendHint(run)
        }
    }

    private fun deckToads(boat: Boat, place: Boolean) {
        if (place) {
            boat.entity.setDeckLoc(
                DeckLoc(JubblyJive.DECK_TOADS.asRSCM(RSCMType.LOC), DECK_X, DECK_Z, DECK_LEVEL, DECK_SHAPE, DECK_ANGLE)
            )
        } else {
            boat.entity.removeDeckLoc(DECK_X, DECK_Z, DECK_LEVEL, DeckLoc.layerOf(DECK_SHAPE))
        }
    }

    /** Whether the boat carries the toads on its deck. */
    public fun toadsOnDeck(boat: Boat): Boolean =
        boat.entity.deckLocs.any { it.x == DECK_X && it.z == DECK_Z && it.id == JubblyJive.DECK_TOADS.asRSCM(RSCMType.LOC) }

    /* The jubbly */

    private fun hop(run: TrialRun, state: JubblyState) {
        val stay = clock.cycle - state.since
        if (stay < MIN_STAY || (stay - MIN_STAY) % CHECK_TICKS != 0) {
            return
        }
        val next = state.at + 1
        if (next > LURE_PILLAR || state.pillars[next] != TOAD) {
            return
        }
        if (clock.cycle - state.landed[next] < TOAD_WAIT) {
            return
        }
        val from = state.at
        setPillar(run, state, from, FREE)
        setPillar(run, state, next, JUBBLY)
        later(state, 1) {
            flyAway(state, from, next)
            spawnBird(state, next, flyDown = true)
        }
        state.at = next
        state.since = clock.cycle
        if (next == LURE_PILLAR) {
            lure(run, state)
        }
    }

    private fun lure(run: TrialRun, state: JubblyState) {
        val player = run.player
        state.lured++
        val required = run.rank.objectives
        player.mes(
            if (required > 1) {
                "<col=3366ff>You successfully lure a jubbly to Gurtob (${state.lured}/$required)!</col>"
            } else {
                "<col=3366ff>You successfully lure a jubbly to Gurtob!</col>"
            }
        )
        later(state, PILLAR_RESET_TICKS) {
            if (trials.runOf(player) !== run || state.pillars[LURE_PILLAR] != JUBBLY) return@later
            setPillar(run, state, LURE_PILLAR, FREE)
            later(state, 1) { flyAway(state, LURE_PILLAR, null) }
        }
        if (state.lured >= required) {
            return
        }
        // The next jubbly appears on the first outcrop at once.
        setPillar(run, state, 0, JUBBLY)
        state.at = 0
        state.since = clock.cycle
        later(state, 1) { spawnBird(state, 0, flyDown = true) }
    }

    private fun setPillar(run: TrialRun, state: JubblyState, n: Int, value: Int) {
        state.pillars[n] = value
        run.player.setVarbit(JubblyJive.pillarVarbit(n), value)
    }

    /* The birds */

    private fun spawnBird(state: JubblyState, n: Int, flyDown: Boolean) {
        val type = ServerCacheManager.getNpc(JubblyJive.BIRD.asRSCM(RSCMType.NPC)) ?: return
        val bird = Npc(type, JubblyJive.PILLARS[n].bird)
        bird.mode = NpcMode.None
        bird.moveRestrict = MoveRestrict.NoClip
        if (runCatching { npcRepo.add(bird, Int.MAX_VALUE) }.isFailure) {
            return
        }
        if (flyDown) {
            bird.anim(SEQ_FLY_DOWN)
            bird.say("Sqwark!")
            later(state, GOBBLE_TICKS) { if (bird.isSlotAssigned) bird.say("*Gobble*") }
        }
        state.birdOn[n] = bird
        state.birds += bird
    }

    private fun flyAway(state: JubblyState, n: Int, toward: Int?) {
        val bird = state.birdOn.remove(n) ?: return
        toward?.let { bird.faceSquare(JubblyJive.PILLARS[it].bird) }
        bird.anim(SEQ_FLY_UP)
        bird.say("Rawk!")
        later(state, BIRD_GONE_TICKS) {
            removeBird(bird)
            state.birds -= bird
        }
    }

    private fun removeBird(bird: Npc) {
        if (bird.isSlotAssigned) {
            runCatching { npcRepo.del(bird, Int.MAX_VALUE) }
        }
    }

    /** The birds on [run]'s outcrops (for tests). */
    public fun birds(run: TrialRun): Collection<Npc> = stateOf(run)?.birds ?: emptyList()

    /* Timers */

    private fun later(state: JubblyState, ticks: Int, action: () -> Unit) {
        state.timers += (clock.cycle + ticks) to action
    }

    private fun runTimers(state: JubblyState) {
        if (state.timers.isEmpty()) {
            return
        }
        val due = state.timers.filter { it.first <= clock.cycle }
        state.timers.removeAll(due.toSet())
        due.forEach { it.second() }
    }

    private fun word(n: Int): String = WORDS.getOrElse(n) { n.toString() }

    public companion object {
        public const val SWORDFISH: Int = 1
        public const val UNUSED: Int = 0
        public const val FREE: Int = 1
        public const val TOAD: Int = 2
        public const val JUBBLY: Int = 3

        public const val LURE_PILLAR: Int = 7
        public const val LAND_TICKS: Int = 2
        public const val MIN_STAY: Int = 11
        public const val CHECK_TICKS: Int = 2
        public const val TOAD_WAIT: Int = 2
        public const val PILLAR_RESET_TICKS: Int = 7
        private const val GOBBLE_TICKS = 3
        private const val BIRD_GONE_TICKS = 3
        private const val LAST_BIRD_TICKS = 4

        /** From the player's own deck to an outcrop. */
        public const val THROW_REACH: Int = 18

        public const val FULL: String = "<col=ff3045>You already have enough balloon toads!"
        public const val NO_TOADS: String = "<col=ff3045>You don't have any balloon toads to throw!"
        public const val TOAD_WAITING: String = "<col=ff3045>There is already a balloon toad on that outcrop!"
        public const val THROWN: String = "You throw a balloon toad onto the outcrop in an attempt to lure a jubbly."

        private const val SOUND_COLLECT = "synth.barracuda_collect_rum_03"
        private const val SOUND_THROW = "synth.bt_jubby_jive_toad_throw_02"
        private const val PROJ_TOAD = "spotanim.sailing_bt_toad_proj"
        private const val SEQ_FLY_DOWN = "seq.jubbly_update_fly_down"
        private const val SEQ_FLY_UP = "seq.jubbly_update_fly_up"

        /** The toads on the player's deck (rsprox: skiff). */
        public const val DECK_X: Int = 4
        public const val DECK_Z: Int = 4
        public const val DECK_LEVEL: Int = 1
        public const val DECK_SHAPE: Int = 22
        public const val DECK_ANGLE: Int = 2

        private val WORDS =
            listOf("zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve")
    }
}

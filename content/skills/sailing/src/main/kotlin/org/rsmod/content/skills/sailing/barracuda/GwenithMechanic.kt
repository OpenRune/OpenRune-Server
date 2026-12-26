package org.rsmod.content.skills.sailing.barracuda

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import kotlin.math.abs
import org.rsmod.api.player.cinematic.Cinematic
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.output.spam
import org.rsmod.api.player.output.spotanimMapPrivate
import org.rsmod.api.player.ui.ifCloseOverlay
import org.rsmod.api.player.ui.ifOpenFullOverlay
import org.rsmod.content.skills.sailing.Boat
import org.rsmod.content.skills.sailing.BoatPlacement
import org.rsmod.content.skills.sailing.SailingBoats
import org.rsmod.content.skills.sailing.WindCatcher
import org.rsmod.content.skills.sailing.setVarbit
import org.rsmod.content.skills.sailing.varbit
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Player

/** A Gwenith Glide run's crystals: the clans its rank needs and those imbued so far, in order. */
public class GwenithState(public val clans: List<String>) {
    public val imbued: LinkedHashSet<String> = LinkedHashSet()

    /** The HUD's "1|0|0|": each clan's crystal in the ranks' order. */
    public fun crystalString(): String = clans.joinToString("") { "${if (it in imbued) 1 else 0}|" }
}

/**
 * - Each clan's crystal by Gwyna has a pair of portals beside it; both send the boat to the same
 *   place far out. That clan's return portal sends it back, beside the other portal of the pair it
 *   last left through, and imbues the crystal if the rank needs it: "You imbue the Crystal of X
 *   (k/N)!". The portals work for any boat on the course; only a run imbues.
 * - A portal at T: the imbue, the HUD closed, the portal effect (the GotR overlay in the clan's
 *   colour, or a fade with colourful fade effects off) and its sound; T+1 "The boat is sucked
 *   through the portal and sent somewhere else.", the boat sent to the exit with a new heading and a
 *   burst of speed; T+5 the effect closed and the HUD back. The last crystal of a three-crystal rank
 *   sends the boat to the start instead.
 * - The ranks need the clans in order: Ithell, Amlodd, Cadarn (Unranked, Swordfish), Crwys, Hefin
 *   (Shark), Iorwerth, Meilyr, Trahaearn (Marlin).
 * - Crystal motes: "The crystal mote grants both a small burst of speed as well as a wind mote.",
 *   its spotanim and sound, and a wind mote for an activated wind catcher; again 6 ticks later.
 * clans, the bursts' size and length, and a mote's reach (3).
 */
@Singleton
public class GwenithMechanic
@Inject
constructor(
    private val trials: BarracudaTrials,
    private val boats: SailingBoats,
    private val resonance: ResonanceCrystals,
    private val clock: MapClock,
    private val eventBus: EventBus,
) : TrialMechanic {
    private class Portal(val loc: CourseLoc, val pair: PortalPair?, val member: Int, val back: ReturnPortal?)

    /** Per boat on the course. */
    private class Waters(var lastX: Int, var lastZ: Int) {
        var portalAt: Int = Int.MIN_VALUE / 2
        var lastOut: Pair<String, Int>? = null

        /** The boat's last speed under way, so a portal can't leave it starting from rest. */
        var speed: Int = 0
        val bursts = HashMap<String, Int>()
        val motes = HashMap<Int, Int>()
    }

    private val waters = HashMap<Boat, Waters>()

    private val portals: List<Portal> by lazy {
        val found = ArrayList<Portal>()
        for (loc in CourseLocs.locs(GwenithGlide.KEY, "portal")) {
            for (pair in GwenithGlide.PORTAL_PAIRS) {
                val member = pair.portals.indexOf(loc.southWest)
                if (member >= 0) found += Portal(loc, pair, member, null)
            }
            GwenithGlide.RETURN_PORTALS.firstOrNull { it.at == loc.southWest }?.let { found += Portal(loc, null, 0, it) }
        }
        found
    }

    private val motes: List<CourseLoc> by lazy { CourseLocs.locs(GwenithGlide.KEY, "mote") }

    init {
        trials.register(GwenithGlide.KEY, this)
        resonance.burst = { burst(it, BURST_CRYSTALS) }
    }

    public fun stateOf(run: TrialRun): GwenithState? = run.state as? GwenithState

    override fun start(run: TrialRun) {
        val clans = GwenithGlide.CLANS.take(run.rank.objectives)
        run.state = GwenithState(clans)
        // Live sends the later ranks' clans first: Marlin's last three, Shark's two, then the first three.
        val order = clans.drop(5) + clans.drop(3).take(2) + clans.take(3)
        for (clan in order) run.player.setVarbit(GwenithGlide.crystalVarbit(clan), 1)
        resonance.clear(run.boat, ResonanceCrystals.By.Gone)
    }

    override fun end(run: TrialRun, packets: Boolean) {
        val state = stateOf(run) ?: return
        resonance.reset(run, packets)
        if (packets) {
            for (clan in state.clans) run.player.setVarbit(GwenithGlide.crystalVarbit(clan), 0)
        }
    }

    override fun hud(run: TrialRun): TrialHud {
        val state = stateOf(run) ?: return TrialHud()
        return TrialHud(state.imbued.size, 0, 0, state.crystalString())
    }

    override fun done(run: TrialRun): Boolean = (stateOf(run)?.imbued?.size ?: 0) >= run.rank.objectives

    /** The run a portal counts for: the player's Gwenith Glide run, once under way. */
    private fun runFor(player: Player): TrialRun? =
        trials.runOf(player)?.takeIf { it.course === GwenithGlide.COURSE && it.state is GwenithState && !it.finishing }

    /* Every tick: each boat on the course, its bursts, portals and motes. */

    public fun tick() {
        val now = clock.cycle
        for (boat in boats.all.toList()) {
            val motion = boat.motion
            if (!GwenithGlide.COURSE.inBounds(motion.tileX, motion.tileZ) || boats.boatAboard(boat.owner) !== boat) {
                waters.remove(boat)?.let { state -> state.bursts.keys.forEach { motion.bursts.remove(it) } }
                continue
            }
            val state = waters.getOrPut(boat) { Waters(motion.fineX, motion.fineZ) }
            if (motion.velocity != 0) state.speed = motion.velocity
            for ((kind, until) in state.bursts.toList()) {
                if (until > now) continue
                state.bursts.remove(kind)
                motion.bursts.remove(kind)
            }
            // A run's boat waits moored until its timer starts.
            val run = trials.runOf(boat.owner)
            if (run != null && !run.timing) {
                state.lastX = motion.fineX
                state.lastZ = motion.fineZ
                continue
            }
            val tiles = BarracudaTrials.pathTiles(state.lastX, state.lastZ, motion.fineX, motion.fineZ)
            if (now - state.portalAt >= PORTAL_WAIT) {
                portals.firstOrNull { portal -> tiles.any { portal.loc.near(it, PORTAL_REACH) } }?.let { enter(boat, state, it) }
            }
            motes(boat, state, tiles)
            state.lastX = motion.fineX
            state.lastZ = motion.fineZ
        }
        waters.keys.retainAll(boats.all.toSet())
    }

    private fun burst(boat: Boat, kind: String) {
        val (speed, ticks) = BURSTS.getValue(kind)
        val key = "gwenith:$kind"
        boat.motion.bursts[key] = speed
        waters.getOrPut(boat) { Waters(boat.motion.fineX, boat.motion.fineZ) }.bursts[key] = clock.cycle + ticks
    }

    /** Through a portal: where it sends the boat, and on a run the imbue if it's a return portal the rank needs. */
    private fun enter(boat: Boat, state: Waters, portal: Portal) {
        val player = boat.owner
        val running = runFor(player)
        state.portalAt = clock.cycle
        // The boat comes out the other side as fast as it went in, even if it touched the portal's rim.
        val speed = state.speed
        var exit: BoatPlacement
        val clan: String?
        val pair = portal.pair
        if (pair != null) {
            clan = pair.clan
            exit = pair.exits[portal.member]
            if (clan != null) state.lastOut = clan to portal.member
        } else {
            val back = checkNotNull(portal.back)
            clan = back.clan
            val member = state.lastOut?.takeIf { it.first == clan }?.second ?: back.default
            exit = back.exits[member]
            val run = running
            val crystals = run?.let(::stateOf)
            if (run != null && crystals != null && clan in crystals.clans && clan !in crystals.imbued) {
                crystals.imbued += clan
                player.setVarbit(GwenithGlide.crystalVarbit(clan), 0)
                val name = clan.replaceFirstChar { it.uppercase() }
                player.mes("<col=3366ff>You imbue the Crystal of $name (${crystals.imbued.size}/${crystals.clans.size})!</col>")
                if (crystals.imbued.size == crystals.clans.size) {
                    if (crystals.clans.size <= SHORT_RANK) exit = GwenithGlide.START
                    if (run.remaining.isEmpty()) trials.finish(run)
                }
            }
        }
        if (running != null) trials.closeHud(player)
        portalEffect(player, clan, trials, eventBus)
        player.soundSynth(SOUND_PORTAL)
        trials.later(player, 1) {
            if (boats.boatAboard(player) !== boat) return@later
            player.spam(SUCKED)
            boats.teleport(boat, exit)
            if (abs(boat.motion.velocity) < abs(speed)) boat.motion.velocity = speed
            burst(boat, BURST_PORTAL)
        }
        trials.later(player, EFFECT_TICKS) {
            player.ifCloseOverlay(OVERLAY, eventBus)
            if (running != null && runFor(player) === running) trials.openHud(player)
        }
    }

    private fun motes(boat: Boat, state: Waters, tiles: List<org.rsmod.map.CoordGrid>) {
        val now = clock.cycle
        val player = boat.owner
        for ((i, mote) in motes.withIndex()) {
            if ((state.motes[i] ?: Int.MIN_VALUE) > now || tiles.none { mote.near(it, MOTE_REACH) }) {
                continue
            }
            state.motes[i] = now + MOTE_WAIT
            if (!WindCatcher.addCrystalMote(player, boat, showStored = true)) {
                continue
            }
            player.mes(MOTE_MESSAGE)
            player.spotanimMapPrivate(SPOT_MOTE.asRSCM(RSCMType.SPOTANIM), mote.southWest, MOTE_HEIGHT)
            player.soundSynth(SOUND_MOTE)
            burst(boat, BURST_MOTE)
        }
    }

    public companion object {
        private fun effectsOff(player: Player): Boolean = player.varbit(EFFECTS_OFF) == 1

        /** A portal's full screen effect, or a fade with the effects off; the overlay closes later. */
        public fun portalEffect(player: Player, clan: String?, trials: BarracudaTrials, eventBus: EventBus) {
            if (effectsOff(player)) {
                trials.fade(player, out = true)
                trials.later(player, 2) { trials.fade(player, out = false) }
                trials.later(player, EFFECT_TICKS - 1) { Cinematic.closeFadeOverlay(player, eventBus) }
                return
            }
            val colour = clan?.let { GwenithGlide.PORTAL_COLOURS[it] } ?: GwenithGlide.DEFAULT_COLOUR
            player.ifOpenFullOverlay(OVERLAY, eventBus)
            player.runClientScript(SCRIPT_PORTAL.asRSCM(RSCMType.CLIENTSCRIPT), PORTAL_MODEL, colour)
            trials.later(player, 2) { player.runClientScript(SCRIPT_REMOVE.asRSCM(RSCMType.CLIENTSCRIPT)) }
        }

        public const val OVERLAY: String = "interface.gotr_overlay"
        public const val SCRIPT_PORTAL: String = "clientscript.[clientscript,script5984]"
        public const val SCRIPT_REMOVE: String = "clientscript.[clientscript,script5985]"
        public const val PORTAL_MODEL: Int = 54330
        public const val EFFECTS_OFF: String = "varbit.settings_colourful_fade_disabled"
        public const val SOUND_PORTAL: String = "synth.bt_gwenith_glide_portal_transition_05"
        public const val SOUND_MOTE: String = "synth.sailing_wind_catcher_02"
        public const val SPOT_MOTE: String = "spotanim.bt_vfx_crystal_mote_idle_01"
        public const val SUCKED: String = "The boat is sucked through the portal and sent somewhere else."
        public const val MOTE_MESSAGE: String = "<col=229628>The crystal mote grants both a small burst of speed as well as a wind mote."
        private const val MOTE_HEIGHT = 50
        private const val PORTAL_REACH = 1
        public const val PORTAL_WAIT: Int = 2
        public const val EFFECT_TICKS: Int = 5
        private const val MOTE_REACH = 3
        private const val MOTE_WAIT = 6
        private const val SHORT_RANK = 3
        public const val BURST_PORTAL: String = "portal"
        public const val BURST_MOTE: String = "mote"
        public const val BURST_CRYSTALS: String = "crystals"

        /** Each burst's extra (fine units a tick, past the sails) and how long it lasts. */
        private val BURSTS = mapOf(BURST_PORTAL to (64 to 8), BURST_MOTE to (64 to 5), BURST_CRYSTALS to (64 to 8))
    }
}

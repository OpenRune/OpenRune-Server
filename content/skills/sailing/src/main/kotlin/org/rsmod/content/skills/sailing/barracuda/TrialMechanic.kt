package org.rsmod.content.skills.sailing.barracuda

/** The HUD's trial-specific part (script 8605): its two counters, its flag and its string. */
public data class TrialHud(val first: Int = 0, val second: Int = 0, val flag: Int = 0, val text: String = "")

/**
 * A trial's own goings-on during a run:
 * the rum, the jubblies, the portals. The run's lost supplies, timer, bounds and completion are
 * [BarracudaTrials]'s.
 */
public interface TrialMechanic {
    /** At the run's start (and each restart), once the boat is at the start. */
    public fun start(run: TrialRun) {}

    /** Every tick while the timer runs, after the lost supplies. */
    public fun tick(run: TrialRun) {}

    /** Whatever the run's timers still owe while it's finishing. */
    public fun finishing(run: TrialRun) {}

    /** The run ends (completed, exited, restarted, left or logged out); [packets] unless logged out. */
    public fun end(run: TrialRun, packets: Boolean) {}

    public fun hud(run: TrialRun): TrialHud

    /** The trial's objectives are done (the lost supplies are counted apart). */
    public fun done(run: TrialRun): Boolean
}

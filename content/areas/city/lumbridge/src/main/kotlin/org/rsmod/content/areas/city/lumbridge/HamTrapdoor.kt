package org.rsmod.content.areas.city.lumbridge

import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc5
import org.rsmod.api.script.onPlayerQueue
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private var Player.trapdoorPicked by boolVarBit("varbit.ham_thief")

/** The way into the H.A.M. Hideout. It stands open only for the player who picked its lock. */
class HamTrapdoor : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.ham_multi_trapdoor") {
            arriveDelay()
            spam("You try to open the trap door.")
            spam("This trapdoor seems totally locked.")
            soundSynth("synth.locked")
        }
        onOpLoc5("loc.osf_trapdoor_closed") { pickLock() }
        onPlayerQueue(PICK_QUEUE) { tryLock() }
        onOpLoc1("loc.osf_trapdoor_open") { climbDown() }
        onOpLoc2("loc.osf_trapdoor_open") { close() }
    }

    /** Clicking again while busy repeats the message but does not hurry or restart the attempt. */
    private suspend fun ProtectedAccess.pickLock() {
        spam(ATTEMPT)
        soundSynth("synth.locked")
        if (actionDelay <= mapClock) {
            startAttempt(queueTicks = ATTEMPT_TICKS)
        } else {
            weakQueue(PICK_QUEUE, actionDelay - mapClock)
        }
    }

    private suspend fun ProtectedAccess.startAttempt(queueTicks: Int) {
        actionDelay = mapClock + ATTEMPT_TICKS
        weakQueue(PICK_QUEUE, queueTicks)
        delay(1)
        anim("seq.human_lockedchest")
        soundSynth("synth.locked")
    }

    private suspend fun ProtectedAccess.tryLock() {
        spam(ATTEMPT)
        anim("seq.human_openchest")
        val lockpick = "obj.lockpick" in inv
        val odds = if (lockpick) LOCKPICK_ODDS else BARE_HANDED_ODDS
        if (statRandom(THIEVING, odds.first, odds.last, invisibleBoost = 0)) {
            spam("You pick the lock on the trapdoor.")
            soundSynth("synth.locked")
            player.trapdoorPicked = true
            delay(1)
            soundSynth("synth.chest_open")
            statAdvance(THIEVING, PICK_XP)
            return
        }
        soundSynth("synth.pick")
        statAdvance(THIEVING, FAIL_XP)
        if (random.randomBoolean(NUMB_FINGERS_CHANCE)) {
            spam("You fail to pick the lock - your fingers get numb from fumbling with the lock.")
            statSub(THIEVING, constant = 1, percent = 0)
        }
        // A queue added by a queue already counts down on this tick.
        startAttempt(queueTicks = ATTEMPT_TICKS + 1)
    }

    private suspend fun ProtectedAccess.climbDown() {
        spam("You climb down through the trapdoor...")
        soundSynth("synth.trapdoor_open")
        player.trapdoorPicked = false
        telejump(HIDEOUT, TeleportType.Exempt)
        loadDelay()
        spam("... and enter a dimly lit cavern area.")
    }

    /** UNVERIFIED: no recording closes this trapdoor; other trapdoors close like this. */
    private fun ProtectedAccess.close() {
        spam("You close the trapdoor.")
        anim("seq.human_closechest")
        soundSynth("synth.door_close")
        player.trapdoorPicked = false
    }

    private companion object {
        const val THIEVING = "stat.thieving"
        const val PICK_QUEUE = "queue.ham_trapdoor_pick"
        const val ATTEMPT = "You attempt to pick the lock on the trap door."
        const val ATTEMPT_TICKS = 7
        const val PICK_XP = 3.8
        const val FAIL_XP = 0.5

        // UNVERIFIED: two of the 14 recorded failures numbed the player's fingers.
        const val NUMB_FINGERS_CHANCE = 7
        val BARE_HANDED_ODDS = 10..250
        val LOCKPICK_ODDS = 60..254
        val HIDEOUT = CoordGrid(3149, 9652, 0)
    }
}

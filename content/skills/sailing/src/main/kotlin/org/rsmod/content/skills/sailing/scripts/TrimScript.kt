package org.rsmod.content.skills.sailing.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.soundSynth
import org.rsmod.api.player.output.spam
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.statAdvance
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc3
import org.rsmod.api.script.onOpLoc4
import org.rsmod.api.script.onOpLoc5
import org.rsmod.content.skills.sailing.Boat
import org.rsmod.content.skills.sailing.BoatDeck
import org.rsmod.content.skills.sailing.BoatMoveMode
import org.rsmod.content.skills.sailing.BoatMovement
import org.rsmod.content.skills.sailing.BoatPart
import org.rsmod.content.skills.sailing.BoatParts
import org.rsmod.content.skills.sailing.BoatType
import org.rsmod.content.skills.sailing.KegBonuses
import org.rsmod.content.skills.sailing.SailingBoats
import org.rsmod.content.skills.sailing.WindCatcher
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * - While the sails are set, a gust comes when the boat's gust timer runs out: "You feel a gust of
 *   wind.", its sound and its wind on the sail cloth, which shows Trim.
 * - Trim within 14 ticks catches it: half a tile a tick more for the sails' speed boost duration,
 *   the helm's trim animations, and the next gust 50 ticks after the trim. A trim is worth the
 *   sails' tier in XP (Wiki, Mast and sails).
 * - Left alone, the gust dies down after 14 ticks and the next comes 49 ticks later.
 * - Either way the end is "The wind dies down and your sails with it."
 * The timer keeps running while the sails are down; a boat's first gust comes 49 ticks after its
 * sails are first set. The helm also replays its loop every 10 ticks while it's held, except while
 * the sails are trimmed.
 */
class TrimScript @Inject constructor(private val boats: SailingBoats) : PluginScript() {
    override fun ScriptContext.startup() {
        for (cloth in BoatType.entries.flatMap(BoatParts::sailCloths).toSet()) {
            val type = ServerCacheManager.getObject(cloth.asRSCM(RSCMType.LOC)) ?: continue
            val index = (0 until OP_COUNT).firstOrNull { type.actions.getOpOrNull(it).equals("Trim", true) } ?: continue
            when (index + 1) {
                1 -> onOpLoc1(cloth) { trim() }
                2 -> onOpLoc2(cloth) { trim() }
                3 -> onOpLoc3(cloth) { trim() }
                4 -> onOpLoc4(cloth) { trim() }
                else -> onOpLoc5(cloth) { trim() }
            }
        }
        onEvent<GameLifecycle.StartCycle> { boats.all.toList().forEach(::tick) }
    }

    /** The sail cloth's Trim: catches the waiting gust for whoever is at the helm. */
    private fun ProtectedAccess.trim() {
        val boat = boats.boatAboard(player) ?: return
        val helmsman = boat.helmPlayer
        if (helmsman == null || boats.boatAboard(helmsman) !== boat) {
            mes(NOT_AT_HELM)
            return
        }
        if (!trimSails(helmsman, boat)) {
            mes(ALREADY_CATCHING)
        }
    }

    private fun tick(boat: Boat) {
        val helmsman = boat.helmPlayer
        if (helmsman != null) {
            boat.helmTicks++
            if (boat.helmTicks % HELM_LOOP_TICKS == 0 && !boat.wind.trimmed) {
                helmsman.anim(BoatDeck.playerHelmSeq(boat.type, "active01_loop"))
                BoatDeck.animate(boat, BoatDeck.helmSeq(boat.type, "active01_loop")) { BoatDeck.isHelm(boat, it) }
            }
        }
        val wind = boat.wind
        if (!wind.started) {
            return
        }
        wind.clock++
        if (helmsman == null) {
            // Nobody at the helm: the sails are down; the wind just passes.
            if (wind.gustEnds?.let { wind.clock >= it } == true) {
                wind.gustEnds = null
                wind.nextGust = wind.clock + GUST_DELAY_AFTER_LULL
            }
            if (wind.boostEnds?.let { wind.clock >= it } == true) {
                wind.boostEnds = null
                boat.motion.boost = 0
            }
            return
        }
        val boostEnds = wind.boostEnds
        if (boostEnds != null) {
            if (wind.clock >= boostEnds) {
                lull(helmsman, boat)
                return
            }
            if (sailsUp(boat)) {
                BoatDeck.spotanim(boat, BoatDeck.boostSpotanim(boat.type)) { BoatDeck.isSailCloth(boat, it) }
            }
            if (!wind.released && (wind.clock - wind.trimmedAt) % TRIM_LOOP_TICKS == 0) {
                helmsman.anim(BoatDeck.playerHelmSeq(boat.type, "trim_sails01_loop"))
                BoatDeck.animate(boat, BoatDeck.helmSeq(boat.type, "trim_sails01_loop")) { BoatDeck.isHelm(boat, it) }
            }
            return
        }
        val gustEnds = wind.gustEnds
        if (gustEnds != null) {
            if (wind.clock >= gustEnds) {
                lull(helmsman, boat)
                return
            }
            if (sailsUp(boat)) {
                BoatDeck.spotanim(boat, BoatDeck.gustSpotanim(boat.type)) { BoatDeck.isSailCloth(boat, it) }
            }
            return
        }
        if (sailsUp(boat) && wind.clock >= wind.nextGust) {
            startGust(helmsman, boat)
        }
    }

    private fun startGust(player: Player, boat: Boat) {
        val wind = boat.wind
        wind.gustStarted = wind.clock
        wind.gustEnds = wind.clock + GUST_TICKS
        player.mes(GUST)
        BoatDeck.setClothOps(boat, set = true, trim = true)
        val state = BoatDeck.sailState(boat.motion.moveMode)
        BoatDeck.animateSails(boat, state, state)
        BoatDeck.spotanim(boat, BoatDeck.gustSpotanim(boat.type)) { BoatDeck.isSailCloth(boat, it) }
        player.soundSynth(SOUND_GUST)
    }

    /** The wind dies down: after an untrimmed gust, or at the end of a trim's burst. */
    private fun lull(player: Player, boat: Boat) {
        val wind = boat.wind
        val trimmed = wind.trimmed
        wind.gustEnds = null
        wind.boostEnds = null
        boat.motion.boost = 0
        if (!trimmed) {
            wind.nextGust = wind.clock + GUST_DELAY_AFTER_LULL
        }
        player.mes(LULL)
        if (trimmed && !wind.released) {
            player.anim(BoatDeck.playerHelmSeq(boat.type, "trim_sails02"))
            BoatDeck.animate(boat, BoatDeck.helmSeq(boat.type, "trim_sails02")) { BoatDeck.isHelm(boat, it) }
        }
        val set = boat.motion.moveMode != BoatMoveMode.Stopped
        BoatDeck.setClothOps(boat, set)
        if (set) {
            val state = BoatDeck.sailState(boat.motion.moveMode)
            BoatDeck.animateSails(boat, state, state, settle = false)
        }
    }

    companion object {
        const val GUST_TICKS = 14
        const val FIRST_GUST_DELAY = 49
        const val GUST_DELAY_AFTER_LULL = 49
        const val GUST_DELAY_AFTER_TRIM = 50
        const val TRIM_LOOP_TICKS = 4
        const val HELM_LOOP_TICKS = 10
        const val OP_COUNT = 5

        const val SOUND_GUST = "synth.sailing_sail_luffing_03"
        val SOUNDS_TRIM = listOf("synth.sailing_sail_trim_01", "synth.sailing_sail_speed_boost_02")

        const val GUST = "You feel a gust of wind."
        const val TRIMMED = "You trim the sails, catching the wind for a burst of speed!"
        const val LULL = "The wind dies down and your sails with it."
        const val NOT_AT_HELM = "You or a crewmate must be navigating at the helm to adjust the sails."
        const val ALREADY_CATCHING = "The sails are already catching the wind well."

        /** A trim's XP by the sails' tier, wooden to rosewood (Wiki, Mast and sails). */
        val TRIM_XP = listOf(10.5, 19.5, 30.0, 48.0, 64.0, 80.0, 125.0)

        private fun sailsUp(boat: Boat): Boolean =
            boat.motion.moveMode == BoatMoveMode.Full || boat.motion.moveMode == BoatMoveMode.Half

        /** Sets the boat's wind going the first time its sails are set. */
        fun startWind(boat: Boat) {
            val wind = boat.wind
            if (!wind.started) {
                wind.started = true
                wind.nextGust = FIRST_GUST_DELAY
            }
        }

        /**
         * Puts the boat's wind back as it was before its sails were first set (a trial's start): no
         * gust or burst, and the first gust [FIRST_GUST_DELAY] ticks after the sails go up again.
         */
        fun resetWind(boat: Boat) {
            val wind = boat.wind
            val busy = wind.gusting || wind.trimmed
            wind.started = false
            wind.clock = 0
            wind.nextGust = 0
            wind.gustEnds = null
            wind.boostEnds = null
            wind.released = false
            boat.motion.boost = 0
            if (busy) {
                BoatDeck.setClothOps(boat, set = sailsUp(boat), trim = false)
            }
        }

        /** Whether a gust is waiting to be caught: Trim shows on the sail cloth. */
        fun canTrim(boat: Boat): Boolean = boat.wind.gusting && sailsUp(boat)

        /**
         * Catches the waiting gust for [player] at the helm, whose XP it is: a burst of speed for
         * the sails' boost duration. False when there's no gust to catch.
         */
        fun trimSails(player: Player, boat: Boat): Boolean {
            if (!canTrim(boat)) {
                return false
            }
            val wind = boat.wind
            // A wind or gale catcher switched on, with room, keeps the gust as a wind mote instead.
            if (WindCatcher.storeFromTrim(player, boat)) {
                storedTrim(player, boat)
                return true
            }
            val look = BoatParts.look(boat.owner, boat.slot, boat.type)
            wind.gustEnds = null
            wind.trimmedAt = wind.clock
            wind.boostEnds = wind.clock + look.stats.speedBoostDuration
            wind.nextGust = wind.clock + GUST_DELAY_AFTER_TRIM
            wind.released = false
            boat.motion.boost = BoatMovement.BURST_STEP
            player.spam(TRIMMED)
            player.anim(BoatDeck.playerHelmSeq(boat.type, "trim_sails01"))
            BoatDeck.animate(boat, BoatDeck.helmSeq(boat.type, "trim_sails01")) { BoatDeck.isHelm(boat, it) }
            BoatDeck.setClothOps(boat, set = true)
            val state = BoatDeck.sailState(boat.motion.moveMode)
            BoatDeck.animateSails(boat, state, state)
            BoatDeck.spotanim(boat, BoatDeck.boostSpotanim(boat.type)) { BoatDeck.isSailCloth(boat, it) }
            SOUNDS_TRIM.forEach { player.soundSynth(it) }
            // Only the owner's own boat pays: its sails' tier.
            if (boat.owner === player) {
                player.statAdvance(SAILING, KegBonuses.sailingXp(player, trimXp(player, boat)))
            }
            return true
        }

        /**
         * A trim whose gust went into the wind catcher: the trim's animations and the gust's wind on
         * the sails, the catcher's sounds, no burst of speed, the next gust 50 ticks on, and three
         * quarters of the trim's XP.
         */
        private fun storedTrim(player: Player, boat: Boat) {
            val wind = boat.wind
            wind.gustEnds = null
            wind.nextGust = wind.clock + GUST_DELAY_AFTER_TRIM
            player.anim(BoatDeck.playerHelmSeq(boat.type, "trim_sails01"))
            BoatDeck.animate(boat, BoatDeck.helmSeq(boat.type, "trim_sails01")) { BoatDeck.isHelm(boat, it) }
            BoatDeck.setClothOps(boat, set = true)
            val state = BoatDeck.sailState(boat.motion.moveMode)
            BoatDeck.animateSails(boat, state, state)
            BoatDeck.spotanim(boat, BoatDeck.gustSpotanim(boat.type)) { BoatDeck.isSailCloth(boat, it) }
            SOUNDS_STORE.forEach { player.soundSynth(it) }
            player.statAdvance(SAILING, KegBonuses.sailingXp(player, trimXp(player, boat) * WindCatcher.STORED_TRIM_XP))
        }

        /**
         * A wind mote released from the catcher: the same burst of speed as a trim, without the
         * trim's animations at the helm; the next gust as after a lull.
         */
        fun releaseBurst(player: Player, boat: Boat) {
            startWind(boat)
            val wind = boat.wind
            val look = BoatParts.look(boat.owner, boat.slot, boat.type)
            wind.gustEnds = null
            wind.released = true
            wind.trimmedAt = wind.clock
            wind.boostEnds = wind.clock + look.stats.speedBoostDuration
            wind.nextGust = wind.clock + GUST_DELAY_AFTER_LULL
            boat.motion.boost = BoatMovement.BURST_STEP
            BoatDeck.setClothOps(boat, set = boat.motion.moveMode != BoatMoveMode.Stopped)
            val state = BoatDeck.sailState(boat.motion.moveMode)
            BoatDeck.animateSails(boat, state, state)
            BoatDeck.spotanim(boat, BoatDeck.boostSpotanim(boat.type)) { BoatDeck.isSailCloth(boat, it) }
            player.soundSynth(SOUND_RELEASE)
        }

        private fun trimXp(player: Player, boat: Boat): Double {
            val tier = BoatParts.value(player, boat.slot, BoatPart.Sails)
            return TRIM_XP.getOrElse(tier) { TRIM_XP.last() }
        }

        const val SOUND_RELEASE = "synth.sailing_sail_speed_boost_02"
        val SOUNDS_STORE = listOf("synth.sailing_sail_trim_01", "synth.sailing_wind_catcher_02")

        private const val SAILING = "stat.sailing"
    }
}

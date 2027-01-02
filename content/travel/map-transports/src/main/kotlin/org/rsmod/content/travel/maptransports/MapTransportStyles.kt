package org.rsmod.content.travel.maptransports

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.SynthType
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.table.MapTransportStyleRow

/** Moves a player with the animation, sound, messages and fade of the loc they used. */
internal class MapTransportStyles {
    private val styles: Map<String, MapTransportStyleRow> =
        MapTransportStyleRow.all().flatMap { row -> row.locsGamevals.map { it to row } }.toMap()

    suspend fun ProtectedAccess.move(transport: MapTransport) {
        val style = styles[transport.loc]
        if (style?.onArrival != true) {
            arriveDelay()
        }
        if (style != null) {
            move(transport, style)
            return
        }
        val climb = ladderClimb(transport)
        if (climb != null) {
            anim(climb)
            delay(1)
        }
        telejump(transport.destination, transport.teleportType)
    }

    /**
     * UNVERIFIED for ladders without a recording. 36 of the 48 recorded climbs up and 22 of the 44
     * down look like this; the others have a style row.
     */
    private fun ladderClimb(transport: MapTransport): String? {
        val type = ServerCacheManager.getObject(transport.loc.asRSCM(RSCMType.LOC))
        if (type?.name != "Ladder") {
            return null
        }
        return when {
            CLIMB_UP.any(transport::hasOption) -> "seq.human_reachforladder"
            CLIMB_DOWN.any(transport::hasOption) -> "seq.human_pickupfloor"
            else -> null
        }
    }

    private suspend fun ProtectedAccess.move(transport: MapTransport, style: MapTransportStyleRow) {
        val fadeInTick = style.fadeInTick
        if (style.startDelay > 0) {
            delay(style.startDelay)
        }
        style.startSeqGameval?.let { anim(it) }
        style.startSound?.let { soundSynth(SynthType(it), style.soundLoops, style.soundDelay) }
        style.laterSound?.let { soundSynth(SynthType(it), delay = style.laterSoundDelay) }
        show(style.startMessages, style.messageType)
        if (fadeInTick != null) {
            fadeOverlay(0, 255, 0, 0, style.fadeOutCycles)
        }
        if (style.ticks > 0) {
            delay(style.ticks)
        }
        if (style.resetSeq && !style.resetWithFade) {
            resetAnim()
        }
        telejump(transport.destination, transport.teleportType)
        style.arriveSeqGameval?.let { anim(it) }
        style.arriveSound?.let { soundSynth(SynthType(it)) }
        show(style.arriveMessages, style.messageType)
        if (fadeInTick != null) {
            fadeIn(fadeInTick, style)
        }
    }

    private suspend fun ProtectedAccess.fadeIn(tick: Int, style: MapTransportStyleRow) {
        if (tick > 0) {
            delay(tick)
        }
        if (style.resetWithFade) {
            resetAnim()
        }
        fadeOverlay(0, 0, 0, 255, style.fadeInCycles)
        closeFadeOverlay(OVERLAY_CLOSE_TICKS)
        if (style.messageType == BOX) {
            style.startMessages.forEach { mesbox(it) }
        }
    }

    private fun ProtectedAccess.show(messages: List<String>, type: Int) {
        for (message in messages) {
            when (type) {
                BOX -> mesboxNp(message)
                ChatType.Spam.id -> spam(message)
                else -> mes(message)
            }
        }
    }

    private companion object {
        const val BOX = 115
        const val OVERLAY_CLOSE_TICKS = 2
        val CLIMB_UP = listOf("Climb-up", "Climb up")
        val CLIMB_DOWN = listOf("Climb-down", "Climb down")
    }
}

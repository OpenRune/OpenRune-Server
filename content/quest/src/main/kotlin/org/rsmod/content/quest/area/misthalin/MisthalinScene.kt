package org.rsmod.content.quest.area.misthalin

import com.github.michaelbull.logging.InlineLogger
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.map.CoordGrid

private val logger = InlineLogger()

internal const val SceneSnapRate = 232

class SceneCamera(
    val eye: CoordGrid,
    val eyeHeight: Int,
    val lookAt: CoordGrid,
    val lookAtHeight: Int,
    val rate: Int = SceneSnapRate,
    val rate2: Int = SceneSnapRate,
)

internal const val SceneDriftRate = 10

internal const val SceneCreepRate = 5

/** Ticks to let a 50-client-cycle (1s) fade finish before closing the overlay. */
internal const val SceneFadeTicks = 2

internal const val SceneFadeDuration = 50

private const val OVERLAPPING_EXIT_FADE_TICKS = 3

/**
 * How long a scene holds each fade, and the black screen between them, on its way in and out. With
 * [keepEntryOverlay] the scene's body closes the entry fade's overlay itself.
 */
class SceneTiming(
    val fadeOutTicks: Int = SceneFadeTicks,
    val blackTicks: Int = 1,
    val exitFadeOutTicks: Int = SceneFadeTicks,
    val exitBlackTicks: Int = 0,
    val exitFadeInTicks: Int = SceneFadeTicks,
    val keepEntryOverlay: Boolean = false,
)

suspend fun ProtectedAccess.lockedScene(
    vantage: CoordGrid,
    faceAt: CoordGrid,
    camera: SceneCamera,
    returnTo: CoordGrid? = null,
    underFade: suspend () -> Unit = {},
    teardown: () -> Unit = {},
    fadeOutDuration: Int = SceneFadeDuration,
    fadeInDuration: Int = SceneFadeDuration,
    reveal: (suspend ProtectedAccess.() -> Unit)? = null,
    exitCut: Boolean = false,
    afterPositioning: suspend () -> Unit = {},
    overlapFades: Boolean = false,
    timing: SceneTiming = SceneTiming(),
    beforeExitReveal: () -> Unit = {},
    body: suspend ProtectedAccess.() -> Unit,
) {
    var finished = false
    try {
        beginScene(vantage, faceAt, camera, underFade, fadeOutDuration, fadeInDuration, reveal, afterPositioning, overlapFades, timing)
        body()
        finished = true
    } finally {
        if (finished) {
            endScene(returnTo, teardown, fadeOutDuration, fadeInDuration, exitCut, overlapFades, timing, beforeExitReveal)
        } else {
            try {
                teardown()
            } catch (t: Throwable) {
                logger.error(t) { "Scene teardown failed; continuing with scene restore." }
            }
            if (returnTo != null) telejump(returnTo)
            rebuildAppearance()
            restoreSceneState()
            closeFadeOverlayNow()
            player.delay = player.processedMapClock
        }
    }
}

internal suspend fun ProtectedAccess.beginScene(
    vantage: CoordGrid,
    faceAt: CoordGrid,
    camera: SceneCamera,
    underFade: suspend () -> Unit = {},
    fadeOutDuration: Int = SceneFadeDuration,
    fadeInDuration: Int = SceneFadeDuration,
    reveal: (suspend ProtectedAccess.() -> Unit)? = null,
    afterPositioning: suspend () -> Unit = {},
    overlapFades: Boolean = false,
    timing: SceneTiming = SceneTiming(),
) {
    fadeOverlay(
        startColour = 0,
        startTransparency = 255,
        endColour = 0,
        endTransparency = 0,
        clientDuration = fadeOutDuration,
    )
    if (!overlapFades) delay(timing.fadeOutTicks)

    hideEntityOps()
    hideTopLevel()
    hideHealthHud()
    clearHealthHud()

    minimapHideMap()
    camModeClose()

    maxDrawDistance(enabled = true)

    tempDisableAcceptAid()
    closeTopLevelTabsLenient()

    // Run viewport-dependent camera scripts after closing the top-level tabs.
    syncDrawDistance()

    camShakeResetAll()

    telejump(vantage)
    rebuildAppearance()
    afterPositioning()
    if (overlapFades) delay(SceneFadeTicks)

    camMoveToV3(camera.eye, height = camera.eyeHeight, rate = camera.rate, rate2 = camera.rate2)
    camLookAtV3(
        camera.lookAt,
        height = camera.lookAtHeight,
        rate = camera.rate,
        rate2 = camera.rate2,
    )
    faceSquare(faceAt)

    underFade()

    if (!overlapFades) delay(timing.blackTicks)

    if (reveal != null) {
        delay(SceneFadeTicks)
        reveal()
        return
    }

    fadeOverlay(
        startColour = 0,
        startTransparency = 0,
        endColour = 0,
        endTransparency = 255,
        clientDuration = fadeInDuration,
    )

    if (!overlapFades) {
        delay(SceneFadeTicks)
        if (!timing.keepEntryOverlay) closeFadeOverlayNow()
    }
}

// Cancellation cleanup cannot suspend again; restore camera, HUD and movement synchronously on failure.
internal suspend fun ProtectedAccess.endScene(
    returnTo: CoordGrid?,
    teardown: () -> Unit = {},
    fadeOutDuration: Int = SceneFadeDuration,
    fadeInDuration: Int = SceneFadeDuration,
    exitCut: Boolean = false,
    overlapFades: Boolean = false,
    timing: SceneTiming = SceneTiming(),
    beforeExitReveal: () -> Unit = {},
) {
    var teardownRan = false
    fun runTeardown() {
        if (teardownRan) {
            return
        }
        teardownRan = true
        try {
            teardown()
        } catch (t: Throwable) {
            logger.error(t) { "Scene teardown failed; continuing with scene restore." }
        }
    }
    try {
        fadeOverlay(
            startColour = 0,
            startTransparency = if (exitCut) 0 else 255,
            endColour = 0,
            endTransparency = 0,
            clientDuration = if (exitCut) 0 else fadeOutDuration,
        )
        if (!overlapFades) delay(if (exitCut) 1 else timing.exitFadeOutTicks)

        runTeardown()

        if (returnTo != null) {
            telejump(returnTo)
        }
        rebuildAppearance()
        restoreSceneState(closeInterfaces = !overlapFades)

        val blackTicks = if (exitCut) 1 else timing.exitBlackTicks
        if (blackTicks > 0) delay(blackTicks)
        beforeExitReveal()

        fadeOverlay(
            startColour = 0,
            startTransparency = 0,
            endColour = 0,
            endTransparency = 255,
            clientDuration = fadeInDuration,
        )

        delay(if (overlapFades) OVERLAPPING_EXIT_FADE_TICKS else timing.exitFadeInTicks)
        if (!overlapFades) closeFadeOverlayNow()
    } catch (cancelled: Throwable) {
        runTeardown()
        if (returnTo != null) {
            telejump(returnTo)
        }
        rebuildAppearance()
        restoreSceneState()
        closeFadeOverlayNow()
        player.delay = player.processedMapClock
        throw cancelled
    }
}

private fun ProtectedAccess.restoreSceneState(closeInterfaces: Boolean = true) {
    if (closeInterfaces) ifClose()

    showEntityOps()
    restoreLastAcceptAid()
    maxDrawDistance(enabled = false)

    minimapReset()
    camModeReset()
    showTopLevel()
    showHealthHud()
    camReset()
    openTopLevelTabs()

    syncDrawDistance()
}

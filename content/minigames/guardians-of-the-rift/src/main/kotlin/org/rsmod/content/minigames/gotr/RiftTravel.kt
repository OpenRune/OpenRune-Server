package org.rsmod.content.minigames.gotr

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.table.GotrPortalRow
import org.rsmod.map.CoordGrid

/** Stepping through the rift, which fills the screen with the colours of where it leads. */
class RiftTravel @Inject constructor(private val hud: RiftHud) {
    internal suspend fun toAltar(access: ProtectedAccess, portal: GotrPortalRow, dest: CoordGrid) =
        stepThrough(
            access,
            portal.model,
            portal.colour,
            dest,
            "You step through the rift and find yourself at the ${portal.name} Altar.",
        )

    internal suspend fun toTemple(access: ProtectedAccess, portal: GotrPortalRow, dest: CoordGrid) =
        stepThrough(
            access,
            portal.model,
            portal.colour,
            dest,
            "You step through the portal and find yourself back in the temple.",
        )

    internal suspend fun stepThrough(
        access: ProtectedAccess,
        model: Int,
        colour: Int,
        dest: CoordGrid,
        message: String,
    ) =
        with(access) {
            resetAnim()
            soundSynth("synth.ft_fairy_teleport")
            hud.startPortalEffect(player, model, colour)
            delay(PORTAL_TICKS)
            spam(message)
            telejump(dest)
            hud.endPortalEffect(player)
        }

    private companion object {
        const val PORTAL_TICKS = 2
    }
}

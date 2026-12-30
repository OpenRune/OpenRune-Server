package org.rsmod.content.minigames.roguesden

import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.table.RoguesdenSectionRow
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

internal var Player.inGallery by boolVarBit("varbit.roguesden_gallery")
private var Player.galleryXpTenths by intVarBit("varbit.roguesden_gallery_xp_tenths")

@Singleton
class MazeSections @Inject constructor() {
    private val sections = RoguesdenSectionRow.all()

    /** The tenths of experience that [player] gets for each drained level when leaving now. */
    fun xpTenths(player: Player): Int =
        if (player.inGallery) player.galleryXpTenths else xpTenthsAt(player.coords)

    fun xpTenthsAt(coords: CoordGrid): Int =
        sections.firstOrNull { it.contains(coords) }?.xpTenths ?: 0

    /** The gallery spans the whole maze, so what counts is where the player went up. */
    fun enterGallery(player: Player) {
        player.galleryXpTenths = xpTenthsAt(player.coords)
        player.inGallery = true
    }

    private fun RoguesdenSectionRow.contains(coords: CoordGrid): Boolean =
        areas.chunked(2).any { (southWest, northEast) ->
            coords.x in southWest.x..northEast.x && coords.z in southWest.z..northEast.z
        }
}

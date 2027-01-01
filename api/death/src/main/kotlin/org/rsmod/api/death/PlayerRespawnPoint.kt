package org.rsmod.api.death

import jakarta.inject.Inject
import jakarta.inject.Singleton
import kotlin.math.abs
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

@Singleton
public class PlayerRespawnPoint
@Inject
constructor(respawnHooks: Set<PlayerRespawnHook>) {
    private val fallbackHooks = respawnHooks.filter { it.isFallback }
    private val specialHooks = respawnHooks.filterNot { it.isFallback }

    public fun hooked(player: Player): CoordGrid? =
        specialHooks.firstNotNullOfOrNull { it.respawnCoords(player) }

    public fun announceDeath(player: Player): Boolean =
        specialHooks.any { it.announceDeath(player) }

    public fun coords(player: Player): CoordGrid =
        fallbackHooks.firstNotNullOfOrNull { it.respawnCoords(player) } ?: DEFAULT

    public fun landing(access: ProtectedAccess): CoordGrid {
        for (hook in fallbackHooks) {
            val centre = hook.respawnCoords(access.player) ?: continue
            val xRadius = hook.landingXRadius
            return access
                .validatedLineOfWalkSquares(centre, minRadius = 0, maxRadius = 2)
                .firstOrNull { abs(it.x - centre.x) <= xRadius } ?: centre
        }
        return access.mapFindSquareLineOfWalk(DEFAULT, minRadius = 0, maxRadius = 2) ?: DEFAULT
    }

    public companion object {
        public val DEFAULT: CoordGrid = CoordGrid(0, 50, 50, 21, 19)
    }
}

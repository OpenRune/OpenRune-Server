package org.rsmod.content.skills.construction

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Isolated
import org.rsmod.api.death.PlayerRespawnHook
import org.rsmod.api.death.PlayerRespawnPoint
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

@Isolated
class PohPortalDestinationsTest {
    @Test
    fun `the respawn portal takes each visitor to their own respawn point`() {
        val owner = Player()
        val guest = Player()
        val falador = CoordGrid(2970, 3342, 0)
        val guestInFalador =
            object : PlayerRespawnHook {
                override val isFallback = true

                override fun respawnCoords(player: Player): CoordGrid? =
                    falador.takeIf { player === guest }
            }
        val respawnPoint = PlayerRespawnPoint(setOf(guestInFalador))
        val portal =
            PohPortalDestinations.all.single { it.teakGameval == "loc.poh_portal_teak_respawn" }

        assertEquals(
            PlayerRespawnPoint.DEFAULT,
            PohPortalDestinations.landing(owner, portal, respawnPoint),
        )
        assertEquals(falador, PohPortalDestinations.landing(guest, portal, respawnPoint))
    }

    private companion object {
        @JvmStatic
        @BeforeAll
        fun loadCache() {
            ServerCacheManager.init(240).close()
        }
    }
}

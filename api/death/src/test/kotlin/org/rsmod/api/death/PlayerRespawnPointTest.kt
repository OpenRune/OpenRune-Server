package org.rsmod.api.death

import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

class PlayerRespawnPointTest {
    @Test
    fun `special death hooks take precedence but do not run for preference lookups`() {
        val preferred = CoordGrid(3094, 3469)
        val special = CoordGrid(3087, 3488)
        var specialCalls = 0
        val preferenceHook = object : PlayerRespawnHook {
            override val isFallback = true

            override fun respawnCoords(player: Player): CoordGrid = preferred
        }
        val specialHook = object : PlayerRespawnHook {
            override fun respawnCoords(player: Player): CoordGrid {
                specialCalls++
                return special
            }
        }
        val player = Player()

        val specialFirst = PlayerRespawnPoint(setOf(specialHook, preferenceHook))
        assertEquals(preferred, specialFirst.coords(player))
        assertEquals(0, specialCalls)

        val preferenceFirst = PlayerRespawnPoint(setOf(preferenceHook, specialHook))
        assertEquals(special, preferenceFirst.hooked(player))
        assertEquals(1, specialCalls)
    }

    @Test
    fun `a narrow respawn skips outer columns without dropping the north row`() {
        val centre = CoordGrid(3094, 3470)
        val west = centre.translateX(-2)
        val east = centre.translateX(2)
        val north = centre.translate(1, 2)
        val hook = object : PlayerRespawnHook {
            override val isFallback = true
            override val landingXRadius = 1

            override fun respawnCoords(player: Player): CoordGrid = centre
        }
        val access = mockk<ProtectedAccess>()
        every { access.player } returns Player()
        every { access.validatedLineOfWalkSquares(centre, 0, 2) } returnsMany
            listOf(sequenceOf(west, east, north), sequenceOf(west, east))

        val respawn = PlayerRespawnPoint(setOf(hook))
        assertEquals(north, respawn.landing(access))
        assertEquals(centre, respawn.landing(access))
    }
}

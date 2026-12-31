package org.rsmod.content.bosses.amoxliatl

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.testing.GameTestState
import org.rsmod.game.entity.Player

class AmoxliatlKillcountTest {
    @Test
    fun GameTestState.`login moves the old kills over once`() =
        runGameTest(AmoxliatlKillcount::class) {
            val player = Player()
            VarPlayerIntMapSetter.set(player, KILLS, 2)
            VarPlayerIntMapSetter.set(player, LEGACY_KILLS, 7)

            registerPlayer(player = player)
            assertEquals(9, player.vars[KILLS])
            assertEquals(0, player.vars[LEGACY_KILLS])

            unregisterPlayer(player)
            registerPlayer(player = player)
            assertEquals(9, player.vars[KILLS])
        }

    private companion object {
        const val KILLS = "varp.total_amoxliatl_kills"
        const val LEGACY_KILLS = "varp.kc_amoxliatl"
    }
}

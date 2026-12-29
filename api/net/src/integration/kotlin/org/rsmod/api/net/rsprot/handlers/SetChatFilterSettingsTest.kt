package org.rsmod.api.net.rsprot.handlers

import io.mockk.mockk
import net.rsprot.protocol.game.incoming.misc.user.SetChatFilterSettings
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.api.db.gateway.GameDbManager
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.testing.GameTestState
import org.rsmod.game.entity.PlayerList

class SetChatFilterSettingsTest {
    @Test
    fun GameTestState.`the private filter is stored without waiting for central`() =
        runInjectedGameTest(PlayerList::class) { players ->
            val unansweredDb = mockk<GameDbManager>(relaxed = true)
            player.characterId = 1
            VarPlayerIntMapSetter.set(player, PRIVATE_FILTER, 1)

            SetChatFilterSettingsHandler(players, unansweredDb, mockk())
                .handle(player, SetChatFilterSettings(0, 0, 0))

            assertEquals(0, player.vars[PRIVATE_FILTER])
        }

    private companion object {
        const val PRIVATE_FILTER = "varbit.chat_filter_private"
    }
}

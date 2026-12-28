package org.rsmod.api.cheat

import dev.or2.central.account.Rights
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.game.cheat.Cheat
import org.rsmod.game.entity.Player

class CheatHandlerBuilderTest {
    @Test
    fun `administrator commands only run for administrators`() {
        val invokedBy = mutableListOf<Rights>()
        val handler =
            CheatHandlerBuilder("test").apply {
                desc = "Test command"
                requiredRights = Rights.ADMINISTRATOR
                cheat { invokedBy += player.modLevel }
            }.build()

        val player = Player()
        for (rights in Rights.entries) {
            player.modLevel = rights
            handler.action(Cheat(player, "test", emptyList()))
        }

        assertEquals(listOf(Rights.ADMINISTRATOR), invokedBy)
    }
}

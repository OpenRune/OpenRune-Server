package org.rsmod.content.interfaces.settings.scripts.tab.impl

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.api.player.ui.ifOpenTop
import org.rsmod.api.testing.GameTestState
import org.rsmod.content.interfaces.settings.scripts.tab.SettingsSideScript

class ControlSettingsScriptTest {
    @Test
    fun GameTestState.`side panel attack dropdowns store the first and last options`() =
        runGameTest(SettingsSideScript::class, ControlSettingsScript::class) {
            player.ifOpenTop("interface.toplevel_osrs_stretch")
            player.ifOpenOverlay("interface.settings_side", "component.toplevel_osrs_stretch:side11")
            val playerButtons = ServerCacheManager.fromComponent("component.settings_side:attack_priority_player_buttons")
            val npcButtons = ServerCacheManager.fromComponent("component.settings_side:attack_priority_npc_buttons")
            player.setVarp(PLAYER_PRIORITY, 2)
            player.setVarp(NPC_PRIORITY, 2)

            player.ifButton(playerButtons, comsub = 1)
            advance()
            assertEquals(0, player.vars[PLAYER_PRIORITY])
            assertEquals(2, player.vars[NPC_PRIORITY])

            player.ifButton(playerButtons, comsub = 5)
            advance()
            assertEquals(4, player.vars[PLAYER_PRIORITY])

            player.ifButton(npcButtons, comsub = 1)
            advance()
            assertEquals(0, player.vars[NPC_PRIORITY])
            assertEquals(4, player.vars[PLAYER_PRIORITY])

            player.ifButton(npcButtons, comsub = 4)
            advance()
            assertEquals(3, player.vars[NPC_PRIORITY])
        }

    private companion object {
        const val PLAYER_PRIORITY = "varp.option_attackpriority"
        const val NPC_PRIORITY = "varp.option_attackpriority_npc"
    }
}

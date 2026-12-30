package org.rsmod.content.other.savedappearance

import dev.openrune.ServerCacheManager
import dev.openrune.types.varp.VarpLifetime
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.api.testing.GameTestState
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.Appearance

class SavedAppearanceTest {
    @Test
    fun GameTestState.`a chosen look is back after logging in again`() =
        runGameTest(SavedAppearanceScript::class) {
            val before = Player()
            before.appearance.bodyType = Appearance.BODY_TYPE_B
            for (slot in 0 until 7) before.appearance.setIdentKit(slot, 300 + slot)
            for (slot in 0 until 5) before.appearance.setColour(slot, slot + 1)
            before.saveAppearance()

            val after = Player()
            for ((id, value) in before.vars.backing) {
                if (ServerCacheManager.getVarp(id)?.scope == VarpLifetime.Perm) {
                    after.vars.backing[id] = value
                }
            }
            registerPlayer(player = after)

            assertEquals(before.appearance.bodyType, after.appearance.bodyType)
            assertEquals(before.appearance.identKitSnapshot(), after.appearance.identKitSnapshot())
            assertEquals(before.appearance.coloursSnapshot(), after.appearance.coloursSnapshot())
        }

    @Test
    fun GameTestState.`an account without a saved look keeps the default`() =
        runGameTest(SavedAppearanceScript::class) {
            val player = Player()
            registerPlayer(player = player)

            val default = Appearance()
            assertEquals(default.identKitSnapshot(), player.appearance.identKitSnapshot())
            assertEquals(default.coloursSnapshot(), player.appearance.coloursSnapshot())
        }
}

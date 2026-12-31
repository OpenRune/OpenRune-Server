package org.rsmod.content.interfaces.settings.scripts.tab.impl

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.api.player.ui.ifOpenTop
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.testing.GameTestState
import org.rsmod.content.interfaces.settings.scripts.AllSettingsScript
import org.rsmod.game.entity.Player

class AudioSettingsScriptTest {
    @Test
    fun GameTestState.`the first click on each mute icon silences a new account`() =
        runGameTest(AllSettingsScript::class, AudioSettingsScript::class) {
            val fresh = Player().also { VarPlayerIntMapSetter.set(it, NEW_ACCOUNT, 1) }
            registerPlayer(player = fresh)
            assertEquals(listOf(100, 20, 45, 25), fresh.read(LEGACY))
            assertEquals(listOf(100, 20, 45, 25), fresh.read(DESKTOP))

            fresh.ifOpenTop("interface.toplevel_osrs_stretch")
            fresh.ifOpenOverlay("interface.settings_side", "component.toplevel_osrs_stretch:side11")
            for (icon in MUTE_ICONS) {
                fresh.ifButton(ServerCacheManager.fromComponent(icon))
                advance()
            }

            assertEquals(listOf(0, 0, 0, 0), fresh.read(LEGACY))
            assertEquals(listOf(0, 0, 0, 0), fresh.read(DESKTOP))
        }

    @Test
    fun GameTestState.`login repairs a drifted desktop volume and keeps muted ones muted`() =
        runGameTest(AllSettingsScript::class) {
            val existing = Player()
            existing.write(LEGACY, listOf(100, 0, 45, 0))
            existing.write(DESKTOP, listOf(0, 0, 45, 25))
            registerPlayer(player = existing)

            assertEquals(listOf(100, 0, 45, 0), existing.read(LEGACY))
            assertEquals(listOf(100, 0, 45, 0), existing.read(DESKTOP))
        }

    private fun Player.read(volumes: List<String>): List<Int> = volumes.map { vars[it] }

    private fun Player.write(volumes: List<String>, values: List<Int>) {
        volumes.zip(values).forEach { (volume, value) ->
            VarPlayerIntMapSetter.set(this, volume, value)
        }
    }

    private companion object {
        const val NEW_ACCOUNT = "varbit.new_player_account"

        val LEGACY =
            listOf(
                "varp.option_master_volume",
                "varp.option_music",
                "varp.option_sounds",
                "varp.option_areasounds",
            )
        val DESKTOP =
            listOf(
                "varbit.option_master_volume_desktop",
                "varbit.option_music_desktop",
                "varbit.option_sounds_desktop",
                "varbit.option_areasounds_desktop",
            )
        val MUTE_ICONS =
            listOf(
                "component.settings_side:master_icon",
                "component.settings_side:music_icon",
                "component.settings_side:sound_icon",
                "component.settings_side:areasound_icon",
            )
    }
}

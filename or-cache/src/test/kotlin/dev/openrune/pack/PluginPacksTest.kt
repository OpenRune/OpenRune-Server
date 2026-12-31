package dev.openrune.pack

import java.io.File
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir

class PluginPacksTest {
    @Test
    fun `definitions without a pack class stop the build and name the module`(@TempDir root: File) {
        val loaded = write(root, "content/bosses/loaded/pack", "pack/configs/loaded.toml")
        write(root, "content/bosses/forgotten/pack", "pack/configs/forgotten.toml")

        val error =
            assertThrows<IllegalStateException> { PluginPacks(root, listOf(Pack(loaded))).validate() }

        assertTrue("content/bosses/forgotten/pack" in error.message.orEmpty())
        assertFalse("loaded/pack" in error.message.orEmpty())
    }

    @Test
    fun `modules that need no pack class do not stop the build`(@TempDir root: File) {
        val disabled = write(root, "content/other/disabled/pack", "pack/dbtables/disabled.toml")
        write(root, "content/other/symbols", "gamevals.toml")
        write(root, "content/other/symbols/pack", "pack/gamevals.toml")
        write(root, "plugins/external/pack", "pack/configs/external.toml")

        assertDoesNotThrow { PluginPacks(root, listOf(Pack(disabled, enabled = false))).validate() }
    }

    private fun write(root: File, module: String, resource: String): File {
        val resources = File(root, "$module/src/main/resources")
        File(resources, resource).apply { parentFile.mkdirs() }.writeText("")
        return File(resources, "pack")
    }

    private class Pack(private val root: File, private val enabled: Boolean = true) : PluginPack() {
        override fun resourceRoot(): File = root

        override fun isEnabled(projectRoot: File): Boolean = enabled
    }
}

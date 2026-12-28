package dev.openrune.tools

import java.nio.file.Path
import kotlin.io.path.createDirectory
import kotlin.io.path.writeText
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir

class VarbitVarpRangeCheckTest {
    @TempDir
    lateinit var directory: Path

    @Test
    fun `accepts unsigned short boundaries and ignores unused high varps`() {
        val raw = directory.resolve("raw-cache").createDirectory()
        val pack = directory.resolve("pack").createDirectory()
        raw.resolve("varbits.toml").writeText(
            """
            [[varbit]]
            id = "varbit.zero"
            varp = 0

            [[varbit]]
            id = "varbit.numeric"
            varp = 1234
            """.trimIndent(),
        )
        pack.resolve("mixed.toml").writeText(
            """
            [[varbit]]
            id = "varbit.max"
            varp = "varp.max"

            [[varp]]
            id = 65536
            """.trimIndent(),
        )
        pack.resolve("no-varbits.toml").writeText("[[varp]]\nid = 65537\n")

        val mappings = mapOf("varp.max" to 65535)
        VarbitVarpRangeCheck.validate(listOf(raw.toFile(), pack.toFile()), mappings::getValue)
    }

    @Test
    fun `reports out of range numeric and named varps in raw and pack configs`() {
        val raw = directory.resolve("raw-cache").createDirectory()
        val pack = directory.resolve("pack").createDirectory()
        raw.resolve("varbits.toml").writeText(
            """
            [[varbit]]
            id = "varbit.wrapped"
            varp = 65536

            [[varbit]]
            id = "varbit.truncated"
            varp = 4294967296

            [[varbit]]
            id = "varbit.numeric_negative"
            varp = -1
            """.trimIndent(),
        )
        pack.resolve("varbits.toml").writeText(
            """
            [[ VARBIT ]] # Unassigned mapping
            id = "varbit.negative"
            varp = "varp.negative"

            [[varbit]]
            id = "varbit.high"
            varp = "varp.high"
            """.trimIndent(),
        )

        val mappings = mapOf("varp.negative" to -1, "varp.high" to 65536)
        val error = assertThrows<IllegalStateException> {
            VarbitVarpRangeCheck.validate(listOf(raw.toFile(), pack.toFile()), mappings::getValue)
        }
        val message = error.message.orEmpty()
        for (diagnostic in listOf(
            "varbit.wrapped -> varp 65536",
            "varbit.truncated -> varp 4294967296",
            "varbit.numeric_negative -> varp -1",
            "varbit.negative -> varp.negative (id -1)",
            "varbit.high -> varp.high (id 65536)",
        )) {
            assertTrue(diagnostic in message, message)
        }
    }
}

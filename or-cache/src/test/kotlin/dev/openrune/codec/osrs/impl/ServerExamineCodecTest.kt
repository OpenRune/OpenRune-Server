package dev.openrune.codec.osrs.impl

import dev.openrune.definition.type.NpcType
import dev.openrune.definition.type.ObjectType
import dev.openrune.gamevals.GameValProvider
import dev.openrune.tools.parseExamines
import dev.openrune.types.NpcServerType
import dev.openrune.types.ObjectServerType
import org.junit.jupiter.api.Assertions.assertAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class ServerExamineCodecTest {
    @ParameterizedTest
    @CsvSource(
        ", 'A name, in \"quotes\".', 'A name, in \"quotes\".'",
        "'', CSV examine, CSV examine",
        "Overlay examine, CSV examine, Overlay examine",
        ", , ''",
    )
    fun `packed examine uses the overlay before the CSV`(
        overlayText: String?,
        csvText: String?,
        expected: String,
    ) {
        val id = 1234
        val rev = 242
        val examines = if (csvText == null) emptyMap() else mapOf(id to csvText)
        val npcOverlay =
            if (overlayText == null) emptyMap() else mapOf(id to NpcServerType(id, examine = overlayText))
        val locOverlay =
            if (overlayText == null) emptyMap() else mapOf(id to ObjectServerType(id, desc = overlayText))
        val npcPacker = NpcServerCodec(rev, mapOf(id to NpcType(id)), npcOverlay, examines)
        val locPacker = ObjectServerCodec(rev, mapOf(id to ObjectType(id)), locOverlay, examines)

        val npc = NpcServerCodec(rev).loadData(id, npcPacker.encodeToBuffer(NpcServerType(id)))
        val loc = ObjectServerCodec(rev).loadData(id, locPacker.encodeToBuffer(ObjectServerType(id)))

        assertAll(
            { assertEquals(expected, npc.examine, "NPC examine") },
            { assertEquals(expected, loc.desc, "Location examine") },
        )
    }

    @Test
    fun `CSV examine preserves commas and unescapes quotes`() {
        val rows = """
            1278,A commonly found tree.
            891,"I don't know much about art, but I like this."

            48550,"Not to be confused with one of those ""strangled"" plants."
        """.trimIndent()

        assertEquals(
            mapOf(
                1278 to "A commonly found tree.",
                891 to "I don't know much about art, but I like this.",
                48550 to "Not to be confused with one of those \"strangled\" plants.",
            ),
            parseExamines(rows.lineSequence()),
        )
    }

    companion object {
        @BeforeAll
        @JvmStatic
        fun loadGamevals() {
            GameValProvider.load("../")
        }
    }
}

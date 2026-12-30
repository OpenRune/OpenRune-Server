package org.rsmod.api.droptable.toml

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.PropertyNamingStrategies
import com.fasterxml.jackson.dataformat.toml.TomlFactory
import com.fasterxml.jackson.module.kotlin.readValue
import com.fasterxml.jackson.module.kotlin.registerKotlinModule
import dtx.core.ArgMap
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.api.droptable.toDropList
import org.rsmod.game.entity.Player

class DropTableTomlCombinedTest {
    private val mapper =
        ObjectMapper(TomlFactory())
            .registerKotlinModule()
            .setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)

    private val toml =
        """
        id = "Test"
        npcs = ["npc.test"]

        [main]
        total = 5

        [[main.entries]]
        weight = 5
        rolls = 2
        multiplier = 3

        [[main.entries.table]]
        weight = 1
        obj = "obj.cert_raw_shark"
        count = "4..6"

        [[main.entries.also]]
        obj = "obj.firerune"
        count = 42
        """.trimIndent()

    @Test
    fun `a nested table is rolled and multiplied while the extra item stays as it is`() {
        val table = DropTableTomlParser.parse(mapper.readValue(toml), mockk(relaxed = true))

        val drops = table.roll(mockk<Player>(relaxed = true), ArgMap()).toDropList()

        assertEquals(
            listOf(
                "obj.cert_raw_shark" to 12..18,
                "obj.cert_raw_shark" to 12..18,
                "obj.firerune" to 42..42,
            ),
            drops.map { it.obj to it.count },
        )
    }

    @Test
    fun `writer round-trips nested tables`() {
        val def = mapper.readValue<TomlDropTableDef>(toml)

        assertEquals(def, mapper.readValue<TomlDropTableDef>(DropTableTomlWriter.write(def)))
    }
}

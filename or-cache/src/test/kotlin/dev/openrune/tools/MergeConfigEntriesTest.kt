package dev.openrune.tools

import dev.openrune.toml.model.TomlValue
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class MergeConfigEntriesTest {
    @Test
    fun `entries for one id add up and the later one wins`() {
        val combat = properties("timer" to 8, "params" to properties("attack" to 1, "death" to 2))
        val quest = properties("wander" to 0, "params" to properties("attack" to 3))

        val merged = PackServerConfig.mergeProperties(combat.properties, quest.properties)

        val expected =
            properties(
                "timer" to 8,
                "wander" to 0,
                "params" to properties("attack" to 3, "death" to 2),
            )
        assertEquals(expected.properties, merged)
    }

    private fun properties(vararg entries: Pair<String, Any>): TomlValue.Map =
        TomlValue.Map(
            entries.associate { (key, value) ->
                key to if (value is Int) TomlValue.Integer(value.toLong()) else value as TomlValue
            }
        )
}

package org.rsmod.tools.wiki.dumping

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.rsmod.tools.wiki.dumping.wiki.bucket.MonsterInfobox

class MissingCombatStatsTest {
    private val wiki =
        arrayOf(
            "hitpoints" to "300",
            "defence_level" to "205",
            "magic_level" to "1",
            "stab_defence_bonus" to "155",
            "attack_bonus" to "64",
            "light_range_defence_bonus" to "0",
            "heavy_range_defence_bonus" to "-20",
            "poison_resistance" to "100",
            "venom_resistance" to "Poisons",
            "elemental_weakness" to "Fire",
            "elemental_weakness_percent" to "40",
            "respawn_time" to "25",
        )

    private val serverOnly =
        mapOf(
            "param.attack_melee" to 64,
            "param.defence_heavy" to -20,
            "param.poison_immunity" to 1,
            "param.venom_immunity" to 1,
            "param.elemental_weakness_type" to 3,
            "param.elemental_weakness_percent" to 40,
            "respawnRate" to 25,
        )

    @Test
    fun `keeps what the cache ships and fills the rest`() {
        val stats = MissingCombatStats.of(mapOf("hitpoints" to 250), listOf(version(*wiki)))

        assertEquals(serverOnly, stats)
    }

    @Test
    fun `takes every stat of an npc the cache has none for`() {
        val stats = MissingCombatStats.of(emptyMap(), listOf(version(*wiki)))

        val levels = mapOf("hitpointsOverride" to 300, "defenceOverride" to 205)
        assertEquals(serverOnly + levels + ("param.defence_stab" to 155), stats)
    }

    @Test
    fun `uses the page version closest to the cache, then the default one`() {
        val normal = version("hitpoints" to "250", "attack_bonus" to "10")
        val hard = version("hitpoints" to "500", "attack_bonus" to "20", isDefault = true)

        fun attack(cached: Map<String, Int>) =
            MissingCombatStats.of(cached, listOf(normal, hard))["param.attack_melee"]

        assertEquals(10, attack(mapOf("hitpoints" to 250)))
        assertEquals(20, attack(mapOf("hitpoints" to 99)))
    }

    private fun version(vararg fields: Pair<String, String>, isDefault: Boolean = false) =
        MonsterInfobox(ids = listOf(1), isDefault = isDefault, fields = mapOf(*fields))
}

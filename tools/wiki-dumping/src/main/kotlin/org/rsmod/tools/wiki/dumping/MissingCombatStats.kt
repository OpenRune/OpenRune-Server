package org.rsmod.tools.wiki.dumping

import org.rsmod.tools.wiki.dumping.wiki.bucket.MonsterInfobox

/**
 * Picks the combat stats and respawn time out of a monster's wiki infobox that the client cache
 * leaves out.
 *
 * The cache is the better source wherever it has a value, so the levels and bonuses it ships are
 * only taken from the wiki for an npc it has no stats for at all, like the Chambers of Xeric bosses.
 */
object MissingCombatStats {
    /** Wiki field to npc property, for what the cache ships for most npcs. */
    val CACHED_LEVELS: Map<String, String> =
        mapOf(
            "hitpoints" to "hitpointsOverride",
            "attack_level" to "attackOverride",
            "strength_level" to "strengthOverride",
            "defence_level" to "defenceOverride",
            "ranged_level" to "rangedOverride",
            "magic_level" to "magicOverride",
        )

    val CACHED_BONUSES: Map<String, String> =
        mapOf(
            "strength_bonus" to "param.melee_strength",
            "range_attack_bonus" to "param.attack_ranged",
            "range_strength_bonus" to "param.ranged_strength",
            "magic_attack_bonus" to "param.attack_magic",
            "magic_damage_bonus" to "param.npc_magic_damage_bonus",
            "stab_defence_bonus" to "param.defence_stab",
            "slash_defence_bonus" to "param.defence_slash",
            "crush_defence_bonus" to "param.defence_crush",
            "magic_defence_bonus" to "param.defence_magic",
        )

    private val SERVER_BONUSES: Map<String, String> =
        mapOf(
            "attack_bonus" to "param.attack_melee",
            "light_range_defence_bonus" to "param.defence_light",
            "standard_range_defence_bonus" to "param.defence_standard",
            "heavy_range_defence_bonus" to "param.defence_heavy",
            "freeze_resistance" to "param.freeze_resistance",
        )

    private const val DEFAULT_RESPAWN_RATE = 100

    private val WEAKNESSES = mapOf("air" to 0, "water" to 1, "earth" to 2, "fire" to 3)

    val WIKI_FIELDS: Set<String> =
        CACHED_LEVELS.keys +
            CACHED_BONUSES.keys +
            SERVER_BONUSES.keys +
            setOf(
                "respawn_time",
                "poison_resistance",
                "venom_resistance",
                "elemental_weakness",
                "elemental_weakness_percent",
                "is_aggressive",
            )

    /** Only a plain yes counts: "Yes, unless wearing ..." and the like need a script. */
    fun isAggressive(versions: List<MonsterInfobox>): Boolean =
        versions.all { it.fields["is_aggressive"].equals("yes", ignoreCase = true) }

    /**
     * Npc properties and their values. [cached] holds the stats the cache has for the npc, by wiki
     * field; of several [versions] of the page the one closest to them counts, then the default one.
     */
    fun of(cached: Map<String, Int>, versions: List<MonsterInfobox>): Map<String, Int> {
        val closest = compareBy<MonsterInfobox> { version ->
            cached.count { (field, value) -> version.number(field) == value }
        }
        val wiki = versions.maxWith(closest.thenBy(MonsterInfobox::isDefault))
        return buildMap {
            if (CACHED_LEVELS.keys.none(cached::containsKey)) {
                putStats(wiki, CACHED_LEVELS, unset = 1)
                putStats(wiki, CACHED_BONUSES, unset = 0)
            }
            putStats(wiki, SERVER_BONUSES, unset = 0)
            respawnRate(wiki)?.let { put("respawnRate", it) }
            if (wiki.isImmune("poison_resistance")) put("param.poison_immunity", 1)
            venomImmunity(wiki)?.let { put("param.venom_immunity", it) }
            WEAKNESSES[wiki.fields["elemental_weakness"]?.lowercase()]?.let { type ->
                put("param.elemental_weakness_type", type)
                val percent = wiki.number("elemental_weakness_percent") ?: 0
                put("param.elemental_weakness_percent", percent)
            }
        }
    }

    private fun MutableMap<String, Int>.putStats(
        wiki: MonsterInfobox,
        properties: Map<String, String>,
        unset: Int,
    ) {
        for ((field, property) in properties) {
            wiki.number(field)?.takeIf { it != unset }?.let { put(property, it) }
        }
    }

    /** The respawn tick counts, so 1 means zero ticks away, and the server never brings that back. */
    private fun respawnRate(wiki: MonsterInfobox): Int? =
        wiki.number("respawn_time")?.takeIf { it > 1 && it != DEFAULT_RESPAWN_RATE }

    /** 1 when venom only poisons the npc, 2 when it does nothing, as `constants` numbers them. */
    private fun venomImmunity(wiki: MonsterInfobox): Int? =
        when {
            wiki.isImmune("venom_resistance") -> 2
            wiki.fields["venom_resistance"] == "Poisons" -> 1
            else -> null
        }

    private fun MonsterInfobox.isImmune(field: String): Boolean = (number(field) ?: 0) >= 100

    private fun MonsterInfobox.number(field: String): Int? = fields[field]?.toIntOrNull()
}

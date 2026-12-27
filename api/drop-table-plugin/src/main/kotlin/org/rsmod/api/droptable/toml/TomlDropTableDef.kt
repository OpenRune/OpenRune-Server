package org.rsmod.api.droptable.toml

public data class TomlDropTableDef(
    val id: String,
    val npcs: List<String> = emptyList(),
    val areas: List<String> = emptyList(),
    val guaranteed: List<TomlGuaranteedEntry> = emptyList(),
    val preRoll: List<TomlChanceEntry> = emptyList(),
    val preRollSeparateRolls: List<TomlSeparateRoll> = emptyList(),
    val main: TomlWeightedSection? = null,
    val tertiary: List<TomlChanceEntry> = emptyList(),
    val brimstoneKeyRoll: Boolean = false,
    val brimstoneKeyRollKonarBonus: Boolean = false,
    val fossilRollChance: Int = 0,
    val fossilRollNumulites: Int = 10,
    val notes: List<String> = emptyList(),
)

public data class TomlWeightedSection(
    val total: Int? = null,
    val name: String? = null,
    val entries: List<TomlWeightedEntry> = emptyList(),
    val separateRolls: List<TomlSeparateRoll> = emptyList(),
)

public data class TomlSeparateRoll(
    val numerator: Int,
    val denominator: Int,
    val boosted: Boolean = false,
    val entries: List<TomlWeightedEntry> = emptyList(),
)

public data class TomlWeightedEntry(
    val weight: Int,
    val boosted: Boolean = false,
    val obj: String? = null,
    val shared: String? = null,
    val count: String? = null,
    val countMin: Int? = null,
    val countMax: Int? = null,
    val nothing: Boolean = false,
    val shouldDropLootingBag: Boolean = false,
    val shouldDropBrimstoneKey: Boolean = false,
    val clue: String? = null,
    val quest: String? = null,
    val questMode: String? = null,
    val area: String? = null,
    val table: List<TomlWeightedEntry> = emptyList(),
    val rolls: Int = 1,
    val multiplier: Int = 1,
    val also: List<TomlGuaranteedEntry> = emptyList(),
)

public data class TomlGuaranteedEntry(
    val obj: String? = null,
    val count: String? = null,
    val countMin: Int? = null,
    val countMax: Int? = null,
    val shouldDropLootingBag: Boolean = false,
    val shouldDropBrimstoneKey: Boolean = false,
    val clue: String? = null,
    val quest: String? = null,
    val questMode: String? = null,
    val area: String? = null,
)

public data class TomlChanceEntry(
    val numerator: Int,
    val denominator: Int,
    val boosted: Boolean = false,
    val obj: String? = null,
    val count: String? = null,
    val countMin: Int? = null,
    val countMax: Int? = null,
    val shouldDropLootingBag: Boolean = false,
    val shouldDropBrimstoneKey: Boolean = false,
    val clue: String? = null,
    val wildernessClueBoost: Boolean? = null,
    val quest: String? = null,
    val questMode: String? = null,
    val area: String? = null,
)

public data class TomlDropHooks(
    val shouldDropLootingBag: Boolean = false,
    val shouldDropBrimstoneKey: Boolean = false,
    val wildernessClueBoost: Boolean? = null,
    val quest: String? = null,
    val questMode: String? = null,
    val area: String? = null,
)

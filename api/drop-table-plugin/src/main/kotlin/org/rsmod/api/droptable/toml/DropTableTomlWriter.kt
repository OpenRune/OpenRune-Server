package org.rsmod.api.droptable.toml

public object DropTableTomlWriter {
    public fun write(def: TomlDropTableDef): String {
        val sb = StringBuilder()
        sb.appendLine("id = ${quote(def.id)}")
        sb.appendLine("npcs = ${quoteList(def.npcs)}")
        if (def.areas.isNotEmpty()) {
            sb.appendLine("areas = ${quoteList(def.areas)}")
        }
        if (def.brimstoneKeyRoll) {
            sb.appendLine("brimstone_key_roll = true")
            if (def.brimstoneKeyRollKonarBonus) {
                sb.appendLine("brimstone_key_roll_konar_bonus = true")
            }
        }
        if (def.fossilRollChance > 0) {
            sb.appendLine("fossil_roll_chance = ${def.fossilRollChance}")
            sb.appendLine("fossil_roll_numulites = ${def.fossilRollNumulites}")
        }
        sb.appendLine()

        for (entry in def.guaranteed) {
            sb.appendLine("[[guaranteed]]")
            appendGuaranteedFields(sb, entry)
            sb.appendLine()
        }

        for (entry in def.preRoll) {
            sb.appendLine("[[pre_roll]]")
            appendChanceFields(sb, entry)
            sb.appendLine()
        }
        for (roll in def.preRollSeparateRolls) {
            sb.appendLine("[[pre_roll_separate_rolls]]")
            sb.appendLine("numerator = ${roll.numerator}")
            sb.appendLine("denominator = ${roll.denominator}")
            appendBoosted(sb, roll.boosted)
            sb.appendLine()
            for (entry in roll.entries) {
                appendWeightedEntry(sb, "pre_roll_separate_rolls.entries", entry)
            }
        }

        def.main?.let { section ->
            sb.appendLine("[main]")
            section.total?.let { sb.appendLine("total = $it") }
            section.name?.let { sb.appendLine("name = ${quote(it)}") }
            sb.appendLine()
            for (entry in section.entries) {
                appendWeightedEntry(sb, "main.entries", entry)
            }
            for (roll in section.separateRolls) {
                sb.appendLine("[[main.separate_rolls]]")
                sb.appendLine("numerator = ${roll.numerator}")
                sb.appendLine("denominator = ${roll.denominator}")
                appendBoosted(sb, roll.boosted)
                sb.appendLine()
                for (entry in roll.entries) {
                    appendWeightedEntry(sb, "main.separate_rolls.entries", entry)
                }
            }
        }

        for (entry in def.tertiary) {
            sb.appendLine("[[tertiary]]")
            appendChanceFields(sb, entry)
            sb.appendLine()
        }

        if (def.notes.isNotEmpty()) {
            sb.appendLine()
            for (note in def.notes) {
                sb.appendLine("# ${note.replace("\n", " ").trim()}")
            }
        }

        return sb.toString().trimEnd() + "\n"
    }

    private fun appendGuaranteedFields(sb: StringBuilder, entry: TomlGuaranteedEntry) {
        appendDrop(sb, entry.obj, entry.clue, entry.count, entry.countMin, entry.countMax)
        appendHooks(sb, entry.toHooks())
    }

    private fun appendChanceFields(sb: StringBuilder, entry: TomlChanceEntry) {
        sb.appendLine("numerator = ${entry.numerator}")
        sb.appendLine("denominator = ${entry.denominator}")
        appendBoosted(sb, entry.boosted)
        appendDrop(sb, entry.obj, entry.clue, entry.count, entry.countMin, entry.countMax)
        appendHooks(sb, entry.toHooks())
    }

    private fun appendWeightedEntry(sb: StringBuilder, path: String, entry: TomlWeightedEntry) {
        sb.appendLine("[[$path]]")
        appendWeightedFields(sb, entry)
        sb.appendLine()
        for (nested in entry.table) {
            appendWeightedEntry(sb, "$path.table", nested)
        }
        for (extra in entry.also) {
            sb.appendLine("[[$path.also]]")
            appendGuaranteedFields(sb, extra)
            sb.appendLine()
        }
    }

    private fun appendWeightedFields(sb: StringBuilder, entry: TomlWeightedEntry) {
        sb.appendLine("weight = ${entry.weight}")
        appendBoosted(sb, entry.boosted)
        when {
            entry.nothing -> sb.appendLine("nothing = true")
            entry.shared != null -> sb.appendLine("shared = ${quote(entry.shared)}")
            else -> appendDrop(sb, entry.obj, entry.clue, entry.count, entry.countMin, entry.countMax)
        }
        if (entry.rolls != 1) {
            sb.appendLine("rolls = ${entry.rolls}")
        }
        if (entry.multiplier != 1) {
            sb.appendLine("multiplier = ${entry.multiplier}")
        }
        appendHooks(sb, entry.toHooks())
    }

    private fun appendDrop(
        sb: StringBuilder,
        obj: String?,
        clue: String?,
        count: String?,
        countMin: Int?,
        countMax: Int?,
    ) {
        if (clue != null) {
            sb.appendLine("clue = ${quote(clue)}")
        } else if (obj != null) {
            sb.appendLine("obj = ${quote(obj)}")
            appendCount(sb, count, countMin, countMax)
        }
    }

    private fun appendBoosted(sb: StringBuilder, boosted: Boolean) {
        if (boosted) {
            sb.appendLine("boosted = true")
        }
    }

    private fun appendCount(
        sb: StringBuilder,
        count: String?,
        countMin: Int?,
        countMax: Int?,
    ) {
        when {
            countMin != null && countMax != null -> {
                if (countMin == countMax) {
                    sb.appendLine("count = $countMin")
                } else {
                    sb.appendLine("count = ${quote("$countMin..$countMax")}")
                }
            }
            countMin != null -> sb.appendLine("count = $countMin")
            count != null && count.isNotBlank() -> appendCountValue(sb, count)
        }
    }

    private fun appendCountValue(sb: StringBuilder, count: String) {
        if (".." in count) {
            sb.appendLine("count = ${quote(count)}")
        } else {
            count.toIntOrNull()?.let { sb.appendLine("count = $it") }
                ?: sb.appendLine("count = ${quote(count)}")
        }
    }

    private fun appendHooks(sb: StringBuilder, hooks: TomlDropHooks) {
        if (hooks.shouldDropLootingBag) {
            sb.appendLine("should_drop_looting_bag = true")
        }
        if (hooks.shouldDropBrimstoneKey) {
            sb.appendLine("should_drop_brimstone_key = true")
        }
        hooks.wildernessClueBoost?.let { sb.appendLine("wilderness_clue_boost = $it") }
        hooks.quest?.takeIf { it.isNotBlank() }?.let { quest ->
            sb.appendLine("quest = ${quote(quest)}")
            hooks.questMode?.takeIf { it.isNotBlank() }?.let { mode ->
                sb.appendLine("quest_mode = ${quote(mode)}")
            }
        }
        hooks.area?.let { sb.appendLine("area = ${quote(it)}") }
    }

    private fun quote(value: String): String =
        "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

    private fun quoteList(values: List<String>): String =
        values.joinToString(prefix = "[", postfix = "]") { quote(it) }

    private fun TomlGuaranteedEntry.toHooks(): TomlDropHooks =
        TomlDropHooks(
            shouldDropLootingBag = shouldDropLootingBag,
            shouldDropBrimstoneKey = shouldDropBrimstoneKey,
            quest = quest,
            questMode = questMode,
            area = area,
        )

    private fun TomlWeightedEntry.toHooks(): TomlDropHooks =
        TomlDropHooks(
            shouldDropLootingBag = shouldDropLootingBag,
            shouldDropBrimstoneKey = shouldDropBrimstoneKey,
            quest = quest,
            questMode = questMode,
            area = area,
        )

    private fun TomlChanceEntry.toHooks(): TomlDropHooks =
        TomlDropHooks(
            shouldDropLootingBag = shouldDropLootingBag,
            shouldDropBrimstoneKey = shouldDropBrimstoneKey,
            wildernessClueBoost = wildernessClueBoost,
            quest = quest,
            questMode = questMode,
            area = area,
        )
}

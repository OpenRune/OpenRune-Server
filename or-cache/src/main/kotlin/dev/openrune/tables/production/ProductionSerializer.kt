package dev.openrune.tables.production

import dev.openrune.definition.constants.ConstantProvider
import dev.openrune.definition.dbtables.DbSerializerColumn
import dev.openrune.definition.dbtables.DbSerializerRules
import dev.openrune.definition.dbtables.DbTableSerializer
import dev.openrune.definition.dbtables.DbTableSerializers
import dev.openrune.definition.diagnostics.Diagnostics
import dev.openrune.definition.util.CacheVarLiteral
import dev.openrune.toml.model.TomlValue

/** One item and how many of it a production row uses. */
data class ProductionItem(
    val symbol: String,
    val id: Int,
    val amount: Int,
)

/** One skill requirement on a production row. */
data class ProductionStatReq(
    val symbol: String,
    val id: Int,
    val level: Int,
)

/**
 * Author-facing production row. The serializer reads this shape, checks it, and packs it into
 * the standard production columns.
 */
data class ProductionRecipe(
    val inputs: List<ProductionItem>,
    val statReqs: List<ProductionStatReq>,
    val xp: Int,
    val outputs: List<ProductionItem>,
    val category: String?,
    val xpExtra: ProductionStatReq? = null,
)

/**
 * Rules a production table can define. Omitted keys keep the defaults the production DSL uses:
 * a category column is allowed, an output is required, and every row needs an input, a stat
 * requirement, and xp.
 */
data class ProductionRules(
    val includeCategory: Boolean = true,
    val requireOutput: Boolean = true,
    val requireInput: Boolean = true,
    val requireStatReq: Boolean = true,
    val requireXp: Boolean = true,
    val defaultCategory: String? = null,
    val xpScale: Int = 1,
    val includeXpExtra: Boolean = false,
) : DbSerializerRules

/** Registers the production serializer under its short name. Safe to call more than once. */
fun registerProductionSerializer() {
    DbTableSerializers.register(ProductionSerializer)
}

/**
 * Production rows stay in recipe form: `input`, `statReq`, `xp`, `output`, and optional
 * `category`. The packed columns are the same for every production table.
 */
object ProductionSerializer : DbTableSerializer {
    override val name: String = "production"

    override val ruleKeys: Set<String> = setOf(
        "includeCategory",
        "requireOutput",
        "requireInput",
        "requireStatReq",
        "requireXp",
        "defaultCategory",
        "xpScale",
        "includeXpExtra",
    )

    const val COL_INPUT = 0
    const val COL_STAT_REQ = 1
    const val COL_XP = 2
    const val COL_OUTPUT = 3
    const val COL_CATEGORY = 4
    const val COL_INPUT_AMOUNT = 5
    const val COL_OUTPUT_AMOUNT = 6
    const val COL_XP_EXTRA = 7

    override fun readRules(
        raw: Map<String, TomlValue>,
        lineOf: (String) -> Int?,
        diagnostics: Diagnostics,
    ): ProductionRules? {
        var failed = false
        raw.keys.filter { it !in ruleKeys }.forEach { key ->
            diagnostics.error(
                lineOf(key),
                "unknown production rule '$key'; expected ${ruleKeys.sorted().joinToString(", ")}",
            )
            failed = true
        }

        fun bool(key: String, default: Boolean): Boolean {
            val value = raw[key] ?: return default
            if (value is TomlValue.Bool) return value.value
            diagnostics.error(lineOf(key), "rule '$key' must be true or false")
            failed = true
            return default
        }

        val defaultCategory = when (val value = raw["defaultCategory"]) {
            null -> null
            is TomlValue.String -> value.value
            else -> {
                diagnostics.error(lineOf("defaultCategory"), "rule 'defaultCategory' must be a string")
                failed = true
                null
            }
        }

        val xpScale = when (val value = raw["xpScale"]) {
            null -> 1
            is TomlValue.Integer -> {
                if (value.value < 1 || value.value > Int.MAX_VALUE) {
                    diagnostics.error(lineOf("xpScale"), "rule 'xpScale' must be an integer of at least 1")
                    failed = true
                    1
                } else {
                    value.value.toInt()
                }
            }
            else -> {
                diagnostics.error(lineOf("xpScale"), "rule 'xpScale' must be an integer")
                failed = true
                1
            }
        }

        val rules = ProductionRules(
            includeCategory = bool("includeCategory", true),
            requireOutput = bool("requireOutput", true),
            requireInput = bool("requireInput", true),
            requireStatReq = bool("requireStatReq", true),
            requireXp = bool("requireXp", true),
            defaultCategory = defaultCategory,
            xpScale = xpScale,
            includeXpExtra = bool("includeXpExtra", false),
        )
        if (!rules.includeCategory && rules.defaultCategory != null) {
            diagnostics.error(
                lineOf("defaultCategory"),
                "defaultCategory needs includeCategory = true",
            )
            failed = true
        }
        return if (failed) null else rules
    }

    override fun columns(rules: DbSerializerRules): List<DbSerializerColumn> {
        val production = rules as ProductionRules
        return buildList {
            add(DbSerializerColumn("input", COL_INPUT, listOf(CacheVarLiteral.OBJ)))
            add(DbSerializerColumn("stat_req", COL_STAT_REQ, listOf(CacheVarLiteral.STAT, CacheVarLiteral.INT)))
            add(DbSerializerColumn("xp", COL_XP, listOf(CacheVarLiteral.INT)))
            add(DbSerializerColumn("output", COL_OUTPUT, listOf(CacheVarLiteral.OBJ)))
            add(DbSerializerColumn("category", COL_CATEGORY, listOf(CacheVarLiteral.STRING)))
            add(DbSerializerColumn("input_amount", COL_INPUT_AMOUNT, listOf(CacheVarLiteral.INT)))
            add(DbSerializerColumn("output_amount", COL_OUTPUT_AMOUNT, listOf(CacheVarLiteral.INT)))
            if (production.includeXpExtra) {
                add(DbSerializerColumn("xp_extra", COL_XP_EXTRA, listOf(CacheVarLiteral.STAT, CacheVarLiteral.INT)))
            }
        }
    }

    override fun rowKeys(rules: DbSerializerRules): Set<String> {
        val production = rules as ProductionRules
        return buildSet {
            add("input")
            add("statReq")
            add("xp")
            add("output")
            if (production.includeCategory) add("category")
            if (production.includeXpExtra) add("xpExtra")
        }
    }

    override fun expandRow(
        symbol: String,
        fields: Map<String, TomlValue>,
        rules: DbSerializerRules,
        lineOf: (String) -> Int?,
        headerLine: Int,
        diagnostics: Diagnostics,
    ): Map<Int, List<Any>>? {
        val production = rules as ProductionRules
        val recipe = readRecipe(symbol, fields, production, lineOf, headerLine, diagnostics) ?: return null
        return pack(recipe)
    }

    private fun readRecipe(
        symbol: String,
        fields: Map<String, TomlValue>,
        rules: ProductionRules,
        lineOf: (String) -> Int?,
        headerLine: Int,
        diagnostics: Diagnostics,
    ): ProductionRecipe? {
        var failed = false
        fun fail(line: Int?, message: String) {
            diagnostics.error(line, message)
            failed = true
        }

        val inputs = readItems(fields["input"], lineOf("input") ?: headerLine, "input", diagnostics)
        if (fields["input"] != null && inputs == null) failed = true
        if (rules.requireInput && inputs.isNullOrEmpty()) {
            fail(lineOf("input") ?: headerLine, "[[$symbol]] needs at least one input")
        }

        val outputs = readItems(fields["output"], lineOf("output") ?: headerLine, "output", diagnostics)
        if (fields["output"] != null && outputs == null) failed = true
        if (rules.requireOutput && outputs.isNullOrEmpty()) {
            fail(lineOf("output") ?: headerLine, "[[$symbol]] needs at least one output")
        }

        val statReqs = readStatReqs(fields["statReq"], lineOf("statReq") ?: headerLine, diagnostics)
        if (fields["statReq"] != null && statReqs == null) failed = true
        if (rules.requireStatReq && statReqs.isNullOrEmpty()) {
            fail(lineOf("statReq") ?: headerLine, "[[$symbol]] needs at least one statReq")
        }

        val xp = readXp(fields["xp"], rules, lineOf("xp") ?: headerLine, symbol, diagnostics)
        if (fields["xp"] != null && xp == null) failed = true
        if (fields["xp"] == null && rules.requireXp) fail(headerLine, "[[$symbol]] needs xp")

        val xpExtra = if (!rules.includeXpExtra) {
            if (fields["xpExtra"] != null) {
                fail(lineOf("xpExtra"), "[[$symbol]] sets xpExtra, but this table has includeXpExtra = false")
            }
            null
        } else {
            fields["xpExtra"]?.let { readStatReq(it, lineOf("xpExtra") ?: headerLine, "xpExtra", diagnostics) }
        }
        if (fields["xpExtra"] != null && xpExtra == null && rules.includeXpExtra) failed = true

        val category = when (val value = fields["category"]) {
            null -> rules.defaultCategory
            is TomlValue.String -> {
                if (!rules.includeCategory) {
                    fail(lineOf("category"), "[[$symbol]] sets category, but this table has includeCategory = false")
                    null
                } else {
                    value.value
                }
            }
            else -> {
                fail(lineOf("category"), "[[$symbol]] category must be a string")
                null
            }
        }

        if (failed || xp == null && rules.requireXp) return null
        return ProductionRecipe(
            inputs = inputs.orEmpty(),
            statReqs = statReqs.orEmpty(),
            xp = xp ?: 0,
            outputs = outputs.orEmpty(),
            category = category,
            xpExtra = xpExtra,
        )
    }

    private fun readXp(
        value: TomlValue?,
        rules: ProductionRules,
        line: Int?,
        symbol: String,
        diagnostics: Diagnostics,
    ): Int? {
        if (value == null) return null
        val scaled = when (value) {
            is TomlValue.Integer -> value.value.toDouble() * rules.xpScale
            is TomlValue.Double -> {
                if (rules.xpScale == 1) {
                    diagnostics.error(line, "[[$symbol]] xp must be an integer")
                    return null
                }
                value.value * rules.xpScale
            }
            else -> {
                diagnostics.error(line, "[[$symbol]] xp must be a number")
                return null
            }
        }
        val rounded = kotlin.math.round(scaled)
        if (rounded < Int.MIN_VALUE || rounded > Int.MAX_VALUE) {
            diagnostics.error(line, "[[$symbol]] xp does not fit in 32 bits")
            return null
        }
        return rounded.toInt()
    }

    private fun pack(recipe: ProductionRecipe): Map<Int, List<Any>> {
        val cells = linkedMapOf<Int, List<Any>>()
        if (recipe.inputs.isNotEmpty()) {
            cells[COL_INPUT] = recipe.inputs.map { it.id }
            cells[COL_INPUT_AMOUNT] = recipe.inputs.map { it.amount }
        }
        if (recipe.statReqs.isNotEmpty()) {
            cells[COL_STAT_REQ] = recipe.statReqs.flatMap { listOf(it.id, it.level) }
        }
        cells[COL_XP] = listOf(recipe.xp)
        if (recipe.outputs.isNotEmpty()) {
            cells[COL_OUTPUT] = recipe.outputs.map { it.id }
            cells[COL_OUTPUT_AMOUNT] = recipe.outputs.map { it.amount }
        }
        recipe.category?.let { cells[COL_CATEGORY] = listOf(it) }
        recipe.xpExtra?.let { cells[COL_XP_EXTRA] = listOf(it.id, it.level) }
        return cells
    }

    private fun readItems(
        value: TomlValue?,
        line: Int?,
        what: String,
        diagnostics: Diagnostics,
    ): List<ProductionItem>? {
        if (value == null) return emptyList()
        val entries = when (value) {
            is TomlValue.List -> {
                if (value.elements.isEmpty()) {
                    diagnostics.error(line, "$what is empty; omit the key instead of assigning []")
                    return null
                }
                value.elements
            }
            else -> listOf(value)
        }
        val items = mutableListOf<ProductionItem>()
        var failed = false
        entries.forEachIndexed { index, entry ->
            val item = readItem(entry, line, "$what entry ${index + 1}", diagnostics)
            if (item == null) failed = true else items += item
        }
        return if (failed) null else items
    }

    private fun readItem(
        value: TomlValue,
        line: Int?,
        what: String,
        diagnostics: Diagnostics,
    ): ProductionItem? {
        val symbolValue: TomlValue
        val amount: Int
        when (value) {
            is TomlValue.String -> {
                symbolValue = value
                amount = 1
            }
            is TomlValue.List -> {
                if (value.elements.size != 2) {
                    diagnostics.error(line, "$what must be a symbol, [symbol, amount], or { obj = symbol, amount = n }")
                    return null
                }
                symbolValue = value.elements[0]
                amount = readAmount(value.elements[1], line, what, diagnostics) ?: return null
            }
            is TomlValue.Map -> {
                val unknown = value.properties.keys - setOf("obj", "amount")
                if (unknown.isNotEmpty()) {
                    diagnostics.error(line, "$what has unknown key '${unknown.first()}'; expected obj, amount")
                    return null
                }
                symbolValue = value.properties["obj"] ?: run {
                    diagnostics.error(line, "$what needs obj")
                    return null
                }
                amount = value.properties["amount"]?.let { readAmount(it, line, what, diagnostics) ?: return null } ?: 1
            }
            else -> {
                diagnostics.error(line, "$what must be a symbol, [symbol, amount], or { obj = symbol, amount = n }")
                return null
            }
        }
        val symbol = (symbolValue as? TomlValue.String)?.value
        val id = readSymbol("obj", symbolValue, line, what, diagnostics) ?: return null
        return ProductionItem(symbol ?: id.toString(), id, amount)
    }

    private fun readAmount(
        value: TomlValue,
        line: Int?,
        what: String,
        diagnostics: Diagnostics,
    ): Int? {
        if (value !is TomlValue.Integer || value.value < 1 || value.value > Int.MAX_VALUE) {
            diagnostics.error(line, "$what amount must be an integer of at least 1")
            return null
        }
        return value.value.toInt()
    }

    private fun readStatReqs(
        value: TomlValue?,
        line: Int?,
        diagnostics: Diagnostics,
    ): List<ProductionStatReq>? {
        if (value == null) return emptyList()
        if (value !is TomlValue.List || value.elements.isEmpty()) {
            diagnostics.error(line, "statReq must be [stat, level] or a list of those pairs")
            return null
        }
        val pairs = if (value.elements.all { it is TomlValue.List }) {
            value.elements
        } else {
            listOf(value)
        }
        val reqs = mutableListOf<ProductionStatReq>()
        var failed = false
        pairs.forEachIndexed { index, pair ->
            val req = readStatReq(pair, line, "statReq entry ${index + 1}", diagnostics)
            if (req == null) failed = true else reqs += req
        }
        return if (failed) null else reqs
    }

    private fun readStatReq(
        value: TomlValue,
        line: Int?,
        what: String,
        diagnostics: Diagnostics,
    ): ProductionStatReq? {
        if (value !is TomlValue.List || value.elements.size != 2) {
            diagnostics.error(line, "$what must be [stat, level]")
            return null
        }
        val symbolValue = value.elements[0]
        val symbol = (symbolValue as? TomlValue.String)?.value
        val id = readSymbol("stat", symbolValue, line, what, diagnostics) ?: return null
        val levelValue = value.elements[1]
        if (levelValue !is TomlValue.Integer || levelValue.value < 0 || levelValue.value > Int.MAX_VALUE) {
            diagnostics.error(line, "$what level must be an integer of at least 0")
            return null
        }
        return ProductionStatReq(symbol ?: id.toString(), id, levelValue.value.toInt())
    }

    private fun readSymbol(
        table: String,
        value: TomlValue,
        line: Int?,
        what: String,
        diagnostics: Diagnostics,
    ): Int? {
        if (value is TomlValue.Integer) {
            diagnostics.error(
                line,
                "$what is $table; write the $table gameval symbol, not the raw id ${value.value}",
            )
            return null
        }
        if (value !is TomlValue.String) {
            diagnostics.error(line, "$what takes a \"$table.…\" symbol, but ${describe(value)} was given")
            return null
        }

        val symbol = value.value
        val prefix = symbol.substringBefore('.', missingDelimiterValue = "")
        if (prefix.isEmpty()) {
            diagnostics.error(
                line,
                "$what; \"$symbol\" is not a gameval symbol (expected \"$table.$symbol\")",
            )
            return null
        }
        if (!prefix.equals(table, ignoreCase = true)) {
            diagnostics.error(
                line,
                "$what symbol must come from the '$table' table, but \"$symbol\" is from '$prefix'",
            )
            return null
        }

        val mapped = ConstantProvider.getMappingOrNull(symbol)
        if (mapped == null) {
            diagnostics.error(line, "$what references \"$symbol\", which no gameval table defines")
            return null
        }
        if (mapped == -1) {
            diagnostics.error(
                line,
                "$what references \"$symbol\", which is still the -1 placeholder; " +
                    "run the gameval merge so it gets a real id",
            )
            return null
        }
        return mapped
    }

    private fun describe(value: TomlValue): String = when (value) {
        is TomlValue.String -> "\"${value.value}\""
        is TomlValue.Integer -> value.value.toString()
        is TomlValue.Bool -> value.value.toString()
        is TomlValue.List -> "an array"
        is TomlValue.Map -> "a table"
        else -> value.toString()
    }
}

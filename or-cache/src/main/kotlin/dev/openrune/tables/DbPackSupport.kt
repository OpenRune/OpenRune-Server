package dev.openrune.tables

import dev.openrune.definition.constants.ConstantProvider
import dev.openrune.definition.dbtables.DBRow
import dev.openrune.definition.dbtables.DBTable
import dev.openrune.definition.dbtables.DbColumnPresets
import dev.openrune.definition.dbtables.DbPresetColumn
import dev.openrune.definition.dbtables.DbResolveContext
import dev.openrune.definition.dbtables.DbTableResolver
import dev.openrune.definition.dbtables.DbTableResolvers
import dev.openrune.definition.diagnostics.Diagnostics
import dev.openrune.definition.type.ObjectType
import dev.openrune.definition.util.CacheVarLiteral
import dev.openrune.filesystem.Cache
import dev.openrune.tables.production.registerProductionSerializer
import dev.openrune.tools.SlayerBossKeys
import dev.openrune.types.SlayerNpcData
import dev.openrune.OsrsCacheProvider

fun registerDbTableSupport() {
    registerProductionSerializer()
    DbTableResolvers.register(FarmingArtResolver)
    DbTableResolvers.register(SlayerNpcResolver)
    DbTableResolvers.register(SlayerBossTaskResolver)
    DbTableResolvers.register(SymbolIdResolver)
    DbColumnPresets.register("crafting_product", craftingProductColumns())
}

fun bindDbResolveContext(
    cache: Cache?,
    revision: Int,
    slayerData: Map<Int, SlayerNpcData> = emptyMap(),
) {
    DbTableResolvers.context = ServerDbResolveContext(cache, revision, slayerData)
}

private class ServerDbResolveContext(
    cache: Cache?,
    revision: Int,
    private val slayerData: Map<Int, SlayerNpcData>,
) : DbResolveContext {
    private val objects: Map<Int, ObjectType> = if (cache == null) {
        emptyMap()
    } else {
        mutableMapOf<Int, ObjectType>().also { OsrsCacheProvider.ObjectDecoder(revision).load(cache, it) }
    }
    private val bossKey: ((String) -> Int)? = cache?.let { SlayerBossKeys.load(it, revision) }

    override fun locTransforms(locId: Int): List<Int>? = objects[locId]?.transforms

    override fun mapping(symbol: String): Int? = ConstantProvider.getMappingOrNull(symbol)

    fun npcs(tasks: List<Int>, variant: Int): List<Int> =
        slayerData
            .filter { (_, npc) -> npc.variant == variant && npc.keys.any { it in tasks } }
            .keys
            .sorted()

    fun boss(symbol: String): Int? = bossKey?.invoke(symbol)
}

private object FarmingArtResolver : DbTableResolver {
    override val name: String = "farming_art"

    private val parents = mapOf(
        "ALLOTMENT" to "loc.farming_veg_patch_1",
        "FLOWER" to "loc.farming_flower_patch_1",
        "HERB" to "loc.farming_herb_patch_1",
        "TREE" to "loc.farming_tree_patch_1",
    )

    override fun resolve(
        table: DBTable,
        row: DBRow,
        columnId: Int,
        values: List<Any>,
        context: DbResolveContext,
        diagnostics: Diagnostics,
    ): List<Any>? {
        if (values.all { it is Number }) return values
        val categoryId = table.columns.entries.firstOrNull { it.value.rscmName == "category" }?.key
        val category = categoryId?.let { row.columns[it]?.firstOrNull() as? String }
        val parentSymbol = category?.let { parents[it] }
        val parentId = parentSymbol?.let { context.mapping(it) }
        val transforms = parentId?.let { context.locTransforms(it) }
        if (transforms == null) {
            diagnostics.error(
                "row '${row.rscmName}' cannot resolve farming art; the patch transform table is not loaded",
            )
            return null
        }
        val out = mutableListOf<Any>()
        var failed = false
        values.forEach { value ->
            when (value) {
                is Number -> out += value.toInt()
                is String -> {
                    val locId = context.mapping(value)
                    val index = locId?.let { transforms.indexOf(it) } ?: -1
                    if (index < 0) {
                        diagnostics.error("row '${row.rscmName}' art loc '$value' is not in the $category transform table")
                        failed = true
                    } else {
                        out += index
                    }
                }
                else -> {
                    diagnostics.error("row '${row.rscmName}' art value is neither a loc symbol nor an index")
                    failed = true
                }
            }
        }
        return if (failed) null else out
    }
}

private object SlayerNpcResolver : DbTableResolver {
    override val name: String = "slayer_npcs"

    override fun resolve(
        table: DBTable,
        row: DBRow,
        columnId: Int,
        values: List<Any>,
        context: DbResolveContext,
        diagnostics: Diagnostics,
    ): List<Any>? {
        if (values.isNotEmpty() && values.none { it is String && it == "auto" }) return values
        val server = context as? ServerDbResolveContext
        if (server == null) {
            diagnostics.error("row '${row.rscmName}' needs slayer monster data to fill npcs")
            return null
        }
        val taskCol = table.columns.entries.first { it.value.rscmName == "task" || it.value.rscmName == "tasks" }.key
        val variantCol = table.columns.entries.first { it.value.rscmName == "variant" }.key
        val tasks = row.columns[taskCol]?.mapNotNull { (it as? Number)?.toInt() }.orEmpty()
        val variant = (row.columns[variantCol]?.firstOrNull() as? Number)?.toInt() ?: 1
        val npcs = server.npcs(tasks, variant)
        if (npcs.isEmpty()) {
            diagnostics.error("row '${row.rscmName}' found no slayer npcs for tasks $tasks variant $variant")
            return null
        }
        return npcs
    }
}

private object SlayerBossTaskResolver : DbTableResolver {
    override val name: String = "slayer_boss_task"

    override fun resolve(
        table: DBTable,
        row: DBRow,
        columnId: Int,
        values: List<Any>,
        context: DbResolveContext,
        diagnostics: Diagnostics,
    ): List<Any>? {
        val server = context as? ServerDbResolveContext
        val out = mutableListOf<Any>()
        var failed = false
        values.forEach { value ->
            when (value) {
                is Number -> out += value.toInt()
                is String -> {
                    val key = server?.boss(value)
                    if (key == null) {
                        diagnostics.error("row '${row.rscmName}' cannot resolve boss task '$value'")
                        failed = true
                    } else {
                        out += key
                    }
                }
            }
        }
        return if (failed) null else out
    }
}

private object SymbolIdResolver : DbTableResolver {
    override val name: String = "symbol_id"

    override fun resolve(
        table: DBTable,
        row: DBRow,
        columnId: Int,
        values: List<Any>,
        context: DbResolveContext,
        diagnostics: Diagnostics,
    ): List<Any>? {
        val out = mutableListOf<Any>()
        var failed = false
        values.forEach { value ->
            when (value) {
                is Number -> out += value.toInt()
                is String -> {
                    val id = context.mapping(value)
                    if (id == null || id == -1) {
                        diagnostics.error("row '${row.rscmName}' references \"$value\", which no gameval table defines")
                        failed = true
                    } else {
                        out += id
                    }
                }
                else -> {
                    diagnostics.error("row '${row.rscmName}' needs a symbol or integer")
                    failed = true
                }
            }
        }
        return if (failed) null else out
    }
}

private fun craftingProductColumns(): List<DbPresetColumn> = listOf(
    DbPresetColumn("section", listOf(CacheVarLiteral.STRING)),
    DbPresetColumn("success_low", listOf(CacheVarLiteral.INT)),
    DbPresetColumn("success_high", listOf(CacheVarLiteral.INT)),
    DbPresetColumn("ticks", listOf(CacheVarLiteral.INT)),
    DbPresetColumn("fail_xp", listOf(CacheVarLiteral.INT)),
    DbPresetColumn("fail_item", listOf(CacheVarLiteral.OBJ)),
    DbPresetColumn("anim", listOf(CacheVarLiteral.STRING)),
    DbPresetColumn("spotanim", listOf(CacheVarLiteral.STRING)),
    DbPresetColumn("triggers", listOf(CacheVarLiteral.OBJ)),
    DbPresetColumn("xp_extra", listOf(CacheVarLiteral.STAT, CacheVarLiteral.INT), listOf("stat", "xp")),
    DbPresetColumn("tool", listOf(CacheVarLiteral.OBJ)),
    DbPresetColumn("sound", listOf(CacheVarLiteral.STRING)),
    DbPresetColumn("message", listOf(CacheVarLiteral.STRING)),
    DbPresetColumn("action_name", listOf(CacheVarLiteral.STRING)),
    DbPresetColumn("confirm_title", listOf(CacheVarLiteral.STRING)),
    DbPresetColumn("confirm_warning", listOf(CacheVarLiteral.STRING)),
    DbPresetColumn("result_dialogue", listOf(CacheVarLiteral.STRING)),
    DbPresetColumn(
        "quest_req",
        listOf(CacheVarLiteral.STRING, CacheVarLiteral.INT),
        listOf("quest", "compare"),
        allowedValues = listOf(null, setOf(0, 1, 2)),
    ),
    DbPresetColumn(
        "unlock_varbit",
        listOf(CacheVarLiteral.STRING, CacheVarLiteral.INT, CacheVarLiteral.INT),
        listOf("varbit", "compare", "value"),
        allowedValues = listOf(null, setOf(0, 1, 2, 3, 4, 5), null),
    ),
    DbPresetColumn("locked_message", listOf(CacheVarLiteral.STRING)),
)

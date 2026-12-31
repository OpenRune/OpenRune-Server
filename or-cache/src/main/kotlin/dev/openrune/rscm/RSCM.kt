package dev.openrune.rscm

import dev.openrune.definition.constants.ConstantProvider
import dev.openrune.rscm.RSCMType.Companion.RSCM_PREFIXES
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap
import java.util.concurrent.ConcurrentHashMap

enum class RSCMType(val prefix: String) {
    AMBIENTSOUNDS("ambientsounds"),
    AREA("area"),
    BAS("bas"),
    CATEGORY("category"),
    CLIENTSCRIPT("clientscript"),
    COMPONENT("component"),
    CONTENT("content"),
    CONTROLLER("controller"),
    DROP_TRIGGER("droptrigger"),
    CURRENCY("currency"),
    DBCOL("dbcol"),
    DBROW("dbrow"),
    DBTABLE("dbtable"),
    ENUM("enum"),
    FONT("font"),
    HEADBAR("headbar"),
    HITMARK("hitmark"),
    HUNT("hunt"),
    INTERFACE("interface"),
    INV("inv"),
    JINGLE("jingle"),
    LOC("loc"),
    MESANIM("mesanim"),
    MIDI("midi"),
    MODELS("models"),
    NPC("npc"),
    OBJ("obj"),
    PARAM("param"),
    PROJANIM("projanim"),
    QUEUE("queue"),
    SEQ("seq"),
    SPOTANIM("spotanim"),
    STAT("stat"),
    STRUCT("struct"),
    SYNTH("synth"),
    TIMER("timer"),
    VARBIT("varbit"),
    VARCON("varcon"),
    VARN("varn"),
    VAROBJ("varobj"),
    VARP("varp"),
    WALKTRIGGER("walktrigger");

    companion object {
        val RSCM_PREFIXES = entries.map { it.prefix }.toSet()
    }
}

object RSCM {

    val NONE = "NONE"

    // O(1) prefix validation instead of scanning with startsWith
    private val PREFIX_SET = RSCM_PREFIXES.toHashSet()

    // Cache for resolved mappings
    private val cache = ConcurrentHashMap<String, Int>(1024)

    // `ConstantProvider.getReverseMapping` is a linear scan of the whole table, so id -> symbol is
    // memoised on the packed (table, id) pair the same way the symbol -> id direction is.
    private val reverseCache = ConcurrentHashMap<Long, String>(1024)

    // One scan per table rather than one per id: the first reverse lookup against a table inverts
    // it into an id -> symbol index. Ids inserted into `mappings` after that are missing from the
    // index and fall through to the scan, so it can never answer where the scan would not.
    private val reverseTables = ConcurrentHashMap<RSCMType, Int2ObjectOpenHashMap<String>>()

    fun getRSCM(entity: Array<String>): List<Int> = entity.map { getRSCM(it) }

    fun String.asRSCM(): Int = getRSCM(this)

    fun String.asRSCM(type: RSCMType): Int {
        require(hasPrefix(this, type.prefix)) {
            "Invalid RSCM key. Expected prefix '${type.prefix}', got '${extractPrefix(this)}'"
        }
        return getRSCM(this)
    }

    fun requireRSCM(type: RSCMType, vararg entities: String) {
        for (entity in entities) {
            if (entity != NONE) {
                if (!hasPrefix(entity, type.prefix)) {
                    val prefix = extractPrefix(entity)
                    error("Invalid RSCM key. Expected '${type.prefix}', got '$prefix'")
                }
            }
        }
    }

    fun getReverseMapping(table: RSCMType, value: Int): String {
        if (value == -1) return "-1"
        reverseIndex(table)?.get(value)?.let { return it }
        val key = (table.ordinal.toLong() shl 32) or (value.toLong() and 0xFFFFFFFFL)
        return reverseCache.getOrPut(key) { ConstantProvider.getReverseMapping(table.prefix, value) }
    }

    /**
     * Inverts [table] on first use, or `null` while it has no mappings to invert. Duplicate ids
     * keep the symbol that comes first in iteration order, which is the one the scan in
     * `ConstantProvider.getReverseMapping` stops on.
     */
    private fun reverseIndex(table: RSCMType): Int2ObjectOpenHashMap<String>? {
        reverseTables[table]?.let { return it }
        val entries = ConstantProvider.mappings[table.prefix]
        if (entries.isNullOrEmpty()) return null
        val index = Int2ObjectOpenHashMap<String>(entries.size)
        for ((symbol, id) in entries) {
            if (id != -1 && !index.containsKey(id)) {
                index.put(id, symbol)
            }
        }
        reverseTables[table] = index
        return index
    }

    fun getRSCM(entity: String): Int {
        if (entity == NONE) return -1

        return cache.getOrPut(entity) {
            val prefix = extractPrefix(entity)

            require(prefix in PREFIX_SET) {
                "Prefix not found for '$prefix'"
            }

            ConstantProvider.getMapping(entity)
        }
    }

    fun getRSCMOrNull(entity: String, type: RSCMType): Int? {
        if (!hasPrefix(entity, type.prefix)) return null
        return cache[entity] ?: ConstantProvider.getMappingOrNull(entity)?.also { cache[entity] = it }
    }

    private fun hasPrefix(entity: String, prefix: String): Boolean =
        entity.startsWith(prefix) &&
            (entity.length == prefix.length || entity[prefix.length] == '.')

    private fun extractPrefix(entity: String): String {
        val idx = entity.indexOf('.')
        return if (idx == -1) entity else entity.substring(0, idx)
    }
}

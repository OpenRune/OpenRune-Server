package org.rsmod.content.skills.construction.rooms

import dev.openrune.ServerCacheManager
import dev.openrune.types.ObjectServerType

/**
 * Looks house locs up by their full gameval. Callers pass `"loc.poh_sink_1"` rather than a bare
 * `"poh_sink_1"` so `checkGamevals` can verify every name against the cache; a bare name would
 * otherwise resolve to null and silently leave its hotspot unregistered.
 */
object PohLocResolver {
    private const val LOC_PREFIX = "loc."

    val typesByInternalName: Map<String, ObjectServerType> by lazy {
        ServerCacheManager.getObjects().values.associateBy { it.internalName }
    }

    fun resolveLocType(gameval: String): ObjectServerType? =
        typesByInternalName[requireLocGameval(gameval)]

    fun resolveLocId(gameval: String): Int? = resolveLocType(gameval)?.id

    /**
     * Every loc whose name begins with [namePrefix], for the hotspots that come in numbered sets
     * (`poh_menagerie_pethouse_1`, `_2`, ...). The prefix is a bare name because it is not itself a
     * gameval, so unlike the exact lookups above `checkGamevals` cannot verify it.
     */
    fun resolveLocIds(namePrefix: String): List<Int> {
        val prefix = LOC_PREFIX + namePrefix
        return typesByInternalName.entries.filter { it.key.startsWith(prefix) }.map { it.value.id }
    }

    private fun requireLocGameval(gameval: String): String {
        require(gameval.startsWith(LOC_PREFIX)) {
            "House loc lookups take a full gameval, not a bare name: $gameval"
        }
        return gameval
    }
}

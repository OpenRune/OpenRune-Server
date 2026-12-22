package org.rsmod.content.skills.construction.rooms

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ObjectServerType

/**
 * Looks house locs up by their full gameval. Callers pass `"loc.poh_sink_1"` rather than a bare
 * `"poh_sink_1"` so `checkGamevals` can verify every name against the cache; a bare name would
 * otherwise resolve to null and silently leave its hotspot unregistered.
 */
object PohLocResolver {
    private const val LOC_PREFIX = "loc."

    fun resolveLocType(gameval: String): ObjectServerType? =
        resolveLocId(gameval)?.let(ServerCacheManager::getObject)

    /** Resolved forward through the gameval table, so no loc is named in reverse to find one. */
    fun resolveLocId(gameval: String): Int? =
        RSCM.getRSCMOrNull(requireLocGameval(gameval), RSCMType.LOC)

    /**
     * Every house loc whose name begins with [namePrefix], for the hotspots that come in numbered
     * sets (`poh_menagerie_pethouse_1`, `_2`, ...). The prefix is a bare name because it is not
     * itself a gameval, so unlike the exact lookups above `checkGamevals` cannot verify it.
     */
    fun resolveLocIds(namePrefix: String): List<Int> {
        val prefix = LOC_PREFIX + namePrefix
        return houseLocsByName.entries.filter { it.key.startsWith(prefix) }.map { it.value.id }
    }

    /**
     * Name to type for house locs only. Naming a loc costs a scan of the whole loc table, and the
     * cache holds ~64k of them, so this is restricted to the two categories house locs belong to —
     * naming all of them instead took ten seconds of boot.
     */
    private val houseLocsByName: Map<String, ObjectServerType> by lazy {
        val categories =
            setOf(
                "category.poh_build_hotspot".asRSCM(RSCMType.CATEGORY),
                "category.poh_built_furniture".asRSCM(RSCMType.CATEGORY),
            )
        ServerCacheManager.getObjects()
            .values
            .filter { it.category in categories }
            .associateBy { it.internalName }
    }

    private fun requireLocGameval(gameval: String): String {
        require(gameval.startsWith(LOC_PREFIX)) {
            "House loc lookups take a full gameval, not a bare name: $gameval"
        }
        return gameval
    }
}

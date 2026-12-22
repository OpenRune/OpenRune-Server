package org.rsmod.content.skills.construction.rooms

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ObjectServerType

object PohLocResolver {
    private const val LOC_PREFIX = "loc."

    fun resolveLocType(gameval: String): ObjectServerType? =
        resolveLocId(gameval)?.let(ServerCacheManager::getObject)

    fun resolveLocId(gameval: String): Int? =
        RSCM.getRSCMOrNull(requireLocGameval(gameval), RSCMType.LOC)

    fun resolveLocIds(namePrefix: String): List<Int> {
        val prefix = LOC_PREFIX + namePrefix
        return houseLocsByName.entries.filter { it.key.startsWith(prefix) }.map { it.value.id }
    }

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

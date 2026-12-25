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

    fun resolveLocIds(namePrefix: String): List<Int> = resolveLocTypes(namePrefix).map { it.id }

    fun requireLocId(gameval: String): Int = requireLocType(gameval).id

    /** Fails startup when [gameval] is gone or lost [op], instead of leaving [action] dead. */
    fun requireLocId(gameval: String, op: Int, action: String): Int {
        val type = requireLocType(gameval)
        check(type.offersOp(op)) { "House loc `$gameval` has no op$op to bind '$action' to." }
        return type.id
    }

    fun requireLocIds(namePrefix: String, op: Int, action: String): List<Int> {
        val ids = resolveLocTypes(namePrefix).filter { it.offersOp(op) }.map { it.id }
        check(ids.isNotEmpty()) {
            "No house loc named `$LOC_PREFIX$namePrefix*` has an op$op to bind '$action' to."
        }
        return ids
    }

    private fun requireLocType(gameval: String): ObjectServerType =
        checkNotNull(resolveLocType(gameval)) { "House loc `$gameval` is not in the cache." }

    private fun resolveLocTypes(namePrefix: String): List<ObjectServerType> {
        require(!namePrefix.startsWith(LOC_PREFIX)) {
            "House loc prefixes are bare names, not gamevals: $namePrefix"
        }
        val prefix = LOC_PREFIX + namePrefix
        return houseLocsByName.entries.filter { it.key.startsWith(prefix) }.map { it.value }
    }

    private fun ObjectServerType.offersOp(op: Int): Boolean =
        hasOwnOp(op) ||
            multiLoc.any { child -> ServerCacheManager.getObject(child)?.hasOwnOp(op) == true }

    private fun ObjectServerType.hasOwnOp(op: Int): Boolean =
        !actions.getOpOrNull(op - 1).isNullOrBlank()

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

package org.rsmod.content.skills.construction.rooms

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ObjectServerType

object PohLocResolver {
    private const val LOC_PREFIX = "loc."

    fun resolveLocType(gameval: String): ObjectServerType? =
        resolveLocId(gameval)?.let(ServerCacheManager::getObject)

    fun resolveLocId(gameval: String): Int? =
        RSCM.getRSCMOrNull(requireLocGameval(gameval), RSCMType.LOC)

    fun requireLocId(gameval: String): Int = requireLocType(gameval).id

    /** Fails startup when [gameval] is gone or lost [op], instead of leaving [action] dead. */
    fun requireLocId(gameval: String, op: Int, action: String): Int =
        requireLocId(requireLocType(gameval), op, action)

    fun requireLocId(type: ObjectServerType, op: Int, action: String): Int {
        check(type.offersOp(op)) { "House loc `${type.gameval}` has no op$op to bind '$action' to." }
        return type.id
    }

    private fun requireLocType(gameval: String): ObjectServerType =
        checkNotNull(resolveLocType(gameval)) { "House loc `$gameval` is not in the cache." }

    private fun ObjectServerType.offersOp(op: Int): Boolean =
        hasOwnOp(op) ||
            multiLoc.any { child -> ServerCacheManager.getObject(child)?.hasOwnOp(op) == true }

    private fun ObjectServerType.hasOwnOp(op: Int): Boolean =
        !actions.getOpOrNull(op - 1).isNullOrBlank()

    private fun requireLocGameval(gameval: String): String {
        require(gameval.startsWith(LOC_PREFIX)) {
            "House loc lookups take a full gameval, not a bare name: $gameval"
        }
        return gameval
    }
}

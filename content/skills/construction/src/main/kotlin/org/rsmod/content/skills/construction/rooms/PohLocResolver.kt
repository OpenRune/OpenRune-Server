package org.rsmod.content.skills.construction.rooms

import dev.openrune.ServerCacheManager
import dev.openrune.types.ObjectServerType

object PohLocResolver {
    val typesByInternalName: Map<String, ObjectServerType> by lazy {
        ServerCacheManager.getObjects().values.associateBy { it.internalName }
    }

    fun resolveLocType(name: String): ObjectServerType? = typesByInternalName["loc.$name"]

    fun resolveLocId(name: String): Int? = typesByInternalName["loc.$name"]?.id

    fun resolveLocIds(prefix: String): List<Int> {
        val fullPrefix = "loc.$prefix"
        return typesByInternalName.entries
            .filter { it.key.startsWith(fullPrefix) }
            .map { it.value.id }
    }
}

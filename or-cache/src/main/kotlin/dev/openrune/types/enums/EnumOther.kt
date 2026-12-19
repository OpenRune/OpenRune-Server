package dev.openrune.types.enums

import dev.openrune.ServerCacheManager

public inline fun <reified K : Any, reified V : Any> enum(internal: String): EnumTypeMap<K, V> {
    val raw = ServerCacheManager.getEnum("enum.${internal}") ?: error("Error finding enum")
    return EnumTypeMap(raw)
}

public inline fun <reified K : Any, reified V : Any> enum(id: Int): EnumTypeMap<K, V> {
    val raw = ServerCacheManager.getEnum(id) ?: error("Error finding enum")
    return EnumTypeMap(raw)
}


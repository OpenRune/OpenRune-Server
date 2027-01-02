package org.rsmod.content.events.randomevents

import dev.openrune.ServerCacheManager
import dev.openrune.types.enums.EnumTypeMap

/** Reads an enum an event cannot do without, so that a gap in the cache stops the boot. */
internal fun <K : Any, V : Any> requireEnum(symbol: String): Map<K, V> {
    val type = checkNotNull(ServerCacheManager.getEnum(symbol)) { "Missing enum: $symbol" }
    val entries = EnumTypeMap<K, V>(type).backing
    check(entries.isNotEmpty()) { "Empty enum: $symbol" }
    return entries.mapValues { (key, value) ->
        checkNotNull(value) { "No value for $key in $symbol" }
    }
}

/** The sequences of an enum that holds them as plain ids. */
internal fun requireSeqs(symbol: String): Map<Int, String> =
    requireEnum<Int, Int>(symbol).mapValues { (key, seq) ->
        checkNotNull(ServerCacheManager.getAnim(seq)) { "No seq for $key in $symbol" }.gameval
    }

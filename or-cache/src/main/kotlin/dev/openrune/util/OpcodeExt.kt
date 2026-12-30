package dev.openrune.util

import dev.openrune.ParamMap
import dev.openrune.definition.opcode.DefinitionOpcode
import dev.openrune.definition.opcode.impl.definitionOpcodeParams
import kotlin.reflect.KMutableProperty1

/**
 * Decoded params are copied once, into a single map that both the raw property and the [ParamMap]
 * then reference.
 *
 * `filterValues().mapValues().toMutableMap()` used to build three throwaway maps per type before
 * handing a fourth to `toParamMap`, and the raw property and the `ParamMap` each retained a separate
 * copy of identical content. Across the ~21k types that carry params that was ~9MB of duplicate
 * `LinkedHashMap` nodes. Nothing mutates either reference after decode, so sharing is safe.
 */
fun <T> DefinitionOpcodeParamMap(
    opcode: Int,
    property: KMutableProperty1<T, MutableMap<Int, Any>?>,
    property2: KMutableProperty1<T, ParamMap?>
): DefinitionOpcode<T> = definitionOpcodeParams(
    opcode,
    { def -> property.get(def) },
    { def, map ->
        val nonNullMap = map?.let { source ->
            val target = LinkedHashMap<Int, Any>(source.size.coerceAtLeast(1) * 2)
            for ((key, value) in source) {
                if (value != null) {
                    target[key] = value
                }
            }
            target
        }

        property.set(def, nonNullMap)
        property2.set(def, nonNullMap?.let { ParamMap(primitiveMap = it) })
    }
)

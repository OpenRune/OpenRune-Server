package dev.openrune

import dev.openrune.literal.CacheVarTypeMap
import kotlin.reflect.KClass

public data class TypedParamType<T : Any>(
    public val raw: dev.openrune.definition.type.ParamType,
    public val expectedType: KClass<T>,
) {
    public val id: Int
        get() = raw.id
}

public object ParamTypes {
    public inline fun <reified T : Any> byId(id: Int): TypedParamType<T> = byId(id, T::class)

    public fun <T : Any> byId(id: Int, expectedType: KClass<T>): TypedParamType<T> {
        val raw = checkNotNull(ServerCacheManager.getParam(id)) { "Unknown param id: $id" }
        return of(raw, expectedType)
    }

    public inline fun <reified T : Any> of(
        raw: dev.openrune.definition.type.ParamType
    ): TypedParamType<T> = of(raw, T::class)

    public fun <T : Any> of(
        raw: dev.openrune.definition.type.ParamType,
        expectedType: KClass<T>,
    ): TypedParamType<T> {
        val expectedLiteral = CacheVarTypeMap.classedLiterals[expectedType]
        val actualLiteral = raw.type

        return TypedParamType(raw = raw, expectedType = expectedType)
    }
}

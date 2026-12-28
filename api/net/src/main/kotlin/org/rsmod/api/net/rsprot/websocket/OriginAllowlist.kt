package org.rsmod.api.net.rsprot.websocket

internal class OriginAllowlist(allowed: List<String>) {
    private val allowed: Set<String> = allowed.mapNotNull(::normaliseOrigin).toSet()

    val enforced: Boolean
        get() = allowed.isNotEmpty()

    fun allows(origin: String?): Boolean {
        if (allowed.isEmpty()) {
            return true
        }
        val normalised = origin?.let(::normaliseOrigin) ?: return false
        return normalised in allowed
    }
}

private fun normaliseOrigin(value: String): String? =
    value.trim().trimEnd('/').lowercase().ifEmpty { null }

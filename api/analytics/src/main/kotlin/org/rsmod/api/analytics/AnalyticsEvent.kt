package org.rsmod.api.analytics

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper

public data class AnalyticsEvent(
    val eventId: String,
    val sequence: Long,
    val eventType: String,
    val occurredAt: Long,
    val worldType: String,
    val accountId: Int?,
    val characterId: Int?,
    val payloadJson: String,
) {
    fun toJsonLine(): String =
        buildString {
            append('{')
            appendJson("eventId", eventId)
            append(',')
            append("\"sequence\":").append(sequence).append(',')
            appendJson("eventType", eventType)
            append(',')
            append("\"occurredAt\":").append(occurredAt).append(',')
            appendJson("worldType", worldType)
            append(',')
            append("\"accountId\":").append(accountId ?: "null").append(',')
            append("\"characterId\":").append(characterId ?: "null").append(',')
            append("\"payload\":").append(payloadJson.ifBlank { "{}" })
            append('}')
        }

    companion object {
        private val mapper = ObjectMapper()

        fun fromJsonLine(line: String): AnalyticsEvent? {
            return try {
                val node = mapper.readTree(line)
                AnalyticsEvent(
                    eventId = node.text("eventId") ?: return null,
                    sequence = node.long("sequence") ?: return null,
                    eventType = node.text("eventType") ?: return null,
                    occurredAt = node.long("occurredAt") ?: return null,
                    worldType = node.text("worldType") ?: "main",
                    accountId = node.intOrNull("accountId"),
                    characterId = node.intOrNull("characterId"),
                    payloadJson = node.get("payload")?.toString() ?: "{}",
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}

private fun JsonNode.text(field: String): String? {
    val value = get(field) ?: return null
    if (value.isNull || !value.isTextual) return null
    return value.asText()
}

private fun JsonNode.long(field: String): Long? {
    val value = get(field) ?: return null
    if (!value.isNumber) return null
    return value.asLong()
}

private fun JsonNode.intOrNull(field: String): Int? {
    val value = get(field) ?: return null
    if (value.isNull || !value.isNumber) return null
    return value.asInt()
}

internal fun StringBuilder.appendJson(key: String, value: String) {
    append('"').append(key).append("\":\"").append(escapeJson(value)).append('"')
}

internal fun escapeJson(value: String): String =
    buildString(value.length) {
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (ch.code < 0x20) append("\\u%04x".format(ch.code)) else append(ch)
            }
        }
    }

internal fun payloadOf(vararg pairs: Pair<String, Any?>): String =
    buildString {
        append('{')
        var first = true
        for ((key, value) in pairs) {
            if (value == null) continue
            if (!first) append(',')
            first = false
            append('"').append(key).append("\":")
            when (value) {
                is Number, is Boolean -> append(value)
                else -> append('"').append(escapeJson(value.toString())).append('"')
            }
        }
        append('}')
    }

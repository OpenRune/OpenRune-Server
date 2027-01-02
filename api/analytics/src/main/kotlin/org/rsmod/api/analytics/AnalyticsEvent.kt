package org.rsmod.api.analytics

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
        fun fromJsonLine(line: String): AnalyticsEvent? {
            return try {
                AnalyticsEvent(
                    eventId = extractString(line, "eventId") ?: return null,
                    sequence = extractLong(line, "sequence") ?: return null,
                    eventType = extractString(line, "eventType") ?: return null,
                    occurredAt = extractLong(line, "occurredAt") ?: return null,
                    worldType = extractString(line, "worldType") ?: "main",
                    accountId = extractInt(line, "accountId"),
                    characterId = extractInt(line, "characterId"),
                    payloadJson = extractObject(line, "payload") ?: "{}",
                )
            } catch (_: Exception) {
                null
            }
        }
    }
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

private fun extractString(json: String, key: String): String? {
    val token = "\"$key\":\""
    val start = json.indexOf(token)
    if (start < 0) return null
    val from = start + token.length
    val out = StringBuilder()
    var i = from
    while (i < json.length) {
        val ch = json[i]
        if (ch == '\\' && i + 1 < json.length) {
            out.append(json[i + 1])
            i += 2
            continue
        }
        if (ch == '"') return out.toString()
        out.append(ch)
        i++
    }
    return null
}

private fun extractLong(json: String, key: String): Long? {
    val token = "\"$key\":"
    val start = json.indexOf(token)
    if (start < 0) return null
    val from = start + token.length
    var end = from
    if (end < json.length && json[end] == '-') end++
    while (end < json.length && json[end].isDigit()) end++
    return json.substring(from, end).toLongOrNull()
}

private fun extractInt(json: String, key: String): Int? {
    val token = "\"$key\":"
    val start = json.indexOf(token)
    if (start < 0) return null
    val from = start + token.length
    if (json.startsWith("null", from)) return null
    return extractLong(json, key)?.toInt()
}

private fun extractObject(json: String, key: String): String? {
    val token = "\"$key\":"
    val start = json.indexOf(token)
    if (start < 0) return null
    val from = json.indexOf('{', start + token.length)
    if (from < 0) return null
    var depth = 0
    for (i in from until json.length) {
        when (json[i]) {
            '{' -> depth++
            '}' -> {
                depth--
                if (depth == 0) return json.substring(from, i + 1)
            }
        }
    }
    return null
}

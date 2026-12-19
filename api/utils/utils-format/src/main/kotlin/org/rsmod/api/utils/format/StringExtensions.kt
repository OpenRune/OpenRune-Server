package org.rsmod.api.utils.format

public fun String.addArticle(): String = "${getArticle()} $this"

/** Edit-distance similarity in `0.0..1.0`, where `1.0` is an exact match. */
public fun String.levenshteinSimilarity(other: String): Float {
    if (isEmpty() && other.isEmpty()) {
        return 1f
    }
    if (isEmpty() || other.isEmpty()) {
        return 0f
    }
    val distance = levenshteinDistance(other)
    return 1f - distance.toFloat() / maxOf(length, other.length)
}

private fun String.levenshteinDistance(other: String): Int {
    var previous = IntArray(other.length + 1) { it }
    var current = IntArray(other.length + 1)
    for (i in 1..length) {
        current[0] = i
        for (j in 1..other.length) {
            val substitution = previous[j - 1] + if (this[i - 1] == other[j - 1]) 0 else 1
            current[j] = minOf(current[j - 1] + 1, previous[j] + 1, substitution)
        }
        val swap = previous
        previous = current
        current = swap
    }
    return previous[other.length]
}

public fun String.getArticle(): String =
    when (first().lowercaseChar()) {
        'a',
        'e',
        'i',
        'o',
        'u' -> "an"
        else -> "a"
    }

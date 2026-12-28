package org.rsmod.api.utils.format

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class LevenshteinSimilarityTest {
    @Test
    fun `identical strings are an exact match`() {
        assertEquals(1f, "abyssal whip".levenshteinSimilarity("abyssal whip"))
    }

    @Test
    fun `two empty strings are an exact match`() {
        assertEquals(1f, "".levenshteinSimilarity(""))
    }

    @ParameterizedTest
    @CsvSource("abc, ''", "'', abc")
    fun `an empty string never matches a populated one`(left: String, right: String) {
        assertEquals(0f, left.levenshteinSimilarity(right))
    }

    @ParameterizedTest
    @CsvSource(
        "kitten, sitting, 0.5714286",
        "saturday, sunday, 0.625",
        "flour, flower, 0.6666667",
        "abc, xyz, 0.0",
        "abc, abcd, 0.75",
    )
    fun `similarity is one minus the edit distance over the longer length`(
        left: String,
        right: String,
        expected: Float,
    ) {
        assertEquals(expected, left.levenshteinSimilarity(right), 1e-6f)
    }

    @ParameterizedTest
    @CsvSource("kitten, sitting", "saturday, sunday", "dragon scimitar, dragon scimmy")
    fun `similarity is symmetric`(left: String, right: String) {
        assertEquals(left.levenshteinSimilarity(right), right.levenshteinSimilarity(left))
    }
}

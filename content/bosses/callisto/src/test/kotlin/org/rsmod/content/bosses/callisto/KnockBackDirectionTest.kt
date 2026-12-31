package org.rsmod.content.bosses.callisto

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class KnockBackDirectionTest {
    @ParameterizedTest
    @CsvSource(
        "4, 1, 1, 0",
        "4, 2, 1, 0",
        "3, 2, 1, 1",
        "-3, 6, 0, 1",
        "-3, 5, -1, 1",
        "2, -5, 0, -1",
        "-6, -1, -1, 0",
        "0, 0, 0, 1",
    )
    fun `flies diagonally only when both axes are close`(dx: Int, dz: Int, x: Int, z: Int) {
        assertEquals(x to z, knockBackDirection(dx, dz))
    }
}

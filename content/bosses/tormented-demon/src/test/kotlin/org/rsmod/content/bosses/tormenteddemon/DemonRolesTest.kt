package org.rsmod.content.bosses.tormenteddemon

import kotlin.random.Random
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test
import org.rsmod.api.random.DefaultGameRandom

class DemonRolesTest {
    private val random = DefaultGameRandom(Random(1))

    @Test
    fun `three demons share the roles and rotate them after every shared bomb`() {
        val pack = mutableListOf<DemonStyle>()
        repeat(3) { pack += DemonRoles.join(pack, random) }

        repeat(50) {
            assertEquals(1, pack.count { it == DemonStyle.Melee })
            assertEquals(1, pack.count { it.isDistance })
            assertEquals(1, pack.count { it == DemonStyle.Bombs })

            val next = pack.map { DemonRoles.next(it, pack.size, random) }
            for ((before, after) in pack.zip(next)) assertNotEquals(role(before), role(after))
            pack.clear()
            pack += next
        }
    }

    private fun role(style: DemonStyle): Int =
        when (style) {
            DemonStyle.Melee -> 0
            DemonStyle.Ranged,
            DemonStyle.Magic -> 1
            DemonStyle.Bombs -> 2
        }
}

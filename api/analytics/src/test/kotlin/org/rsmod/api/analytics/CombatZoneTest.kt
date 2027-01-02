package org.rsmod.api.analytics

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.rsmod.map.CoordGrid

class CombatZoneTest {
    @Test
    fun `boss names are flagged from gameval or display name`() {
        assertTrue(CombatZone.isBoss("npc.corporeal_beast_boss", "Corporeal Beast", 785, 2000))
        assertTrue(CombatZone.isBoss("npc.kalphite_queen", "Kalphite Queen boss", 333, 255))
        assertTrue(CombatZone.isBoss("npc.king_black_dragon", "King Black Dragon", 276, 240))
        assertFalse(CombatZone.isBoss("npc.goblin", "Goblin", 2, 5))
    }

    @Test
    fun `daimons crater counts as bounty hunter`() {
        assertTrue(CombatZone.inBountyHunterCrater(CoordGrid(3419, 4065, 0)))
        assertFalse(CombatZone.inBountyHunterCrater(CoordGrid(3200, 3200, 0)))
    }
}

package org.rsmod.api.bosses.runtime

import dev.openrune.ServerCacheManager
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.npc.owner.assignSpawnOwner
import org.rsmod.api.player.isInPvnCombat
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.npc.NpcUid
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
@OptIn(InternalApi::class)
class SingleWayCombatTest {
    private val areas = mockk<AreaChecker> { every { inArea("area.multiway", any()) } returns false }
    private val singleWay = SingleWayCombat(areas)
    private val player = player(slot = 1)
    private val first = dragon(slot = 1)
    private val second = dragon(slot = 2)

    @Test
    fun `a second monster waits until the first stops attacking`() {
        singleWay.recordAttack(first, player)

        assertTrue(singleWay.mayAttack(first, player))
        assertFalse(singleWay.mayAttack(second, player))

        player.currentMapClock += 9
        assertTrue(singleWay.mayAttack(second, player))
    }

    @Test
    fun `a player who is not under attack can be attacked by either monster`() {
        singleWay.recordAttack(first, player)

        val other = player(slot = 2)
        assertTrue(singleWay.mayAttack(first, other))
        assertTrue(singleWay.mayAttack(second, other))
    }

    @Test
    fun `the player counts as fighting the monster that attacked`() {
        singleWay.recordAttack(first, player)

        assertTrue(player.isInPvnCombat())
        assertEquals(first.uid, NpcUid(player.vars["varp.aggressive_npc"]))
    }

    @Test
    fun `a monster that changes form keeps its player`() {
        singleWay.recordAttack(first, player)
        first.transmog(ServerCacheManager.getNpc("npc.red_dragon")!!, Int.MAX_VALUE)
        first.assignUid()

        assertTrue(singleWay.mayAttack(first, player))
        assertEquals(first.uid, NpcUid(player.vars["varp.aggressive_npc"]))
    }

    @Test
    fun `multi-way areas, instances, summons and owned spawns are left alone`() {
        singleWay.recordAttack(first, player)

        assertTrue(singleWay.mayAttack(dragon(slot = 3, coords = INSTANCE), player))
        assertTrue(singleWay.mayAttack(dragon(slot = 3).apply { respawns = false }, player))
        assertTrue(singleWay.mayAttack(dragon(slot = 3).apply { assignSpawnOwner(player, 100) }, player))
        every { areas.inArea("area.multiway", any()) } returns true
        assertTrue(singleWay.mayAttack(second, player))

        val other = player(slot = 2)
        singleWay.recordAttack(second, other)
        assertFalse(other.isInPvnCombat())
    }

    private fun dragon(slot: Int, coords: CoordGrid = CoordGrid(2900, 9800)): Npc =
        Npc("npc.blue_dragon", coords).apply {
            slotId = slot
            assignUid()
            respawns = true
        }

    private fun player(slot: Int): Player =
        Player().apply {
            slotId = slot
            uuid = slot.toLong()
            assignUid()
            currentMapClock = 100
        }

    private companion object {
        private val INSTANCE = CoordGrid(6464, 64)

        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(243).close()
        }
    }
}

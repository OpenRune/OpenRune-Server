package org.rsmod.api.player.hit

import dev.openrune.ServerCacheManager
import dev.openrune.types.NpcServerType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.player.clearQueuedHits
import org.rsmod.api.player.hit.modifier.PlayerHitModifier
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class ClearQueuedHitsTest {
    private val modifier = PlayerHitModifier {}

    @Test
    fun `only hits from the given npc are removed`() {
        val player = Player()
        val boss = npc(slot = 1)
        val other = npc(slot = 2)
        player.queueHit(boss, 1, HitType.Ranged, 10, modifier)
        player.queueImpactHit(boss, 2, HitType.Magic, 10, modifier)
        player.queueHit(other, 1, HitType.Melee, 10, modifier)
        player.queueImpactHit(other, 2, HitType.Magic, 10, modifier)
        player.queueHit(1, HitType.Typeless, 6, modifier)

        player.clearQueuedHits(boss)

        assertEquals(2, player.queueList.count("queue.hit"))
        assertEquals(1, player.queueList.count("queue.impact_hit"))

        player.clearQueuedHits(other)

        assertEquals(1, player.queueList.count("queue.hit"))
        assertEquals(0, player.queueList.count("queue.impact_hit"))
    }

    @OptIn(InternalApi::class)
    private fun npc(slot: Int): Npc =
        Npc(NpcServerType(id = 1, name = "Test", size = 1, hitpoints = 100), CoordGrid.ZERO).apply {
            slotId = slot
            assignUid()
        }

    companion object {
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(240).close()
        }
    }
}

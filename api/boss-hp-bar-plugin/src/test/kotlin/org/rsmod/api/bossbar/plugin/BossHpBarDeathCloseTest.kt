package org.rsmod.api.bossbar.plugin

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.instances.InstanceId
import org.rsmod.api.instances.InstanceManager
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.map.CoordGrid

@ResourceLock("ServerCacheManager")
@OptIn(InternalApi::class)
class BossHpBarDeathCloseTest {
    private val player =
        Player().apply {
            uuid = 605L
            observerUUID = 605L
            slotId = 1
            assignUid()
        }
    private val boss =
        Npc(ServerCacheManager.getNpc("npc.leviathan".asRSCM(RSCMType.NPC))!!, CoordGrid(3200, 3200))
            .apply { hitpoints = 0 }
    private val script = mockk<BossHpBarScript>(relaxed = true)
    private val instances =
        mockk<InstanceManager> {
            every { instanceForNpc(boss) } returns INSTANCE
            every { sessionForId(INSTANCE) } returns mockk { every { occupants } returns mutableSetOf(605L) }
        }
    private val queued = ArrayDeque<() -> Unit>()
    private val worldQueues =
        mockk<WorldQueueList> { every { add(any(), any()) } answers { queued += secondArg<() -> Unit>() } }
    private val contributor =
        BossHpBarDamageContributor(
            { script },
            instances,
            PlayerList().apply { this[1] = player },
            MapClock(),
            worldQueues,
        )

    @Test
    fun `the bar closes for a boss that already left its instance`() {
        every { script.openGeneration(player) } returns 1
        contributor.onPlayerDamageNpc(boss, player, damage = 1)
        every { instances.instanceForNpc(boss) } returns null

        while (queued.isNotEmpty()) queued.removeFirst()()

        verify(exactly = 1) { script.fadeOut(player) }
        verify(exactly = 1) { script.onDeathClose(player) }
    }

    @Test
    fun `a bar opened for the next boss stays open`() {
        every { script.openGeneration(player) } returnsMany listOf(1, 1, 2)
        contributor.onPlayerDamageNpc(boss, player, damage = 1)

        while (queued.isNotEmpty()) queued.removeFirst()()

        verify(exactly = 1) { script.fadeOut(player) }
        verify(exactly = 0) { script.onDeathClose(any()) }
    }

    private companion object {
        private val INSTANCE = InstanceId(1)

        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(243).close()
        }
    }
}

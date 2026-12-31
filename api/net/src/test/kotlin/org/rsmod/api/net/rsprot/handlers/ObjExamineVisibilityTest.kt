package org.rsmod.api.net.rsprot.handlers

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import io.mockk.every
import io.mockk.mockk
import net.rsprot.protocol.game.incoming.objs.ExamineObjV2
import net.rsprot.protocol.game.outgoing.misc.player.RunClientScript
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.market.MarketPrices
import org.rsmod.api.registry.obj.ObjRegistry
import org.rsmod.api.registry.zone.ZoneUpdateMap
import org.rsmod.api.repo.EntityLifecycleProcess
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.testing.capture.CaptureClient
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

@OptIn(InternalApi::class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class ObjExamineVisibilityTest {
    private val clock = MapClock(100)
    private val registry = ObjRegistry(ZoneUpdateMap())
    private val objs = ObjRepository(clock, registry)
    private val lifecycle =
        EntityLifecycleProcess(
            npcRepo = mockk(relaxed = true),
            locRepo = mockk(relaxed = true),
            objRepo = objs,
            conRepo = mockk(relaxed = true),
        )
    private val prices = mockk<MarketPrices>().also { every { it[any()] } returns null }
    private val handler = ExamineObjHandler(registry, prices)
    private val owner = player(104L)

    @Test
    fun `another player examines the public stack and never the private pile`() {
        for (pileFirst in listOf(true, false)) {
            val other = player(105L)
            val tile = if (pileFirst) TILE else TILE.translateX(1)
            if (pileFirst) dropPile(tile)
            objs.add(COINS, tile, duration = 300, receiver = owner, count = 5, reveal = 100)
            if (!pileFirst) dropPile(tile)

            assertEquals(emptyList<Int>(), examinedCounts(other, tile))
            if (pileFirst) assertEquals(listOf(5000), examinedCounts(owner, tile))
            repeat(100) {
                clock.tick()
                lifecycle.process()
            }
            assertEquals(listOf(5), examinedCounts(other, tile), "pileFirst=$pileFirst")
        }
    }

    private fun dropPile(tile: CoordGrid) {
        objs.add(
            COINS,
            tile,
            duration = 6000,
            receiver = owner,
            count = 5000,
            reveal = Int.MAX_VALUE,
        )
    }

    private fun examinedCounts(player: Player, tile: CoordGrid): List<Any> {
        val client = CaptureClient()
        player.client = client
        handler.handle(player, ExamineObjV2(COINS.asRSCM(RSCMType.OBJ), tile.x, tile.z))
        return client.filterIsInstance<RunClientScript>().map { it.values[1] }
    }

    private fun player(id: Long) =
        Player().apply {
            uuid = id
            observerUUID = id
            coords = TILE
            currentMapClock = 100
        }

    private companion object {
        private val TILE = CoordGrid(3200, 3200)
        private const val COINS = "obj.coins"

        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(242).close()
        }
    }
}

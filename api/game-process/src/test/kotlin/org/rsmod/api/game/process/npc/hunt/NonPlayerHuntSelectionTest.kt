package org.rsmod.api.game.process.npc.hunt

import dev.openrune.ServerCacheManager
import dev.openrune.types.HuntModeType
import dev.openrune.types.NpcMode
import dev.openrune.types.hunt.HuntType
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.Isolated
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.rsmod.api.hunt.Hunt
import org.rsmod.api.random.DefaultGameRandom
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.npc.NoopNpcInfo
import org.rsmod.game.entity.npc.NpcInfoProtocol
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.obj.Obj
import org.rsmod.game.obj.ObjEntity
import org.rsmod.game.obj.ObjScope
import org.rsmod.map.CoordGrid

@Isolated("Stubs ServerCacheManager, which every other test in this JVM shares.")
@Execution(ExecutionMode.SAME_THREAD)
class NonPlayerHuntSelectionTest {
    private val spawn = CoordGrid(2272, 4696, 0)

    @BeforeEach
    fun cache() {
        ServerCacheManager.init(240).close()
        mockkObject(ServerCacheManager)
    }

    @AfterEach
    fun restoreCache() {
        unmockkObject(ServerCacheManager)
    }

    @ParameterizedTest
    @EnumSource(HuntType::class, names = ["Npc", "Obj", "Scenery"])
    fun `a sole eligible candidate is always selected`(type: HuntType) {
        val mode = HuntModeType(type = type, findNewMode = NpcMode.Queue1)
        every { ServerCacheManager.getHunt(any<Int>()) } returns mode

        val hunter = npc(slot = 1)
        val candidate = npc(slot = 2)
        val npcs = NpcList().also { it[candidate.slotId] = candidate }
        val obj = Obj(spawn, ObjEntity(id = 995, count = 1, scope = ObjScope.Temp.id), 0, 0L)
        val loc = LocInfo(2, spawn, LocEntity(16680, 10, 0))
        val hunt =
            mockk<Hunt> {
                every { findNpcs(any(), any(), any()) } returns sequenceOf(candidate)
                every { findObjs(any(), any(), any()) } returns sequenceOf(obj)
                every { findLocs(any(), any(), any()) } returns sequenceOf(loc)
            }
        val processor =
            NpcHuntProcessor(
                DefaultGameRandom(1L),
                MapClock(cycle = 100),
                hunt,
                PlayerList(),
                npcs,
                mockk(),
                mockk(),
                mockk(),
                mockk(),
            )

        val selected =
            (1..HUNTS).count {
                hunter.resetHunt()
                processor.process(hunter)
                hunter.isHuntPaused
            }

        assertEquals(HUNTS, selected)
    }

    private fun npc(slot: Int): Npc =
        Npc("npc.king_dragon", spawn).apply {
            slotId = slot
            assignUid()
            infoProtocol =
                object : NpcInfoProtocol by NoopNpcInfo {
                    override fun isActive() = true
                }
        }

    private companion object {
        private const val HUNTS = 100
    }
}

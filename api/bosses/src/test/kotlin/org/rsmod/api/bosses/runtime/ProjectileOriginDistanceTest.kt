package org.rsmod.api.bosses.runtime

import dev.openrune.ServerCacheManager
import dev.openrune.types.NpcServerType
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.parallel.ResourceLock
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.rsmod.annotations.InternalApi
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.spec.BossSpec
import org.rsmod.api.bosses.spec.BossStats
import org.rsmod.api.bosses.spec.PhaseSpec
import org.rsmod.api.bosses.spec.ProjectileConfig
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.proj.ProjAnim
import org.rsmod.map.CoordGrid

@ResourceLock("ServerCacheManager")
class ProjectileOriginDistanceTest {
    @OptIn(InternalApi::class)
    @ParameterizedTest
    @ValueSource(ints = [-10, 10])
    fun `originDistance measures from the south-west tile, not from the start tile`(dx: Int) {
        val npc =
            Npc(NpcServerType(id = 1, name = "Boss", size = 5), CoordGrid(3200, 3200)).apply {
                slotId = 1
                assignUid()
            }
        val player =
            Player().apply {
                uuid = 902L
                slotId = 1
                assignUid()
                coords = CoordGrid(3200 + dx, 3200)
            }
        val spec =
            BossSpec(
                npcTypes = listOf("npc.bob"),
                stats = BossStats(),
                abilities = mapOf("a" to resetAnim()),
                phases = mapOf("main" to PhaseSpec("main")),
                triggers = emptyList(),
            )
        val worldRepo = mockk<WorldRepository>(relaxed = true)
        val deps = mockk<BossDeps>(relaxed = true)
        every { deps.worldRepo } returns worldRepo
        every { deps.encounterRegistry.isActive(any()) } returns true
        val config =
            ProjectileConfig(
                startDelay = 20,
                travelTime = 0,
                stepMultiplier = 2,
                originDistance = true,
            )

        EffectInterpreter(npc, player, spec, BossEncounter(npc, spec, MapClock()), deps)
            .run(null, projectile("spotanim.chaoselemental_spotanim_confusion_travel", config = config))

        val fired = slot<ProjAnim>()
        verify(exactly = 1) { worldRepo.projAnim(capture(fired)) }
        assertEquals(CoordGrid(3202, 3202), fired.captured.startCoord)
        assertEquals(20 + 2 * 10, fired.captured.endTime)
    }

    private companion object {
        @OptIn(InternalApi::class)
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(242).close()
        }
    }
}

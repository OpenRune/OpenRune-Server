package org.rsmod.api.bosses.runtime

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
import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.spec.BossSpec
import org.rsmod.api.bosses.spec.BossStats
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.api.bosses.spec.PhaseSpec
import org.rsmod.api.player.hit.modifier.NoopPlayerHitModifier
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.testing.random.SequenceRandom
import org.rsmod.game.MapClock
import org.rsmod.game.client.NoopClient
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

@ResourceLock("ServerCacheManager")
@OptIn(InternalApi::class)
class HazardHitTest {
    @Test
    fun `a hazard hit runs its onHit effect`() {
        val npc =
            Npc(ServerCacheManager.getNpc("npc.bob".asRSCM(RSCMType.NPC))!!, CoordGrid(3200, 3200, 0))
        npc.slotId = 1
        npc.assignUid()
        val player = Player()
        player.client = NoopClient
        player.uuid = 604L
        player.observerUUID = 604L
        player.slotId = 1
        player.assignUid()
        player.statMap.setCurrentLevel("stat.hitpoints", 99)
        val worldRepo = mockk<WorldRepository>(relaxed = true)
        val clock = MapClock()
        val spec =
            BossSpec(
                npcTypes = listOf("npc.bob"),
                stats = BossStats(),
                abilities = mapOf("a" to resetAnim()),
                phases = mapOf("main" to PhaseSpec("main")),
                triggers = emptyList(),
            )
        val deps = mockk<BossDeps>(relaxed = true)
        every { deps.random } returns SequenceRandom().apply { then = 5 }
        every { deps.worldRepo } returns worldRepo
        every { deps.encounterRegistry.isActive(any()) } returns true
        every { deps.playerHitModifier } returns NoopPlayerHitModifier
        val effect = hit {
            damage(5..10).roll()
            type(Typeless)
            hazard()
            onHit(Effect.Sound(LANDED))
        }

        EffectInterpreter(npc, player, spec, BossEncounter(npc, spec, clock), deps).run(null, effect)

        verify(exactly = 1) { worldRepo.soundArea(npc.coords, LANDED, any(), any(), any(), any()) }
    }

    private companion object {
        private const val LANDED = "synth.chinchompa_explode"

        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(242).close()
        }
    }
}

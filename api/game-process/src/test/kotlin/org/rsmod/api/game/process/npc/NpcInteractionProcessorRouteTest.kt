package org.rsmod.api.game.process.npc

import dev.openrune.ServerCacheManager
import dev.openrune.types.NpcMode
import dev.openrune.types.NpcServerType
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.rsmod.annotations.InternalApi
import org.rsmod.api.npc.access.StandardNpcAccessLauncher
import org.rsmod.api.npc.interact.AiLocInteractions
import org.rsmod.api.npc.interact.AiLocTInteractions
import org.rsmod.api.npc.interact.AiNpcInteractions
import org.rsmod.api.npc.interact.AiNpcTInteractions
import org.rsmod.api.npc.interact.AiObjInteractions
import org.rsmod.api.npc.interact.AiPlayerInteractions
import org.rsmod.api.npc.interact.AiPlayerTInteractions
import org.rsmod.api.random.GameRandom
import org.rsmod.api.registry.loc.LocRegistry
import org.rsmod.api.registry.obj.ObjRegistry
import org.rsmod.api.route.BoundValidator
import org.rsmod.api.route.RayCastValidator
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.interact.InteractionOp
import org.rsmod.game.interact.InteractionPlayerOp
import org.rsmod.game.movement.RouteRequestPathingEntity
import org.rsmod.map.CoordGrid

class NpcInteractionProcessorRouteTest {
    @Test
    @OptIn(InternalApi::class)
    fun `in range ap trigger clears request but preserves residual route destination`() {
        val spawn = CoordGrid(0, 0, 0, 0, 0)
        val type =
            NpcServerType(
                id = 1,
                name = "man",
                defaultMode = NpcMode.ApPlayer2,
                hitpoints = 10,
                attackRange = 15,
                maxRange = 100,
            )
        val npc =
            Npc(type, spawn).apply {
                slotId = 1
                processedMapClock = 0
                apRequiresLineOfSight = false
                mode = NpcMode.ApPlayer2
            }
        val player =
            Player().apply {
                coords = CoordGrid(0, 0, 0, 5, 0)
                slotId = 2
                uuid = 1L
                assignUid()
            }
        val interaction =
            InteractionPlayerOp(
                target = player,
                op = InteractionOp.Op2,
                hasOpTrigger = false,
                hasApTrigger = true,
                startApRange = 15,
            )
        val residual = CoordGrid(0, 0, 0, 0, 3)
        npc.interaction = interaction
        npc.routeRequest = RouteRequestPathingEntity(player.avatar)
        npc.routeDestination.add(residual)

        val playerInteractions =
            mockk<AiPlayerInteractions>(relaxed = true).also {
                every { it.apTrigger(any(), any(), any()) } returns null
            }
        val movement = mockk<NpcMovementProcessor>(relaxed = true)
        val processor =
            NpcInteractionProcessor(
                random = mockk<GameRandom>(relaxed = true),
                eventBus = EventBus(),
                locRegistry = mockk<LocRegistry>(relaxed = true),
                objRegistry = mockk<ObjRegistry>(relaxed = true),
                boundValidator = mockk<BoundValidator>(relaxed = true),
                rayCastValidator = mockk<RayCastValidator>(relaxed = true),
                locInteractions = mockk<AiLocInteractions>(relaxed = true),
                locTInteractions = mockk<AiLocTInteractions>(relaxed = true),
                npcInteractions = mockk<AiNpcInteractions>(relaxed = true),
                npcTInteractions = mockk<AiNpcTInteractions>(relaxed = true),
                objInteractions = mockk<AiObjInteractions>(relaxed = true),
                playerInteractions = playerInteractions,
                playerTInteractions = mockk<AiPlayerTInteractions>(relaxed = true),
                accessLauncher = mockk<StandardNpcAccessLauncher>(relaxed = true),
                movement = movement,
            )

        processor.process(npc)

        assertNull(npc.routeRequest)
        assertEquals(residual, npc.routeDestination.lastOrNull())
        assertEquals(spawn, npc.coords)
    }

    companion object {
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(240).close()
        }
    }
}

package org.rsmod.content.raids.toa.integration

import com.google.inject.AbstractModule
import com.google.inject.TypeLiteral
import com.google.inject.multibindings.Multibinder
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import io.mockk.mockk
import io.mockk.verify
import jakarta.inject.Inject
import net.rsprot.protocol.api.NetworkService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.death.PlayerDeathDrops
import org.rsmod.api.npc.hit.modifier.NpcHitModifier
import org.rsmod.api.npc.hit.processor.StandardNpcHitProcessor
import org.rsmod.api.npc.hit.queueHit
import org.rsmod.api.script.onNpcQueueWithArgs
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.other.consumables.potion.toa.ToaPotionEffect
import org.rsmod.content.other.gravestones.RetrievalService
import org.rsmod.content.raids.toa.party.ToaLobbyParty
import org.rsmod.content.raids.toa.party.ToaPartySettings
import org.rsmod.content.raids.toa.raid.ToaRaid
import org.rsmod.content.raids.toa.raid.ToaRaidDeps
import org.rsmod.content.raids.toa.raid.ToaRoom
import org.rsmod.content.raids.toa.raid.encounter.ToaRoomScript
import org.rsmod.content.raids.toa.raid.encounter.ToaStage
import org.rsmod.content.raids.toa.raid.encounter.het.akkha.AkkhaBoss
import org.rsmod.content.raids.toa.raid.encounter.het.akkha.AkkhaEncounter
import org.rsmod.content.raids.toa.raid.encounter.het.akkha.AkkhaFinalStand
import org.rsmod.content.raids.toa.raid.encounter.het.akkha.AkkhaHitpointsFloor
import org.rsmod.content.raids.toa.raid.encounter.het.akkha.AkkhaNpcs
import org.rsmod.content.raids.toa.raid.encounter.het.akkha.AkkhaScript
import org.rsmod.content.raids.toa.raid.encounter.het.akkha.AkkhaSeqs
import org.rsmod.content.raids.toa.raid.encounter.het.akkha.AkkhaShadows
import org.rsmod.content.raids.toa.raid.encounter.het.akkha.Quadrant
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.npc.NpcInfoProtocol
import org.rsmod.game.hit.HitType
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class AkkhaEncounterTest {
    @Test
    fun GameTestState.`two queued hits leave Akkha at one hitpoint and start Final Stand`() =
        withAkkha { room, boss ->
            boss.queueHit(player, delay = 2, HitType.Ranged, damage = 20)
            boss.queueHit(player, delay = 1, HitType.Ranged, damage = 20)
            assertEquals(30, boss.hitpoints)

            advance(ticks = 1)
            assertEquals(21, boss.hitpoints)
            assertEquals(AkkhaFinalStand.Phase.NONE, room.finalStand.phase)

            advance(ticks = 1)
            assertPendingInNormalForm(room, boss)

            advance(ticks = 1)
            assertEquals(AkkhaNpcs.ENRAGE_SPAWN, boss.visType.gameval)
            assertEquals(1, boss.hitpoints)

            advance(ticks = 1)
            assertEquals(AkkhaNpcs.ENRAGE_SPAWN, boss.visType.gameval)
            advance(ticks = 1)
            assertEquals(AkkhaNpcs.ENRAGE_INITIAL, boss.visType.gameval)

            advance(ticks = 2)
            assertEquals(AkkhaFinalStand.Phase.PENDING, room.finalStand.phase)
            advance(ticks = 1)
            assertEquals(AkkhaNpcs.ENRAGE, boss.visType.gameval)
            assertEquals(AkkhaFinalStand.Phase.ACTIVE, room.finalStand.phase)
        }

    @Test
    fun GameTestState.`hits that bypass the queue modifier cannot kill Akkha during entry`() =
        withAkkha { room, boss ->
            val bypass = NpcHitModifier {}
            boss.queueHit(delay = 1, HitType.Typeless, damage = 30, modifier = bypass)
            boss.queueHit(delay = 1, HitType.Typeless, damage = 10, modifier = bypass)

            advance(ticks = 1)
            assertPendingInNormalForm(room, boss)

            advance(ticks = 1)
            assertEquals(AkkhaNpcs.ENRAGE_SPAWN, boss.visType.gameval)
        }

    @Test
    fun GameTestState.`living shadows clear their graphics on the Final Stand presentation tick`() =
        withAkkha { room, boss ->
            val bypass = NpcHitModifier {}
            boss.queueHit(delay = 1, HitType.Typeless, damage = 1, modifier = bypass)
            advance(ticks = 2)
            val shadowInfo = mockk<NpcInfoProtocol>(relaxed = true)
            for (quadrant in Quadrant.entries) {
                val tile = room.coords(AkkhaShadows.cornerTile(quadrant))
                val shadow = npcRepo.findAll(tile).single { it.type.gameval == AkkhaNpcs.SHADOW }
                shadow.infoProtocol = shadowInfo
            }

            val death = AkkhaSeqs.DEATH.asRSCM(RSCMType.SEQ)
            boss.queueHit(delay = 1, HitType.Typeless, damage = 30, modifier = bypass)
            advance(ticks = 1)
            verify(exactly = 0) { shadowInfo.setSpotanim(any(), any(), any(), any()) }
            verify(exactly = 0) { shadowInfo.setSequence(death, 0) }

            advance(ticks = 1)
            verify(exactly = Quadrant.entries.size) { shadowInfo.setSpotanim(-1, 0, 0, 0) }
            verify(exactly = Quadrant.entries.size) { shadowInfo.setSequence(death, 0) }
        }

    @Test
    fun GameTestState.`reset before Final Stand leaves both bosses untransformed`() =
        withAkkha { room, boss ->
            boss.queueHit(player, delay = 1, HitType.Ranged, damage = 30)
            advance(ticks = 1)
            assertPendingInNormalForm(room, boss)

            room.reset()
            advance(ticks = 1)
            assertEquals(ToaStage.NOT_STARTED, room.stage)
            assertEquals(AkkhaFinalStand.Phase.NONE, room.finalStand.phase)
            val replacement = checkNotNull(room.akkha)
            assertNotSame(boss, replacement)
            assertEquals(AkkhaNpcs.MELEE, boss.visType.gameval)
            assertEquals(AkkhaNpcs.SPAWN, replacement.visType.gameval)
        }

    private fun assertPendingInNormalForm(room: AkkhaEncounter, boss: Npc) {
        assertEquals(AkkhaNpcs.MELEE, boss.visType.gameval)
        assertEquals(1, boss.hitpoints)
        assertEquals(AkkhaFinalStand.Phase.PENDING, room.finalStand.phase)
        assertEquals(ToaStage.STARTED, room.stage)
        assertFalse("queue.death" in boss.queueList)
    }

    private fun GameTestState.withAkkha(test: GameTestScope.(AkkhaEncounter, Npc) -> Unit) =
        runInjectedGameTest(
            ToaRaidDeps::class,
            FixtureModule(),
            ToaRoomScript::class,
            AkkhaBoss::class,
            AkkhaScript::class,
            HitScript::class,
        ) { deps ->
            val raid = ToaRaid(ToaLobbyParty(player, mapClock.cycle), ToaPartySettings(), deps)
            try {
                val room = raid.advanceTo(ToaRoom.HET_BOSS) as AkkhaEncounter
                room.start()
                val boss = checkNotNull(room.akkha)
                boss.hitpoints = 30
                test(room, boss)
            } finally {
                raid.destroyAll()
            }
        }

    private class FixtureModule : AbstractModule() {
        override fun configure() {
            bind(object : TypeLiteral<NetworkService<Player>>() {}).toInstance(mockk())
            bind(PlayerDeathDrops::class.java).toInstance(mockk())
            bind(ToaPotionEffect::class.java).toInstance(mockk())
            Multibinder.newSetBinder(binder(), RetrievalService::class.java)
        }
    }

    class HitScript @Inject constructor(players: PlayerList, events: EventBus) : PluginScript() {
        private val processor =
            StandardNpcHitProcessor(players, events, emptySet(), setOf(AkkhaHitpointsFloor()))

        @OptIn(InternalApi::class)
        override fun ScriptContext.startup() {
            onNpcQueueWithArgs("queue.hit") { processQueuedHit(it.args, processor) }
        }
    }
}

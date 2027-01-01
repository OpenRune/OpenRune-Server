package org.rsmod.content.raids.toa.integration

import com.google.inject.AbstractModule
import com.google.inject.Scopes
import com.google.inject.TypeLiteral
import com.google.inject.multibindings.Multibinder
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import io.mockk.mockk
import io.mockk.verify
import jakarta.inject.Inject
import net.rsprot.protocol.api.NetworkService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.combat.weapon.scripts.WeaponAttackStylesScript
import org.rsmod.api.combat.weapon.styles.AttackStyles
import org.rsmod.api.death.PlayerDeathDrops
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
import org.rsmod.content.raids.toa.raid.encounter.scabaras.kephri.KephriBoss
import org.rsmod.content.raids.toa.raid.encounter.scabaras.kephri.KephriEncounter
import org.rsmod.content.raids.toa.raid.encounter.scabaras.kephri.KephriHitpointsFloor
import org.rsmod.content.raids.toa.raid.encounter.scabaras.kephri.KephriNpcs
import org.rsmod.content.raids.toa.raid.encounter.scabaras.kephri.KephriScript
import org.rsmod.content.raids.toa.raid.encounter.scabaras.kephri.KephriSeqs
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.npc.NpcInfoProtocol
import org.rsmod.game.hit.HitType
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class KephriEncounterTest {
    @Test
    fun GameTestState.`shields break a tick after the last hit until the final phase`() =
        withKephri { room, boss ->
            val info = mockk<NpcInfoProtocol>(relaxed = true)
            boss.infoProtocol = info
            for (stun in listOf(FIRST_STUN, SECOND_STUN)) {
                boss.hitpoints = 30
                boss.queueHit(player, delay = 1, HitType.Ranged, damage = 40)
                advance(ticks = 1)
                assertEquals(KephriNpcs.SHIELDED, boss.visType.gameval)
                assertEquals(0, boss.hitpoints)

                advance(ticks = 1)
                assertEquals(KephriNpcs.WEAK, boss.visType.gameval)
                assertEquals(1, boss.hitpoints)

                advance(ticks = stun)
                assertEquals(KephriNpcs.SHIELDED, boss.visType.gameval)
            }

            player.coords = boss.coords.translate(-3, 0)
            room.raid.place(player, room)
            boss.hitpoints = 30
            boss.queueHit(player, delay = 1, HitType.Ranged, damage = 40)
            advance(ticks = 1)
            assertEquals(KephriNpcs.SHIELDED, boss.visType.gameval)

            val throwSeq = KephriSeqs.THROW.asRSCM(RSCMType.SEQ)
            advance(ticks = 1)
            assertEquals(KephriNpcs.ENRAGE, boss.visType.gameval)
            assertEquals(boss.baseHitpointsLvl, boss.hitpoints)
            verify { info.setSequence(throwSeq, any()) }
            assertEquals(ToaStage.STARTED, room.stage)
        }

    @Test
    fun GameTestState.`queued hits break one shield and cannot skip a phase`() =
        withKephri { room, boss ->
            boss.queueHit(player, delay = 1, HitType.Ranged, damage = 20)
            boss.queueHit(player, delay = 1, HitType.Ranged, damage = 20)
            boss.queueHit(player, delay = 3, HitType.Ranged, damage = 20)

            advance(ticks = 1)
            assertEquals(KephriNpcs.WEAK, boss.visType.gameval)
            assertEquals(1, boss.hitpoints)

            advance(ticks = 3)
            assertEquals(KephriNpcs.WEAK, boss.visType.gameval)
            assertEquals(1, boss.hitpoints)
            assertEquals(ToaStage.STARTED, room.stage)
        }

    @Test
    fun GameTestState.`a shield healed to ninety percent ends the second stun early`() =
        withKephri { _, boss ->
            stun(boss)
            advance(ticks = FIRST_STUN)
            stun(boss)
            advance(ticks = HEALED_SECOND_STUN - 1)
            boss.hitpoints = boss.baseHitpointsLvl * 95 / 100
            assertEquals(KephriNpcs.WEAK, boss.visType.gameval)

            advance(ticks = 1)
            assertEquals(KephriNpcs.SHIELDED, boss.visType.gameval)
        }

    @Test
    fun GameTestState.`an agile scarab shoots from range and flees from a close player`() =
        withKephri { room, boss ->
            player.coords = boss.coords.translate(7, -4)
            room.raid.place(player, room)
            val scarab = hatch(room, player.coords.translate(-3, 0))
            val start = scarab.coords
            val info = mockk<NpcInfoProtocol>(relaxed = true)
            scarab.infoProtocol = info
            val shotSeq = KephriSeqs.SCARAB_ATTACK.asRSCM(RSCMType.SEQ)

            advance(ticks = AGILE_HATCH)
            assertEquals(start, scarab.coords)
            verify(exactly = 0) { info.setSequence(shotSeq, any()) }

            advance(ticks = 1)
            assertEquals(5, scarab.coords.chebyshevDistance(player.coords))

            advance(ticks = 11)
            assertTrue(scarab.coords.chebyshevDistance(player.coords) in 5..6)
            verify(exactly = 3) { info.setSequence(shotSeq, any()) }
        }

    private fun GameTestScope.stun(boss: Npc) {
        boss.hitpoints = 30
        boss.queueHit(player, delay = 1, HitType.Ranged, damage = 40)
        advance(ticks = 2)
        assertEquals(KephriNpcs.WEAK, boss.visType.gameval)
    }

    private fun GameTestScope.hatch(room: KephriEncounter, tile: CoordGrid): Npc {
        room.agile.hatch(tile)
        return npcRepo.findAll(tile).first { it.visType.gameval == KephriNpcs.AGILE_SCARAB }
    }

    private fun GameTestState.withKephri(test: GameTestScope.(KephriEncounter, Npc) -> Unit) =
        runInjectedGameTest(
            ToaRaidDeps::class,
            FixtureModule(),
            ToaRoomScript::class,
            KephriBoss::class,
            KephriScript::class,
            HitScript::class,
            WeaponAttackStylesScript::class,
        ) { deps ->
            val raid = ToaRaid(ToaLobbyParty(player, mapClock.cycle), ToaPartySettings(), deps)
            try {
                val room = raid.advanceTo(ToaRoom.SCABARAS_BOSS) as KephriEncounter
                room.start()
                val boss = checkNotNull(room.kephri)
                boss.hitpoints = 30
                test(room, boss)
            } finally {
                raid.destroyAll()
            }
        }

    private class FixtureModule : AbstractModule() {
        override fun configure() {
            bind(object : TypeLiteral<NetworkService<Player>>() {}).toInstance(mockk())
            bind(AttackStyles::class.java).`in`(Scopes.SINGLETON)
            bind(PlayerDeathDrops::class.java).toInstance(mockk())
            bind(ToaPotionEffect::class.java).toInstance(mockk())
            Multibinder.newSetBinder(binder(), RetrievalService::class.java)
        }
    }

    class HitScript @Inject constructor(players: PlayerList, events: EventBus) : PluginScript() {
        private val processor =
            StandardNpcHitProcessor(players, events, emptySet(), setOf(KephriHitpointsFloor()))

        @OptIn(InternalApi::class)
        override fun ScriptContext.startup() {
            onNpcQueueWithArgs("queue.hit") { processQueuedHit(it.args, processor) }
        }
    }

    private companion object {
        const val FIRST_STUN = 54
        const val SECOND_STUN = 51
        const val HEALED_SECOND_STUN = 39
        const val AGILE_HATCH = 4
    }
}

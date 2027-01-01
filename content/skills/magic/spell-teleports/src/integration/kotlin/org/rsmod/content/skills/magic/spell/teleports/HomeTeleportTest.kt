package org.rsmod.content.skills.magic.spell.teleports

import com.google.inject.AbstractModule
import com.google.inject.Provides
import com.google.inject.multibindings.Multibinder
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.util.UncheckedType
import net.rsprot.protocol.message.ZoneProt
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.combat.commons.magic.SpellQuestRequirement
import org.rsmod.api.combat.manager.MagicRuneManager
import org.rsmod.api.death.PlayerRespawnHook
import org.rsmod.api.death.PlayerRespawnPoint
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.player.hit.modifier.NoopPlayerHitModifier
import org.rsmod.api.player.hit.queueHit
import org.rsmod.api.player.hook.PlayerHomeTeleportDestinationHook
import org.rsmod.api.player.hook.PlayerTeleportValidator
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.registry.zone.ZoneUpdateMap
import org.rsmod.api.registry.zone.ZoneUpdateTransformer
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.server.config.ServerConfig
import org.rsmod.api.spells.MagicSpellModule
import org.rsmod.api.spells.MagicSpellRegistry
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.api.utils.time.epochMinute
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.game.seq.EntitySeq
import org.rsmod.game.spot.EntitySpotanim
import org.rsmod.map.CoordGrid

@OptIn(UncheckedType::class)
@Execution(ExecutionMode.SAME_THREAD)
class HomeTeleportTest {
    @Test
    fun GameTestState.`home teleport lands on the 24th tick and starts the cooldown`() =
        runInjectedGameTest(SpellTeleportScript::class, HomeTeleportTestModule(), SpellTeleportScript::class) {
            prepare()
            castHome()

            advance(ticks = 21)
            assertEquals(0, player.vars[BUSY])
            advance(ticks = 1)
            assertEquals(1, player.vars[BUSY])
            advance(ticks = 2)
            assertEquals(START, player.coords)
            assertEquals(0, player.vars[TIMER])

            advance(ticks = 1)
            assertTrue(player.coords.chebyshevDistance(LUMBRIDGE) <= 1, "${player.coords}")
            assertEquals(0, player.vars[BUSY])
            assertTrue(epochMinute() - player.vars[TIMER] in 0..1, "${player.vars[TIMER]}")
        }

    @Test
    fun GameTestState.`home teleport plays the live cast stages sounds and landing`() {
        val recorder = CastRecorder()
        runInjectedGameTest(
            SpellTeleportScript::class,
            HomeTeleportTestModule(recorder.zoneUpdates),
            SpellTeleportScript::class,
        ) {
            prepare()
            eventBus.subscribeUnbound(GameLifecycle.UpdateInfo::class.java) { recorder.record(player) }
            castHome()

            advance()
            assertEquals(EntitySeq.ZERO, recorder.latest.sequence)
            assertEquals(listOf(resetSpotanim()), recorder.latest.spotanims)

            advance()
            assertStage(
                recorder,
                seq = "seq.aide_drawing_chalk_circle",
                spot = "spotanim.aide_chalk_circle",
                sound = "synth.aide_teleport_chalk",
            )

            advance(ticks = 6)
            assertStage(
                recorder,
                seq = "seq.aide_sitting_down_crosslegged",
                spot = null,
                sound = "synth.aide_teleport_sitdown",
            )

            advance(ticks = 6)
            assertStage(
                recorder,
                seq = "seq.aide_player_getting_book",
                spot = "spotanim.aide_player_book_get",
                sound = "synth.aide_teleport_book",
            )

            advance(ticks = 4)
            assertStage(
                recorder,
                seq = "seq.aide_reciting_incantation",
                spot = "spotanim.aide_player_book_portal",
                sound = "synth.aide_teleport_portal",
                height = 65526,
            )

            advance(ticks = 4)
            assertStage(
                recorder,
                seq = "seq.aide_player_teleporting",
                spot = "spotanim.aide_player_teleport",
                sound = null,
            )
            assertEquals(1, player.vars[BUSY])

            advance(ticks = 3)
            assertEquals(EntitySeq.ZERO, recorder.latest.sequence)
            assertEquals(listOf(resetSpotanim()), recorder.latest.spotanims)
            assertTrue(player.coords.chebyshevDistance(LUMBRIDGE) <= 1, "${player.coords}")
            assertEquals(0, player.vars[BUSY])
        }
    }

    @Test
    fun GameTestState.`walking away cancels the cast without a cooldown`() =
        runInjectedGameTest(SpellTeleportScript::class, HomeTeleportTestModule(), SpellTeleportScript::class) {
            prepare()
            castHome()
            advance(ticks = 5)

            player.clearPendingAction()
            advance(ticks = 30)

            assertEquals(START, player.coords)
            assertEquals(0, player.vars[TIMER])
        }

    @Test
    fun GameTestState.`a hit cancels the cast`() =
        runInjectedGameTest(SpellTeleportScript::class, HomeTeleportTestModule(), SpellTeleportScript::class) {
            prepare()
            castHome()
            advance(ticks = 3)

            player.queueHit(1, HitType.Typeless, 1, NoopPlayerHitModifier)
            advance(ticks = 30)

            assertEquals(START, player.coords)
            assertEquals(0, player.vars[TIMER])
        }

    @Test
    fun GameTestState.`casting while moving is refused`() =
        runInjectedGameTest(SpellTeleportScript::class, HomeTeleportTestModule(), SpellTeleportScript::class) {
            prepare()
            player.routeDestination.add(START.translate(0, 5))
            castHome()
            advance(ticks = 1)

            assertMessageSent("You can't use that teleport at the moment.")
            player.routeDestination.clear()
            advance(ticks = 30)
            assertTrue(player.coords.chebyshevDistance(LUMBRIDGE) > 1, "${player.coords}")
            assertEquals(0, player.vars[TIMER])
        }

    @Test
    fun GameTestState.`casting on cooldown names the minutes left`() =
        runInjectedGameTest(SpellTeleportScript::class, HomeTeleportTestModule(), SpellTeleportScript::class) {
            prepare()
            VarPlayerIntMapSetter.set(player, TIMER, epochMinute() - 12)
            castHome()
            advance(ticks = 1)

            assertMessageSent("You need to wait another 18 minutes to cast this spell.")
            advance(ticks = 30)
            assertEquals(START, player.coords)
        }

    private fun GameTestScope.prepare() {
        allocZoneCollision(START)
        for (dx in -1..1) for (dz in -1..1) allocZoneCollision(LUMBRIDGE.translate(dx, dz))
        player.teleport(START)
        player.ifOpenOverlay("interface.magic_spellbook", "component.toplevel_osrs_stretch:side6")
        // A fresh world's map clock is still within the active-combat window of `lastcombat` 0.
        advance(ticks = 10)
    }

    private fun GameTestScope.castHome() {
        player.ifButton(ServerCacheManager.fromComponent("component.magic_spellbook:teleport_home_standard"))
    }

    private fun GameTestScope.assertStage(
        recorder: CastRecorder,
        seq: String,
        spot: String?,
        sound: String?,
        height: Int = 0,
    ) {
        assertEquals(seq.asRSCM(RSCMType.SEQ), recorder.latest.sequence.id)
        if (spot == null) {
            assertTrue(recorder.latest.spotanims.isEmpty(), "${recorder.latest.spotanims}")
        } else {
            assertEquals(
                listOf(EntitySpotanim(spot.asRSCM(RSCMType.SPOTANIM), 0, height, 0)),
                recorder.latest.spotanims,
            )
        }
        assertEquals(listOfNotNull(sound?.let(::soundAtStart)), recorder.takeZoneUpdates())
    }

    private fun soundAtStart(synth: String): ZoneProt =
        ZoneUpdateTransformer.toSoundAreaProt(
            START,
            synth.asRSCM(RSCMType.SYNTH),
            delay = 0,
            loops = 1,
            radius = 4,
            size = 0,
        )

    private fun resetSpotanim(): EntitySpotanim = EntitySpotanim(65535, 0, 0, 0)

    private class CastRecorder {
        data class Frame(val sequence: EntitySeq, val spotanims: List<EntitySpotanim>)

        val zoneUpdates = ZoneUpdateMap()

        private val frames = mutableListOf<Frame>()

        val latest: Frame
            get() = frames.last()

        fun takeZoneUpdates(): List<ZoneProt> {
            val updates = zoneUpdates.updatedZones.values.flatten()
            zoneUpdates.clear()
            return updates
        }

        fun record(player: Player) {
            frames +=
                Frame(
                    player.pendingSequence,
                    player.pendingSpotanims.map(::EntitySpotanim),
                )
        }
    }

    private class HomeTeleportTestModule(
        private val zoneUpdates: ZoneUpdateMap = ZoneUpdateMap(),
    ) : AbstractModule() {
        override fun configure() {
            install(MagicSpellModule())
            Multibinder.newSetBinder(binder(), SpellQuestRequirement::class.java)
            Multibinder.newSetBinder(binder(), PlayerRespawnHook::class.java)
            Multibinder.newSetBinder(binder(), PlayerHomeTeleportDestinationHook::class.java)
        }

        @Provides
        fun script(
            spells: MagicSpellRegistry,
            runes: MagicRuneManager,
            teleportValidator: PlayerTeleportValidator,
            areaChecker: AreaChecker,
            config: ServerConfig,
            respawnPoint: PlayerRespawnPoint,
            homeDestinations: Set<@JvmSuppressWildcards PlayerHomeTeleportDestinationHook>,
        ): SpellTeleportScript =
            SpellTeleportScript(
                spells,
                runes,
                teleportValidator,
                areaChecker,
                config,
                respawnPoint,
                WorldRepository(zoneUpdates),
                homeDestinations,
            )
    }

    private companion object {
        val START = CoordGrid(0, 50, 50, 10, 10)
        val LUMBRIDGE = CoordGrid(3221, 3218, 0)
        const val BUSY = "varbit.busy"
        const val TIMER = "varp.aide_tele_timer"
    }
}

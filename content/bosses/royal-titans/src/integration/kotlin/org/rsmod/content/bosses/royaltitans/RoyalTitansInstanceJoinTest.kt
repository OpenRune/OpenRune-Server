package org.rsmod.content.bosses.royaltitans

import com.google.inject.AbstractModule
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import io.mockk.every
import io.mockk.mockk
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.db.DatabaseConnection
import org.rsmod.api.db.gateway.GameDbManager
import org.rsmod.api.db.gateway.model.GameDbRequest
import org.rsmod.api.db.gateway.model.GameDbResponse
import org.rsmod.api.db.gateway.model.GameDbResult
import org.rsmod.api.instances.InstanceAccess
import org.rsmod.api.instances.InstanceArea
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.InstanceSession
import org.rsmod.api.instances.InstanceSpec
import org.rsmod.api.instances.RegionLocal
import org.rsmod.api.net.central.CentralSocialService
import org.rsmod.api.net.central.OpenRuneCentralWorldLink
import org.rsmod.api.net.central.WorldLinkFrameSpecs
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.input.ResumePNameDialogInput
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.music.MusicPlayer
import org.rsmod.api.repo.region.RegionTemplate
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocEntity
import org.rsmod.game.loc.LocInfo
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class RoyalTitansInstanceJoinTest {
    @Test
    fun GameTestState.`late join rechecks titan health after confirmation`() {
        val snapshot =
            WorldLinkFrameSpecs.CentralSocialSnapshot(
                publicChat = 0,
                privateChat = 0,
                tradeChat = 0,
                friends =
                    listOf(
                        WorldLinkFrameSpecs.CentralSocialFriend(
                            displayName = "joiner",
                            previousDisplayName = null,
                            worldId = 1,
                        )
                    ),
                ignores = emptyList(),
            )
        val social = mockk<CentralSocialService>()
        every { social.socialSnapshot(101) } returns
            GameDbResult.Ok(OpenRuneCentralWorldLink.CentralSocialSnapshotResult.Ok(snapshot))
        val db = mockk<GameDbManager>()
        every { db.request(any<GameDbRequest<Any>>(), any<GameDbResponse<Any>>()) } answers {
            val request = firstArg<GameDbRequest<Any>>()
            val response = secondArg<GameDbResponse<Any>>()
            response(request(mockk<DatabaseConnection>(relaxed = true)))
        }

        runInjectedGameTest(
            Deps::class,
            JoinModule(social, db),
            RoyalTitansInstance::class,
        ) { deps ->
            val owner =
                registerPlayer(uuid = 101L).apply {
                    username = "owner"
                    displayName = "owner"
                }
            player.username = "joiner"
            player.displayName = "joiner"
            val session = deps.createSession(owner)
            deps.manager.finalizeEntry(owner, session, mapClock.cycle)
            val queen = deps.addTitan(session, FIRE_QUEEN)
            val king = deps.addTitan(session, ICE_KING)

            triggerJoin()
            checkNotNull(player.activeCoroutine)
                .resumeWith(
                    ResumePNameDialogInput(
                        ResumePNameDialogInput.Result.SameWorld(owner.uid),
                        "owner",
                    )
                )
            assertTrue(
                player.ui.containsModal("interface.objectbox") ||
                    player.ui.containsModal("interface.messagebox") ||
                    player.ui.containsModal("interface.chatmenu"),
                "Expected the entry confirmation to be open.",
            )

            queen.hitpoints = 400
            king.hitpoints = 400
            finishConfirmation(option = 1)

            assertEquals(setOf(owner.uuid), session.occupants)
            assertMessageSent(LATE_JOIN_REJECTED)
        }
    }

    private fun GameTestScope.triggerJoin() {
        val type = checkNotNull(ServerCacheManager.getObject(ENTRANCE.asRSCM(RSCMType.LOC)))
        val bound =
            BoundLocInfo(
                LocInfo(0, player.coords, LocEntity(type.id, SHAPE, ANGLE)),
                type,
            )
        player.withProtectedAccess {
            check(eventBus.publish(this, LocEvents.Op2(bound, bound, type)))
        }
    }

    private fun GameTestScope.finishConfirmation(option: Int) {
        repeat(20) {
            val coroutine = player.activeCoroutine ?: return
            if (coroutine.isIdle) return
            if (!coroutine.isAwaiting(ResumePauseButtonInput::class)) return
            when {
                player.ui.containsModal("interface.chatmenu") -> {
                    coroutine.resumeWith(
                        ResumePauseButtonInput("component.chatmenu:options", option)
                    )
                    return
                }
                player.ui.containsModal("interface.objectbox") ->
                    coroutine.resumeWith(
                        ResumePauseButtonInput("component.objectbox:universe", -1)
                    )
                player.ui.containsModal("interface.messagebox") ->
                    coroutine.resumeWith(
                        ResumePauseButtonInput("component.messagebox:continue", -1)
                    )
                player.ui.containsModal("interface.chat_left") ->
                    coroutine.resumeWith(
                        ResumePauseButtonInput("component.chat_left:continue", -1)
                    )
                player.ui.containsModal("interface.chat_right") ->
                    coroutine.resumeWith(
                        ResumePauseButtonInput("component.chat_right:continue", -1)
                    )
                else -> error("Unexpected confirmation modal: ${player.ui}")
            }
        }
        error("Confirmation did not finish.")
    }

    class Deps
    @Inject
    constructor(val manager: InstanceManager) {
        fun createSession(owner: Player): InstanceSession {
            val result =
                manager.create(
                    owner = owner,
                    key =
                        RoyalTitansEncounter.INSTANCE_KEY,
                    spec = SPEC,
                    access = InstanceAccess.Friends,
                    currentTick = 0,
                )
            check(result is InstanceManager.Result.Created) { "Create failed: $result" }
            return result.session
        }

        fun addTitan(session: InstanceSession, typeName: String): Npc {
            val type = checkNotNull(ServerCacheManager.getNpc(typeName.asRSCM(RSCMType.NPC)))
            val npc =
                Npc(type, CoordGrid.ZERO).apply {
                    baseHitpointsLvl = 600
                    hitpoints = 600
                }
            manager.attachNpc(session.id, npc)
            return npc
        }
    }

    private class JoinModule(
        private val social: CentralSocialService,
        private val db: GameDbManager,
    ) : AbstractModule() {
        override fun configure() {
            bind(CentralSocialService::class.java).toInstance(social)
            bind(GameDbManager::class.java).toInstance(db)
            bind(MusicPlayer::class.java).toInstance(mockk(relaxed = true))
            bind(RoyalTitansEncounter::class.java).toInstance(mockk(relaxed = true))
        }
    }

    private companion object {
        const val ENTRANCE = "loc.royal_titans_entrance"
        const val FIRE_QUEEN = "npc.rt_fire_queen"
        const val ICE_KING = "npc.rt_ice_king"
        const val SHAPE = 10
        const val ANGLE = 0
        const val LATE_JOIN_REJECTED =
            "You cannot join this fight; the Titans have already lost too much health."

        val SPEC =
            InstanceSpec(
                fee = 0,
                maxPlayers = 2,
                reclaimTicks = 0,
                graceTicks = 0,
                destroyWhenEmpty = true,
                area =
                    InstanceArea.template(
                        template =
                            RegionTemplate.create {
                                copy(225, 562, 0) {
                                    zoneWidth = 4
                                    zoneLength = 4
                                }
                            },
                        enterCoord = RegionLocal(0, 28, 70, 9, 17),
                        exitCoord = CoordGrid(0, 50, 50, 0, 0),
                    ),
                settingsRowId = 0,
            )
    }
}

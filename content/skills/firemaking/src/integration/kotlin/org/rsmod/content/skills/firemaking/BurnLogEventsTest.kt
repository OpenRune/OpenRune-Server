package org.rsmod.content.skills.firemaking

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import net.rsprot.protocol.game.outgoing.sound.SynthSound
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.player.events.PlayerSkillRollEvents
import org.rsmod.api.player.events.interact.HeldUEvents
import org.rsmod.api.player.events.interact.ObjEvents
import org.rsmod.api.player.queueDeath
import org.rsmod.api.player.stat.PlayerSkillXP
import org.rsmod.api.registry.obj.ObjRegistry
import org.rsmod.api.registry.obj.isSuccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.events.EventBus
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.game.obj.Obj
import org.rsmod.game.seq.EntitySeq
import org.rsmod.game.stat.PlayerStatMap
import org.rsmod.game.type.getInvObj
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

/* Obj transaction system is not thread-safe. */
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("PlayerSkillXP.eventBus")
class BurnLogEventsTest {
    @Test
    fun GameTestState.`one chosen inventory log becomes private and burns a tick after the step`() =
        runInjectedGameTest(Deps::class, null, BurnLogEvents::class) { (objs, locs) ->
            player.fillInv()
            seedBurner()
            player.inv.set(1, InvObj("obj.logs"))
            player.inv.set(2, InvObj("obj.logs"))
            val xpBefore = firemakingXp()

            lightInventoryLog(slot = 2)
            val log = objs.findAll(TILE).single()
            assertNull(player.inv[2])
            assertEquals(1, player.inv[1]?.count)
            assertTrue(log.isVisibleTo(player))
            assertFalse(log.isVisibleTo(null))
            assertEquals(100, log.timeUntilPublic(mapClock.cycle))
            assertEquals(300, log.timeUntilDespawn(mapClock.cycle))

            advance(ticks = 3)
            assertEquals(TILE, player.coords)
            advance()
            assertEquals(TILE.translateX(-1), player.coords)
            assertEquals(log, objs.findAll(TILE).single())
            assertNull(locs.findExact(TILE, LocShape.CentrepieceStraight))
            assertEquals(xpBefore, firemakingXp())
            assertTrue(client.hasNone<SynthSound>())

            player.clearPendingAction()
            lightInventoryLog(slot = 1)
            val relightTile = player.coords
            assertEquals(1, player.inv[1]?.count)
            advance()
            val fire = locs.findExact(TILE, LocShape.CentrepieceStraight)
            assertNotNull(fire)
            assertEquals(LocAngle.North, fire.angle)
            assertTrue(objs.findAll(TILE).none())
            assertEquals(xpBefore + PlayerStatMap.toFineXP(40.0).toInt(), firemakingXp())
            assertEquals(SynthSound("synth.fire_lit".asRSCM(RSCMType.SYNTH), 1, 0), client.single<SynthSound>())
            assertEquals(1, player.inv[1]?.count)
            assertTrue(objs.findAll(relightTile).none())

            advance()
            assertNull(player.inv[1])
            assertTrue(objs.findAll(relightTile).single().isOriginalOwner(player))
            assertMessageNotSent(ATTEMPT)
            advance(ticks = 2)
            assertEquals(relightTile.translateX(-1), player.coords)
            assertNull(locs.findExact(relightTile, LocShape.CentrepieceStraight))
            advance()
            assertNotNull(locs.findExact(relightTile, LocShape.CentrepieceStraight))
            assertEquals(xpBefore + PlayerStatMap.toFineXP(80.0).toInt(), firemakingXp())
        }

    @ParameterizedTest
    @ValueSource(ints = [1, 2, 3, 4])
    fun `relight timing depends on when its log drops`(offset: Int, state: GameTestState) =
        state.runInjectedGameTest(Deps::class, null, BurnLogEvents::class) { (objs, locs) ->
            seedBurner()
            player.inv.set(1, InvObj("obj.logs"))
            player.inv.set(2, InvObj("obj.logs"))
            lightInventoryLog(slot = 1)
            advance(ticks = 5)
            val tile = player.coords
            val xpBefore = firemakingXp()

            advance(ticks = offset - 1)
            client.clearOutgoing()
            lightInventoryLog(slot = 2)
            assertNull(player.inv[2])
            assertTrue(objs.findAll(tile).single().isOriginalOwner(player))
            val untilStep = if (offset < 4) {
                assertMessageNotSent(ATTEMPT)
                4 - offset
            } else {
                assertMessageSent(ATTEMPT)
                4
            }

            advance(ticks = untilStep - 1)
            assertEquals(tile, player.coords)
            advance()
            assertEquals(tile.translateX(-1), player.coords)
            assertEquals(xpBefore, firemakingXp())
            assertNull(locs.findExact(tile, LocShape.CentrepieceStraight))

            advance()
            assertNotNull(locs.findExact(tile, LocShape.CentrepieceStraight))
            assertTrue(objs.findAll(tile).none())
            assertEquals(xpBefore + PlayerStatMap.toFineXP(40.0).toInt(), firemakingXp())
        }

    @Test
    fun GameTestState.`failed fast roll starts the animation and retries without another drop`() =
        runInjectedGameTest(Deps::class, null, BurnLogEvents::class) { (objs, locs, events) ->
            seedBurner()
            player.inv.set(1, InvObj("obj.logs"))
            player.inv.set(2, InvObj("obj.logs"))
            lightInventoryLog(slot = 1)
            advance(ticks = 5)
            val tile = player.coords
            val xpBefore = firemakingXp()
            val oldBus = PlayerSkillXP.eventBus
            var rolls = 0
            var sequence = -1
            events.subscribeUnbound(GameLifecycle.UpdateInfo::class.java) {
                sequence = player.pendingSequence.id
            }
            PlayerSkillXP.eventBus = EventBus().apply {
                subscribeUnbound(PlayerSkillRollEvents.Modify::class.java) {
                    success = ++rolls > 1
                }
            }
            try {
                lightInventoryLog(slot = 2)
                val log = objs.findAll(tile).single()
                advance()
                assertEquals(EntitySeq.NULL.id, sequence)
                advance(ticks = 2)
                assertEquals(tile, player.coords)
                assertEquals(xpBefore, firemakingXp())
                assertMessageNotSent(ATTEMPT)
                assertEquals("seq.human_createfire".asRSCM(RSCMType.SEQ), sequence)
                assertEquals(1, rolls)

                advance(ticks = 4)
                assertEquals(tile.translateX(-1), player.coords)
                assertEquals(log, objs.findAll(tile).single())
                assertEquals(xpBefore, firemakingXp())
                advance()
                assertNotNull(locs.findExact(tile, LocShape.CentrepieceStraight))
                assertTrue(objs.findAll(tile).none())
                assertEquals(xpBefore + PlayerStatMap.toFineXP(40.0).toInt(), firemakingXp())
                assertEquals(2, rolls)
            } finally {
                PlayerSkillXP.eventBus = oldBus
            }
        }

    @ParameterizedTest
    @ValueSource(strings = ["click", "blocked tile", "replacement", "missing tinderbox"])
    fun `buffered relight rechecks the click before dropping its log`(interruption: String, state: GameTestState) =
        state.runInjectedGameTest(Deps::class, null, BurnLogEvents::class) { (objs, locs) ->
            seedBurner()
            player.inv.set(1, InvObj("obj.logs"))
            player.inv.set(2, InvObj("obj.logs"))
            lightInventoryLog(slot = 1)
            advance(ticks = 4)
            player.clearPendingAction()
            lightInventoryLog(slot = 2)
            val tile = player.coords
            advance()
            val xpBefore = firemakingXp()

            when (interruption) {
                "click" -> player.clearPendingAction()
                "blocked tile" -> placeMapLoc(tile, "loc.fire")
                "replacement" -> player.inv.set(2, InvObj("obj.logs"))
                "missing tinderbox" -> player.inv.set(0, null)
            }
            advance()
            if (interruption == "blocked tile") {
                assertMessageSent("You can't light a fire here.")
            }
            if (interruption == "missing tinderbox") {
                assertMessageSent("You do not have any fire source to light this.")
            }
            advance(ticks = 5)
            assertNotNull(locs.findExact(TILE, LocShape.CentrepieceStraight))
            assertEquals(tile, player.coords)
            assertEquals(1, player.inv[2]?.count)
            assertTrue(objs.findAll(tile).none())
            assertEquals(xpBefore, firemakingXp())
        }

    @ParameterizedTest
    @ValueSource(booleans = [false, true])
    fun `missing selected log does not burn its twin or award experience`(afterStep: Boolean, state: GameTestState) =
        state.runInjectedGameTest(Deps::class, null, BurnLogEvents::class) { (objs, locs) ->
            seedBurner()
            val xpBefore = firemakingXp()
            val selected = Obj.fromServer(mapClock, TILE, "obj.logs", 1)
            val twin = Obj.fromServer(mapClock, TILE, "obj.logs", 1)
            check(objs.add(selected).isSuccess())
            check(objs.add(twin).isSuccess())

            player.withProtectedAccess { check(publish(ObjEvents.Op4(selected))) }
            if (afterStep) {
                advanceUntil({ player.coords != TILE }, timeoutTicks = 4)
            }
            check(objs.del(selected).isSuccess())
            advance(ticks = 5)

            assertEquals(if (afterStep) TILE.translateX(-1) else TILE, player.coords)
            assertNull(locs.findExact(TILE, LocShape.CentrepieceStraight))
            assertEquals(xpBefore, firemakingXp())
            assertEquals(listOf(twin), objs.findAll(TILE).toList())
        }

    @ParameterizedTest
    @ValueSource(strings = ["walk", "death", "disconnect", "missing tinderbox"])
    fun `interrupted inventory burn leaves its log and grants no experience`(interruption: String, state: GameTestState) =
        state.runInjectedGameTest(Deps::class, null, BurnLogEvents::class) { (objs, locs) ->
            seedBurner()
            player.inv.set(1, InvObj("obj.logs"))
            val xpBefore = firemakingXp()
            lightInventoryLog(slot = 1)
            val log = objs.findAll(TILE).single()
            if (interruption == "walk") {
                player.moveGameClick(TILE.translateZ(1))
            } else {
                advance(ticks = 4)
                assertEquals(TILE.translateX(-1), player.coords)
                when (interruption) {
                    "death" -> {
                        player.setCurrentLevel("stat.hitpoints", 0)
                        player.queueDeath()
                    }
                    "disconnect" -> player.clientDisconnected.set(true)
                    "missing tinderbox" -> player.inv.set(0, null)
                }
            }

            advance(ticks = 5)
            assertNull(locs.findExact(TILE, LocShape.CentrepieceStraight))
            assertEquals(xpBefore, firemakingXp())
            assertEquals(log, objs.findAll(TILE).single())
            assertNull(player.inv[1])
        }

    private fun GameTestScope.seedBurner() {
        player.placeAt(TILE)
        player.observerUUID = 1L
        player.setCurrentLevel("stat.firemaking", 50)
        player.xpRate = 1.0
        player.inv.set(0, InvObj("obj.tinderbox"))
    }

    private fun GameTestScope.lightInventoryLog(slot: Int) {
        val tinderbox = getInvObj(checkNotNull(player.inv[0]))
        val log = getInvObj(checkNotNull(player.inv[slot]))
        player.withProtectedAccess { check(publish(HeldUEvents.Type(tinderbox, 0, log, slot))) }
    }

    private fun GameTestScope.firemakingXp(): Int = player.statMap.getFineXP("stat.firemaking")

    data class Deps @Inject constructor(val objs: ObjRegistry, val locs: LocRepository, val events: EventBus)

    private companion object {
        const val ATTEMPT = "You attempt to light the logs."
        val TILE = CoordGrid(0, 50, 50, 10, 10)
    }
}

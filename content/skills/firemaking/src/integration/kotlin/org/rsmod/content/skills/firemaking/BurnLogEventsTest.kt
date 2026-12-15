package org.rsmod.content.skills.firemaking

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import net.rsprot.protocol.game.outgoing.sound.SynthSound
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.rsmod.api.player.events.interact.HeldUEvents
import org.rsmod.api.player.events.interact.ObjEvents
import org.rsmod.api.player.queueDeath
import org.rsmod.api.registry.obj.ObjRegistry
import org.rsmod.api.registry.obj.isSuccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.game.obj.Obj
import org.rsmod.game.stat.PlayerStatMap
import org.rsmod.game.type.getInvObj
import org.rsmod.map.CoordGrid

/* Obj transaction system is not thread-safe. */
@Execution(ExecutionMode.SAME_THREAD)
class BurnLogEventsTest {
    @Test
    fun GameTestState.`one chosen inventory log becomes private and burns a tick after the step`() =
        runInjectedGameTest(Deps::class, null, BurnLogEvents::class) { (objs, locs) ->
            player.fillInv()
            seedBurner()
            player.inv[1] = InvObj("obj.logs")
            player.inv[2] = InvObj("obj.logs")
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
            advance()
            val fire = locs.findExact(TILE, LocShape.CentrepieceStraight)
            assertNotNull(fire)
            assertEquals(LocAngle.North, fire.angle)
            assertTrue(objs.findAll(TILE).none())
            assertEquals(xpBefore + PlayerStatMap.toFineXP(40.0).toInt(), firemakingXp())
            assertEquals(SynthSound("synth.fire_lit".asRSCM(RSCMType.SYNTH), 1, 0), client.single<SynthSound>())
            assertTrue(objs.findAll(player.coords).single().isOriginalOwner(player))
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
            player.inv[1] = InvObj("obj.logs")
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
                    "missing tinderbox" -> player.inv[0] = null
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
        player.inv[0] = InvObj("obj.tinderbox")
    }

    private fun GameTestScope.lightInventoryLog(slot: Int) {
        val tinderbox = getInvObj(checkNotNull(player.inv[0]))
        val log = getInvObj(checkNotNull(player.inv[slot]))
        player.withProtectedAccess { check(publish(HeldUEvents.Type(tinderbox, 0, log, slot))) }
    }

    private fun GameTestScope.firemakingXp(): Int = player.statMap.getFineXP("stat.firemaking")

    data class Deps @Inject constructor(val objs: ObjRegistry, val locs: LocRepository)

    private companion object {
        val TILE = CoordGrid(0, 50, 50, 10, 10)
    }
}

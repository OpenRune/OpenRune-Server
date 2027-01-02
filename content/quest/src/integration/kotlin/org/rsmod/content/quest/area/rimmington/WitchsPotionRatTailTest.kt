package org.rsmod.content.quest.area.rimmington

import com.google.inject.AbstractModule
import com.google.inject.multibindings.Multibinder
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import net.rsprot.protocol.game.incoming.objs.OpObjV2
import net.rsprot.protocol.game.outgoing.zone.payload.ObjAddV3
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.death.NpcDeathDropHook
import org.rsmod.api.death.NpcDeathKillHook
import org.rsmod.api.death.plugin.NpcDeathScript
import org.rsmod.api.hit.plugin.NpcHitScript
import org.rsmod.api.net.rsprot.handlers.OpObjHandler
import org.rsmod.api.obj.plugin.ObjTakePlugin
import org.rsmod.api.registry.zone.ZoneUpdateTransformer
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.game.inv.InvObj
import org.rsmod.game.obj.Obj
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class WitchsPotionRatTailTest {
    @Test
    fun GameTestState.`a rat tail stays private until pickup or despawn`() =
        runInjectedGameTest(
            Deps::class,
            DeathHooks(),
            NpcHitScript::class,
            NpcDeathScript::class,
            ObjTakePlugin::class,
        ) { deps ->
            player.placeAt(GROUND)
            player.observerUUID = 1L
            player.setVarBit("varbit.witchs_potion_progress", 1)
            val other = registerPlayer(GROUND).apply { observerUUID = 2L }
            val ratType = checkNotNull(ServerCacheManager.getNpc("npc.rat_indoors"))
            val tailId = TAIL.asRSCM(RSCMType.OBJ)
            fun tails() = deps.repo.findAll(GROUND).filter { it.type == tailId }

            fun killRat(): Obj {
                val rat = spawnNpc(GROUND, ratType)
                advance()
                rat.queueHit(player, 1, HitType.Melee, rat.hitpoints)
                advanceUntil({ tails().any() }, timeoutTicks = 10)
                return tails().single()
            }

            val drop = killRat()
            val packet =
                ZoneUpdateTransformer.toPersistentObjAdd(drop, player.observerUUID, drop.timerCycle)
                    as ObjAddV3
            assertNull(
                ZoneUpdateTransformer.toPersistentObjAdd(drop, other.observerUUID, drop.timerCycle)
            )
            assertEquals(1, packet.quantity)
            assertEquals(1, packet.ownershipType)
            assertEquals(200, packet.timeUntilDespawn)
            assertEquals(0, packet.timeUntilPublic)
            assertTrue(packet.neverBecomesPublic)

            advance(drop.timerCycle + 101 - mapClock.cycle)
            assertNull(ZoneUpdateTransformer.toPersistentObjAdd(drop, other.observerUUID, mapClock.cycle))
            deps.take(other, drop)
            advance(3)
            assertEquals(0, other.inv.count(TAIL))
            assertEquals(1, tails().sumOf { it.count })

            advance(drop.timerCycle + 199 - mapClock.cycle)
            assertEquals(1, tails().sumOf { it.count })
            advance()
            assertFalse(tails().any())

            val nextDrop = killRat()
            player.fillInv(InvObj("obj.bones", 1))
            deps.take(player, nextDrop)
            advance(3)
            assertEquals(0, player.inv.count(TAIL))
            assertEquals(1, tails().sumOf { it.count })

            player.inv.set(0, null)
            deps.take(player, nextDrop)
            advance(3)
            deps.take(player, nextDrop)
            advance(3)
            assertEquals(1, player.inv.count(TAIL))
            assertFalse(tails().any())
        }

    class Deps @Inject constructor(
        val repo: ObjRepository,
        private val opObj: OpObjHandler,
    ) {
        fun take(player: Player, obj: Obj) {
            opObj.handle(player, OpObjV2(obj.type, obj.x, obj.z, false, op = 3, subop = 0))
        }
    }

    private class DeathHooks : AbstractModule() {
        override fun configure() {
            Multibinder.newSetBinder(binder(), NpcDeathDropHook::class.java)
            Multibinder.newSetBinder(binder(), NpcDeathKillHook::class.java)
                .addBinding().to(WitchsPotionRatTail::class.java)
        }
    }

    private companion object {
        val GROUND = CoordGrid(0, 50, 50, 10, 10)
        const val TAIL = "obj.rats_tail"
    }
}

package org.rsmod.content.quest.area.taverley.witchshouse

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.fail
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.player.dialogue.align.TextAlignment
import org.rsmod.api.player.events.interact.NpcEvents
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.interact.NpcInteractions
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.player.protect.clearPendingAction
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.registry.obj.ObjRegistry
import org.rsmod.api.registry.zone.ZoneUpdateMap
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.game.MapClock
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.client.Client
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.obj.Obj
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class WitchsHouseBallTest {
    private val objRegistry = ObjRegistry(ZoneUpdateMap())
    private val objRepo = ObjRepository(MapClock(100), objRegistry)

    @Test
    fun `taking the ball moves exactly one ball off the ground`() {
        val player = player()
        val ball = spawnBall()
        assertEquals(BallTake.Taken, player.takeBall(objRepo, ball))
        assertEquals(1, player.inv.count(BALL))
        assertEquals(0, groundBalls())
    }

    @Test
    fun `a full inventory leaves the ball on the ground`() {
        val player = player()
        for (slot in 0 until INV_SIZE) player.inv[slot] = InvObj(BONES, 1)
        val ball = spawnBall()
        assertEquals(BallTake.NoSpace, player.takeBall(objRepo, ball))
        assertEquals(0, player.inv.count(BALL))
        assertEquals(1, groundBalls())
        assertEquals(INV_SIZE, player.inv.count(BONES))
    }

    @Test
    fun `a ball taken by someone else first gives nothing`() {
        val first = player()
        val second = player()
        val ball = spawnBall()
        assertEquals(BallTake.Taken, first.takeBall(objRepo, ball))
        assertEquals(BallTake.Gone, second.takeBall(objRepo, ball))
        assertEquals(1, first.inv.count(BALL))
        assertEquals(0, second.inv.count(BALL))
        assertEquals(0, groundBalls())
    }

    @Test
    fun `a repeated take on the same tick only gives one ball`() {
        val player = player()
        val ball = spawnBall()
        player.takeBall(objRepo, ball)
        assertEquals(BallTake.Gone, player.takeBall(objRepo, ball))
        assertEquals(1, player.inv.count(BALL))
    }

    @Test
    fun `interrupting any handover acknowledgement keeps the ball until completion`() {
        for (boundary in 0..2) {
            val f = Handover()
            f.talk()
            repeat(boundary) { f.continueDialogue() }
            f.interrupt()
            assertEquals(1, f.player.inv.count(BALL), "boundary=$boundary")
            assertEquals(6, f.script.stage(f.player), "boundary=$boundary")
            assertEquals(0, f.player.vars["varp.qp"])
            assertEquals(0, f.player.statMap.getXP("stat.hitpoints"))
            f.talk()
            f.finish()
            f.assertCompleted()
        }
    }

    @Test
    fun `a full pack handover consumes only the ball and rewards once`() {
        val f = Handover()
        for (slot in 1 until INV_SIZE) f.player.inv[slot] = InvObj(BONES)
        f.talk()
        f.finish()
        f.assertCompleted()
        assertEquals(INV_SIZE - 1, f.player.inv.count(BONES))
        f.talk()
        f.finish()
        f.assertCompleted()
        assertEquals(INV_SIZE - 1, f.player.inv.count(BONES))
    }

    @Test
    fun `a ball removed during the dialogue cannot complete the quest`() {
        for (boundary in 0..2) {
            val f = Handover()
            f.talk()
            repeat(boundary) { f.continueDialogue() }
            f.player.inv[0] = null
            f.finish()
            assertEquals(6, f.script.stage(f.player), "boundary=$boundary")
            assertEquals(0, f.player.vars["varp.qp"])
            assertEquals(0, f.player.statMap.getXP("stat.hitpoints"))
        }
    }

    private class Handover {
        private val events = EventBus()
        private val coroutine = GameCoroutine("witchs-house-handover")
        private var result: Result<Unit>? = null
        private val context = ProtectedAccessContextFactory.empty().copy(
            getEventBus = { events },
            getAlignment = { TextAlignment() },
            getNpcInteractions = { NpcInteractions(events) },
        )

        @OptIn(InternalApi::class)
        val player = Player().apply {
            client = object : Client<Any, Any> {
                override fun write(message: Any) {}
                override fun close() {}
                override fun read(player: Player) {}
                override fun flush() {}
                override fun flushHighPriority() {}
                override fun unregister(service: Any, player: Player) {}
            }
            uuid = 798L
            slotId = 1
            assignUid()
            coords = CoordGrid(2928, 3455, 0)
            currentMapClock = 100
            processedMapClock = 100
            inv = Inventory(checkNotNull(ServerCacheManager.getInventory("inv.inv".asRSCM())), arrayOfNulls(INV_SIZE))
            worn = Inventory(checkNotNull(ServerCacheManager.getInventory("inv.worn".asRSCM())), arrayOfNulls(14))
            inv[0] = InvObj(BALL)
        }
        val script = WitchsHouseQuest()

        init {
            with(script) { ScriptContext(events, CheatCommandMap(), EngineQueueCache()).startup() }
            VarPlayerIntMapSetter.set(player, "varbit.witchs_house_progress", 6)
        }

        fun interrupt() {
            player.clearPendingAction(events)
        }

        fun talk() {
            while (player.isDelayed) tick()
            interrupt()
            result = null
            player.activeCoroutine = coroutine
            val npc = Npc(WitchsHouseQuest.BOY, player.coords.translateZ(1))
            val block: suspend () -> Unit = {
                assertTrue(events.publish(ProtectedAccess(player, coroutine, context), NpcEvents.Op1(npc)))
            }
            block.startCoroutine(object : Continuation<Unit> {
                override val context = EmptyCoroutineContext
                override fun resumeWith(result: Result<Unit>) { this@Handover.result = result }
            })
            result?.getOrThrow()
        }

        fun continueDialogue() {
            repeat(10) {
                if (coroutine.isAwaiting(ResumePauseButtonInput::class)) {
                    val component = when {
                        player.ui.containsModal("interface.chat_left") -> "component.chat_left:continue"
                        player.ui.containsModal("interface.chat_right") -> "component.chat_right:continue"
                        player.ui.containsModal("interface.messagebox") -> "component.messagebox:continue"
                        else -> error("Unknown handover dialogue")
                    }
                    coroutine.resumeWith(ResumePauseButtonInput(component, -1))
                    result?.getOrThrow()
                    return
                }
                tick()
            }
            fail<Unit>("Handover did not reach an acknowledgement")
        }

        fun finish() {
            repeat(10) {
                if (coroutine.isIdle) return
                continueDialogue()
            }
            fail<Unit>("Handover did not finish")
        }

        private fun tick() {
            player.currentMapClock++
            player.processedMapClock = player.currentMapClock
            coroutine.advance()
            result?.getOrThrow()
        }

        fun assertCompleted() {
            assertEquals(7, script.stage(player))
            assertEquals(7, player.vars["varp.ballquest"])
            assertEquals(0, player.inv.count(BALL))
            assertEquals(4, player.vars["varp.qp"])
            assertEquals(1, player.vars["varbit.quests_completed_count"])
            assertEquals(6325, player.statMap.getXP("stat.hitpoints"))
        }
    }

    private fun spawnBall(): Obj = objRepo.add(BALL, SHED_TILE, duration = 100)

    private fun groundBalls(): Int =
        objRegistry.findAll(SHED_TILE).filter { it.type == BALL.asRSCM(RSCMType.OBJ) }.sumOf { it.count }

    @OptIn(InternalApi::class)
    private fun player() =
        Player().apply {
            inv = Inventory(checkNotNull(ServerCacheManager.getInventory("inv.inv".asRSCM())), arrayOfNulls(INV_SIZE))
            coords = SHED_TILE
        }

    companion object {
        private const val INV_SIZE = 28
        private const val BALL = "obj.ball"
        private const val BONES = "obj.bones"
        private val SHED_TILE = CoordGrid(2935, 3460, 0)
        private val restored = mutableListOf<() -> Unit>()

        @OptIn(InternalApi::class)
        @JvmStatic
        @BeforeAll
        fun cache() {
            ServerCacheManager.init(240).close()
            for ((owner, name) in listOf(
                "org.rsmod.api.invtx.InvTransactionsScriptKt" to "cachedInventoryTransactions",
                "org.rsmod.api.invtx.VirtualInvTransactionsKt" to "cachedPlayerItemStorage",
            )) {
                val field = Class.forName(owner).getDeclaredField(name).apply { isAccessible = true }
                val old = field.get(null)
                restored += { field.set(null, old) }
            }
            val oldStorage = InvVirtualStorageHolder.instance
            restored += { InvVirtualStorageHolder.instance = oldStorage }
            with(InvTransactionsScript(PlayerItemStorage(emptySet()))) {
                ScriptContext(EventBus(), CheatCommandMap(), EngineQueueCache()).startup()
            }
        }

        @JvmStatic
        @AfterAll
        fun restore() {
            restored.asReversed().forEach { it() }
            restored.clear()
        }
    }
}

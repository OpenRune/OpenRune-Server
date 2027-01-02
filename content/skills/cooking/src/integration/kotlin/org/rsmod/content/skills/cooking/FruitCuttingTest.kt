package org.rsmod.content.skills.cooking

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import net.rsprot.protocol.game.incoming.resumed.ResumePauseButton
import net.rsprot.protocol.util.CombinedId
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.net.rsprot.handlers.ResumePauseButtonHandler
import org.rsmod.api.player.events.interact.HeldUEvents
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class FruitCuttingTest {
    @Test
    fun GameTestState.`the first cut lands after the choice and the others every two ticks`() =
        runGameTest(FruitCuttingEvents::class) {
            pack("obj.lemon", fruit = 3, free = 24)
            cut("obj.lemon", "component.skillmulti:b", amount = 3)

            val chunks = (1..6).map {
                advance()
                player.inv.count("obj.lemon_chunks")
            }
            assertEquals(listOf(0, 1, 1, 2, 2, 3), chunks)
            assertEquals(0, player.inv.count("obj.lemon"))
        }

    @Test
    fun GameTestState.`a pineapple gives four rings and drops what does not fit`() =
        runInjectedGameTest(Ground::class, null, FruitCuttingEvents::class) { ground ->
            player.observerUUID = 1L
            for (free in listOf(0, 2, 3)) {
                pack("obj.pineapple", fruit = 1, free = free)
                val dropped = ground.rings(player)
                cut("obj.pineapple", "component.skillmulti:a", amount = 1)
                advance(ticks = 3)
                assertEquals(free + 1, player.inv.count("obj.pineapple_ring"))
                assertEquals(3 - free, ground.rings(player) - dropped)
            }
        }

    @Test
    fun GameTestState.`a fruit removed while choosing cuts nothing`() =
        runGameTest(FruitCuttingEvents::class) {
            pack("obj.lime", fruit = 1, free = 3)
            choose("obj.lime")
            player.inv.set(1, null)
            select("component.skillmulti:a", amount = 1)
            advance(ticks = 4)
            assertEquals(0, player.inv.count("obj.lime_slices"))
        }

    private fun GameTestScope.pack(obj: String, fruit: Int, free: Int) {
        player.clearInv()
        player.inv.set(0, InvObj("obj.knife"))
        for (slot in 1..fruit) player.inv.set(slot, InvObj(obj))
        for (slot in fruit + 1 until player.inv.size - free) player.inv.set(slot, InvObj("obj.spade"))
    }

    private fun GameTestScope.cut(obj: String, button: String, amount: Int) {
        choose(obj)
        select(button, amount)
    }

    private fun GameTestScope.choose(obj: String) {
        val knife = checkNotNull(ServerCacheManager.getItem("obj.knife"))
        val fruit = checkNotNull(ServerCacheManager.getItem(obj))
        player.clearPendingAction()
        player.withProtectedAccess {
            check(eventBus.publish(this, HeldUEvents.Type(knife, 0, fruit, 1)))
        }
        assertModalOpen("interface.skillmulti")
    }

    private fun GameTestScope.select(button: String, amount: Int) {
        val packed = button.asRSCM(RSCMType.COMPONENT)
        val input = ResumePauseButton(CombinedId(packed ushr 16, packed and 0xffff), amount)
        ResumePauseButtonHandler().handle(player, input)
    }

    class Ground @Inject constructor(private val objRepo: ObjRepository) {
        fun rings(player: Player): Int =
            objRepo
                .findAll(player.coords)
                .filter { it.type == "obj.pineapple_ring".asRSCM(RSCMType.OBJ) }
                .sumOf { it.count }
    }
}

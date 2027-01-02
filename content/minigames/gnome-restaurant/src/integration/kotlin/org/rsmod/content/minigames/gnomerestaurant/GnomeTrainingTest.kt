package org.rsmod.content.minigames.gnomerestaurant

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.events.interact.NpcEvents
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class GnomeTrainingTest {
    @Test
    fun GameTestState.`Aluft trades four dishes for a recommendation and the dough`() =
        runTrainingTest {
            val aluft = npc("npc.aluft_gianne")
            train(aluft, COOK_BOOK, TrainingTask.entries.take(4)) { cookingTraining }

            assertTrue(player.isTrainedCook)
            assertEquals(100, carried("obj.cert_gianne_dough"))

            talk(aluft)
            assertEquals(100, carried("obj.cert_gianne_dough"))
        }

    @Test
    fun GameTestState.`Blurberry trades four cocktails for a recommendation`() =
        runTrainingTest {
            val blurberry = npc("npc.blurberry")
            train(blurberry, COCKTAIL_GUIDE, TrainingTask.entries.drop(4)) { cocktailTraining }

            assertTrue(player.isTrainedBartender)
            assertFalse(player.isTrainedCook)
            assertEquals(0, carried("obj.cert_gianne_dough"))
        }

    @Test
    fun GameTestState.`the first option turns the training down`() =
        runTrainingTest {
            talk(npc("npc.aluft_gianne"), 1)
            assertEquals(TrainingTask.NOT_STARTED, player.cookingTraining)
            assertEquals(0, carried(COOK_BOOK))
        }

    @Test
    fun GameTestState.`a premade dish does not count and a lost tray is replaced`() =
        runTrainingTest {
            val aluft = npc("npc.aluft_gianne")
            val task = TrainingTask.TOAD_CRUNCHIES
            player.cookingTraining = task.making
            player.inv.set(0, InvObj(task.premade))
            talk(aluft)
            assertEquals(task.making, player.cookingTraining)
            assertEquals(1, carried(task.premade))

            player.clearInv()
            talk(aluft, 1)
            assertEquals(1, carried(task.utensil))

            talk(aluft)
            assertEquals(1, carried(task.utensil))

            player.clearInv()
            talk(aluft, 2)
            assertEquals(0, carried(task.utensil))
            assertEquals(task.making, player.cookingTraining)
        }

    @Test
    fun GameTestState.`leaving after handing in a dish still brings the next supplies`() =
        runTrainingTest {
            val aluft = npc("npc.aluft_gianne")
            val task = TrainingTask.TOAD_CRUNCHIES
            player.cookingTraining = task.making
            player.inv.set(0, InvObj(task.dish))
            open(aluft)
            converseUntil { player.cookingTraining == task.done }
            assertEquals(0, carried(task.dish))
            player.ifClose()
            player.cancelActiveCoroutine()
            advance()

            talk(aluft)
            assertEquals(2, carried("obj.chocolate_bar"))
            assertEquals(TrainingTask.CHOCCHIP_CRUNCHIES.making, player.cookingTraining)
        }

    private fun GameTestScope.train(
        teacher: Npc,
        book: String,
        tasks: List<TrainingTask>,
        stage: Player.() -> Int,
    ) {
        talk(teacher, 2)
        assertEquals(1, carried(book))
        talk(teacher)
        for (task in tasks) {
            assertEquals(task.making, player.stage())
            for ((supply, count) in task.supplies.groupingBy { it }.eachCount()) {
                assertEquals(count, carried(supply))
            }
            player.clearInv()
            player.inv.set(0, InvObj(task.dish))
            talk(teacher)
            assertEquals(0, carried(task.dish))
        }
    }

    private fun GameTestScope.talk(npc: Npc, vararg choices: Int) {
        open(npc)
        converse(*choices)
    }

    private fun GameTestScope.open(npc: Npc) {
        player.withProtectedAccess { check(eventBus.publish(this, NpcEvents.Op1(npc))) }
    }

    private fun GameTestState.runTrainingTest(body: GameTestScope.() -> Unit) =
        runGameTest(CookingTrainingScript::class, CocktailTrainingScript::class) {
            allocZoneCollision(RESTAURANT)
            player.placeAt(RESTAURANT)
            player.clearAllInvs()
            body()
        }
}

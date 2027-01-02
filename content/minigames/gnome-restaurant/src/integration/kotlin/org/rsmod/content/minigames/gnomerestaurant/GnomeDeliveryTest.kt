package org.rsmod.content.minigames.gnomerestaurant

import com.google.inject.AbstractModule
import com.google.inject.multibindings.Multibinder
import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.death.NpcDeathDropHook
import org.rsmod.api.death.NpcDropReceiveHook
import org.rsmod.api.droptable.toml.DropTableTomlResolver
import org.rsmod.api.player.events.interact.HeldObjEvents
import org.rsmod.api.player.events.interact.NpcEvents
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.table.GnomeRestaurantCustomersRow
import org.rsmod.api.table.GnomeRestaurantOrdersRow
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.api.utils.time.epochMinute
import org.rsmod.content.drops.toml.ContentDropTableTomlResolver
import org.rsmod.game.entity.Npc
import org.rsmod.game.interact.InteractionOp
import org.rsmod.game.inv.InvObj
import org.rsmod.map.zone.ZoneKey
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class GnomeDeliveryTest {
    @Test
    fun GameTestState.`there is no work without both recommendations`() =
        runDeliveryTest {
            val gianne = gianne()
            player.cocktailTraining = TrainingTask.NOT_STARTED
            for (option in listOf(1, 3, 4)) {
                talk(gianne, option)
                assertFalse(player.isDelivering)
            }
            player.cocktailTraining = TrainingTask.ALL_DONE
            player.setBaseLevel(COOKING, 28)
            talk(gianne, 3)
            assertFalse(player.isDelivering)
        }

    @Test
    fun GameTestState.`the introduction leads to the first order`() =
        runDeliveryTest {
            player.knowsDeliveries = false
            open(gianne(), 1)
            converse(1, 1, 2, 3, 4, 1, 1)

            assertTrue(player.knowsDeliveries)
            assertTrue(player.isDelivering)
            assertEquals(1, carried(DELIVERY_BOX))
            assertFalse(customer().hard)
            assertTrue(order().easy)
            awaitMessage(
                "You have less than 6 minutes to deliver your current Aluft Aloft Delivery."
            )
        }

    @Test
    fun GameTestState.`leaving Gianne does not cancel the order`() =
        runDeliveryTest {
            open(gianne(), 4)
            converseUntil { player.isDelivering }
            leave()

            assertTrue(player.isDelivering)
            assertTrue(customer().hard)
            assertEquals(Deliveries.HARD_MINUTES, player.deliveryMinutes)
        }

    @Test
    fun GameTestState.`a refused order keeps its kind away for five minutes`() =
        runDeliveryTest {
            val gianne = gianne()
            talk(gianne, 3, 2, 2)
            assertFalse(player.isDelivering)
            assertTrue(player.refusedEasyOrder)
            assertEquals(0, carried(DELIVERY_BOX))

            talk(gianne, 3, 3)
            assertFalse(player.isDelivering)
            talk(gianne, 3, 1, 2, 2)
            assertTrue(player.refusedHardOrder)
            talk(gianne, 4)
            assertFalse(player.isDelivering)

            player.deliveryStart -= 5
            talk(gianne, 4)
            assertFalse(player.isDelivering)
            player.deliveryStart -= 1
            talk(gianne, 4, 1)
            assertTrue(player.isDelivering)
            assertFalse(player.refusedEasyOrder)
        }

    @Test
    fun GameTestState.`Froono pays for a fruit batta`() =
        runDeliveryTest { restaurant ->
            val froono = customer("npc.aluft_gnome_child", FRUIT_BATTA)
            player.inv.set(1, InvObj("obj.fruit_batta", 2))
            val xp = player.statMap.getFineXP(COOKING)

            assertTrue(give(restaurant, froono))
            converseUntil { !player.isDelivering }
            assertMessageSent("Froono gives you some coins as a tip.")
            converse()

            assertEquals(0, carried(DELIVERY_BOX))
            assertEquals(1, carried("obj.fruit_batta"))
            assertTrue(carried("obj.coins") in 2..500)
            assertEquals(800, player.statMap.getFineXP(COOKING) - xp)
            assertEquals(1, player.deliveryCredits)
            assertEquals(1, player.easyDeliveries)
        }

    @Test
    fun GameTestState.`customers want their own dish, made by hand, and the box with it`() =
        runDeliveryTest { restaurant ->
            val froono = customer("npc.aluft_gnome_child", FRUIT_BATTA)
            for (wrong in listOf("obj.toad_batta", "obj.premade_fruit_batta")) {
                player.inv.set(1, InvObj(wrong))
                assertTrue(give(restaurant, froono))
                converse()
                assertTrue(player.isDelivering)
                assertEquals(1, carried(wrong))
            }

            player.inv.set(0, null)
            player.inv.set(1, InvObj("obj.fruit_batta"))
            assertFalse(give(restaurant, froono))
        }

    @Test
    fun GameTestState.`a hard delivery pays its tip even if the player walks off`() =
        runDeliveryTest { restaurant ->
            val spanfipple = customer("npc.aluft_gnome_diplomat_falador", FRUIT_BATTA)
            player.inv.set(1, InvObj("obj.fruit_batta"))

            assertTrue(give(restaurant, spanfipple))
            converseUntil { !player.isDelivering }
            leave()

            assertEquals(3, player.deliveryCredits)
            assertEquals(1, player.hardDeliveries)
            assertEquals(0, carried(DELIVERY_BOX))
            assertEquals(0, carried("obj.fruit_batta"))
            assertTrue(player.inv.any { it != null })
        }

    @Test
    fun GameTestState.`pilots take orders on their talk option only`() =
        runDeliveryTest { restaurant ->
            val errdo = customer("npc.pilot_grand_tree", FRUIT_BATTA)
            player.inv.set(1, InvObj("obj.fruit_batta"))

            assertFalse(give(restaurant, errdo))
            assertTrue(give(restaurant, errdo, InteractionOp.Op3))
            converse()
            assertFalse(player.isDelivering)
        }

    @Test
    fun GameTestState.`time runs out on the minute after the last`() =
        runDeliveryTest {
            customer("npc.aluft_gnome_child", FRUIT_BATTA)
            player.refusedHardOrder = true
            player.deliveryStart -= Deliveries.EASY_MINUTES
            player.timer(DELIVERY_TIMER, 1)
            awaitMessage(
                "You have less than a minute to deliver your current Aluft Aloft Delivery."
            )
            assertTrue(player.isDelivering)

            player.deliveryStart -= 1
            advance(ticks = 100)
            converse()
            assertFalse(player.isDelivering)
            assertFalse(player.refusedHardOrder)
            assertEquals(0, carried(DELIVERY_BOX))
        }

    @Test
    fun GameTestState.`every customer thanks and every tip has a name`() =
        runDeliveryTest {
            for (customer in GnomeRestaurantCustomersRow.all()) {
                repeat(400) {
                    for (tip in DeliveryTips.roll(player, customer)) {
                        val text = DeliveryTips.describe(tip.obj, 2).text
                        assertTrue(text.matches(TIP_TEXT)) { text }
                    }
                }
            }
            assertEquals("some seed pods", DeliveryTips.describe("obj.aluft_seed_pod", 5).text)
            assertEquals("an uncut diamond", DeliveryTips.describe("obj.uncut_diamond", 1).text)
            assertEquals("some uncut ruby", DeliveryTips.describe("obj.cert_uncut_ruby", 3).text)
        }

    @Test
    fun GameTestState.`credits turn into food up to ten items`() =
        runDeliveryTest {
            player.addDeliveryCredits(11)
            assertEquals(0, player.earnedFood)
            player.addDeliveryCredits(3)
            assertEquals(1, player.earnedFood)
            assertEquals(2, player.deliveryCredits)
            assertTrue(player.isOwedToken)

            talk(gianne(), 2)
            assertEquals(1, carried(REWARD_TOKEN))
            assertFalse(player.isOwedToken)

            repeat(50) { player.addDeliveryCredits(3) }
            assertEquals(MAX_FOOD, player.earnedFood)
            assertEquals(0, player.deliveryCredits)
        }

    @Test
    fun GameTestState.`a full token lets the player change the order`() =
        runDeliveryTest {
            player.earnedFood = MAX_FOOD
            player.inv.set(0, InvObj(REWARD_TOKEN))
            val gianne = gianne()
            talk(gianne, 3, 1, 1, 1)
            assertFalse(customer().hard)
            talk(gianne, 4, 1, 2, 1)
            assertTrue(customer().hard)
            assertEquals(1, carried(DELIVERY_BOX))
        }

    @Test
    fun GameTestState.`the token calls a rider with all the food`() =
        runDeliveryTest { restaurant ->
            player.earnedFood = 3
            player.deliveryCredits = 5
            player.inv.set(0, InvObj(REWARD_TOKEN))
            activateToken()
            assertEquals(1, carried(REWARD_TOKEN))
            assertMessageSent(
                "You have made your order, please be patient while the gnome finds you."
            )

            advanceUntil({ player.earnedFood == 0 }, timeoutTicks = FoodOrderScript.PATIENCE_TICKS)
            assertEquals(0, carried(REWARD_TOKEN))
            assertEquals(5, player.deliveryCredits)
            val food = GnomeRestaurantOrdersRow.all().sumOf { carried(it.deliveredGameval) }
            assertEquals(3, food)
            assertTrue(restaurant.rider())

            advance(ticks = FoodOrderScript.LEAVE_TICKS + 1)
            assertFalse(restaurant.rider())
        }

    @Test
    fun GameTestState.`a rider who cannot hand over the food leaves it on the token`() =
        runDeliveryTest { restaurant ->
            player.earnedFood = 2
            player.inv.set(0, InvObj(REWARD_TOKEN))
            activateToken()
            player.inv.set(0, null)

            awaitMessage(
                "Your food order has timed out. Make sure you're somewhere it can be delivered!",
                ticks = FoodOrderScript.PATIENCE_TICKS + 2,
            )
            assertEquals(2, player.earnedFood)
            assertFalse(restaurant.rider())
        }

    private fun GameTestScope.gianne(): Npc = npc("npc.aluft_gnome_delivery_controller")

    private fun GameTestScope.talk(npc: Npc, vararg choices: Int) {
        // The first number is the option on Gianne jnr., the others are picked from his menus.
        open(npc, choices.first())
        converse(*choices.drop(1).toIntArray())
    }

    private fun GameTestScope.open(npc: Npc, option: Int) {
        val event =
            when (option) {
                1 -> NpcEvents.Op1(npc)
                3 -> NpcEvents.Op3(npc)
                else -> NpcEvents.Op4(npc)
            }
        player.withProtectedAccess { check(eventBus.publish(this, event)) }
    }

    /** Hands [npc] the order, or returns false if the hook leaves them to their own handlers. */
    private fun GameTestScope.give(
        restaurant: Restaurant,
        npc: Npc,
        op: InteractionOp = InteractionOp.Op1,
    ): Boolean {
        val hook = restaurant.customers
        if (!hook.claims(player, npc, op)) return false
        player.withProtectedAccess { with(hook) { op(npc, op) } }
        return true
    }

    private fun GameTestScope.activateToken() {
        val token = checkNotNull(player.inv[0])
        val type = checkNotNull(ServerCacheManager.getItem(token.id))
        player.withProtectedAccess {
            check(eventBus.publish(this, HeldObjEvents.Op3(0, token, type, player.inv)))
        }
    }

    /** Only the messages of the last tick are kept. */
    private fun GameTestScope.awaitMessage(text: String, ticks: Int = 5) {
        repeat(ticks) {
            if (runCatching { assertMessageSent(text) }.isSuccess) return
            advance()
        }
        error("Not sent: $text")
    }

    private fun GameTestScope.leave() {
        player.ifClose()
        player.cancelActiveCoroutine()
        advance()
    }

    private fun GameTestScope.customer(): GnomeRestaurantCustomersRow =
        GnomeRestaurantCustomersRow.all().first { it.id == player.deliveryCustomer }

    private fun GameTestScope.order(): GnomeRestaurantOrdersRow =
        GnomeRestaurantOrdersRow.all().first { it.id == player.deliveryOrder }

    /** Spawns [type] as the customer of an order for [order]. */
    private fun GameTestScope.customer(type: String, order: Int): Npc {
        val row = GnomeRestaurantCustomersRow.all().first { type in it.npcGamevals }
        player.isDelivering = true
        player.deliveryCustomer = row.id
        player.deliveryOrder = order
        player.deliveryMinutes =
            if (row.hard) Deliveries.HARD_MINUTES else Deliveries.EASY_MINUTES
        player.deliveryStart = epochMinute()
        player.inv.set(0, InvObj(DELIVERY_BOX))
        return npc(type)
    }

    private fun GameTestState.runDeliveryTest(body: GameTestScope.(Restaurant) -> Unit) =
        runInjectedGameTest(
            Restaurant::class,
            DeliveryTestModule,
            GianneJnrScript::class,
            DeliveryBoxScript::class,
            FoodOrderScript::class,
        ) { restaurant ->
            allocZoneCollision(RESTAURANT)
            player.placeAt(RESTAURANT)
            player.clearAllInvs()
            player.setBaseLevel(COOKING, 29)
            player.cookingTraining = TrainingTask.ALL_DONE
            player.cocktailTraining = TrainingTask.ALL_DONE
            player.knowsDeliveries = true
            body(restaurant)
        }

    class Restaurant
    @Inject
    constructor(val customers: CustomerHook, private val repo: NpcRepository) {
        fun rider(): Boolean =
            repo.findAll(ZoneKey.from(RESTAURANT), zoneRadius = 2).any {
                it.type.internalName == FoodOrderScript.RIDER
            }
    }

    private object DeliveryTestModule : AbstractModule() {
        override fun configure() {
            Multibinder.newSetBinder(binder(), NpcDeathDropHook::class.java)
            Multibinder.newSetBinder(binder(), NpcDropReceiveHook::class.java)
            bind(DropTableTomlResolver::class.java).to(ContentDropTableTomlResolver::class.java)
        }
    }

    private companion object {
        const val COOKING = "stat.cooking"
        const val FRUIT_BATTA = 9

        /** An item without a name is called null. */
        val TIP_TEXT = Regex("(a|an|some) (?!null)[a-z' ]+")
    }
}

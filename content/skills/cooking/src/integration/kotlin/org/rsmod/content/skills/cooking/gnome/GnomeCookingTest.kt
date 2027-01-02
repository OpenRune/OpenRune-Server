package org.rsmod.content.skills.cooking.gnome

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import net.rsprot.protocol.game.incoming.resumed.ResumePauseButton
import net.rsprot.protocol.util.CombinedId
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.net.rsprot.handlers.ResumePauseButtonHandler
import org.rsmod.api.player.events.interact.HeldUEvents
import org.rsmod.api.player.events.interact.LocUContentEvents
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.table.cooking.GnomeCookingCocktailsRow
import org.rsmod.api.table.cooking.GnomeCookingDishesRow
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class GnomeCookingTest {
    @Test
    fun GameTestState.`crunchies pay for every step and the spice stays`() =
        runKitchenTest(level = 99) {
            give("obj.gianne_dough", "obj.crunchy_tray", "obj.gnome_spice")
            give("obj.toads_legs", "obj.toads_legs", "obj.equa_leaves")

            use("obj.gianne_dough", "obj.crunchy_tray")
            assertEquals(slotOf("obj.raw_crunchies"), 0)
            assertEquals(0, count("obj.crunchy_tray"))

            bake("obj.raw_crunchies")
            assertEquals(30.0, xp())

            open("obj.half_baked_crunchy")
            create()
            assertEquals(60.0, xp())
            assertEquals(0, count("obj.toads_legs"))
            assertEquals(0, slotOf("obj.aluft_half_baked_toad_crunchy"))

            bake("obj.aluft_half_baked_toad_crunchy")
            assertEquals(60.0, xp())
            assertEquals(1, count("obj.crunchy_tray"))

            use("obj.equa_leaves", "obj.aluft_baked_toad_crunchy")
            assertEquals(100.0, xp())
            assertEquals(0, slotOf("obj.toad_crunchies"))
            assertEquals(0, count("obj.equa_leaves"))
            assertEquals(1, count("obj.gnome_spice"))
        }

    @Test
    fun GameTestState.`every dish and cocktail can be made from what the cache asks for`() =
        runKitchenTest(level = 99) {
            for (menu in 0..3) {
                GnomeCuisine.menu(menu).forEachIndexed { index, recipe ->
                    player.clearInv()
                    give(containers.getValue(menu))
                    recipe.ingredients.forEach { material ->
                        repeat(material.count) { give(material.internal) }
                    }
                    val before = xp()
                    open(containers.getValue(menu))
                    choose(index)
                    create()

                    val dish = GnomeCookingDishesRow.all().find { it.cuisine == recipe.cuisine }
                    val drink = GnomeCookingCocktailsRow.all().find { it.cuisine == recipe.cuisine }
                    val made = dish?.preparedGameval ?: checkNotNull(drink).mixedGameval
                    assertEquals(1, count(made))

                    if (dish != null) finish(dish) else finish(checkNotNull(drink))
                    assertEquals(1, count(recipe.finished.internalName))
                    val preparing = mapOf(0 to 30, 1 to 40, 2 to 30, 3 to 50).getValue(menu)
                    val finishing = dish?.finishXp ?: checkNotNull(drink).totalXp()
                    assertEquals((preparing + finishing).toDouble(), xp() - before)
                }
            }
        }

    @Test
    fun GameTestState.`nothing is made without the level or an ingredient`() =
        runKitchenTest(level = 9) {
            give("obj.half_baked_crunchy", "obj.gnome_spice", "obj.toads_legs", "obj.toads_legs")
            open("obj.half_baked_crunchy")
            create()
            assertEquals(0, count("obj.aluft_half_baked_toad_crunchy"))

            player.setCurrentLevel("stat.cooking", 10)
            player.inv.set(slotOf("obj.toads_legs"), null)
            open("obj.half_baked_crunchy")
            create()
            assertEquals(1, count("obj.half_baked_crunchy"))
            assertEquals(0.0, xp())
        }

    @Test
    fun GameTestState.`a cocktail stays in the shaker until its garnish and a glass are there`() =
        runKitchenTest(level = 99) {
            give("obj.aluft_shaker_fruit_blast", "obj.lemon_slices")
            op("obj.aluft_shaker_fruit_blast")
            assertEquals(1, count("obj.aluft_shaker_fruit_blast"))
            assertEquals(1, count("obj.lemon_slices"))

            give("obj.cocktail_glass_empty")
            op("obj.aluft_shaker_fruit_blast")
            assertEquals(1, count("obj.fruit_blast"))
            assertEquals(1, count("obj.cocktail_shaker"))
            assertEquals(0, count("obj.lemon_slices") + count("obj.cocktail_glass_empty"))
            assertEquals(20.0, xp())
        }

    @Test
    fun GameTestState.`burnt bases pay nothing and give the mould back`() =
        runKitchenTest(level = 1) {
            player.fillInv(InvObj("obj.raw_batta"))
            useOnRange("obj.raw_batta")
            select(28)
            advance(ticks = 120)

            val burnt = count("obj.burnt_batta")
            val good = count("obj.half_baked_batta")
            assertEquals(28, burnt + good)
            assertTrue(burnt in 5..25)
            assertEquals(good * 30.0, xp())

            op("obj.burnt_batta")
            assertEquals(1, count("obj.batta_tin"))
            assertEquals(burnt - 1, count("obj.burnt_batta"))
        }

    @Test
    fun GameTestState.`a drunk dragon is never spoiled, only its xp`() =
        runKitchenTest(level = 32) {
            player.fillInv(InvObj("obj.aluft_shaker_drunk_dragon_preheat"))
            useOnRange("obj.aluft_shaker_drunk_dragon_preheat")
            select(28)
            advance(ticks = 120)
            assertEquals(28, count("obj.drunk_dragon"))
            assertEquals(0.0, xp() % 130)
        }

    private fun GameTestScope.finish(dish: GnomeCookingDishesRow) {
        bake(dish.preparedGameval)
        assertEquals(1, count(dish.mouldGameval))
        if (dish.garnish.isEmpty()) return
        dish.garnishGamevals.zip(dish.garnishCount).forEach { (garnish, count) ->
            repeat(count) { give(garnish) }
        }
        use(dish.garnishGamevals.last(), dish.bakedGameval)
        dish.garnishGamevals.filter { it != GNOME_SPICE }.forEach { assertEquals(0, count(it)) }
    }

    private fun GameTestScope.finish(drink: GnomeCookingCocktailsRow) {
        give("obj.cocktail_glass_empty", *drink.garnishGamevals.toTypedArray())
        op(drink.mixedGameval)
        assertEquals(1, count("obj.cocktail_shaker"))
        val topping = drink.toppingGamevals.toTypedArray()
        val steps =
            listOf(
                drink.unheatedGameval to { bake(checkNotNull(drink.unheatedGameval)) },
                drink.plainGameval to
                    {
                        give(*topping)
                        op(checkNotNull(drink.plainGameval))
                    },
            )
        repeat(steps.size) {
            steps.firstOrNull { (from) -> from != null && count(from) == 1 }?.second?.invoke()
        }
    }

    private fun GnomeCookingCocktailsRow.totalXp() = pourXp + (heatXp ?: 0) + (topXp ?: 0)

    private fun GameTestScope.give(vararg objs: String) {
        for (obj in objs) player.inv.set(player.inv.objs.indexOfFirst { it == null }, InvObj(obj))
    }

    private fun GameTestScope.count(obj: String) = player.inv.count(obj)

    private fun GameTestScope.slotOf(obj: String) =
        player.inv.objs.indexOfFirst { it?.id == type(obj).id }

    private fun type(obj: String): ItemServerType =
        checkNotNull(ServerCacheManager.getItem(obj.asRSCM(RSCMType.OBJ)))

    private fun GameTestScope.xp() = player.statMap.getFineXP("stat.cooking") / 10.0

    private fun GameTestScope.act(action: suspend ProtectedAccess.() -> Unit) {
        player.clearPendingAction()
        player.withProtectedAccess(action)
    }

    private fun GameTestScope.op(obj: String) = act { opHeld1(slotOf(obj)) }

    private fun GameTestScope.open(obj: String) {
        op(obj)
        assertModalOpen("interface.aluft_cooking")
    }

    private fun GameTestScope.choose(index: Int) {
        val button = ServerCacheManager.fromComponent("component.aluft_cooking:cuisine_clickzone")
        player.ifButton(button, comsub = index)
        advance()
    }

    private fun GameTestScope.create() {
        player.ifButton(ServerCacheManager.fromComponent("component.aluft_cooking:confirmation"))
        advance()
    }

    /** Uses [first] on [second], whichever of the two the script names first. */
    private fun GameTestScope.use(first: String, second: String) = act {
        val forward = HeldUEvents.Type(type(first), slotOf(first), type(second), slotOf(second))
        val back = HeldUEvents.Type(type(second), slotOf(second), type(first), slotOf(first))
        check(eventBus.publish(this, forward) || eventBus.publish(this, back))
    }

    private fun GameTestScope.bake(obj: String) {
        useOnRange(obj)
        assertEquals(0, count(obj))
    }

    private fun GameTestScope.useOnRange(obj: String) {
        val range = placeMapLoc(CoordGrid(0, 50, 50, 34, 31), "loc.aluft_gnome_cooker")
        val loc = checkNotNull(ServerCacheManager.getObject(range.id))
        act {
            val slot = slotOf(obj)
            check(eventBus.publish(this, LocUContentEvents.OpType(range, range, loc, type(obj), slot)))
        }
    }

    private fun GameTestScope.select(amount: Int) {
        val packed = "component.skillmulti:a".asRSCM(RSCMType.COMPONENT)
        val button = ResumePauseButton(CombinedId(packed ushr 16, packed and 0xffff), amount)
        ResumePauseButtonHandler().handle(player, button)
    }

    private fun GameTestState.runKitchenTest(level: Int, body: GameTestScope.() -> Unit) =
        runGameTest(
            GnomeMenuEvents::class,
            GnomeOvenEvents::class,
            GnomeFinishingEvents::class,
        ) {
            allocZoneCollision(CoordGrid(0, 50, 50, 34, 31))
            player.clearAllInvs()
            player.setBaseLevel("stat.cooking", 99)
            player.setCurrentLevel("stat.cooking", level)
            body()
        }

    private val containers =
        mapOf(
            0 to "obj.cocktail_shaker",
            1 to "obj.half_baked_batta",
            2 to "obj.half_baked_crunchy",
            3 to "obj.half_baked_bowl",
        )
}

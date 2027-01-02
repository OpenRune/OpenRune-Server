package org.rsmod.api.shops.operation

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.interf.IfButtonOp
import org.junit.jupiter.api.Test
import org.rsmod.api.shops.ShopScript
import org.rsmod.api.shops.Shops
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.Inventory
import org.rsmod.game.shop.Shop
import org.rsmod.api.invtx.set

class StandardGpShopOperationsBuyTest {
    @Test
    fun GameTestState.`buy single obj successfully`() =
        runGameTest(ShopScript::class) {
            val shop = openGeneralShop()

            player.inv.set(0, InvObj("obj.coins", 5))
            shop.inv.set(0, InvObj("obj.newcomer_map", 5))

            buyStock(shop, "obj.newcomer_map", OP_BUY1)

            assertEquals(4, shop.inv.count("obj.newcomer_map"))
            assertEquals(1, player.inv.count("obj.newcomer_map"))
            assertEquals(4, player.inv.count("obj.coins"))
            assertNoMessageSent()
        }

    @Test
    fun GameTestState.`buy obj fails with no currency`() =
        runGameTest(ShopScript::class) {
            val shop = openGeneralShop()
            shop.inv.set(0, InvObj("obj.newcomer_map", 5))
            buyStock(shop, "obj.newcomer_map", OP_BUY1)
            assertMessageSent("You don't have enough coins.")
        }

    @Test
    fun GameTestState.`buy obj fails with no currency or stock available`() =
        runGameTest(ShopScript::class) {
            val shop = openGeneralShop()
            shop.inv.set(0, InvObj("obj.newcomer_map", 0))
            buyStock(shop, "obj.newcomer_map", OP_BUY1)
            assertMessageSent("That item is currently out of stock.")
        }

    @Test
    fun GameTestState.`buy 5 objs with limited inventory space`() =
        runGameTest(ShopScript::class) {
            val shop = openGeneralShop()

            player.fillInv()
            player.inv.set(0, null)
            player.inv.set(1, InvObj("obj.coins", 2))
            shop.inv.set(0, InvObj("obj.newcomer_map", 5))

            buyStock(shop, "obj.newcomer_map", OP_BUY5)

            assertEquals(1, player.inv.count("obj.newcomer_map"))
            assertEquals(4, shop.inv.count("obj.newcomer_map"))
            assertMessageSent("You don't have enough inventory space.")
        }

    @Test
    fun GameTestState.`buy 50 objs with sufficient space and currency`() =
        runGameTest(ShopScript::class) {
            val shop = openGeneralShop()

            player.fillInv()
            player.inv.set(0, null)
            player.inv.set(1, null)
            player.inv.set(2, null)
            player.inv.set(3, null)
            player.inv.set(4, null)
            player.inv.set(5, InvObj("obj.coins", 5))
            shop.inv.set(0, InvObj("obj.newcomer_map", 5))

            buyStock(shop, "obj.newcomer_map", OP_BUY50)

            assertEquals(0, shop.inv.count("obj.newcomer_map"))
            assertEquals(5, player.inv.count("obj.newcomer_map"))
            assertNoMessageSent()
        }

    @Test
    fun GameTestState.`buy 50 objs with spare slots and too few coins for the next item`() =
        runGameTest(ShopScript::class) {
            val shop = openGeneralShop(sellPercentage = 100.0)

            player.fillInv()
            for (slot in 0 until 5) {
                player.inv.set(slot, null)
            }
            player.inv.set(5, InvObj("obj.coins", 25))
            shop.inv.set(0, InvObj("obj.bronze_dagger", 10))

            buyStock(shop, "obj.bronze_dagger", OP_BUY50)

            assertEquals(2, player.inv.count("obj.bronze_dagger"))
            assertEquals(5, player.inv.count("obj.coins"))
            assertEquals(8, shop.inv.count("obj.bronze_dagger"))
            assertMessageSent("You don't have enough coins.")
            assertMessageNotSent("You don't have enough inventory space.")
        }

    @Test
    fun GameTestState.`buy 50 objs with no space and insufficient currency`() =
        runGameTest(ShopScript::class) {
            val shop = openGeneralShop()

            player.fillInv()
            player.inv.set(5, InvObj("obj.coins", 2))
            shop.inv.set(0, InvObj("obj.sos_security_book", 5))

            buyStock(shop, "obj.sos_security_book", OP_BUY50)

            assertEquals(4, shop.inv.count("obj.sos_security_book"))
            assertEquals(1, player.inv.count("obj.sos_security_book"))
            assertMessageSent("You don't have enough coins.")
        }

    @Test
    fun GameTestState.`buy all available stock successfully`() =
        runGameTest(ShopScript::class) {
            val shop = openGeneralShop()

            player.inv.set(0, InvObj("obj.coins", Int.MAX_VALUE))
            shop.inv.set(0, InvObj("obj.newcomer_map", 5))

            buyStock(shop, "obj.newcomer_map", OP_BUY50)

            assertEquals(0, shop.inv.count("obj.newcomer_map"))
            assertEquals(5, player.inv.count("obj.newcomer_map"))
            assertNoMessageSent()
        }

    private fun GameTestScope.buyStock(shop: Shop, obj: String, op: IfButtonOp) {
        val id = obj.asRSCM(RSCMType.OBJ)
        val slot = shop.inv.indexOfFirst { it?.id == id }
        check(slot != -1) { "Obj not found in stock: obj=$obj, stock=${shop.inv}" }

        val component = ServerCacheManager.fromComponent("component.shopmain:items")
        player.ifButton(component, comsub = slot + 1, obj = id, op = op)
        advance(ticks = 1)
    }

    private fun GameTestScope.openGeneralShop(sellPercentage: Double = 130.0): Shop {
        val inventory = Inventory.create("inv.swordshop").apply { fillNulls() }
        val shops = Shops(eventBus)

        shops.open(
            player = player,
            title = "",
            shopInv = inventory,
            sideInv = player.inv,
            buyPercentage = 40.0,
            sellPercentage = sellPercentage,
            changePercentage = 3.0,
        )

        client.clearOutgoing()

        check(player.ui.containsModal("interface.shopmain"))
        check(player.ui.containsModal("interface.shopside"))
        return checkNotNull(player.openedShop)
    }

    private companion object {
        private val OP_BUY1 = IfButtonOp.Op2
        private val OP_BUY5 = IfButtonOp.Op3
        private val OP_BUY50 = IfButtonOp.Op5
    }
}

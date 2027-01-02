package org.rsmod.content.skills.shootingstars.scripts

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.interf.IfButtonOp
import org.junit.jupiter.api.Test
import org.rsmod.api.shops.ShopScript
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

class DusuriShopTest {
    @Test
    fun GameTestState.`Dusuri refunds his ring once and refuses another shop's clay pack`() =
        runGameTest(ShopScript::class, DusuriScript::class) {
            val type = checkNotNull(ServerCacheManager.getNpc("npc.star_trader_2op".asRSCM(RSCMType.NPC)))
            val dusuri = spawnNpc(CoordGrid(3022, 3342, 0), type)
            player.teleport(dusuri.coords.translateZ(-1))
            player.fillInv()
            player.inv.set(0, InvObj(RING))
            player.inv.set(1, InvObj(FOREIGN_PACK))
            player.opNpc3(dusuri)
            advanceUntil({ player.ui.containsModal("interface.shopmain") }, timeoutTicks = 5)
            val stock = checkNotNull(player.openedShop).inv
            val rings = stock.count(RING)

            shopItemAction(0, RING, IfButtonOp.Op1)
            assertMessageSent("Celestial ring (uncharged): shop will buy for 1,600 stardust.")

            shopItemAction(0, RING, IfButtonOp.Op2)
            assertEquals(0, player.inv.count(RING))
            assertEquals(1600, player.inv.count(STARDUST))
            assertEquals(rings + 1, stock.count(RING))

            shopItemAction(0, RING, IfButtonOp.Op2)
            shopItemAction(1, FOREIGN_PACK, IfButtonOp.Op2)
            assertEquals(1, player.inv.count(FOREIGN_PACK))
            assertEquals(1600, player.inv.count(STARDUST))
            assertEquals(rings + 1, stock.count(RING))
            assertMessageSent("You can't sell this item.")
        }

    private fun GameTestScope.shopItemAction(slot: Int, obj: String, op: IfButtonOp) {
        player.ifButton(
            ServerCacheManager.fromComponent("component.shopside:items"),
            comsub = slot,
            op = op,
            obj = obj.asRSCM(RSCMType.OBJ),
        )
        advance()
    }

    private companion object {
        const val RING = "obj.celestial_ring"
        const val FOREIGN_PACK = "obj.pack_softclay"
        const val STARDUST = "obj.star_dust"
    }
}

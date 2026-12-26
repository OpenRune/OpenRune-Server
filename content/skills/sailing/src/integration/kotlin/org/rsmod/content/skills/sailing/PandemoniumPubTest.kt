@file:OptIn(UncheckedType::class)

package org.rsmod.content.skills.sailing

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.interf.IfButtonOp
import dev.openrune.types.util.UncheckedType
import org.junit.jupiter.api.Test
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.shops.ShopScript
import org.rsmod.api.table.QuestRow
import org.rsmod.api.testing.GameTestState
import org.rsmod.content.areas.city.karamja.npcs.PandemoniumShopkeepersScript
import org.rsmod.content.skills.sailing.scripts.PandemoniumNpcsScript
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid

class PandemoniumPubTest {
    @Test
    fun GameTestState.`Steve's Trade opens the pub, where a beer costs 2 coins and the stock never runs down`() =
        runGameTest(PandemoniumNpcsScript::class, PandemoniumShopkeepersScript::class, ShopScript::class) {
            allocZoneCollision(STEVE_TILE)
            player.placeAt(STEVE_TILE.translate(0, -1))
            val steve = spawnNpc(STEVE_TILE, checkNotNull(ServerCacheManager.getNpc("npc.steve_beanie".asRSCM(RSCMType.NPC))))
            player.clearInv()
            player.inv[0] = InvObj("obj.coins", 10)

            // Trade is only on Steve once Pandemonium is done.
            val done = QuestRow.getRow("dbrow.quest_pandemonium").endstate
            VarPlayerIntMapSetter.set(player, "varbit.sailing_intro", done)

            player.opNpc3(steve)
            advanceUntil({ player.ui.containsModal("interface.shopmain") }, timeoutTicks = 5)
            val shop = checkNotNull(player.openedShop)
            val beer = "obj.beer".asRSCM(RSCMType.OBJ)
            val slot = shop.inv.indexOfFirst { it?.id == beer }
            assertTrue(slot != -1) { "No beer in the pub's stock: ${shop.inv}" }
            val stock = checkNotNull(shop.inv[slot]).count
            assertTrue(stock > 0)

            player.ifButton(ServerCacheManager.fromComponent("component.shopmain:items"), comsub = slot + 1, obj = beer, op = IfButtonOp.Op2)
            advance(1)
            assertEquals(8, player.inv.count("obj.coins"))
            assertEquals(1, player.inv.count("obj.beer"))
            assertEquals(stock, shop.inv[slot]?.count ?: 0)
        }

    private companion object {
        val STEVE_TILE = CoordGrid(3050, 2966, 0)
    }
}

@file:OptIn(UncheckedType::class)

package org.rsmod.content.skills.sailing

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.interf.IfButtonOp
import dev.openrune.types.util.UncheckedType
import net.rsprot.protocol.common.game.outgoing.inv.InventoryObject
import net.rsprot.protocol.game.outgoing.inv.UpdateInvPartial
import org.junit.jupiter.api.Test
import org.rsmod.api.player.input.ResumePauseButtonInput
import org.rsmod.api.player.ui.ifCloseModals
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.shops.ShopScript
import org.rsmod.api.table.QuestRow
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.areas.city.karamja.npcs.PandemoniumShopkeepersScript
import org.rsmod.content.skills.sailing.scripts.PandemoniumNpcsScript
import org.rsmod.game.entity.Npc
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

    @Test
    fun GameTestState.`after the claim, talking to Steve and Trade both sell whirlpool surprise without running out`() =
        runGameTest(PandemoniumNpcsScript::class, PandemoniumShopkeepersScript::class, ShopScript::class) {
            allocZoneCollision(STEVE_TILE)
            player.placeAt(STEVE_TILE.translate(0, -1))
            val steve = spawnNpc(STEVE_TILE, checkNotNull(ServerCacheManager.getNpc("npc.steve_beanie".asRSCM(RSCMType.NPC))))
            val done = QuestRow.getRow("dbrow.quest_pandemonium").endstate
            VarPlayerIntMapSetter.set(player, "varbit.sailing_intro", done)
            VarPlayerIntMapSetter.set(player, WHIRLPOOL_UNLOCK, 1)

            for (open in listOf<GameTestScope.(Npc) -> Unit>({ openThroughTalk(it) }, { player.opNpc3(it) })) {
                player.clearInv()
                player.inv[0] = InvObj("obj.coins", 1_000)
                open(steve)
                advanceUntil({ player.ui.containsModal("interface.shopmain") }, timeoutTicks = 10)
                val shop = checkNotNull(player.openedShop)
                assertEquals("inv.pub_pandemonium_2".asRSCM(RSCMType.INV), shop.inv.type.id)
                val drink = "obj.whirlpool_surprise".asRSCM(RSCMType.OBJ)
                val slot = shop.inv.indexOfFirst { it?.id == drink }
                assertTrue(slot != -1) { "No whirlpool surprise in the pub's stock: ${shop.inv}" }
                val stock = checkNotNull(shop.inv[slot]).count

                player.ifButton(ServerCacheManager.fromComponent("component.shopmain:items"), comsub = slot + 1, obj = drink, op = IfButtonOp.Op2)
                advance(1)
                assertEquals(1, player.inv.count("obj.whirlpool_surprise"))
                assertEquals(700, player.inv.count("obj.coins"))
                assertEquals(stock, shop.inv[slot]?.count ?: 0)
                assertTrue(slot in sentSlots(shop.inv.type.id)) { "The purchased slot wasn't sent again" }
                player.ifCloseModals(eventBus)
                advance(1)
            }
        }

    /** The slots of inventory [inv] sent to the client in the last tick. */
    private fun GameTestScope.sentSlots(inv: Int): List<Int> =
        client
            .filterIsInstance<UpdateInvPartial>()
            .filter { it.inventoryId == inv }
            .flatMap { sent -> (0 until sent.count).map { InventoryObject.getSlot(sent.getObject(it)) } }

    /** Talk-to, then "Let's see what you have." through to the shop. */
    private fun GameTestScope.openThroughTalk(steve: Npc) {
        player.opNpc1(steve)
        repeat(20) {
            val input =
                when {
                    player.ui.containsModal("interface.shopmain") -> return
                    player.ui.containsModal("interface.chatmenu") -> ResumePauseButtonInput("component.chatmenu:options", 1)
                    player.ui.containsModal("interface.chat_left") -> ResumePauseButtonInput("component.chat_left:continue", -1)
                    player.ui.containsModal("interface.chat_right") -> ResumePauseButtonInput("component.chat_right:continue", -1)
                    else -> null
                }
            input?.let { player.activeCoroutine?.resumeWith(it) }
            advance(1)
        }
    }

    private companion object {
        val STEVE_TILE = CoordGrid(3050, 2966, 0)
        const val WHIRLPOOL_UNLOCK = "varbit.sailing_bt_tempor_tantrum_collected_whirlpool_surprise"
    }
}

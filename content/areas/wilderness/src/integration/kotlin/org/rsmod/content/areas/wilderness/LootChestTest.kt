package org.rsmod.content.areas.wilderness

import dev.openrune.ServerCacheManager
import dev.openrune.types.aconverted.interf.IfButtonOp
import net.rsprot.protocol.game.outgoing.inv.UpdateInvFull
import net.rsprot.protocol.game.outgoing.inv.UpdateInvStopTransmit
import org.junit.jupiter.api.Test
import org.rsmod.api.testing.GameTestState
import org.rsmod.game.inv.InvObj
import org.rsmod.game.type.cert
import org.rsmod.map.CoordGrid

class LootChestTest {
    @Test
    fun GameTestState.`the key remains until the last item is taken and stale clicks do nothing`() =
        runGameTest(LootChestScript::class) {
            val chest = placeMapLoc(CoordGrid(0, 50, 50, 34, 31), "loc.wildy_hub_loot_chest_multi")
            player.placeAt(chest.coords.translateZ(-1))
            player.clearAllInvs()
            val loot = InvObj("obj.rune_platebody", 2)
            player.inv[0] = InvObj("obj.wildy_loot_key1")
            player.invMap.getOrPut("inv.deadman_loot_inv1")[0] = loot
            player.opLoc1(chest)
            advance(2)

            val contents = player.invMap.getValue("inv.deadman_loot_inv1")
            assertEquals(InvObj("obj.wildy_loot_key1"), player.inv[0])
            assertEquals(loot, contents[0])
            val items = ServerCacheManager.fromComponent("component.wildy_loot_chest:items")
            player.ifButton(items, 0, IfButtonOp.Op1, loot.id)
            player.ifButton(items, 28, IfButtonOp.Op1, InvObj("obj.coins").id)
            advance()
            assertEquals(loot, contents[0])

            player.ifButton(ServerCacheManager.fromComponent("component.wildy_loot_chest:withdrawnote"))
            advance()
            player.ifButton(items, 28, IfButtonOp.Op5, loot.id)
            player.ifButton(items, 28, IfButtonOp.Op5, loot.id)
            advance()
            assertTrue(contents.isEmpty())
            assertEquals(InvObj(cert("obj.rune_platebody"), 2), player.inv[0])
            assertEquals(1, player.inv.occupiedSpace())
        }

    @Test
    fun GameTestState.`nonadjacent key tabs keep separate loot through switching and reopening`() =
        runGameTest(LootChestScript::class) {
            val chest = placeMapLoc(CoordGrid(0, 50, 50, 34, 31), "loc.wildy_hub_loot_chest_multi")
            player.placeAt(chest.coords.translateZ(-1))
            player.clearAllInvs()
            val first = player.invMap.getOrPut("inv.deadman_loot_inv0")
            val third = player.invMap.getOrPut("inv.deadman_loot_inv2")
            player.inv[4] = InvObj("obj.wildy_loot_key0")
            player.inv[8] = InvObj("obj.wildy_loot_key2")
            first[0] = InvObj("obj.coins", 100)
            third[0] = InvObj("obj.coins", 30)
            val coins = InvObj("obj.coins").id
            val tabs = ServerCacheManager.fromComponent("component.wildy_loot_chest:tabs")
            val items = ServerCacheManager.fromComponent("component.wildy_loot_chest:items")
            player.opLoc1(chest)
            advanceUntil({ client.anyOf<UpdateInvFull> { it.inventoryId == first.type.id } }, timeoutTicks = 3)
            assertTrue(client.anyOf<UpdateInvFull> { it.inventoryId == third.type.id })
            assertModalOpen("interface.wildy_loot_chest")
            player.ifButton(items, 0, IfButtonOp.Op2, coins)
            advance()
            player.ifButton(tabs, 2)
            advance()
            player.ifButton(items, 0, IfButtonOp.Op5, coins)
            player.ifButton(items, 56, IfButtonOp.Op3, coins)
            advance()
            assertEquals(95, first[0]?.count)
            assertEquals(20, third[0]?.count)
            assertEquals(15, player.inv.physicalCount("obj.coins"))
            player.ifClose()
            assertTrue(client.anyOf<UpdateInvStopTransmit> { it.inventoryId == first.type.id })
            assertTrue(client.anyOf<UpdateInvStopTransmit> { it.inventoryId == third.type.id })
            advance()
            assertEquals(InvObj("obj.wildy_loot_key0"), player.inv[4])
            assertEquals(InvObj("obj.wildy_loot_key2"), player.inv[8])

            player.opLoc1(chest)
            advance(2)
            player.ifButton(tabs, 0)
            advance()
            val takeAll = ServerCacheManager.fromComponent("component.wildy_loot_chest:withdrawinv")
            player.ifButton(takeAll)
            player.ifButton(takeAll)
            advance()
            assertTrue(first.isEmpty())
            assertModalOpen("interface.wildy_loot_chest")
            assertNull(player.inv[4])
            assertEquals(InvObj("obj.wildy_loot_key2"), player.inv[8])
            assertEquals(20, third[0]?.count)
            assertEquals(110, player.inv.physicalCount("obj.coins"))
            player.ifButton(tabs, 2)
            advance()
            player.ifButton(ServerCacheManager.fromComponent("component.wildy_loot_chest:destroy_confirm"))
            advance()
            assertNull(player.inv[8])
            assertTrue(third.isEmpty())
            assertModalNotOpen("interface.wildy_loot_chest")
            assertEquals(110, player.inv.physicalCount("obj.coins"))
        }
}

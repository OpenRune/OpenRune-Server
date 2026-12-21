package org.rsmod.content.areas.wilderness

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.interf.IfButtonOp
import net.rsprot.protocol.game.incoming.resumed.ResumePauseButton
import net.rsprot.protocol.game.outgoing.inv.UpdateInvFull
import net.rsprot.protocol.game.outgoing.inv.UpdateInvStopTransmit
import net.rsprot.protocol.game.outgoing.misc.player.MessageGame
import net.rsprot.protocol.game.outgoing.misc.player.RunClientScript
import net.rsprot.protocol.util.CombinedId
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.net.rsprot.handlers.ResumePauseButtonHandler
import org.rsmod.api.player.events.interact.HeldObjEvents
import org.rsmod.api.player.interact.LocUInteractions
import org.rsmod.api.player.ironman.PlayerGamemode
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.area.AreaIndex
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.type.cert
import org.rsmod.game.type.getInvObj
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class LootChestTest {
    @Test
    fun GameTestState.`Ferox directs new players to Skully but other empty chests only send chat`() =
        runInjectedGameTest(AreaIndex::class, null, LootChestScript::class) { areas ->
            val chest = "loc.wildy_hub_loot_chest_multi"
            val ferox = placeMapLoc(CoordGrid(3138, 3626), chest, angle = LocAngle.East)
            val edgeville = placeMapLoc(CoordGrid(3094, 3488), chest, angle = LocAngle.East)
            areas.registerAll(ferox.coords, listOf("area.ferox_enclave".asRSCM().toShort()).iterator())
            player.clearAllInvs()
            player.placeAt(ferox.coords.translateZ(1))
            player.opLoc1(ferox)
            advanceUntil({ player.ui.containsModal("interface.chat_left") }, timeoutTicks = 4)
            assertTrue(client.anyOf<MessageGame> { it.message.startsWith("Skully|") && "unlock" in it.message })
            player.clearPendingAction()
            player.setVarBit("varbit.wildy_keys_unlocked", 1)
            client.clearOutgoing()
            player.opLoc1(ferox)
            advanceUntil({ player.ui.containsModal("interface.chat_left") }, timeoutTicks = 4)
            assertTrue(client.anyOf<MessageGame> { it.message.startsWith("Skully|") && "unlock" !in it.message })
            player.clearPendingAction()
            player.placeAt(edgeville.coords.translateZ(1))
            val expected = "You do not currently have any Wilderness Loot Keys. " +
                "For more information, speak to Skully in the Ferox Enclave."
            client.clearOutgoing()
            player.opLoc1(edgeville)
            advanceUntil({ client.anyOf<MessageGame> { it.message == expected } }, timeoutTicks = 4)
            assertModalNotOpen("interface.chat_left")
            assertModalNotOpen("interface.wildy_loot_chest")
        }

    @Test
    fun GameTestState.`a Wilderness destroy waits and cannot consume a replacement key`() =
        runInjectedGameTest(AreaIndex::class, null, LootChestScript::class) { areas ->
            val tile = CoordGrid(3100, 3600)
            areas.registerAll(tile, listOf("area.wilderness".asRSCM().toShort()).iterator())
            player.placeAt(tile)
            player.clearAllInvs()
            val key = InvObj("obj.wildy_loot_key0")
            val contents = player.invMap.getOrPut("inv.deadman_loot_inv0")
            player.inv[0] = key
            contents[0] = InvObj("obj.coins", 1_000_001)
            client.clearOutgoing()
            clickDestroy(key)
            assertMessageSent(
                "The loot is worth too much for you to destroy it here. Go somewhere safe first."
            )
            assertModalNotOpen("interface.confirmdestroy")
            assertEquals(key, player.inv[0])
            assertEquals(1_000_001, contents[0]?.count)

            player.clearPendingAction()
            contents[0] = InvObj("obj.coins", 999_999)
            clickDestroy(key)
            confirmDestroy()
            assertEquals(key, player.inv[0])
            player.inv[0] = key.copy()
            contents[0] = InvObj("obj.coins", 50)
            advance(3)
            assertEquals(key, player.inv[0])
            assertEquals(50, contents[0]?.count)
            assertEquals(0, player.vars["varp.wildy_keys_claimed"])

            player.clearPendingAction()
            clickDestroy(player.inv.getValue(0))
            confirmDestroy()
            assertEquals(key, player.inv[0])
            advanceUntil({ player.inv[0] == null }, timeoutTicks = 3)
            assertTrue(contents.isEmpty())
            assertEquals(50, player.vars["varp.wildy_loot_destroyed_low"])
        }

    private fun GameTestScope.clickDestroy(key: InvObj) {
        player.withProtectedAccess {
            check(eventBus.publish(this, HeldObjEvents.Op5(0, key, getInvObj(key), inv)))
        }
    }

    private fun GameTestScope.confirmDestroy() {
        assertModalOpen("interface.confirmdestroy")
        resume("component.confirmdestroy:universe", 1)
    }

    private fun GameTestScope.resume(component: String, option: Int) {
        val packed = component.asRSCM(RSCMType.COMPONENT)
        ResumePauseButtonHandler().handle(
            player,
            ResumePauseButton(CombinedId(packed ushr 16, packed and 0xffff), option),
        )
    }

    @Test
    fun GameTestState.`take bank and destroy quantities account for the same key until it is empty`() =
        runGameTest(LootChestScript::class) {
            val chest = placeMapLoc(CoordGrid(0, 50, 50, 34, 31), "loc.wildy_hub_loot_chest_multi")
            player.placeAt(chest.coords.translateZ(-1))
            player.clearAllInvs()
            player.setVarBit("varbit.bank_capacity", 800)
            val key = InvObj("obj.wildy_loot_key0")
            val loot = InvObj("obj.coins", 100)
            val contents = player.invMap.getOrPut("inv.deadman_loot_inv0")
            player.inv[0] = key
            contents[0] = loot
            player.opLoc1(chest)
            advance(2)
            val items = ServerCacheManager.fromComponent("component.wildy_loot_chest:items")
            fun quantity(op: IfButtonOp, count: Int) {
                player.ifButton(items, 0, op, loot.id)
                advance()
                player.resumeCountDialog(count)
                advance()
            }

            quantity(IfButtonOp.Op4, 20)
            quantity(IfButtonOp.Op6, 30)
            quantity(IfButtonOp.Op8, 15)
            assertModalOpen("interface.chatmenu")
            resume("component.chatmenu:options", 2)
            advance()
            assertEquals(50, contents[0]?.count)
            assertEquals(0, player.vars["varp.wildy_loot_destroyed_low"])
            quantity(IfButtonOp.Op8, 15)
            resume("component.chatmenu:options", 1)
            advance()
            assertEquals(35, contents[0]?.count)
            assertEquals(key, player.inv[0])
            player.ifButton(items, 0, IfButtonOp.Op7, loot.id)
            advance()
            assertTrue(contents.isEmpty())
            assertNull(player.inv[0])
            assertEquals(20, player.inv.physicalCount("obj.coins"))
            assertEquals(65, player.invMap.getValue("inv.bank").physicalCount("obj.coins"))
            assertEquals(15, player.vars["varp.wildy_loot_destroyed_low"])
            assertEquals(100, player.vars["varp.wildy_loot_claimed_low"])
            assertEquals(1, player.vars["varp.wildy_keys_claimed"])
        }

    @Test
    fun GameTestState.`an Iron player can preview a specific key but only confirm destruction for that tab`() =
        runInjectedGameTest(LocUInteractions::class, null, LootChestScript::class) { interactions ->
            val chest = placeMapLoc(CoordGrid(0, 50, 50, 34, 31), "loc.wildy_hub_loot_chest_multi")
            player.placeAt(chest.coords.translateZ(-1))
            player.clearAllInvs()
            player.gamemode = PlayerGamemode.IRONMAN
            val first = player.invMap.getOrPut("inv.deadman_loot_inv0")
            val last = player.invMap.getOrPut("inv.deadman_loot_inv4")
            first[0] = InvObj("obj.coins", 10)
            last[0] = InvObj("obj.coins", 20)
            player.inv[0] = InvObj("obj.wildy_loot_key0")
            player.inv[1] = InvObj("obj.wildy_loot_key4")
            player.withProtectedAccess {
                val type = checkNotNull(ServerCacheManager.getObject(chest.id))
                interactions.interactOp(this, chest, chest, type, getInvObj(inv.getValue(1)), inv, 1)
            }
            assertModalOpen("interface.wildy_loot_chest")
            assertEquals(4, player.vars["varbit.deadman_loot_tab"])
            val confirm = ServerCacheManager.fromComponent("component.wildy_loot_chest:destroy_confirm")
            val destroy = ServerCacheManager.fromComponent("component.wildy_loot_chest:destroy")
            player.ifButton(ServerCacheManager.fromComponent("component.wildy_loot_chest:withdrawinv"))
            player.ifButton(ServerCacheManager.fromComponent("component.wildy_loot_chest:withdrawbank"))
            player.ifButton(confirm)
            advance()
            assertEquals(20, last[0]?.count)
            player.ifButton(destroy)
            advance()
            player.ifButton(ServerCacheManager.fromComponent("component.wildy_loot_chest:destroy_cancel"))
            player.ifButton(confirm)
            advance()
            assertEquals(20, last[0]?.count)
            player.ifButton(destroy)
            advance()
            player.ifButton(ServerCacheManager.fromComponent("component.wildy_loot_chest:tabs"), 0)
            player.ifButton(confirm)
            advance()
            assertEquals(10, first[0]?.count)
            assertEquals(20, last[0]?.count)
            player.ifButton(destroy)
            advance()
            player.ifButton(confirm)
            advance()
            assertTrue(first.isEmpty())
            assertNull(player.inv[0])
            assertEquals(20, last[0]?.count)
            assertEquals(InvObj("obj.wildy_loot_key4"), player.inv[1])
            assertEquals(0, player.inv.physicalCount("obj.coins"))
        }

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
    fun GameTestState.`refilling the selected tab updates its title and rejects stale destruction`() =
        runInjectedGameTest(LootKeyDrops::class, null, LootChestScript::class) { drops ->
            val chest = placeMapLoc(CoordGrid(0, 50, 50, 34, 31), "loc.wildy_hub_loot_chest_multi")
            player.placeAt(chest.coords.translateZ(-1))
            player.clearAllInvs()
            player.setVarBit("varbit.wildy_keys_unlocked", 1)
            player.setVarBit("varbit.wildy_keys_enabled", 1)
            val victim = registerPlayer(CoordGrid(3100, 3600))
            val first = player.invMap.getOrPut("inv.deadman_loot_inv0")
            first[0] = InvObj("obj.coins", 25)
            player.inv[0] = InvObj("obj.wildy_loot_key0")
            player.inv[1] = InvObj("obj.wildy_loot_key1")
            player.invMap.getOrPut("inv.deadman_loot_inv1")[0] = InvObj("obj.coins", 50)
            player.opLoc1(chest)
            advance(2)
            player.ifButton(ServerCacheManager.fromComponent("component.wildy_loot_chest:withdrawinv"))
            advance()
            assertTrue(first.isEmpty())
            player.ifButton(ServerCacheManager.fromComponent("component.wildy_loot_chest:destroy"))
            advance()

            val replacement = InvObj("obj.coins", 500)
            assertTrue(drops.distribute(victim, player, victim.coords, listOf(replacement)).isEmpty())
            assertTrue(client.anyOf<RunClientScript> { "Loot keys (500 gp)" in it.values })
            player.ifButton(ServerCacheManager.fromComponent("component.wildy_loot_chest:destroy_confirm"))
            advance()
            assertEquals(replacement, first[0])
            assertEquals(1, player.inv.physicalCount("obj.wildy_loot_key0"))
            assertEquals(25, player.inv.physicalCount("obj.coins"))
            assertEquals(0, player.vars["varp.wildy_loot_destroyed_low"])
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
            player.ifButton(ServerCacheManager.fromComponent("component.wildy_loot_chest:destroy"))
            advance()
            player.ifButton(ServerCacheManager.fromComponent("component.wildy_loot_chest:destroy_confirm"))
            advance()
            assertNull(player.inv[8])
            assertTrue(third.isEmpty())
            assertModalNotOpen("interface.wildy_loot_chest")
            assertEquals(110, player.inv.physicalCount("obj.coins"))
        }
}

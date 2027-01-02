package org.rsmod.content.skills.fishing

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.interact.HeldUInteractions
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.skills.fishing.scripts.FishOffcutsScript
import org.rsmod.content.skills.fishing.scripts.Fishing
import org.rsmod.game.inv.InvObj
import org.rsmod.game.stat.PlayerStatMap
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class FishOffcutsTest {
    @Test
    fun GameTestState.`a trout frees room for offcuts in a full inventory`() =
        runGameTest(FishOffcutsScript::class) {
            fillInventory()
            val before = player.inv.objs.toList()
            val xp = player.statMap.getFineXP(COOKING)

            cutTrout()
            assertMessageSent("You cut the fish into offcuts.")
            client.clearOutgoing()
            cutTrout()

            assertEquals(before.toMutableList().apply { this[1] = InvObj(OFFCUTS, 1) }, player.inv.objs.toList())
            assertEquals(PlayerStatMap.toFineXP(2.0).toInt(), player.statMap.getFineXP(COOKING) - xp)
            assertNoMessageSent()
        }

    @Test
    fun GameTestState.`a full offcut stack leaves trout and experience unchanged`() =
        runGameTest(FishOffcutsScript::class) {
            fillInventory()
            player.inv.set(2, InvObj(OFFCUTS, Int.MAX_VALUE))
            val before = player.inv.objs.toList()
            val xp = player.statMap.getFineXP(COOKING)

            cutTrout()

            assertEquals(before, player.inv.objs.toList())
            assertEquals(xp, player.statMap.getFineXP(COOKING))
            assertMessageSent("You don't have enough inventory space to do that.")
            assertMessageNotSent("You cut the fish into offcuts.")
        }

    @Test
    fun GameTestState.`barbarian fishing spends normal offcuts before ordinary bait`() =
        runGameTest(Fishing::class) {
            player.clearInv()
            player.setBaseLevel("stat.fishing", 48)
            player.setCurrentLevel("stat.fishing", 48)
            player.setCurrentLevel("stat.agility", 15)
            player.setCurrentLevel("stat.strength", 15)
            player.inv.set(0, InvObj("obj.brut_fishing_rod", 1))
            player.inv.set(1, InvObj(OFFCUTS, 1))
            player.inv.set(2, InvObj("obj.fishing_bait", 1))
            val tile = player.coords.translateZ(1)
            allocZoneCollision(tile)
            val type = checkNotNull(ServerCacheManager.getNpc("npc.0_39_54_brut_fishing_spot"))
            val spot = spawnNpc(tile, type)
            random.next = 0

            player.opNpc1(spot)
            advanceUntil({ player.inv.count("obj.brut_spawning_trout") == 1 }, timeoutTicks = 12)

            assertEquals(0, player.inv.count(OFFCUTS))
            assertEquals(1, player.inv.count("obj.fishing_bait"))
        }

    private fun GameTestScope.fillInventory() {
        player.clearInv()
        player.xpRate = 1.0
        player.inv.set(0, InvObj(KNIFE, 1))
        player.inv.set(1, InvObj(TROUT, 1))
        for (slot in 2 until player.inv.size) player.inv.set(slot, InvObj("obj.bones", 1))
    }

    private fun GameTestScope.cutTrout() {
        val knife = checkNotNull(ServerCacheManager.getItem(KNIFE))
        val trout = checkNotNull(ServerCacheManager.getItem(TROUT))
        player.withProtectedAccess {
            HeldUInteractions(eventBus).interact(this, inv, knife, 0, trout, 1)
        }
    }

    private companion object {
        const val COOKING = "stat.cooking"
        const val KNIFE = "obj.knife"
        const val TROUT = "obj.raw_trout"
        const val OFFCUTS = "obj.brut_fish_cuts"
    }
}

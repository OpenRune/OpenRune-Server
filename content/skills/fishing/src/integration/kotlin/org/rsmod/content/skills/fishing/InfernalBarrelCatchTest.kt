package org.rsmod.content.skills.fishing

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.attr.AttributeKey
import org.rsmod.api.testing.GameTestState
import org.rsmod.content.skills.fishing.scripts.FishBarrelScript
import org.rsmod.content.skills.fishing.scripts.Fishing
import org.rsmod.game.inv.InvObj
import org.rsmod.game.stat.PlayerStatMap
import org.rsmod.map.CoordGrid

@Execution(ExecutionMode.SAME_THREAD)
class InfernalBarrelCatchTest {
    @Test
    fun GameTestState.`infernal catches are destroyed before an open barrel can store them`() =
        catchTuna(open = true, full = false, proc = true)

    @Test
    fun GameTestState.`surviving catches enter an open barrel`() =
        catchTuna(open = true, full = false, proc = false)

    @Test
    fun GameTestState.`infernal catches are destroyed with a closed barrel`() =
        catchTuna(open = false, full = false, proc = true)

    @Test
    fun GameTestState.`surviving catches stay outside a closed barrel`() =
        catchTuna(open = false, full = false, proc = false)

    @Test
    fun GameTestState.`infernal catches are destroyed with a full barrel`() =
        catchTuna(open = true, full = true, proc = true)

    @Test
    fun GameTestState.`surviving catches stay outside a full barrel`() =
        catchTuna(open = true, full = true, proc = false)

    @Test
    fun GameTestState.`an infernal catch does not deposit or destroy an older raw tuna`() =
        catchTuna(open = true, full = false, proc = true, existingTuna = 1)

    private fun GameTestState.catchTuna(open: Boolean, full: Boolean, proc: Boolean, existingTuna: Int = 0) =
        runGameTest(Fishing::class, FishBarrelScript::class) {
            player.clearAllInvs()
            player.setBaseLevel("stat.fishing", 75)
            player.setCurrentLevel("stat.fishing", 75)
            player.xpRate = 1.0
            player.inv[0] = InvObj("obj.infernal_harpoon", 1)
            player.inv[1] = InvObj(if (open) "obj.fish_barrel_open" else "obj.fish_barrel_closed", 1)
            val store = player.attr.getOrPut(BARREL_ATTR) { mutableMapOf() }
            if (existingTuna > 0) player.inv[2] = InvObj("obj.raw_tuna", existingTuna)
            if (full) store["obj.raw_shark"] = 28
            val target = CoordGrid(0, 50, 50, 0, 1)
            allocZoneCollision(player.coords)
            allocZoneCollision(target)
            val type = checkNotNull(ServerCacheManager.getNpc("npc.0_37_59_lobster".asRSCM(RSCMType.NPC)))
            val spot = spawnNpc(target, type)
            val fishingBefore = player.statMap.getFineXP("stat.fishing")
            val cookingBefore = player.statMap.getFineXP("stat.cooking")
            random.next = 100
            random.then = 0
            random.then = if (proc) 0 else 1

            player.opNpc3(spot)
            advanceUntil({ player.statMap.getFineXP("stat.fishing") > fishingBefore }, timeoutTicks = 12)

            val storedTuna = store["obj.raw_tuna"] ?: 0
            val inventoryTuna = player.inv.count("obj.raw_tuna")
            assertEquals(existingTuna + if (proc) 0 else 1, inventoryTuna + storedTuna)
            assertEquals(if (!proc && open && !full) 1 else 0, storedTuna)
            assertEquals(if (full) 28 else 0, store["obj.raw_shark"] ?: 0)
            assertEquals(PlayerStatMap.toFineXP(80.0).toInt(), player.statMap.getFineXP("stat.fishing") - fishingBefore)
            assertEquals(PlayerStatMap.toFineXP(if (proc) 50.0 else 0.0).toInt(), player.statMap.getFineXP("stat.cooking") - cookingBefore)
        }

    private companion object {
        val BARREL_ATTR = AttributeKey<MutableMap<String, Int>>(persistenceKey = "fish_barrel")
    }
}

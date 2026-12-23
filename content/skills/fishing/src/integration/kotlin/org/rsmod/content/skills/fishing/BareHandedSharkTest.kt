package org.rsmod.content.skills.fishing

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.script.onEvent
import org.rsmod.api.testing.GameTestState
import org.rsmod.content.skills.fishing.scripts.Fishing
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

@Execution(ExecutionMode.SAME_THREAD)
class BareHandedSharkTest {
    @Test
    fun GameTestState.`only a shark caught without a harpoon counts as bare handed`() {
        assertActivity(harpoon = false, expected = listOf("barehand_fish:Raw shark"))
        assertActivity(harpoon = true, expected = emptyList())
    }

    private fun GameTestState.assertActivity(harpoon: Boolean, expected: List<String>) =
        runGameTest(Fishing::class, ActivityRecorder::class) {
            ActivityRecorder.seen.clear()
            player.clearAllInvs()
            for (stat in listOf("stat.fishing", "stat.strength")) {
                player.setBaseLevel(stat, 99)
                player.setCurrentLevel(stat, 99)
            }
            if (harpoon) player.inv[0] = InvObj("obj.harpoon", 1)
            val target = CoordGrid(0, 50, 50, 0, 1)
            allocZoneCollision(player.coords)
            allocZoneCollision(target)
            val type = checkNotNull(ServerCacheManager.getNpc("npc.0_54_49_memberfish"))
            val spot = spawnNpc(target, type)
            random.next = 0
            player.opNpc3(spot)
            advanceUntil({ player.inv.count("obj.raw_shark") > 0 }, timeoutTicks = 12)
            assertEquals(1, player.inv.count("obj.raw_shark"))
            assertEquals(expected, ActivityRecorder.seen.toList())
        }
}

@Singleton
class ActivityRecorder @Inject constructor() : PluginScript() {
    override fun ScriptContext.startup() {
        onEvent<PlayerActivityEvent> { seen += activity }
    }

    companion object {
        val seen = mutableListOf<String>()
    }
}

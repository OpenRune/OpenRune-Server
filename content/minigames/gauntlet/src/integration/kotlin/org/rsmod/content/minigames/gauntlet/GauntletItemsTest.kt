package org.rsmod.content.minigames.gauntlet

import com.google.inject.AbstractModule
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import io.mockk.mockk
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.interact.HeldUInteractions
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj

@Execution(ExecutionMode.SAME_THREAD)
class GauntletItemsTest {
    @Test
    fun GameTestState.`a full pack with leftover shards loses nothing`() =
        runShardTest { shard, dust ->
            fillPack(shard, 11)
            val before = player.inv.objs.toList()

            crush(shard)
            crush(shard)

            assertEquals(before, player.inv.objs.toList())
            assertEquals(0, player.inv.count(dust))
        }

    @Test
    fun GameTestState.`the last ten shards free a slot for dust`() =
        runShardTest { shard, dust ->
            fillPack(shard, 10)

            crush(shard)

            assertEquals(0, player.inv.count(shard))
            assertEquals(10, player.inv.count(dust))
            assertEquals(26, player.inv.count("obj.bones"))
            assertEquals(1, player.inv.count("obj.gauntlet_pestle"))
        }

    @Test
    fun GameTestState.`dust stacks in a full pack and repeated clicks cannot create more`() =
        runShardTest { shard, dust ->
            fillPack(shard, 20)
            player.inv[2] = InvObj(dust, 50)

            repeat(3) { crush(shard) }

            assertEquals(0, player.inv.count(shard))
            assertEquals(70, player.inv.count(dust))
            assertEquals(25, player.inv.count("obj.bones"))
            assertEquals(1, player.inv.count("obj.gauntlet_pestle"))
        }

    @Test
    fun GameTestState.`dust stack overflow leaves every item unchanged`() =
        runShardTest { shard, dust ->
            fillPack(shard, 20)
            player.inv[2] = InvObj(dust, Int.MAX_VALUE - 5)
            val before = player.inv.objs.toList()

            crush(shard)

            assertEquals(before, player.inv.objs.toList())
        }

    @Test
    fun GameTestState.`too few shards cannot produce dust`() =
        runShardTest { shard, dust ->
            fillPack(shard, 9)
            player.inv[2] = null
            val before = player.inv.objs.toList()

            crush(shard)

            assertEquals(before, player.inv.objs.toList())
            assertEquals(0, player.inv.count(dust))
        }

    @Test
    fun GameTestState.`component grinding overflow leaves every item unchanged`() =
        runItemTest(COMPONENTS) { component, shard ->
            fillPack(component, 1)
            player.inv[2] = InvObj(shard, Int.MAX_VALUE - 5)
            val before = player.inv.objs.toList()

            crush(component)
            crush(component)

            assertEquals(before, player.inv.objs.toList())
        }

    @Test
    fun GameTestState.`component grinding stacks eighty shards once in a full pack`() =
        runItemTest(COMPONENTS) { component, shard ->
            fillPack(component, 1)
            player.inv[2] = InvObj(shard, 50)

            crush(component)
            crush(component)

            assertEquals(0, player.inv.count(component))
            assertEquals(130, player.inv.count(shard))
            assertEquals(25, player.inv.count("obj.bones"))
            assertEquals(1, player.inv.count("obj.gauntlet_pestle"))
        }

    @Test
    fun GameTestState.`component grinding frees its slot for a new shard stack`() =
        runItemTest(COMPONENTS) { component, shard ->
            fillPack(component, 1)

            crush(component)
            crush(component)

            assertEquals(0, player.inv.count(component))
            assertEquals(80, player.inv.count(shard))
            assertEquals(26, player.inv.count("obj.bones"))
            assertEquals(1, player.inv.count("obj.gauntlet_pestle"))
        }

    private fun GameTestState.runShardTest(body: GameTestScope.(String, String) -> Unit) =
        runItemTest(MODES, body)

    private fun GameTestState.runItemTest(
        items: List<Pair<String, String>>,
        body: GameTestScope.(String, String) -> Unit,
    ) {
        for ((input, output) in items) {
            val module = object : AbstractModule() {
                override fun configure() {
                    bind(GauntletRuns::class.java).toInstance(mockk())
                }
            }
            runInjectedGameTest(GauntletItems::class, module, GauntletItems::class) {
                body(input, output)
            }
        }
    }

    private fun GameTestScope.fillPack(shard: String, count: Int) {
        player.clearInv()
        player.inv[0] = InvObj("obj.gauntlet_pestle", 1)
        player.inv[1] = InvObj(shard, count)
        for (slot in 2 until player.inv.size) player.inv[slot] = InvObj("obj.bones", 1)
    }

    private fun GameTestScope.crush(shard: String) {
        val pestle = checkNotNull(ServerCacheManager.getItem(player.inv[0]!!.id))
        val target = checkNotNull(ServerCacheManager.getItem(shard.asRSCM(RSCMType.OBJ)))
        player.withProtectedAccess {
            HeldUInteractions(eventBus).interact(this, inv, pestle, 0, target, 1)
        }
        advance()
    }

    private companion object {
        val MODES = listOf(
            "obj.gauntlet_crystal_shard" to "obj.gauntlet_crystal_shard_crushed",
            "obj.gauntlet_crystal_shard_hm" to "obj.gauntlet_crystal_shard_crushed_hm",
        )
        val COMPONENTS = listOf(
            "obj.gauntlet_melee_component" to "obj.gauntlet_crystal_shard",
            "obj.gauntlet_magic_component" to "obj.gauntlet_crystal_shard",
            "obj.gauntlet_ranged_component" to "obj.gauntlet_crystal_shard",
            "obj.gauntlet_melee_component_hm" to "obj.gauntlet_crystal_shard_hm",
            "obj.gauntlet_magic_component_hm" to "obj.gauntlet_crystal_shard_hm",
            "obj.gauntlet_ranged_component_hm" to "obj.gauntlet_crystal_shard_hm",
        )
    }
}

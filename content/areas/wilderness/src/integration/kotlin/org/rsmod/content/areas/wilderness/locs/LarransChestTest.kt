package org.rsmod.content.areas.wilderness.locs

import com.google.inject.AbstractModule
import com.google.inject.multibindings.Multibinder
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.death.NpcDeathDropHook
import org.rsmod.api.death.NpcDropReceiveHook
import org.rsmod.api.droptable.DropTableRegistry
import org.rsmod.api.droptable.toml.DropTableTomlResolver
import org.rsmod.api.testing.GameTestState
import org.rsmod.content.drops.toml.ContentDropTableTomlResolver
import org.rsmod.game.inv.InvObj
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class LarransChestTest {
    @Test
    fun GameTestState.`opening the big chest twice in a tick uses one key and gives one loot`() =
        runInjectedGameTest(
            DropTableRegistry::class,
            LootDependencies(),
            LarransChestScript::class,
        ) {
            val chest = placeMapLoc(CHEST, "loc.slayer_larran_chest_big_closed")
            player.placeAt(CHEST.translateZ(-1))
            player.inv.set(0, InvObj(KEY, 2))

            player.opLoc1(chest)
            player.opLoc1(chest)
            advance(ticks = 4)

            assertEquals(1, player.inv.count(KEY))
            assertEquals(1, player.vars["varp.kc_larrans_big_chest"])
            assertEquals(2, player.inv.occupiedSpace())
        }

    private class LootDependencies : AbstractModule() {
        override fun configure() {
            bind(DropTableTomlResolver::class.java).to(ContentDropTableTomlResolver::class.java)
            Multibinder.newSetBinder(binder(), NpcDeathDropHook::class.java)
            Multibinder.newSetBinder(binder(), NpcDropReceiveHook::class.java)
        }
    }

    private companion object {
        const val KEY = "obj.slayer_wilderness_key"
        val CHEST = CoordGrid(3018, 3955)
    }
}

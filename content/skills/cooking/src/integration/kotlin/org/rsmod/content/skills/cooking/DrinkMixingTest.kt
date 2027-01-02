package org.rsmod.content.skills.cooking

import dev.openrune.ServerCacheManager
import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.interact.HeldUInteractions
import org.rsmod.api.player.interact.LocUInteractions
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class DrinkMixingTest {
    @Test
    fun GameTestState.`every step of milky nettle tea keeps its containers in a full pack`() =
        mixing { uses ->
            fill("obj.nettles_picked", "obj.bowl_water", "obj.chinacup_empty", "obj.bucket_milk")
            use(uses, 0, 1)
            assertEquals("obj.bowl_nettlewater", held(1))
            player.inv.set(0, InvObj("obj.spade"))

            val fire = placeMapLoc(CoordGrid(0, 50, 50, 34, 31), "loc.fire_cook")
            player.placeAt(fire.coords.translateX(-1))
            boil(uses, fire, slot = 1)
            assertEquals("obj.bowl_nettletea", held(1))

            use(uses, 1, 2)
            assertEquals("obj.bowl_empty", held(1))
            assertEquals("obj.chinacup_of_nettletea", held(2))

            use(uses, 3, 2)
            assertEquals("obj.chinacup_of_nettletea_milky", held(2))
            assertEquals("obj.bucket_empty", held(3))
            assertEquals(25, player.inv.count("obj.spade"))
        }

    @Test
    fun GameTestState.`boiled damiana tea goes to the first free slot`() = mixing { uses ->
        fill("obj.damiana_leaves", "obj.cup_empty", "obj.spade", "obj.bowl_water")
        use(uses, 0, 3)
        assertNull(player.inv[0])
        assertEquals("obj.bowl_damiana_water", held(3))

        val fire = placeMapLoc(CoordGrid(0, 50, 50, 34, 31), "loc.fire_cook")
        player.placeAt(fire.coords.translateX(-1))
        boil(uses, fire, slot = 3)
        assertEquals("obj.bowl_damiana_tea", held(0))
        assertNull(player.inv[3])

        use(uses, 0, 1)
        assertEquals("obj.bowl_empty", held(0))
        assertEquals("obj.cup_damiana_tea", held(1))
        assertEquals(27, player.inv.occupiedSpace())
    }

    @Test
    fun GameTestState.`hangover cure uses up each ingredient exactly once`() = mixing { uses ->
        fill("obj.chocolate_dust", "obj.bucket_milk", "obj.snape_grass", "obj.snape_grass")
        use(uses, 0, 1)
        player.ifClose()
        assertEquals("obj.chocolaty_milk", held(0))
        assertEquals(0, player.inv.count("obj.bucket_milk"))
        use(uses, 0, 3)
        player.ifClose()
        assertEquals(1, player.inv.count("obj.hangover_cure"))
        assertEquals(1, player.inv.count("obj.snape_grass"))
        assertEquals(0, player.inv.count("obj.chocolaty_milk"))
        assertEquals(24, player.inv.count("obj.spade"))
    }

    private fun GameTestState.mixing(block: GameTestScope.(Uses) -> Unit) =
        runInjectedGameTest(
            Uses::class,
            null,
            TeaEvents::class,
            HangoverCureEvents::class,
        ) { uses ->
            player.setBaseLevel("stat.cooking", 99)
            player.setCurrentLevel("stat.cooking", 99)
            block(uses)
        }

    private fun GameTestScope.fill(vararg items: String) {
        player.clearInv()
        player.fillInv(InvObj("obj.spade"))
        items.forEachIndexed { slot, item -> player.inv.set(slot, InvObj(item))}
    }

    private fun GameTestScope.held(slot: Int): String? =
        player.inv[slot]?.let { ServerCacheManager.getItem(it.id)?.gameval }

    private fun GameTestScope.type(slot: Int): ItemServerType =
        checkNotNull(ServerCacheManager.getItem(checkNotNull(player.inv[slot]).id))

    private fun GameTestScope.use(uses: Uses, first: Int, second: Int) {
        player.withProtectedAccess {
            uses.held.interact(this, inv, type(first), first, type(second), second)
        }
        advance(ticks = 2)
    }

    private fun GameTestScope.boil(uses: Uses, fire: BoundLocInfo, slot: Int) {
        val loc = checkNotNull(ServerCacheManager.getObject(fire.id))
        player.withProtectedAccess {
            uses.locs.interactOp(this, fire, fire, loc, type(slot), inv, slot)
        }
        advance()
    }

    class Uses @Inject constructor(val held: HeldUInteractions, val locs: LocUInteractions)
}

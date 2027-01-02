package org.rsmod.content.skills.firemaking

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.events.interact.HeldUEvents
import org.rsmod.api.player.events.interact.LocUEvents
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.events.EventBus
import org.rsmod.game.inv.InvObj
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class LanternItemsTest {
    @Test
    fun GameTestState.`one tar fills one lamp`() =
        runInjectedGameTest(Deps::class, null, LampOilStill::class) { (events) ->
            val still = placeMapLoc(STILL, "loc.lamp_oil_still")
            carry("obj.bullseye_lantern_empty", null, "obj.oil_lamp_empty")
            player.inv.set(1, InvObj("obj.swamp_tar", 3))

            useOn(events, still, slot = 0)
            assertEquals("obj.bullseye_lantern_empty", held(0))

            useOn(events, still, slot = 1)
            useOn(events, still, slot = 1)
            assertEquals(2, player.inv.count("obj.swamp_tar"))

            useOn(events, still, slot = 0)
            useOn(events, still, slot = 2)
            assertEquals("obj.bullseye_lantern_unlit", held(0))
            assertEquals("obj.oil_lamp_empty", held(2))
        }

    @Test
    fun GameTestState.`one repellent coats one jar`() =
        runInjectedGameTest(Deps::class, null, LampOilStill::class) { (events) ->
            val still = placeMapLoc(STILL, "loc.lamp_oil_still")
            carry("obj.butterfly_jar", "obj.butterfly_jar", "obj.ii_imp_repellent")
            player.inv.set(3, InvObj("obj.ii_imp_repellent"))

            useOn(events, still, slot = 2)
            assertEquals(1, player.inv.count("obj.vial_empty"))
            useOn(events, still, slot = 3)
            assertEquals(1, player.inv.count("obj.ii_imp_repellent"))

            useOn(events, still, slot = 0)
            useOn(events, still, slot = 1)
            assertEquals("obj.ii_impling_jar", held(0))
            assertEquals("obj.butterfly_jar", held(1))
        }

    @Test
    fun GameTestState.`swapping a lens and a sapphire keeps both`() =
        runInjectedGameTest(Deps::class, null, LanternAssembly::class) { (events) ->
            player.setBaseLevel("stat.crafting", 99)
            player.setCurrentLevel("stat.crafting", 99)
            carry("obj.sapphire", "obj.bullseye_lantern_unlit")

            useTogether(events, 0, 1)
            assertEquals("obj.bullseye_lantern_lens", held(0))
            assertEquals("obj.tog_sapphire_lantern_unlit", held(1))

            useTogether(events, 0, 1)
            assertEquals("obj.sapphire", held(0))
            assertEquals("obj.bullseye_lantern_unlit", held(1))

            carry("obj.sapphire", "obj.bullseye_lantern_nolens")
            useTogether(events, 0, 1)
            assertEquals(null, held(0))
            assertEquals("obj.tog_sapphire_lantern_empty", held(1))
        }

    private fun GameTestScope.carry(vararg objs: String?) {
        for (slot in player.inv.indices) {
            player.inv.set(slot, objs.getOrNull(slot)?.let { InvObj(it) })
        }
    }

    private fun GameTestScope.held(slot: Int): String? =
        player.inv[slot]?.let { ServerCacheManager.getItem(it.id)?.internalName }

    private fun GameTestScope.useOn(events: EventBus, still: BoundLocInfo, slot: Int) {
        val type = checkNotNull(ServerCacheManager.getObject(still.id))
        player.withProtectedAccess {
            val used = checkNotNull(ServerCacheManager.getItem(checkNotNull(player.inv[slot]).id))
            check(events.publish(this, LocUEvents.Op(still, still, type, used, slot)))
        }
        advance(2)
    }

    private fun GameTestScope.useTogether(events: EventBus, first: Int, second: Int) {
        player.withProtectedAccess {
            val firstType = checkNotNull(ServerCacheManager.getItem(player.inv[first]!!.id))
            val secondType = checkNotNull(ServerCacheManager.getItem(player.inv[second]!!.id))
            check(events.publish(this, HeldUEvents.Type(firstType, first, secondType, second)))
        }
        advance(2)
    }

    private data class Deps @Inject constructor(val events: EventBus)

    private companion object {
        val STILL = CoordGrid(2937, 3210)
    }
}

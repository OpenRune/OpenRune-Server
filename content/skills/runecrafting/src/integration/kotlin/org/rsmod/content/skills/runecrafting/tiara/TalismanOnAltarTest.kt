package org.rsmod.content.skills.runecrafting.tiara

import dev.openrune.ServerCacheManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.player.events.interact.LocUEvents
import org.rsmod.api.table.runecrafting.RunecraftingAltarsRow
import org.rsmod.api.testing.GameTestState
import org.rsmod.api.testing.scope.GameTestScope
import org.rsmod.content.skills.runecrafting.altar.ComboEvents
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("PlayerSkillXP.eventBus")
class TalismanOnAltarTest {
    @Test
    fun GameTestState.`every altar puts the bound tiara in the slot of the used item`() =
        runGameTest(TiaraEvents::class, ComboEvents::class) {
            val altars = RunecraftingAltarsRow.all().filter { it.talisman != null }
            assertTrue(altars.isNotEmpty())
            for (altar in altars) {
                val talisman = checkNotNull(altar.talisman).internalName
                val bound = checkNotNull(altar.tiara).item.internalName

                useOnAltar(altar, talisman, usedSlot = 9)
                assertInv(altar, 5 to talisman, 9 to bound)

                useOnAltar(altar, "obj.tiara", usedSlot = 3)
                assertInv(altar, 3 to bound, 9 to talisman)
            }
        }

    private fun GameTestScope.useOnAltar(altar: RunecraftingAltarsRow, used: String, usedSlot: Int) {
        val talisman = checkNotNull(altar.talisman)
        player.inv.fillNulls()
        player.inv.set(3, InvObj("obj.tiara"))
        player.inv.set(5, InvObj(talisman))
        player.inv.set(9, InvObj(talisman))

        val type = altar.altarObject
        val loc = placeMapLoc(player.coords.translateX(2), type)
        val usedType = checkNotNull(ServerCacheManager.getItem(used))
        var handled = false
        player.withProtectedAccess {
            handled = eventBus.publish(this, LocUEvents.Op(loc, loc, type, usedType, usedSlot))
        }
        assertTrue(handled, type.internalName)
    }

    private fun GameTestScope.assertInv(
        altar: RunecraftingAltarsRow,
        vararg expected: Pair<Int, String>,
    ) {
        val actual = player.inv.indices.mapNotNull { slot -> player.inv[slot]?.let { slot to it } }
        assertEquals(expected.map { it.first to InvObj(it.second) }, actual, altar.altarObject.internalName)
    }
}

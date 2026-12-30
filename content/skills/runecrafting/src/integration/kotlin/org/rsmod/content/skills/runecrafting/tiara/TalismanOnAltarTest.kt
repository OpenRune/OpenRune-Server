package org.rsmod.content.skills.runecrafting.tiara

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.api.player.events.interact.LocUEvents
import org.rsmod.api.table.runecrafting.RunecraftingAltarsRow
import org.rsmod.api.testing.GameTestState
import org.rsmod.content.skills.runecrafting.altar.ComboEvents
import org.rsmod.game.inv.InvObj

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("PlayerSkillXP.eventBus")
class TalismanOnAltarTest {
    @Test
    fun GameTestState.`every talisman binds one tiara on its own altar`() =
        runGameTest(TiaraEvents::class, ComboEvents::class) {
            val altars = RunecraftingAltarsRow.all().filter { it.talisman != null }
            assertTrue(altars.isNotEmpty())
            for (altar in altars) {
                val name = altar.altarObject.internalName
                val talisman = checkNotNull(altar.talisman)
                val tiara = checkNotNull(altar.tiara).item
                val loc = placeMapLoc(player.coords.translateX(2), altar.altarObject)
                player.inv.fillNulls()
                player.inv[0] = InvObj(talisman)
                player.inv[1] = InvObj(talisman)
                player.inv[2] = InvObj("obj.tiara")

                var handled = false
                player.withProtectedAccess {
                    val event = LocUEvents.Op(loc, loc, altar.altarObject, talisman, invSlot = 0)
                    handled = eventBus.publish(this, event)
                }

                assertTrue(handled, name)
                assertEquals(1, player.inv.count(talisman), name)
                assertEquals(0, player.inv.count("obj.tiara"), name)
                assertEquals(1, player.inv.count(tiara), name)
            }
        }
}

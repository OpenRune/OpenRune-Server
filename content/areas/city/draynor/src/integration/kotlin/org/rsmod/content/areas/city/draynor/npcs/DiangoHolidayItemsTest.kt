package org.rsmod.content.areas.city.draynor.npcs

import dev.openrune.ServerCacheManager
import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.rsmod.api.player.ui.ifOpenMainModal
import org.rsmod.api.player.ui.ifSetEvents
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.testing.GameTestState
import org.rsmod.game.inv.InvObj
import org.rsmod.api.invtx.set

@Execution(ExecutionMode.SAME_THREAD)
class DiangoHolidayItemsTest {
    @Test
    fun GameTestState.`cannot reclaim an unlocked holiday item while wearing it`() =
        runGameTest(DiangoHolidayItems::class) {
            player.clearAllInvs()
            val ears = checkNotNull(ServerCacheManager.getItem("obj.bunnyears"))
            val items = checkNotNull(
                ServerCacheManager.getEnum("enum.holiday_items"),
            )
            val index = items.values.entries.single {
                (it.value as Number).toInt() == ears.id
            }.key
            check(index in 0..31)
            VarPlayerIntMapSetter.set(player, "varp.diango_holiday_items_1", 1 shl index)
            player.worn.set(ears.wearpos1, InvObj(ears, 1))
            player.ifOpenMainModal("interface.rareitems_diango", eventBus)
            player.ifSetEvents("component.rareitems_diango:items", index..index, IfEvent.Op1)
            val component = ServerCacheManager.fromComponent(
                "component.rareitems_diango:items".asRSCM(RSCMType.COMPONENT),
            )

            player.ifButton(component, comsub = index)
            advance()

            assertEquals(0, player.inv.count(ears.internalName))
            assertEquals(1, player.worn.count(ears.internalName))
            assertMessageSent("You already have one of those.")
        }
}

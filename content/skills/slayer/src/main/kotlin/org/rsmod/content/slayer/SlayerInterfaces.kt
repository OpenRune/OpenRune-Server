package org.rsmod.content.slayer

import dev.openrune.definition.type.widget.IfEvent
import org.rsmod.api.enums.SlayerItemRewardsEnums.slayer_item_rewards_ids
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.ui.ifSetEvents
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.content.slayer.core.SlayerTaskManager
import org.rsmod.content.slayer.rewards.SlayerRewardsScript.Companion.BUY_COMPONENT
import org.rsmod.content.slayer.rewards.SlayerRewardsScript.Companion.CONFIRM_COMPONENT

object SlayerInterfaces {

    fun openInterface(access: ProtectedAccess, npcId: String, equipment: Boolean = false) {
        val master = SlayerTaskManager.findMasterByNpc(npcId) ?: return

        VarPlayerIntMapSetter.set(access.player, "varbit.slayer_master_in_focus", master.masterId)
        VarPlayerIntMapSetter.set(access.player, "varp.if2", access.vars["varp.slayer_target"])
        VarPlayerIntMapSetter.set(access.player, "varp.if1", access.vars["varp.slayer_count"])

        access.ifOpenMainModal("interface.slayer_rewards")

        access.player.ifSetEvents(CONFIRM_COMPONENT, 0..78, IfEvent.Op1)
        access.player.ifSetEvents("component.slayer_rewards:view_tasks", 0..1, IfEvent.Op1)

        access.player.ifSetEvents(
            BUY_COMPONENT,
            0 until slayer_item_rewards_ids.values.size,
            IfEvent.Op2,
            IfEvent.Op3,
            IfEvent.Op4,
            IfEvent.Op5,
            IfEvent.Op10,
        )
    }
}

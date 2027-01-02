package org.rsmod.content.raids.cox

import org.rsmod.api.combat.commons.npc.NpcAttackHook
import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.death.PlayerDeathOverrideHook
import org.rsmod.api.npc.hit.NpcDamageContributor
import org.rsmod.api.npc.hit.NpcHitpointsFloorHook
import org.rsmod.api.player.hook.PlayerLocOpHook
import org.rsmod.api.player.hook.PlayerTeleportValidateHook
import org.rsmod.content.other.consumables.ConsumableActivityGate
import org.rsmod.content.raids.cox.raid.CoxAttackHook
import org.rsmod.content.raids.cox.raid.CoxAttackValidateHook
import org.rsmod.content.raids.cox.raid.CoxConsumableGate
import org.rsmod.content.raids.cox.raid.CoxDamageHook
import org.rsmod.content.raids.cox.raid.CoxDeathOverrideHook
import org.rsmod.content.raids.cox.raid.CoxHpFloor
import org.rsmod.content.raids.cox.raid.CoxTeleportHook
import org.rsmod.content.raids.cox.rooms.CoxLyingToolHook
import org.rsmod.plugin.module.PluginModule

class CoxModule : PluginModule() {
    override fun bind() {
        addSetBinding<PlayerDeathOverrideHook>(CoxDeathOverrideHook::class.java)
        addSetBinding<PlayerTeleportValidateHook>(CoxTeleportHook::class.java)
        addSetBinding<NpcDamageContributor>(CoxDamageHook::class.java)
        addSetBinding<NpcHitpointsFloorHook>(CoxHpFloor::class.java)
        addSetBinding<NpcAttackHook>(CoxAttackHook::class.java)
        addSetBinding<NpcAttackValidateHook>(CoxAttackValidateHook::class.java)
        addSetBinding<ConsumableActivityGate>(CoxConsumableGate::class.java)
        addSetBinding<PlayerLocOpHook>(CoxLyingToolHook::class.java)
    }
}

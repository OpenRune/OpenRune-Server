package org.rsmod.content.raids.tob

import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.death.PlayerDeathCleanupHook
import org.rsmod.api.death.PlayerDeathOverrideHook
import org.rsmod.api.npc.hit.NpcDamageContributor
import org.rsmod.api.npc.hit.NpcHitpointsFloorHook
import org.rsmod.api.player.hook.PlayerTeleportValidateHook
import org.rsmod.content.raids.tob.raid.TobAttackHook
import org.rsmod.content.raids.tob.raid.TobDamageHook
import org.rsmod.content.raids.tob.raid.TobDeathOverrideHook
import org.rsmod.content.raids.tob.raid.TobHpFloor
import org.rsmod.content.raids.tob.raid.TobRetrievalDeathHook
import org.rsmod.content.raids.tob.raid.TobTeleportHook
import org.rsmod.plugin.module.PluginModule

class TobModule : PluginModule() {
    override fun bind() {
        addSetBinding<PlayerDeathOverrideHook>(TobDeathOverrideHook::class.java)
        addSetBinding<PlayerDeathCleanupHook>(TobRetrievalDeathHook::class.java)
        addSetBinding<PlayerTeleportValidateHook>(TobTeleportHook::class.java)
        addSetBinding<NpcAttackValidateHook>(TobAttackHook::class.java)
        addSetBinding<NpcDamageContributor>(TobDamageHook::class.java)
        addSetBinding<NpcHitpointsFloorHook>(TobHpFloor::class.java)
    }
}

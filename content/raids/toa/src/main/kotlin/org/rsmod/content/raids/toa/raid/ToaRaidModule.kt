package org.rsmod.content.raids.toa.raid

import org.rsmod.api.combat.commons.npc.NpcAttackHook
import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.death.PlayerDeathCleanupHook
import org.rsmod.api.death.PlayerDeathOverrideHook
import org.rsmod.api.npc.hit.NpcDamageContributor
import org.rsmod.api.npc.hit.NpcHitpointsFloorHook
import org.rsmod.api.player.hook.PlayerTeleportValidateHook
import org.rsmod.api.specials.SpecialAttackMap
import org.rsmod.content.other.consumables.ConsumableActivityGate
import org.rsmod.content.other.gravestones.RetrievalService
import org.rsmod.content.raids.toa.raid.encounter.apmeken.puzzle.ApmekenAttackHook
import org.rsmod.content.raids.toa.raid.encounter.het.akkha.AkkhaHitpointsFloor
import org.rsmod.content.raids.toa.raid.encounter.scabaras.kephri.KephriHitpointsFloor
import org.rsmod.content.raids.toa.raid.supplies.ToaConsumableGate
import org.rsmod.plugin.module.PluginModule

class ToaRaidModule : PluginModule() {
    override fun bind() {
        addSetBinding<PlayerTeleportValidateHook>(ToaTeleportHook::class.java)
        addSetBinding<NpcAttackValidateHook>(ToaAttackHook::class.java)
        addSetBinding<NpcAttackHook>(ApmekenAttackHook::class.java)
        addSetBinding<NpcDamageContributor>(ToaDamageContributor::class.java)
        addSetBinding<NpcHitpointsFloorHook>(AkkhaHitpointsFloor::class.java)
        addSetBinding<NpcHitpointsFloorHook>(KephriHitpointsFloor::class.java)
        addSetBinding<ConsumableActivityGate>(ToaConsumableGate::class.java)
        addSetBinding<PlayerDeathCleanupHook>(ToaRetrievalDeathHook::class.java)
        addSetBinding<PlayerDeathOverrideHook>(ToaDeathOverrideHook::class.java)
        addSetBinding<RetrievalService>(ToaRetrievalService::class.java)
        addSetBinding<SpecialAttackMap>(ToaKerisSpecial::class.java)
    }
}

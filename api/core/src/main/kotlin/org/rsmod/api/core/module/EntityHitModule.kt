package org.rsmod.api.core.module

import org.rsmod.api.npc.aggression.NpcAggressionHook
import org.rsmod.api.npc.hit.NpcDamageContributor
import org.rsmod.api.npc.hit.NpcHitpointsFloorHook
import org.rsmod.api.npc.hit.modifier.NpcHitModifier
import org.rsmod.api.npc.hit.modifier.StandardNpcHitModifier
import org.rsmod.api.npc.hit.processor.NpcHitProcessor
import org.rsmod.api.npc.hit.processor.StandardNpcHitProcessor
import org.rsmod.api.player.hit.modifier.PlayerHitModifier
import org.rsmod.api.player.hit.modifier.StandardPlayerHitModifier
import org.rsmod.api.player.hit.processor.DamageOnlyPlayerHitProcessor
import org.rsmod.api.player.hit.processor.InstantPlayerHitProcessor
import org.rsmod.module.ExtendedModule

public object EntityHitModule : ExtendedModule() {
    override fun bind() {
        newSetBinding<NpcAggressionHook>()
        newSetBinding<NpcDamageContributor>()
        newSetBinding<NpcHitpointsFloorHook>()
        bindBaseInstance<NpcHitModifier>(StandardNpcHitModifier::class.java)
        bindBaseInstance<NpcHitProcessor>(StandardNpcHitProcessor::class.java)
        bindBaseInstance<PlayerHitModifier>(StandardPlayerHitModifier::class.java)
        bindBaseInstance<InstantPlayerHitProcessor>(DamageOnlyPlayerHitProcessor::class.java)
    }
}

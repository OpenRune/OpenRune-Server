package org.rsmod.content.areas.misc.revenantcaves

import jakarta.inject.Inject
import org.rsmod.api.combat.commons.npc.NpcAttackHook
import org.rsmod.api.death.NpcAttackValidateHook
import org.rsmod.api.death.NpcDeathKillHook
import org.rsmod.api.death.NpcDropReceiveHook
import org.rsmod.api.death.PlayerDeathContext
import org.rsmod.api.death.PlayerDeathStorageHook
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.plugin.module.PluginModule

internal class RevenantCavesModule : PluginModule() {
    override fun bind() {
        addSetBinding<NpcAttackHook>(RevenantCombat::class.java)
        addSetBinding<NpcAttackValidateHook>(MaledictusAttackRule::class.java)
        addSetBinding<NpcDeathKillHook>(MaledictusAwakening::class.java)
        addSetBinding<NpcDropReceiveHook>(EtherAbsorption::class.java)
        addSetBinding<PlayerDeathStorageHook>(EtherDeathHook::class.java)
    }
}

internal class EtherAbsorption @Inject constructor(private val bracelet: EthereumBracelet) :
    NpcDropReceiveHook {
    override fun tryReceive(receiver: Player, obj: String, count: Int): Boolean =
        obj == EthereumBracelet.ETHER && bracelet.absorb(receiver, count)
}

class EtherDeathHook @Inject constructor(private val bracelet: EthereumBracelet) :
    PlayerDeathStorageHook {
    override fun takeLost(
        carried: MutableList<InvObj>,
        context: PlayerDeathContext,
    ): List<InvObj> = if (context.inWilderness) bracelet.takeLost(carried) else emptyList()
}

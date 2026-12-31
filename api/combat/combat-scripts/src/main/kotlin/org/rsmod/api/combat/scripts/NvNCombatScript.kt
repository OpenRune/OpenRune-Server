package org.rsmod.api.combat.scripts

import jakarta.inject.Inject
import org.rsmod.api.combat.NvNCombat
import org.rsmod.api.combat.commons.npc.combatDefaultRetaliate
import org.rsmod.api.npc.interact.AiNpcInteractions
import org.rsmod.api.script.advanced.onDefaultAiApNpc2
import org.rsmod.api.script.advanced.onDefaultAiOpNpc2
import org.rsmod.api.script.onNpcQueueWithArgs
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.npc.NpcUid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal class NvNCombatScript
@Inject
constructor(
    private val combat: NvNCombat,
    private val npcs: NpcList,
    private val interactions: AiNpcInteractions,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onDefaultAiOpNpc2 { combat.attack(this, it.target) }
        onDefaultAiApNpc2 { combat.attack(this, it.target) }
        onNpcQueueWithArgs<NpcUid>("queue.com_retaliate_npc") {
            val source = it.args.resolve(npcs) ?: return@onNpcQueueWithArgs
            npc.combatDefaultRetaliate(source, interactions)
        }
    }
}

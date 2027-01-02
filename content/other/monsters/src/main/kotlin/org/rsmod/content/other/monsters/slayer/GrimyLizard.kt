package org.rsmod.content.other.monsters.slayer

import jakarta.inject.Inject
import org.rsmod.api.combat.commons.CombatEffects
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onPlayerHit
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.NpcList
import org.rsmod.game.entity.npc.NpcStateEvents
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class GrimyLizard
@Inject
constructor(private val npcList: NpcList, private val random: GameRandom) : PluginScript() {
    override fun ScriptContext.startup() {
        onEvent<NpcStateEvents.Create> { npc.setFlatArmour() }
        onEvent<NpcStateEvents.Respawn> { npc.setFlatArmour() }
        onPlayerHit {
            if (!hit.isFromNpc || hit.damage == 0) return@onPlayerHit
            if (hit.resolveNpcSource(npcList)?.isGrimyLizard != true) return@onPlayerHit
            if (random.of(POISON_ODDS) == 0) CombatEffects.poison(player, POISON_DAMAGE)
        }
    }

    private fun Npc.setFlatArmour() {
        if (isGrimyLizard) vars["varn.flat_armour"] = FLAT_ARMOUR
    }

    private val Npc.isGrimyLizard: Boolean
        get() = type.internalName == "npc.grimy_lizard"

    private companion object {
        private const val FLAT_ARMOUR = -2
        private const val POISON_DAMAGE = 3

        // UNVERIFIED: the wiki's odds for poisoned melee weapons, one in four.
        private const val POISON_ODDS = 4
    }
}

package org.rsmod.content.minigames.pyramidplunder

import jakarta.inject.Inject
import org.rsmod.api.combat.commons.CombatEffects
import org.rsmod.api.combat.commons.npc.NpcAttackHook
import org.rsmod.api.random.GameRandom
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player

/** Protection prayers stop the swarm's damage but not its poison, so this ignores the hit. */
internal class ScarabSwarmPoison @Inject constructor(private val random: GameRandom) :
    NpcAttackHook {
    override fun onAttack(npc: Npc, target: Player) {
        if (!npc.type.isType(PlunderMonsters.SCARAB_SWARM)) return
        if (random.of(POISON_ODDS) == 0) CombatEffects.poison(target, POISON_DAMAGE)
    }

    private companion object {
        // UNVERIFIED: the swarm's own odds are not documented; one in four is the melee default.
        const val POISON_ODDS = 4
        const val POISON_DAMAGE = 3
    }
}

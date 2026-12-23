package org.rsmod.api.npc.aggression

import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player

/** Lets content spare players from npcs that would otherwise attack them on sight. */
public fun interface NpcAggressionHook {
    public fun ignores(npc: Npc, player: Player): Boolean
}

package org.rsmod.api.death

import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj

/** Items that hold others, and what becomes of their contents on death. */
public interface PlayerDeathStorageHook {
    /**
     * Empties a storage item's contents, for the "Always empty ... on death" settings: with one on,
     * or on a PvP death, the contents go with the death's lost items even when the storage item
     * itself is kept. Returns what was taken out, or nothing to leave the contents in the storage
     * item.
     *
     * TODO(content): [system:rune_pouch] `varbit.emptyondeath_runepouch`.
     * TODO(content): [system:essence_pouch] `varbit.emptyondeath_essencepouch`.
     * TODO(content): [system:bolt_pouch] `varbit.emptyondeath_boltpouch`.
     * TODO(content): [system:herb_sack] `varbit.emptyondeath_herbsack`.
     * TODO(content): [system:seed_box] `varbit.emptyondeath_seedbox`.
     */
    public fun empty(player: Player, isPvpDeath: Boolean): List<InvObj> = emptyList()

    /**
     * Takes what can never be kept out of [carried], before the protected items are picked, and
     * returns what falls to the ground for it, even where a gravestone holds the other lost items.
     * The Items Kept on Death screen asks as well, so this must not touch the player's own
     * inventories.
     */
    public fun takeLost(carried: MutableList<InvObj>, context: PlayerDeathContext): List<InvObj> =
        emptyList()
}

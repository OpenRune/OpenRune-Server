package org.rsmod.content.skills.construction

import dev.openrune.ServerCacheManager
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.table.construction.ConstructionDummyKindRow
import org.rsmod.game.entity.Player

/** What an ornate combat dummy can be swapped to. */
internal object PohDummyKinds {
    const val BUILT_LOC = "loc.poh_combat_dummy_upgraded_1_undead"

    val kinds: List<ConstructionDummyKindRow> =
        ConstructionDummyKindRow.all().sortedBy { it.option }

    fun shown(player: Player): ConstructionDummyKindRow =
        kinds.getOrNull(player.vars[CURRENT]) ?: kinds.first()

    fun show(player: Player, kind: ConstructionDummyKindRow) {
        VarPlayerIntMapSetter.set(player, CURRENT, kind.option)
    }

    fun isUnlocked(player: Player, kind: ConstructionDummyKindRow): Boolean {
        val varbit = kind.unlocked?.let(ServerCacheManager::getVarbit) ?: return true
        return player.vars[varbit] == 1
    }

    fun unlock(player: Player, kind: ConstructionDummyKindRow) {
        val varbit = kind.unlocked?.let(ServerCacheManager::getVarbit) ?: return
        VarPlayerIntMapSetter.set(player, varbit, 1)
    }

    fun costOf(kind: ConstructionDummyKindRow): String =
        kind.cost.joinToString(" or ") { "${kind.costCount} x ${it.name}" }

    private const val CURRENT = "varbit.poh_dummy_current"
}

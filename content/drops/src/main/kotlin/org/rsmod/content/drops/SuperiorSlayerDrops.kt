package org.rsmod.content.drops

import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.config.refs.BaseParams
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.random.GameRandom
import org.rsmod.content.slayer.requirements.SlayerLevelGate
import org.rsmod.game.entity.Npc

private const val ITEMS_PER_KILL = 3

internal fun Npc.isSuperior(): Boolean = type.hasParam(BaseParams.slayer_superior_form)

/**
 * A superior drops three items: rolls on its lesser counterpart's table, of which a unique replaces
 * one.
 */
@Singleton
public class SuperiorSlayerDrops @Inject constructor(private val random: GameRandom) {
    public fun rollUnique(npc: Npc): DropRollItem? {
        if (!npc.isSuperior()) {
            return null
        }
        val obj =
            when (random.of(uniqueTableRate(SlayerLevelGate.required(npc)))) {
                0 -> rollFirstTable()
                1 -> if (random.of(8) == 0) "obj.slayer_eternal_gem" else null
                else -> null
            }
        return obj?.let { DropRollItem(it, 1) }
    }

    public fun itemRolls(npc: Npc, unique: DropRollItem?): Int =
        when {
            !npc.isSuperior() -> 1
            unique == null -> ITEMS_PER_KILL
            else -> ITEMS_PER_KILL - 1
        }

    private fun rollFirstTable(): String =
        when (random.of(16)) {
            in 0..1 -> "obj.imbued_heart"
            in 2..8 -> "obj.mist_battlestaff"
            else -> "obj.dust_battlestaff"
        }

    internal companion object {
        /** One in this many superiors rolls the first unique table, and as many the second. */
        fun uniqueTableRate(slayerLevel: Int): Int =
            200 - (slayerLevel + 55) * (slayerLevel + 55) / 125
    }
}

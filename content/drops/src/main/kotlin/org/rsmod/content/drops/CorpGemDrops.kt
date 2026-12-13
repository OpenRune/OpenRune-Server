package org.rsmod.content.drops

import dtx.core.ArgMap
import dtx.core.with
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.KillRollContext
import org.rsmod.api.droptable.NpcKillExtraDrops
import org.rsmod.api.droptable.toDropList
import org.rsmod.api.random.GameRandom
import org.rsmod.content.drops.tables.shared.SharedDropTables
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player

/**
 * Corporeal Beast's gem roll is a separate 12/512 roll that rolls the gem table ten times, rather
 * than a single entry in the 512 main table. The main table keeps a 12-weight nothing entry in its
 * place so every other weight and its probability stay unchanged.
 */
@Singleton
class CorpGemDrops
@Inject
constructor(private val random: GameRandom, private val areaChecker: AreaChecker) :
    NpcKillExtraDrops {
    override fun drops(player: Player, npc: Npc): List<DropRollItem> {
        if (!npc.type.isType(CORP_BEAST)) return emptyList()
        if (random.of(GEM_ROLL_DENOMINATOR) >= GEM_ROLL_NUMERATOR) return emptyList()
        val args = ArgMap(KillRollContext.npc with npc, KillRollContext.areaChecker with areaChecker)
        return buildList {
            repeat(GEM_ROLLS) { addAll(SharedDropTables.gem.roll(player, args).toDropList()) }
        }
    }

    private companion object {
        private const val CORP_BEAST = "npc.corp_beast"
        private const val GEM_ROLL_NUMERATOR = 12
        private const val GEM_ROLL_DENOMINATOR = 512
        private const val GEM_ROLLS = 10
    }
}

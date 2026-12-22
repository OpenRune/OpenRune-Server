package org.rsmod.content.skills.mining.drops

import dtx.core.ArgMap
import dtx.core.RollResult
import dtx.core.flatten
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.content.skills.mining.MiningEquipment.wearingChargedGlory
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.type.getInvObj

/** The outcome of the gem roll made before every mining attempt. */
sealed interface GemPreRoll {
    data object KeepOre : GemPreRoll

    data object SkipOre : GemPreRoll

    data class Gem(val item: String) : GemPreRoll
}

object RandomGems {
    fun roll(player: Player): GemPreRoll {
        val table =
            if (player.wearingChargedGlory()) {
                MiningGemDropTables.randomGemGlory
            } else {
                MiningGemDropTables.randomGem
            }
        return when (val result = table.roll(player, ArgMap()).flatten()) {
            is RollResult.Nothing -> GemPreRoll.KeepOre
            is RollResult.Single -> interpret(result.result)
            is RollResult.ListOf ->
                result.results.map(::interpret).firstOrNull { it != GemPreRoll.KeepOre }
                    ?: GemPreRoll.KeepOre
        }
    }

    fun foundMessage(gem: String): String {
        val name = getInvObj(InvObj(gem)).name.removePrefix("Uncut ")
        val article = if (name.first().lowercaseChar() in "aeiou") "an" else "a"
        return "You just found $article ${name.replaceFirstChar(Char::uppercase)}!"
    }

    private fun interpret(drop: DropRollItem): GemPreRoll =
        when {
            drop.obj == MiningGemDropTables.KEEP_ORE -> GemPreRoll.KeepOre
            drop.isNothing || drop.obj.isEmpty() -> GemPreRoll.SkipOre
            else -> GemPreRoll.Gem(drop.obj)
        }
}

package org.rsmod.content.skills.hunter

import org.rsmod.api.table.hunter.HunterOutfitRow
import org.rsmod.game.entity.Player

object GuildHunterOutfit {
    private const val BANK = "inv.bank"
    private val ROW = HunterOutfitRow.getRow("dbrow.hunter_outfit")
    private val PIECES: List<Pair<String, Int>> = ROW.pieces.map { it.internalName }.zip(ROW.bonusTenths)
    internal val PIECE_NAMES: List<String> = PIECES.map { it.first }
    private val SET_BONUS: Int get() = ROW.setBonusTenths

    private fun owns(player: Player, obj: String): Boolean =
        obj in player.worn || obj in player.inv || (player.invMap[BANK]?.let { obj in it } ?: false)

    internal fun catchBonusTenths(player: Player): Int {
        val worn = PIECES.filter { (obj, _) -> obj in player.worn }
        if (worn.isEmpty()) return 0
        // UNVERIFIED: the set's bonus with one piece worn and all owned (the wiki says it of rumours alone)
        val set = if (PIECES.all { (obj, _) -> owns(player, obj) }) SET_BONUS else 0
        return worn.sumOf { it.second } + set
    }

    internal fun partBonusPermille(player: Player): Int = catchBonusTenths(player) * 2

    internal fun wearsFullSet(player: Player): Boolean = PIECES.all { (obj, _) -> obj in player.worn }

    // UNVERIFIED: the bonus multiplies the chance (the wiki: unknown whether it adds or multiplies)
    internal fun applyTo(chance256: Int, player: Player): Int = chance256 * (1000 + catchBonusTenths(player)) / 1000
}

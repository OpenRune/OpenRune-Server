package org.rsmod.content.travel.jewellery

import dev.openrune.types.ItemServerType
import org.rsmod.api.invtx.HeldStacks
import org.rsmod.api.invtx.InvGain
import org.rsmod.api.invtx.invConsumeAndAdd
import org.rsmod.api.table.TeleportJewelleryPiecesRow
import org.rsmod.game.entity.Player

/** Moves the charges of the teleport jewellery a player carries into as few pieces as possible. */
class JewelleryCombiner {
    enum class Result {
        Done,
        Nothing,

        /** Nothing to combine, but some of it could be charged at the Fountain of Rune. */
        NeedsFountain,
        ShortOfSpace,
    }

    private val kinds: List<TeleportJewelleryPiecesRow> by lazy {
        TeleportJewelleryPiecesRow.all().filter { it.eternal != true }
    }

    fun combineAll(player: Player): Result {
        val results = kinds.map { player.combine(it) }
        return when {
            Result.ShortOfSpace in results -> Result.ShortOfSpace
            Result.Done in results -> Result.Done
            kinds.any { it.spent != null && player.carries(it) } -> Result.NeedsFountain
            else -> Result.Nothing
        }
    }

    private fun Player.carries(kind: TeleportJewelleryPiecesRow): Boolean =
        kind.charged.any { HeldStacks(inv, it).total > 0 }

    private fun Player.combine(kind: TeleportJewelleryPiecesRow): Result {
        val limit = kind.combineLimit ?: kind.charged.size
        val byCharges = kind.charged.reversed().take(limit)
        val held = byCharges.map { HeldStacks(inv, it) }

        val pieces = held.sumOf { it.total }
        val charges = held.withIndex().sumOf { (index, stacks) -> (index + 1) * stacks.total }
        val full = charges / limit
        val remainder = (charges % limit).toInt()
        val alreadyCombined =
            held.withIndex().all { (index, stacks) ->
                val wanted =
                    when (index + 1) {
                        limit -> full
                        remainder -> 1L
                        else -> 0L
                    }
                stacks.total == wanted
            }
        if (alreadyCombined) {
            return Result.Nothing
        }

        val drained = pieces - full - if (remainder > 0) 1 else 0
        val outputs =
            listOfNotNull(
                if (full > 0) byCharges.last() to full else null,
                if (remainder > 0) byCharges[remainder - 1] to 1L else null,
                kind.spent?.takeIf { drained > 0 }?.let { it to drained },
            )
        if (outputs.any { (_, count) -> count > Int.MAX_VALUE }) {
            return Result.ShortOfSpace
        }
        val noted = held.any { it.noted > 0 }
        val gains = outputs.map { (type, count) -> InvGain(type.idAs(noted), count.toInt()) }
        val main = gains.first()
        val result =
            invConsumeAndAdd(
                inv,
                held.flatMap { it.costs(it.total) },
                main.obj,
                main.count,
                gains.drop(1),
            )
        return if (result.success) Result.Done else Result.ShortOfSpace
    }

    private fun ItemServerType.idAs(noted: Boolean): Int = if (noted && canCert) certlink else id
}

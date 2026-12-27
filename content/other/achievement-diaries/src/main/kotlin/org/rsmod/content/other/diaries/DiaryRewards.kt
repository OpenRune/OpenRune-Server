package org.rsmod.content.other.diaries

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.invtx.invDel
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.game.entity.Player

class DiaryRewards @Inject constructor(private val diaries: Diaries) {
    sealed class Claim {
        data class Tier(val name: String, val reward: String, val isUpgrade: Boolean) : Claim()

        data object Replacement : Claim()

        data object NoSpace : Claim()

        data object Nothing : Claim()
    }

    /**
     * Gives the lowest unclaimed tier whose tasks are done, as long as every tier under it has been
     * claimed. The item is an upgrade, so the lower tiers' items are taken back. With none due, hands
     * back the best claimed item if the player no longer has it.
     */
    fun claim(player: Player, diary: Diary): Claim {
        val next = diary.tiers.firstOrNull { !it.isClaimed(player) }
        if (next != null && next.isComplete(player)) {
            if (player.inv.freeSpace() < REWARD_SLOTS) {
                return Claim.NoSpace
            }
            VarPlayerIntMapSetter.set(player, next.source.claimed, 1)
            diary.tiers.takeWhile { it !== next }.forEach { player.takeBack(it.source.reward) }
            player.invAdd(player.inv, next.source.reward)
            player.invAdd(player.inv, next.source.lamp)
            val isUpgrade = next !== diary.tiers.first()
            return Claim.Tier(next.name, next.source.reward, isUpgrade)
        }
        val best = diary.tiers.takeWhile { it.isClaimed(player) }.lastOrNull()
        if (best == null || player.owns(best.source.reward)) {
            return Claim.Nothing
        }
        if (player.inv.freeSpace() == 0) {
            return Claim.NoSpace
        }
        player.invAdd(player.inv, best.source.reward)
        return Claim.Replacement
    }

    fun lost(player: Player, diary: Diary): String? =
        diary.tiers
            .takeWhile { it.isClaimed(player) }
            .lastOrNull()
            ?.source
            ?.reward
            ?.takeUnless { player.owns(it) }

    private fun Player.takeBack(obj: String) {
        val wasWorn = obj in worn
        for (held in listOfNotNull(inv, worn, invMap[BANK])) {
            val count = held.count(obj)
            if (count > 0) {
                invDel(held, obj, count)
            }
        }
        if (wasWorn) {
            rebuildAppearance()
        }
    }

    private fun Player.owns(obj: String): Boolean =
        obj in inv || obj in worn || invMap[BANK]?.let { obj in it } == true

    suspend fun Dialogue.claimDiaryRewards(taskmaster: String) {
        val diary = diaries.all.first { it.taskmaster == taskmaster }
        val name = diary.name
        when (val claim = claim(player, diary)) {
            is Claim.Tier ->
                chatNpc(
                    happy,
                    "Well done! You've finished all of the ${claim.name} tasks in the $name " +
                        "diary. " +
                        if (claim.isUpgrade) {
                            "I've upgraded your ${itemName(claim.reward)} for you."
                        } else {
                            "Here's your reward, and a lamp to go with it."
                        },
                )
            Claim.Replacement ->
                chatNpc(happy, "Lost it, did you? Here's another. Take better care of it!")
            Claim.NoSpace ->
                chatNpc(neutral, "You don't have enough room, make some space and come back.")
            Claim.Nothing ->
                chatNpc(
                    neutral,
                    "I've nothing for you at the moment. Finish every task of the next tier in " +
                        "the $name diary, then come back to me.",
                )
        }
    }

    fun itemName(obj: String): String =
        checkNotNull(ServerCacheManager.getItem(obj)).name.trimEnd { it.isDigit() || it == ' ' }

    private companion object {
        const val BANK = "inv.bank"
        const val REWARD_SLOTS = 2
    }
}

package org.rsmod.content.other.diaries.perks

import org.rsmod.game.entity.Player

/** Diary perks start once the tier's reward has been claimed from its taskmaster. */
internal val ARDOUGNE_CLAIMED =
    listOf(
        "varbit.ardougne_easy_reward",
        "varbit.ardougne_medium_reward",
        "varbit.ardougne_hard_reward",
        "varbit.ardougne_elite_reward",
    )
internal val KANDARIN_CLAIMED =
    listOf(
        "varbit.kandarin_easy_reward",
        "varbit.kandarin_medium_reward",
        "varbit.kandarin_hard_reward",
        "varbit.kandarin_elite_reward",
    )
internal val KOUREND_CLAIMED =
    listOf(
        "varbit.kourend_easy_reward",
        "varbit.kourend_medium_reward",
        "varbit.kourend_hard_reward",
        "varbit.kourend_elite_reward",
    )
internal val MORYTANIA_CLAIMED =
    listOf(
        "varbit.morytania_easy_reward",
        "varbit.morytania_medium_reward",
        "varbit.morytania_hard_reward",
        "varbit.morytania_elite_reward",
    )
internal val VARROCK_CLAIMED =
    listOf(
        "varbit.varrock_easy_reward",
        "varbit.varrock_medium_reward",
        "varbit.varrock_hard_reward",
        "varbit.varrock_elite_reward",
    )
internal val WESTERN_CLAIMED =
    listOf(
        "varbit.western_easy_reward",
        "varbit.western_medium_reward",
        "varbit.western_hard_reward",
        "varbit.western_elite_reward",
    )
internal val WILDERNESS_CLAIMED =
    listOf(
        "varbit.wilderness_easy_reward",
        "varbit.wilderness_medium_reward",
        "varbit.wilderness_hard_reward",
        "varbit.wilderness_elite_reward",
    )

internal fun Player.claimedTiers(claimed: List<String>): Int =
    claimed.indexOfLast { vars[it] != 0 } + 1

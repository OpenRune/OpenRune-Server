package org.rsmod.api.droptable

import dtx.core.RollResult
import dtx.core.flatten
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.random.GameRandom
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player

public data class DropRollItem(
    public val obj: String,
    public val count: IntRange,
    public val countChoices: List<Int>? = null,
    public val condition: (Player) -> Boolean = { true },
    public val killCondition: ((Player, Npc, AreaChecker) -> Boolean)? = null,
    public val transformObj: (Player) -> String? = { null },
    public val bonusDrops: List<DropRollItem> = emptyList(),
    public val isNothing: Boolean = false,
    public val clue: ClueTier? = null,
    /** Ticks on the ground, when the item does not follow the usual drop duration. */
    public val duration: Int? = null,
    /** Only ever visible to the receiver, instead of turning public after a minute. */
    public val keepPrivate: Boolean = false,
) {
    public constructor(
        obj: String,
        count: Int,
        condition: (Player) -> Boolean = { true },
        killCondition: ((Player, Npc, AreaChecker) -> Boolean)? = null,
        transformObj: (Player) -> String? = { null },
        bonusDrops: List<DropRollItem> = emptyList(),
        isNothing: Boolean = false,
    ) : this(
        obj = obj,
        count = count..count,
        countChoices = null,
        condition = condition,
        killCondition = killCondition,
        transformObj = transformObj,
        bonusDrops = bonusDrops,
        isNothing = isNothing,
    )

    public constructor(
        obj: String,
        count: Int,
        countMax: Int?,
        condition: (Player) -> Boolean = { true },
        killCondition: ((Player, Npc, AreaChecker) -> Boolean)? = null,
        transformObj: (Player) -> String? = { null },
        bonusDrops: List<DropRollItem> = emptyList(),
        isNothing: Boolean = false,
    ) : this(
        obj = obj,
        count = if (countMax != null && countMax > count) count..countMax else count..count,
        countChoices = null,
        condition = condition,
        killCondition = killCondition,
        transformObj = transformObj,
        bonusDrops = bonusDrops,
        isNothing = isNothing,
    )
}

public fun DropRollItem.rollCount(random: GameRandom): Int {
    countChoices?.let { choices ->
        require(choices.isNotEmpty()) { "Drop count choices must not be empty." }
        return choices[random.of(choices.size)]
    }
    if (count.first == count.last) {
        return count.first
    }
    return random.of(count.first, count.last)
}

public fun RollResult<DropRollItem>.toDropList(): List<DropRollItem> =
    when (val result = flatten()) {
        is RollResult.Nothing -> emptyList()
        is RollResult.Single -> listOf(result.result)
        is RollResult.ListOf -> result.results
    }

public fun nothingDrop(
    includeWhen: (Player) -> Boolean = { player -> !player.wearingRingOfWealth() },
): DropRollItem =
    DropRollItem(
        obj = "",
        count = 1,
        isNothing = true,
        condition = includeWhen,
    )

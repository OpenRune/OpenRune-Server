package org.rsmod.game.stat

import dev.openrune.types.StatType

/** [level] and [totalLevel] are as they were right after this advance, before any later one. */
public data class StatAdvance(
    val stat: StatType,
    val previousLevel: Int,
    val level: Int,
    val totalLevel: Int,
)

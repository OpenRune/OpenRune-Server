package org.rsmod.content.slayer.core

import dev.openrune.types.StatType
import org.rsmod.api.table.Tuple2

internal inline fun meetsTaskStatRequirements(
    mandatory: List<Tuple2<Int, StatType>>,
    alternatives: List<Tuple2<Int, StatType>>,
    statLevel: (StatType) -> Int,
): Boolean =
    mandatory.all { (level, stat) -> statLevel(stat) >= level } &&
        (alternatives.isEmpty() || alternatives.any { (level, stat) -> statLevel(stat) >= level })

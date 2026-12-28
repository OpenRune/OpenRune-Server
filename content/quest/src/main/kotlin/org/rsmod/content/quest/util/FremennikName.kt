package org.rsmod.content.quest.util

import org.rsmod.api.enums.FremennikNameEnums.fremennik_name_prefixes
import org.rsmod.api.enums.FremennikNameEnums.fremennik_name_suffixes
import org.rsmod.game.entity.Player

private const val NAME_PARTS = 16

/**
 * What the Fremennik call the player. The Fremennik Trials, which hands out a random one, isn't
 * built, so each account always gets the same name out of the 256 possible.
 */
public val Player.fremennikName: String
    get() {
        val id = (uuid ?: 0L).mod(NAME_PARTS * NAME_PARTS)
        val prefix = fremennik_name_prefixes.getValue(id % NAME_PARTS)
        val suffix = fremennik_name_suffixes.getValue(id / NAME_PARTS)
        return prefix + suffix
    }

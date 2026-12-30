package org.rsmod.content.drops

import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.area.checker.isInWilderness
import org.rsmod.api.area.checker.isInWildernessBasic
import org.rsmod.api.droptable.wearingImbuedRingOfWealth
import org.rsmod.game.entity.Player

public fun Player.hasWildernessClueBoost(areaChecker: AreaChecker): Boolean =
    wearingImbuedRingOfWealth() && coords.isInWilderness(areaChecker)

public fun Player.hasWildernessClueBoost(): Boolean =
    wearingImbuedRingOfWealth() && coords.isInWildernessBasic()

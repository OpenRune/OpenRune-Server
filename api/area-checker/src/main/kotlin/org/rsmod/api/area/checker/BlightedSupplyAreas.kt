package org.rsmod.api.area.checker

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

public object BlightedSupplyAreas {
    // TODO: Allow blighted supplies in Mage Arena bank, PvP worlds, Castle Wars, Clan Wars and Soul Wars.
    public val NAMES: List<String> = listOf("area.wilderness", "area.ferox_enclave")

    public fun contains(checker: AreaChecker, coords: CoordGrid): Boolean =
        NAMES.any { checker.inArea(it, coords) }

    public fun isActiveFor(player: Player): Boolean =
        NAMES.any { player.activeAreas.contains(it.asRSCM(RSCMType.AREA).toShort()) }
}

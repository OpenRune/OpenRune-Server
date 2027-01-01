package org.rsmod.content.skills.construction.rooms

import jakarta.inject.Inject
import org.rsmod.api.area.checker.isInWildernessBasic
import org.rsmod.api.death.PlayerRespawnPoint
import org.rsmod.api.table.construction.ConstructionPortalDestinationRow
import org.rsmod.content.skills.construction.PohNexus
import org.rsmod.content.skills.construction.PohNexusTeleports
import org.rsmod.content.skills.construction.PohPortalDestinations
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

/** Where the greater magic cage can send those inside: wherever a portal of the house leads. */
internal class CageDestinations @Inject constructor(private val respawnPoint: PlayerRespawnPoint) {
    fun of(host: Player): List<ConstructionPortalDestinationRow> {
        val portals = PohPortalDestinations.ofHouse(host)
        val nexus =
            PohNexus.saved(host).teleports.mapNotNull {
                PohNexusTeleports[PohNexus.baseId(it)]?.destination
            }
        return (portals + nexus)
            .distinctBy { it.rowId }
            .filterNot { landing(host, it).isInWildernessBasic() }
    }

    fun landing(guest: Player, destination: ConstructionPortalDestinationRow): CoordGrid =
        PohPortalDestinations.landing(guest, destination, respawnPoint)
}

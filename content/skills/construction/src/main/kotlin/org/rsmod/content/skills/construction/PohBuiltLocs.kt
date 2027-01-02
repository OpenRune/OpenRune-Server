package org.rsmod.content.skills.construction

import dev.openrune.types.ObjectServerType
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.table.FurnitureRow
import org.rsmod.content.skills.construction.rooms.PohLocResolver
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.LocInfo

/** Resolves furniture to the loc standing in [Player]'s house, including any state it carries. */
internal object PohBuiltLocs {
    fun resolve(player: Player, key: String, furniture: FurnitureRow): ObjectServerType? {
        val base = PohDefinitions.resolveBuiltLoc(furniture) ?: return null
        if (base.internalName == PohBossDisplays.BLANK_DISPLAY) {
            return PohBossDisplays.shown(player)?.display ?: base
        }
        if (base.internalName == PohTopiary.PLAIN_BUSH) {
            return PohTopiary.shape(player)?.topiary ?: base
        }
        if (base.internalName == PohDummyKinds.BUILT_LOC) return PohDummyKinds.shown(player).loc
        val amulet = PohMountedAmulet.entries.firstOrNull { it.plainLoc == base.internalName }
        if (amulet != null) return PohLocResolver.resolveLocType(amulet.shownLoc(player))
        PohStyledFurniture.styled(player, key, base)?.let { return it }
        val destination = PohPortalDestinations.get(player, key) ?: return base
        return PohPortalDestinations.portalLoc(base, destination) ?: base
    }
}

/** Takes away a built [loc] together with the marker of the room's template it uncovers. */
internal fun LocRepository.delBuilt(loc: LocInfo, duration: Int) {
    del(loc, duration)
    findAll(loc.coords)
        .filter { it.layer == loc.layer && PohInstance.isMarker(it) }
        .toList()
        .forEach { del(it, Int.MAX_VALUE) }
}

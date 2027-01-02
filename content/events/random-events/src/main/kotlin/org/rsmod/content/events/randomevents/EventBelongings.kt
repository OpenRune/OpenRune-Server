package org.rsmod.content.events.randomevents

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.invtx.invDel
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.game.entity.Player
import org.rsmod.game.obj.Obj
import org.rsmod.game.region.Region
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Sorts out what is left when an event room ends. Items that belong to the event stay behind, and
 * everything else the player left on the ground goes back to them.
 */
@Singleton
class EventBelongings @Inject constructor(private val objRepo: ObjRepository) : PluginScript() {
    override fun ScriptContext.startup() {
        // A save made inside a room, before a crash, still holds the items of that event.
        onPlayerLogin { removeEventItems(player) }
    }

    fun removeEventItems(player: Player) {
        for (item in EVENT_ITEMS) {
            for (inv in listOfNotNull(player.inv, player.invMap[BANK])) {
                val count = inv.count(item)
                if (count > 0) player.invDel(inv, item, count)
            }
        }
    }

    /**
     * Empties the ground of [region], which would otherwise show up in the next room that gets the
     * same place. The player's own items go to the inventory, or to [returnTile] when it is full.
     */
    fun clearGround(player: Player, region: Region, returnTile: CoordGrid) {
        val eventItems = EVENT_ITEMS.map { it.asRSCM(RSCMType.OBJ) }.toSet()
        for (zone in region.toZoneList()) {
            for (obj in objRepo.findAll(zone).toList()) {
                val owned = obj.receiverId == player.observerUUID && obj.type !in eventItems
                if (!objRepo.del(obj, Int.MAX_VALUE) || !owned) continue
                if (player.invAdd(player.inv, obj.type, obj.count).success) continue
                objRepo.add(
                    Obj(returnTile, obj.entity, obj.creationCycle, obj.receiverId, obj.ownerId),
                    RandomEvents.FULL_INV_DROP_TICKS,
                )
            }
        }
    }

    companion object {
        private const val BANK = "inv.bank"
        val EVENT_ITEMS =
            GravediggerRandomEvent.COFFINS +
                ForesterRandomEvent.CARCASSES +
                EvilBobRandomEvent.ISLAND_ITEMS +
                PrisonPeteRandomEvent.KEY
    }
}

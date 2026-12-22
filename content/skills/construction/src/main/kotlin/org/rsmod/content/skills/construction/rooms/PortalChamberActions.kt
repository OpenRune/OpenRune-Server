package org.rsmod.content.skills.construction.rooms

import jakarta.inject.Inject
import org.rsmod.api.attr.AttributeKey
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.baseMagicLvl
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.content.skills.construction.PohInstance
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class PortalChamberActions
@Inject
constructor(private val pohInstance: PohInstance) : PluginScript() {

    override fun ScriptContext.startup() {
        for (focusName in FOCUS_LOC_NAMES) {
            PohLocResolver.resolveLocId(focusName)?.let { id ->
                onProtectedEvent<LocEvents.Op1>(id) { focusInteract() }
            }
        }

        for ((slot, prefixes) in PORTAL_SLOT_PREFIXES) {
            for (prefix in prefixes) {
                for (id in PohLocResolver.resolveLocIds(prefix)) {
                    onProtectedEvent<LocEvents.Op1>(id) { portalEnter(slot) }
                }
            }
        }
    }

    private suspend fun ProtectedAccess.focusInteract() {
        val destinations = getDestinationMap(player)
        val slot = pickPortalSlot(destinations)
        if (slot < 0) return
        val destIndex = pickDestination()
        if (destIndex < 0) return
        val slotKey = slot.toString()
        destinations[slotKey] = destIndex
        player.attr[POH_PORTAL_DESTINATIONS_ATTR] = destinations
        val dest = DESTINATIONS[destIndex]
        mes("The portal now leads to ${dest.name}.")
    }

    private suspend fun ProtectedAccess.pickPortalSlot(destinations: MutableMap<String, Int>): Int {
        fun slotLabel(slot: Int): String {
            val idx = destinations[slot.toString()]
            return if (idx != null) "Portal $slot: ${DESTINATIONS[idx].name}" else "Portal $slot: Not focused"
        }
        return choice3(
            slotLabel(1), 1,
            slotLabel(2), 2,
            slotLabel(3), 3,
            title = "Which portal to focus?",
        )
    }

    private suspend fun ProtectedAccess.pickDestination(): Int {
        val page1 = choice5(
            DESTINATIONS[0].name, 0,
            DESTINATIONS[1].name, 1,
            DESTINATIONS[2].name, 2,
            DESTINATIONS[3].name, 3,
            "More options...", PAGE2_SENTINEL,
            title = "Choose a destination...",
        )
        if (page1 != PAGE2_SENTINEL) return page1
        val page2 = choice5(
            DESTINATIONS[4].name, 4,
            DESTINATIONS[5].name, 5,
            DESTINATIONS[6].name, 6,
            DESTINATIONS[7].name, 7,
            "More options...", PAGE3_SENTINEL,
            title = "Choose a destination...",
        )
        if (page2 != PAGE3_SENTINEL) return page2
        return choice3(
            DESTINATIONS[8].name, 8,
            DESTINATIONS[9].name, 9,
            DESTINATIONS[10].name, 10,
            title = "Choose a destination...",
        )
    }

    private suspend fun ProtectedAccess.portalEnter(slot: Int) {
        val destinations = getDestinationMap(player)
        val destIndex = destinations[slot.toString()]
        if (destIndex == null) {
            mes("This portal has not been focused.")
            return
        }
        val dest = DESTINATIONS[destIndex]
        if (player.baseMagicLvl < dest.magicLevel) {
            mes("You need a Magic level of ${dest.magicLevel} to use this portal.")
            return
        }
        teleport(dest.coords)
        // Leaving by portal has to drop the house session, or re-entry treats the player's
        // overworld position as a house-relative offset.
        pohInstance.clearRegion(player)
    }

    private fun getDestinationMap(player: Player): MutableMap<String, Int> {
        return player.attr.getOrPut(POH_PORTAL_DESTINATIONS_ATTR) { mutableMapOf() }
    }

    private data class PortalDest(val name: String, val coords: CoordGrid, val magicLevel: Int)

    companion object {
        val POH_PORTAL_DESTINATIONS_ATTR =
            AttributeKey<MutableMap<String, Int>>(persistenceKey = "poh_portal_destinations")

        private const val PAGE2_SENTINEL = -2
        private const val PAGE3_SENTINEL = -3

        private val FOCUS_LOC_NAMES = listOf(
            "loc.poh_teleport_focus_1",
            "loc.poh_teleport_focus_2",
            "loc.poh_scrying_pool",
        )

        private val PORTAL_SLOT_PREFIXES: Map<Int, List<String>> = mapOf(
            1 to listOf("loc.poh_portal_teak_1_", "loc.poh_portal_mag_1_", "loc.poh_portal_marble_1_"),
            2 to listOf("loc.poh_portal_teak_2_", "loc.poh_portal_mag_2_", "loc.poh_portal_marble_2_"),
            3 to listOf("loc.poh_portal_teak_3_", "loc.poh_portal_mag_3_", "loc.poh_portal_marble_3_"),
        )

        private val DESTINATIONS = listOf(
            PortalDest("Varrock", CoordGrid(3213, 3423, 0), 25),
            PortalDest("Lumbridge", CoordGrid(3222, 3218, 0), 31),
            PortalDest("Falador", CoordGrid(2965, 3378, 0), 37),
            PortalDest("Camelot", CoordGrid(2757, 3479, 0), 45),
            PortalDest("Ardougne", CoordGrid(2661, 3306, 0), 51),
            PortalDest("Watchtower", CoordGrid(2547, 3112, 2), 58),
            PortalDest("Kharyrll", CoordGrid(3492, 3471, 0), 66),
            PortalDest("Lunar Isle", CoordGrid(2112, 3915, 0), 69),
            PortalDest("Kourend", CoordGrid(1643, 3673, 0), 69),
            PortalDest("Annakarl", CoordGrid(3288, 3886, 0), 90),
            PortalDest("Senntisten", CoordGrid(3348, 3346, 0), 60),
        )
    }
}

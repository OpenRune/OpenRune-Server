package org.rsmod.content.skills.construction.rooms

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.player.output.ClientScripts
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onIfClose
import org.rsmod.api.player.ui.ifSetEvents
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.script.onProtectedEvent
import jakarta.inject.Inject
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.content.skills.construction.PohInstance
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class AchievementGalleryActions
@Inject
constructor(private val pohInstance: PohInstance) : PluginScript() {

    private var Player.spellbook: Int by intVarBit("varbit.spellbook")

    override fun ScriptContext.startup() {
        PohLocResolver.resolveLocId("loc.poh_altar_ancient")?.let { id ->
            onProtectedEvent<LocEvents.Op1>(id) { switchAncient() }
        }
        PohLocResolver.resolveLocId("loc.poh_altar_lunar")?.let { id ->
            onProtectedEvent<LocEvents.Op1>(id) { switchLunar() }
        }
        PohLocResolver.resolveLocId("loc.poh_altar_dark")?.let { id ->
            onProtectedEvent<LocEvents.Op1>(id) { switchArceuus() }
        }
        PohLocResolver.resolveLocId("loc.poh_altar_occult")?.let { id ->
            onProtectedEvent<LocEvents.Op1>(id) { switchOccult() }
        }

        val boxTierMap = mutableMapOf<Int, Int>()
        for ((prefix, tier) in JEWELLERY_BOX_TIERS) {
            for (id in PohLocResolver.resolveLocIds(prefix)) {
                boxTierMap[id] = tier
            }
        }
        for ((id, tier) in boxTierMap) {
            onProtectedEvent<LocEvents.Op2>(id) { openJewelleryBox(tier) }
        }

        onIfClose("interface.poh_jewellery_box") {
            ClientScripts.chatDefaultRestoreInput(player)
        }

        for (id in PohLocResolver.resolveLocIds("poh_adventure_log")) {
            onProtectedEvent<LocEvents.Op1>(id) { mes("You read the adventure log...") }
        }

        PohLocResolver.resolveLocId("loc.poh_boss_display")?.let { id ->
            onProtectedEvent<LocEvents.Op1>(id) { admire("An impressive display of your conquests.") }
        }

        PohLocResolver.resolveLocId("loc.poh_quest_list")?.let { id ->
            onProtectedEvent<LocEvents.Op1>(id) { mes("A list of your completed quests.") }
        }

        PohLocResolver.resolveLocId("loc.poh_cape_hanger")?.let { id ->
            onProtectedEvent<LocEvents.Op1>(id) { admire("A fine display of your achievement capes.") }
        }

        PohLocResolver.resolveLocId("loc.poh_mounted_emblem")?.let { id ->
            onProtectedEvent<LocEvents.Op1>(id) { admire("A mounted emblem commemorating your achievements.") }
        }

        PohLocResolver.resolveLocId("loc.poh_mounted_coins")?.let { id ->
            onProtectedEvent<LocEvents.Op1>(id) { admire("A mounted display of your wealth.") }
        }

    }

    private suspend fun ProtectedAccess.admire(message: String) {
        anim("seq.human_pray")
        mes(message)
        delay(5)
    }

    private suspend fun ProtectedAccess.switchAncient() = venerateAltar(BOOK_ANCIENT)

    private suspend fun ProtectedAccess.switchLunar() = venerateAltar(BOOK_LUNAR)

    private suspend fun ProtectedAccess.switchArceuus() = venerateAltar(BOOK_ARCEUUS)

    private suspend fun ProtectedAccess.switchOccult() {
        val selected = choice4(
            "Modern", BOOK_MODERN,
            "Ancient", BOOK_ANCIENT,
            "Lunar", BOOK_LUNAR,
            "Arceuus", BOOK_ARCEUUS,
            title = "Switch to which spellbook?",
        )
        venerateAltar(selected)
    }

    private suspend fun ProtectedAccess.venerateAltar(book: Int) {
        if (player.spellbook == book) {
            mes("You are already using the ${BOOK_NAMES[book]} spellbook.")
            return
        }
        anim("seq.human_pray")
        delay(1)
        setSpellbook(book)
    }

    private fun ProtectedAccess.setSpellbook(book: Int) {
        player.spellbook = book
        mes("You are now using the ${BOOK_NAMES[book]} spellbook.")
    }

    private suspend fun ProtectedAccess.openJewelleryBox(tier: Int) {
        val title = "${JEWELLERY_BOX_NAMES[tier - 1]} Jewellery Box"

        ifOpenMainModal("interface.poh_jewellery_box")
        player.runClientScript(CS2_JEWELLERY_BOX_INIT, tier, title, 15)
        ifSetEvents("component.poh_jewellery_box:universe", 0..30, IfEvent.PauseButton)

        val input = pauseButton()
        val slot = input.subcomponent

        if (slot < 0 || slot >= JEWELLERY_TELEPORTS.size) return

        val maxSlot = when (tier) {
            1 -> 8
            2 -> 18
            else -> JEWELLERY_TELEPORTS.size
        }
        if (slot >= maxSlot) {
            mes("Your jewellery box doesn't support that teleport.")
            return
        }

        val dest = JEWELLERY_TELEPORTS[slot]
        ifClose()
        teleport(dest.coords)
        pohInstance.leaveByTeleport(player)
    }

    private data class JewelleryDest(val name: String, val coords: CoordGrid)

    private companion object {
        val CS2_JEWELLERY_BOX_INIT: Int by lazy {
            "clientscript.[clientscript,poh_jewellery_box_init]".asRSCM(RSCMType.CLIENTSCRIPT)
        }

        const val BOOK_MODERN = 0
        const val BOOK_ANCIENT = 1
        const val BOOK_LUNAR = 2
        const val BOOK_ARCEUUS = 3

        val BOOK_NAMES = mapOf(
            BOOK_MODERN to "modern",
            BOOK_ANCIENT to "ancient",
            BOOK_LUNAR to "lunar",
            BOOK_ARCEUUS to "arceuus",
        )

        val JEWELLERY_BOX_TIERS = listOf(
            "loc.poh_jewellery_box_1" to 1,
            "loc.poh_jewellery_box_2" to 2,
            "loc.poh_jewellery_box_3" to 3,
        )

        val JEWELLERY_BOX_NAMES = arrayOf("Basic", "Fancy", "Ornate")

        val JEWELLERY_TELEPORTS = listOf(
            JewelleryDest("Emir's Arena", CoordGrid(3316, 3234, 0)),
            JewelleryDest("Castle Wars", CoordGrid(2441, 3089, 0)),
            JewelleryDest("Ferox Enclave", CoordGrid(3365, 3162, 0)),
            JewelleryDest("Fortis Colosseum", CoordGrid(1792, 3109, 0)),
            JewelleryDest("Burthorpe", CoordGrid(2898, 3545, 0)),
            JewelleryDest("Barbarian Outpost", CoordGrid(2518, 3570, 0)),
            JewelleryDest("Corporeal Beast", CoordGrid(2965, 4382, 2)),
            JewelleryDest("Tears of Guthix", CoordGrid(3251, 9516, 2)),
            JewelleryDest("Wintertodt Camp", CoordGrid(1631, 3945, 0)),
            JewelleryDest("Warriors' Guild", CoordGrid(2878, 3546, 0)),
            JewelleryDest("Champions' Guild", CoordGrid(3191, 3364, 0)),
            JewelleryDest("Monastery", CoordGrid(3051, 3499, 0)),
            JewelleryDest("Ranging Guild", CoordGrid(2656, 3439, 0)),
            JewelleryDest("Fishing Guild", CoordGrid(2611, 3392, 0)),
            JewelleryDest("Mining Guild", CoordGrid(3016, 3339, 0)),
            JewelleryDest("Crafting Guild", CoordGrid(2933, 3290, 0)),
            JewelleryDest("Cooking Guild", CoordGrid(3143, 3442, 0)),
            JewelleryDest("Woodcutting Guild", CoordGrid(1659, 3504, 0)),
            JewelleryDest("Farming Guild", CoordGrid(1248, 3718, 0)),
            JewelleryDest("Miscellania", CoordGrid(2527, 3859, 0)),
            JewelleryDest("Grand Exchange", CoordGrid(3164, 3464, 0)),
            JewelleryDest("Falador Park", CoordGrid(2995, 3374, 0)),
            JewelleryDest("Dondakan's Rock", CoordGrid(2819, 10155, 0)),
            JewelleryDest("Edgeville", CoordGrid(3088, 3490, 0)),
            JewelleryDest("Karamja", CoordGrid(2912, 3171, 0)),
            JewelleryDest("Draynor Village", CoordGrid(3104, 3249, 0)),
            JewelleryDest("Al Kharid", CoordGrid(3292, 3163, 0)),
        )

    }
}

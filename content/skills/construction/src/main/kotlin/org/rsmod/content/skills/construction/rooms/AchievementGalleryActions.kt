package org.rsmod.content.skills.construction.rooms

import dev.openrune.definition.type.widget.IfEvent
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.enums.PohJewelleryBoxEnums
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.hook.ItemTeleportCaster
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.output.ClientScripts
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.output.runClientScript
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.ui.ifSetEvents
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class AchievementGalleryActions @Inject constructor(private val caster: ItemTeleportCaster) :
    PluginScript() {

    private var Player.spellbook: Int by intVarBit("varbit.spellbook")

    override fun ScriptContext.startup() {
        PohLocResolver.requireLocId("loc.poh_altar_ancient", op = 1, action = "Venerate").let { id ->
            onProtectedEvent<LocEvents.Op1>(id) { switchAncient() }
        }
        PohLocResolver.requireLocId("loc.poh_altar_lunar", op = 1, action = "Venerate").let { id ->
            onProtectedEvent<LocEvents.Op1>(id) { switchLunar() }
        }
        PohLocResolver.requireLocId("loc.poh_altar_dark", op = 1, action = "Venerate").let { id ->
            onProtectedEvent<LocEvents.Op1>(id) { switchArceuus() }
        }
        PohLocResolver.requireLocId("loc.poh_altar_occult", op = 1, action = "Venerate").let { id ->
            onProtectedEvent<LocEvents.Op1>(id) { switchOccult() }
        }

        for ((box, tier) in PohJewelleryBoxEnums.poh_jewellery_box_tiers.filterValuesNotNull()) {
            val id = PohLocResolver.requireLocId(box, op = 2, action = "Teleport menu")
            onProtectedEvent<LocEvents.Op2>(id) { openJewelleryBox(tier) }
            onProtectedEvent<LocEvents.Op3>(id) { travel(tier, player.vars[LAST_DESTINATION] - 1) }
        }

        onIfClose("interface.poh_jewellery_box") {
            ClientScripts.chatDefaultRestoreInput(player)
        }

        for (log in ADVENTURE_LOGS) {
            val id = PohLocResolver.requireLocId(log, op = 1, action = "Read log")
            onProtectedEvent<LocEvents.Op1>(id) { mes("You read the adventure log...") }
        }

        PohLocResolver.requireLocId("loc.poh_quest_list", op = 1, action = "Read quest list").let { id ->
            onProtectedEvent<LocEvents.Op1>(id) { mes("A list of your completed quests.") }
        }

        PohLocResolver.requireLocId("loc.poh_mounted_emblem", op = 1, action = "Admire").let { id ->
            onProtectedEvent<LocEvents.Op1>(id) { admire("A mounted emblem commemorating your achievements.") }
        }

        PohLocResolver.requireLocId("loc.poh_mounted_coins", op = 1, action = "Admire").let { id ->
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
        val destinations = JewelleryBox.destinationsOf(tier)
        val unlocked = JewelleryBox.unlockedBits { isUnlocked(it) }
        val title = "${JEWELLERY_BOX_NAMES[tier - 1]} Jewellery Box"

        ifOpenMainModal("interface.poh_jewellery_box")
        player.runClientScript(CS2_JEWELLERY_BOX_INIT, tier, title, unlocked)
        ifSetEvents(
            "component.poh_jewellery_box:universe",
            destinations.indices,
            IfEvent.PauseButton,
        )

        val slot = pauseButton().subcomponent
        ifClose()
        travel(tier, slot)
    }

    private suspend fun ProtectedAccess.travel(tier: Int, slot: Int) {
        val destination = JewelleryBox.destinationsOf(tier).getOrNull(slot) ?: return
        val lock = JewelleryBox.lockOf(slot)
        if (lock != null && JewelleryBox.unlockedBits { isUnlocked(it) } and (1 shl lock) == 0) {
            mesbox("You have not yet unlocked that destination.")
            return
        }
        with(caster) {
            cast(TeleportType.Standard, landing(destination)) {
                VarPlayerIntMapSetter.set(player, LAST_DESTINATION, slot + 1)
                true
            }
        }
    }

    private companion object {
        val ADVENTURE_LOGS =
            listOf("loc.poh_adventure_log_1", "loc.poh_adventure_log_2", "loc.poh_adventure_log_3")

        val CS2_JEWELLERY_BOX_INIT: Int =
            "clientscript.[clientscript,poh_jewellery_box_init]".asRSCM(RSCMType.CLIENTSCRIPT)

        const val LAST_DESTINATION = "varbit.poh_jewellerybox_multi"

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

        val JEWELLERY_BOX_NAMES = arrayOf("Basic", "Fancy", "Ornate")
    }
}

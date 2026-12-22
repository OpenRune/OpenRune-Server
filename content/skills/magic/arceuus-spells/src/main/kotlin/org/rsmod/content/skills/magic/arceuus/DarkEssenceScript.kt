package org.rsmod.content.skills.magic.arceuus

import org.rsmod.api.invtx.invExchange
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Only the Ape Atoll tablet can be made at the lectern so far. */
class DarkEssenceScript : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.archeus_altar_dark") { venerate() }
        onOpLoc1(LECTERN) { makeTablet() }
        onOpLoc2(LECTERN) { makeTablet() }
    }

    private suspend fun ProtectedAccess.venerate() {
        arriveDelay()
        val blocks = invTotal(inv, DENSE_BLOCK)
        if (blocks == 0) {
            mes("You have no dense essence blocks for the altar to change.")
            return
        }
        anim("seq.human_pray")
        delay(VENERATE_TICKS)
        if (!player.invExchange(mapOf(DENSE_BLOCK to blocks), DARK_BLOCK, blocks)) {
            return
        }
        statSub("stat.prayer", constant = blocks, percent = 0)
        statAdvance("stat.runecrafting", RUNECRAFT_XP * blocks)
        mes("The altar turns your essence blocks dark.")
    }

    private suspend fun ProtectedAccess.makeTablet() {
        arriveDelay()
        if (vars["varbit.spellbook"] != ARCEUUS_BOOK) {
            mes("You need to be using the Arceuus spellbook to make these tablets.")
            return
        }
        if (stat("stat.magic") < TABLET_LEVEL) {
            mes("You need a Magic level of $TABLET_LEVEL to make an Ape Atoll teleport tablet.")
            return
        }
        if (TABLET_MATERIALS.any { (obj, count) -> invTotal(inv, obj) < count }) {
            mes("You need a dark essence block and 2 law, 2 soul and 2 blood runes.")
            return
        }
        while (TABLET_MATERIALS.all { (obj, count) -> invTotal(inv, obj) >= count }) {
            anim("seq.poh_create_magic_tablet")
            delay(TABLET_TICKS)
            if (!player.invExchange(TABLET_MATERIALS, TABLET)) {
                return
            }
            statAdvance("stat.magic", TABLET_XP)
            publish(PlayerActivityEvent(player, "tablet_made:Ape Atoll"))
        }
    }

    private companion object {
        const val LECTERN = "loc.arceuus_lectern"
        const val DENSE_BLOCK = "obj.arceuus_essence_block"
        const val DARK_BLOCK = "obj.arceuus_essence_block_dark"
        const val TABLET = "obj.teletab_ape"
        const val ARCEUUS_BOOK = 3
        const val TABLET_LEVEL = 90
        const val TABLET_XP = 100.0
        const val TABLET_TICKS = 4
        const val VENERATE_TICKS = 3
        const val RUNECRAFT_XP = 2.5
        val TABLET_MATERIALS =
            mapOf(
                DARK_BLOCK to 1,
                "obj.lawrune" to 2,
                "obj.soulrune" to 2,
                "obj.bloodrune" to 2,
            )
    }
}

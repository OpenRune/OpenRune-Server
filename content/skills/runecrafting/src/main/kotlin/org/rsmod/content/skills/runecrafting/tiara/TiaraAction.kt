package org.rsmod.content.skills.runecrafting.tiara

import org.rsmod.api.player.events.skilling.SkillingInput
import org.rsmod.api.player.events.skilling.SkillingProductSource
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.api.table.runecrafting.RunecraftingTiaraRow
import org.rsmod.content.skills.runecrafting.action.RunecraftAction.awardRunecraftProduct

object TiaraAction {
    fun ProtectedAccess.createTiara(
        talismanId: String,
        def: RunecraftingTiaraRow,
        xpMods: XpModifiers,
        tiaraSlot: Int? = null,
        talismanSlot: Int? = null,
    ) {
        val tiaraItem = "obj.tiara"
        if (!inv.contains(tiaraItem)) {
            mes("You need a tiara to bind to your talisman.")
            return
        }

        if (!inv.contains(talismanId)) {
            mes("You need a talisman to bind a tiara here.")
            return
        }

        val tiara = SkillingInput(tiaraItem, slot = tiaraSlot)
        val talisman = SkillingInput(talismanId, slot = talismanSlot)
        bindTiara(tiara, talisman, def.item.internalName, def.xp / 10.0, xpMods)
    }

    fun ProtectedAccess.createSpecialTiara(
        talismanId: String,
        outputTiara: String,
        xp: Double,
        xpMods: XpModifiers,
    ) {
        if (!inv.contains("obj.tiara_gold")) {
            mes("You need a gold tiara to bind to your talisman.")
            return
        }

        if (!inv.contains(talismanId)) {
            mes("You need a talisman to bind a tiara here.")
            return
        }

        val tiara = SkillingInput("obj.tiara_gold")
        bindTiara(tiara, SkillingInput(talismanId), outputTiara, xp, xpMods)
    }

    private fun ProtectedAccess.bindTiara(
        tiara: SkillingInput,
        talisman: SkillingInput,
        output: String,
        xp: Double,
        xpMods: XpModifiers,
    ) {
        val bound =
            awardRunecraftProduct(
                output,
                1,
                xp,
                xpMods,
                SkillingProductSource.TiaraBinding,
                listOf(tiara, talisman),
            )
        if (bound) {
            spam("You bind the power of the talisman into your Tiara.")
        }
    }
}

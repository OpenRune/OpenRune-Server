package org.rsmod.content.generic.locs.banks

import dev.openrune.types.ItemServerType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpContentLoc1
import org.rsmod.api.script.onOpContentLoc2
import org.rsmod.api.script.onOpContentLoc3
import org.rsmod.api.script.onOpContentLocU
import org.rsmod.api.script.onOpLocU
import org.rsmod.content.interfaces.bank.confirmAndExchangeBanknote
import org.rsmod.content.interfaces.bank.confirmAndExchangeCurrency
import org.rsmod.content.interfaces.bank.isBankCurrency
import org.rsmod.content.interfaces.bank.openCollectionBox
import org.rsmod.content.interfaces.bank.tryOpenBank
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class BankLocs : PluginScript() {
    override fun ScriptContext.startup() {
        onOpContentLoc1("content.bank_booth") { tryOpenBank() }
        onOpContentLoc2("content.bank_booth") { tryOpenBank() }
        onOpContentLoc3("content.bank_booth") { openCollectionBox() }
        onOpContentLocU("content.bank_booth") { useObj(it.invSlot, it.objType) }

        onOpContentLoc1("content.bank_chest") { tryOpenBank() }
        onOpContentLoc3("content.bank_chest") { openCollectionBox() }
        onOpContentLocU("content.bank_chest") { useObj(it.invSlot, it.objType) }

        for (chest in UNGROUPED_CHESTS) {
            onOpLocU(chest) { useObj(it.invSlot, it.objType) }
        }
    }

    private suspend fun ProtectedAccess.useObj(invSlot: Int, objType: ItemServerType) {
        if (objType.isBankCurrency) {
            startDialogue { confirmAndExchangeCurrency(objType) }
            return
        }
        if (!objType.isCert) {
            mes("Nothing interesting happens.")
            return
        }
        if (inv.isFull()) {
            mes("You don't have any inventory space.")
            return
        }
        startDialogue { confirmAndExchangeBanknote(invSlot, objType) }
    }

    private companion object {
        /** Chests whose own areas open the bank for them instead of sharing a content group. */
        private val UNGROUPED_CHESTS =
            listOf(
                "loc.blast_bank_chest",
                "loc.castlewars_bankchest",
                "loc.diary_guild_bankchest",
                "loc.giants_foundry_chest_quest",
            )
    }
}

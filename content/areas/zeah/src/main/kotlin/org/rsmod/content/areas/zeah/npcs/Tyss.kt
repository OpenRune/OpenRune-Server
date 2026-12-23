package org.rsmod.content.areas.zeah.npcs

import jakarta.inject.Inject
import org.rsmod.api.combat.commons.magic.Spellbook
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.spells.autocast.MagicSpellbookManager
import org.rsmod.content.quest.manager.menu
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class Tyss @Inject constructor(private val spellbooks: MagicSpellbookManager) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(TYSS) { startDialogue(it.npc) { tyss() } }
        onOpNpc3(TYSS) { startDialogue(it.npc) { switchSpellbook() } }
    }

    private suspend fun Dialogue.tyss() {
        chatNpc(
            neutral,
            "Tread carefully in this hallowed place, traveller. The magicks of the Dark Altar " +
                "are not to be treated lightly.",
        )
        val switch =
            if (isOnArceuus()) "I'd like to stop using your spellbook now."
            else "Can I try the magicks myself?"
        when (
            menu(
                "What is this place?" to 1,
                switch to 2,
                "Do you have a reward for me?" to 4,
                "Goodbye." to 3,
            )
        ) {
            1 -> {
                chatPlayer(quiz, "What is this place?")
                chatNpc(
                    neutral,
                    "The Dark Altar is the treasure of Arceuus. Our forebears spent their lives " +
                        "- literally, in some cases - learning to unlock its secrets and wield " +
                        "its power.",
                )
            }
            2 -> {
                chatPlayer(quiz, switch)
                switchSpellbook()
            }
            3 -> chatPlayer(neutral, "Goodbye.")
            4 -> claimSanctifier()
        }
    }

    private suspend fun Dialogue.claimSanctifier() {
        chatPlayer(quiz, "Do you have a reward for me?")
        if (player.vars["varbit.kourend_hard_reward"] == 0) {
            chatNpc(neutral, "Only for those who finish the hard tasks of the Kourend Diary.")
            return
        }
        if (SANCTIFIER in player.inv || SANCTIFIER in access.bank) {
            chatNpc(neutral, "You already have an ash sanctifier.")
            return
        }
        if (access.invAdd(player.inv, SANCTIFIER).failure) {
            access.mes("You don't have enough inventory space.")
            return
        }
        objbox(SANCTIFIER, "Tyss hands you an ash sanctifier.")
    }

    private suspend fun Dialogue.switchSpellbook() {
        if (isOnArceuus()) {
            spellbooks.setSpellbook(player, Spellbook.Standard)
            chatNpc(
                neutral,
                "Very well, the magicks of the Dark Altar have been lifted from your mind.",
            )
            return
        }
        spellbooks.setSpellbook(player, Spellbook.Arceuus)
        access.publish(PlayerActivityEvent(player, "spellbook:Tyss"))
        chatNpc(
            neutral,
            "Very well. If you find an ensouled cadaver in your travels, you may attempt to " +
                "reanimate it with the magicks I have placed in your mind.",
        )
        chatPlayer(happy, "Thanks.")
    }

    private fun Dialogue.isOnArceuus(): Boolean =
        spellbooks.activeSpellbook(player) == Spellbook.Arceuus

    private companion object {
        const val TYSS = "npc.arceuus_darkguardian"
        const val SANCTIFIER = "obj.ash_sanctifier"
    }
}

package org.rsmod.content.skills.hunter

import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpWorn2
import org.rsmod.api.table.SkillcapeTeleportDestinationsRow
import org.rsmod.content.skills.hunter.HunterShopsScript.Companion.GUILD_LEVEL
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private var Player.metApatura by boolVarBit("varbit.afl_mastermet")
private var Player.guildTeleport by boolVarBit("varbit.hunter_cape_guild_unlocked")

class HunterCapeScript : PluginScript() {
    private val hunterCapes = capesTo("dbrow.skillcape_teleport_hunter_hunter_guild")
    private val guildCapes = hunterCapes + capesTo("dbrow.skillcape_teleport_max_hunter_guild")

    override fun ScriptContext.startup() {
        for (cape in hunterCapes) {
            onOpWorn2(cape) { boost() }
        }
        onOpNpc1(APATURA) { startDialogue(it.npc) { apatura() } }
    }

    private fun capesTo(teleport: String): List<String> =
        SkillcapeTeleportDestinationsRow.getRow(teleport).capes.map { it.internalName }

    private fun ProtectedAccess.boost() {
        // UNVERIFIED: a boost shows no message, animation or sound (guess).
        statBoost(HUNTER, constant = 1, percent = 0)
    }

    private suspend fun Dialogue.apatura() {
        // UNVERIFIED: the expressions below the level (guess).
        if (player.statBase(HUNTER) < GUILD_LEVEL) {
            chatNpc(
                neutral,
                "Sorry, but you need to be a better hunter before we can help you out.",
            )
            mesbox("You need $GUILD_LEVEL Hunter to access Hunter Guild amenities.")
            return
        }
        if (!player.metApatura) {
            chatNpc(quiz, "Oh, you're a new face around here, aren't you?")
            chatPlayer(happy, "I am indeed. Just exploring the savannah.")
            player.metApatura = true
            chatNpc(happy, "Well, I'm Apatura. Let me welcome you to our small corner of Varlamore.")
        } else {
            // UNVERIFIED: the greeting once met (Leagues capture only).
            chatNpc(neutral, "Nilsal, hunter.")
            chatPlayer(neutral, "Nilsal, Apatura.")
        }
        if (!player.guildTeleport && guildCapes.any { it in player.inv || it in player.worn }) {
            chatNpc(quiz, "Is that a skillcape you have with you?")
            chatPlayer(neutral, "It is.")
            chatNpc(quiz, "Would you like me to enhance it with the ability to teleport directly to the guild?")
            if (choice2("Yes please.", true, "No thanks.", false)) {
                chatPlayer(happy, "Yes please.")
                player.guildTeleport = true
                access.soundSynth(UNLOCK_SYNTH)
                chatNpc(happy, "Kuani! That should be done for you now.")
            } else {
                // UNVERIFIED: the expression (guess).
                chatPlayer(neutral, "No thanks.")
            }
        }
        // UNVERIFIED: the expressions from here on (guess).
        if (choice2("What do you do here?", true, "I'd better be off.", false)) {
            chatPlayer(neutral, "What do you do here?")
            chatNpc(
                neutral,
                "We're mostly here to keep an eye on the local animal populations, and provide animal parts to the " +
                    "city.",
            )
            chatNpc(neutral, "As for me personally, I'm the current master of this guild.")
            chatPlayer(quiz, "Current master?")
            chatNpc(
                neutral,
                "A hunter's work is dangerous. We tend to go through members faster than other guilds. That said, " +
                    "I'm usually too busy with politics and paperwork to go out hunting these days.",
            )
        } else {
            chatPlayer(neutral, "I'd better be off.")
        }
    }

    private companion object {
        const val HUNTER = "stat.hunter"
        const val APATURA = "npc.hg_apatura"
        const val UNLOCK_SYNTH = "synth.enchant_emerald_amulet"
    }
}

package org.rsmod.content.areas.city.varrock.npcs

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.area.morytania.priestinperil.PriestInPeril
import org.rsmod.content.quest.area.varrock.shieldofarrav.ShieldOfArravQuest
import org.rsmod.content.quest.manager.menu
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

// TODO(content): [quest:the_blood_moon_rises] topic after that quest
class KingRoald
@Inject
constructor(
    private val shieldOfArrav: ShieldOfArravQuest,
    private val priestInPeril: PriestInPeril,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.king_roald") { startDialogue(it.npc) { kingRoald() } }
    }

    private suspend fun Dialogue.kingRoald() {
        chatPlayer(happy, "Greetings, your majesty.")
        if (shieldOfArrav.canReclaimLamp(player)) {
            with(shieldOfArrav) { roaldLamp() }
            return
        }
        chatNpc(quiz, "Yes, citizen. Do you need something?")
        val options = buildList {
            add(priestInPeril.roaldOption(player) to Topic.PriestInPeril)
            if (shieldOfArrav.hasRoaldTopic(player)) {
                add("I'm here about the Shield of Arrav." to Topic.ShieldOfArrav)
            }
            add("Not really." to Topic.None)
        }
        when (menu(options)) {
            Topic.PriestInPeril -> with(priestInPeril) { roaldTopic() }
            Topic.ShieldOfArrav -> with(shieldOfArrav) { roaldShieldTopic() }
            Topic.None -> {
                chatPlayer(neutral, "Not really.")
                chatNpc(
                    neutral,
                    "You will have to excuse me then. I am very busy as I have a kingdom to run!",
                )
            }
        }
    }

    private enum class Topic {
        PriestInPeril,
        ShieldOfArrav,
        None,
    }
}

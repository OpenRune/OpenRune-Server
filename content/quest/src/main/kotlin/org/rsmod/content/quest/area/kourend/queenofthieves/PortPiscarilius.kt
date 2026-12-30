package org.rsmod.content.quest.area.kourend.queenofthieves

import jakarta.inject.Inject
import org.rsmod.api.combat.commons.fx.playMeleeSwing
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.area.kourend.queenofthieves.QueenOfThievesQuest.Companion.STAGE_CONRAD_DEAD
import org.rsmod.content.quest.area.kourend.queenofthieves.QueenOfThievesQuest.Companion.STAGE_FETCH_STEW
import org.rsmod.content.quest.area.kourend.queenofthieves.QueenOfThievesQuest.Companion.STAGE_FIND_ROBERT
import org.rsmod.content.quest.area.kourend.queenofthieves.QueenOfThievesQuest.Companion.STAGE_FIND_WARRENS
import org.rsmod.content.quest.area.kourend.queenofthieves.QueenOfThievesQuest.Companion.STAGE_IN_WARRENS
import org.rsmod.content.quest.area.kourend.queenofthieves.QueenOfThievesQuest.Companion.STAGE_STARTED
import org.rsmod.game.entity.Npc
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class PortPiscarilius
@Inject
constructor(private val quest: QueenOfThievesQuest, private val npcRepo: NpcRepository) :
    PluginScript() {

    override fun ScriptContext.startup() {
        for (citizen in POOR_CITIZENS) {
            onOpNpc1(citizen) { startDialogue(it.npc) { poorCitizen() } }
        }
        onOpNpc1("npc.piscquest_citizen") { startDialogue(it.npc) { robert() } }
        onOpNpc1("npc.piscquest_target_alive") { murder(it.npc) }
    }

    private suspend fun Dialogue.poorCitizen() {
        when (quest.stage(player)) {
            STAGE_STARTED -> {
                chatPlayer(
                    quiz,
                    "Hey there. I'm looking for the Saviours of Kourend. Do you know where I can " +
                        "find them?",
                )
                chatNpc(angry, "Keep your voice down! You've no idea who might be listening!")
                chatPlayer(shifty, "Oh sorry. Do you know where I can find them though?")
                chatNpc(angry, "No I don't! I keep my distance from that lot!")
                quest.advance(player, STAGE_FIND_ROBERT)
                chatNpc(
                    shifty,
                    "However, word on the streets is that Robert O'Reilly has been working with " +
                        "them. Perhaps he could help you. He lives in the middle of town.",
                )
                chatPlayer(happy, "Great. Thanks for the help.")
            }
            STAGE_FIND_ROBERT -> {
                chatPlayer(quiz, "Where can I find Robert O'Reilly?")
                chatNpc(
                    neutral,
                    "He'll probably be at his home. You'll find it in the middle of town.",
                )
                chatPlayer(happy, "Thanks for the help.")
            }
            else -> complain()
        }
    }

    private suspend fun Dialogue.complain() {
        chatPlayer(quiz, "Hey there, is this where you live?")
        chatNpc(
            angry,
            "Yes it is! Don't look down your nose at me. I have to put up with an awful lot to " +
                "earn my living, life is a daily struggle.",
        )
        chatPlayer(quiz, "Sorry, I am just curious. Why is life so difficult here?")
        when (access.random.of(maxExclusive = 5)) {
            0 ->
                chatNpc(
                    sad,
                    "Just look at the place, rats, flies and all sorts just swarming the area. " +
                        "Doesn't help that I stink but ain't no one who likes using those tin " +
                        "baths right in public view.",
                )
            1 ->
                chatNpc(
                    sad,
                    "It is difficult to make ends meet. There are just so many skilled fishermen " +
                        "here that the competition is too much! Leaves no room for someone like " +
                        "me.",
                )
            2 ->
                chatNpc(
                    angry,
                    "Thieves! Thieves everywhere. Come to think of it, they always look " +
                        "remarkably like you! Adventurers running about stealing our things, get " +
                        "out of my sight.",
                )
            3 -> {
                chatNpc(
                    angry,
                    "Look, this is none of your business, I'd appreciate it if you left me to " +
                        "it. I don't want to see another fancy adventurer again!",
                )
                chatPlayer(neutral, "Okay okay! I'll be off now.")
            }
            else -> {
                chatNpc(
                    worried,
                    "Gang crime is everywhere! I see them sometimes... it makes me very uneasy. " +
                        "It becomes difficult to sleep at night, never mind the draft in here.",
                )
                chatPlayer(
                    neutral,
                    "I've heard about those gangs! The Shayzien soldiers do a lot of work to put " +
                        "an end to it.",
                )
                chatNpc(
                    angry,
                    "Don't talk to me about those soldiers, all they ever do is blitz onto these " +
                        "docks with not a care in the world for us folk.",
                )
            }
        }
    }

    private suspend fun Dialogue.robert() {
        when (quest.stage(player)) {
            STAGE_STARTED,
            STAGE_FIND_ROBERT -> {
                chatPlayer(
                    quiz,
                    "Hello. I'm looking for the Saviours of Kourend and I was hoping you could " +
                        "help me.",
                )
                chatNpc(shifty, "Yeah I can help you, but not for free.")
                chatPlayer(quiz, "What's your price?")
                quest.advance(player, STAGE_FETCH_STEW)
                chatNpc(
                    sad,
                    "It's been too long since I've eaten some proper food. All we get around " +
                        "here is fish. Bring me a nice stew and I'll help you out.",
                )
                if (access.inv.contains(STEW)) {
                    chatPlayer(happy, "It just so happens I have some stew right here.")
                    chatNpc(neutral, "Well that's suspiciously convenient.")
                    chatPlayer(happy, "I know right, what are the chances?")
                    offerStew()
                } else {
                    chatPlayer(quiz, "Where am I going to get some stew?")
                    chatNpc(neutral, "Buy some? Cook some? Doesn't matter to me.")
                    chatPlayer(neutral, "Very well. I'll return when I have some stew.")
                }
            }
            STAGE_FETCH_STEW -> {
                chatNpc(quiz, "Do you have my stew yet?")
                if (access.inv.contains(STEW)) {
                    chatPlayer(happy, "I do indeed.")
                    offerStew()
                } else {
                    chatPlayer(neutral, "Not yet.")
                    chatNpc(neutral, "No stew, no information. Come back when you have some.")
                }
            }
            STAGE_FIND_WARRENS,
            STAGE_IN_WARRENS -> {
                chatNpc(quiz, "How goes things?")
                chatPlayer(neutral, "I haven't found the Saviours of Kourend yet.")
                chatNpc(
                    neutral,
                    "Well you should look in the sewers beneath us. There you'll find the " +
                        "Warrens, where the Saviours make their home.",
                )
            }
            // UNVERIFIED: that he already says this before the quest is complete.
            else -> chatNpc(neutral, "No time to talk. I have things to attend to.")
        }
    }

    private suspend fun Dialogue.offerStew() {
        chatNpc(neutral, "Well hand it over then.")
        if (!choice2("Okay.", true, "No.", false)) {
            chatPlayer(neutral, "No.")
            chatNpc(neutral, "No information for you then. Come back if you change your mind.")
            return
        }
        chatPlayer(happy, "Okay.")
        if (!access.invDel(access.inv, STEW).success) return
        quest.advance(player, STAGE_FIND_WARRENS)
        objbox(STEW, zoom = 400, "You give Robert O'Reilly some stew.")
        chatNpc(
            neutral,
            "Thanks. The Saviours of Kourend make their home in a place called the Warrens. " +
                "You'll find it in the sewers beneath us.",
        )
        chatPlayer(happy, "Thank you for your help. I'll be on my way.")
    }

    private suspend fun ProtectedAccess.murder(conrad: Npc) {
        val deed =
            choice2(
                "Brutally.",
                "You brutally murder Conrad King. You monster.",
                "Softly.",
                "You realise that you can't really kill someone softly. You brutally murder him " +
                    "instead.",
                title = "How would you like to kill him?",
            )
        if (conrad.isInvisible || conrad.isDelayed) return
        conrad.delay(SCENE_TICKS)
        mesboxNp(deed)
        delay(1)
        playMeleeSwing()
        delay(1)
        conrad.anim("seq.human_death")
        conrad.say(
            random.pick("I'm coming Elizabeth!", "Here I go!", "Not like this!", "Oh wow!")
        )
        soundSynth("synth.human_death")
        delay(2)
        npcRepo.despawn(conrad, RESPAWN_TICKS)
        quest.advance(player, STAGE_CONRAD_DEAD)
        delay(1)
        mesbox(deed)
    }

    private companion object {
        const val STEW = "obj.stew"
        const val SCENE_TICKS = 5

        // UNVERIFIED: he stays away for at least 26 ticks.
        const val RESPAWN_TICKS = 30

        val POOR_CITIZENS =
            listOf(
                "npc.piscarilius_poor_citizen",
                "npc.piscarilius_poor_citizen_2",
                "npc.piscarilius_poor_citizen_female",
                "npc.piscarilius_poor_citizen_female_2",
                "npc.piscarilius_poor_citizen_female_3",
            )
    }
}

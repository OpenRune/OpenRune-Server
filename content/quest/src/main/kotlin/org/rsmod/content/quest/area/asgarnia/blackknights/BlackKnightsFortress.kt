package org.rsmod.content.quest.area.asgarnia.blackknights

import dev.openrune.types.MesAnimType
import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.manager.ItemRewardDisplay
import org.rsmod.content.quest.manager.QuestScript
import org.rsmod.content.quest.manager.chooseLampSkill
import org.rsmod.content.quest.manager.rewards
import org.rsmod.content.quest.manager.startQuestPrompt
import org.rsmod.plugin.scripts.ScriptContext

class BlackKnightsFortress @Inject constructor(private val scenes: BlackKnightsScene) :
    QuestScript(
        BlackKnightsProgress.QUEST,
        "varp.spy",
        rewards {
            item(COINS, BlackKnightsProgress.REWARD_COINS, label = "2,500 Coins")
            item(LAMP, BlackKnightsProgress.REWARD_LAMPS, label = "2 Antique lamps")
        },
        ItemRewardDisplay("obj.bkfortress_cauldron_broken", zoom = 400, x = 78, y = 128),
        questVarbit = BlackKnightsProgress.STAGE,
    ) {
    private val p
        get() = BlackKnightsProgress

    override fun ScriptContext.init() {
        onOpNpc1("npc.sir_amik_varze") {
            startDialogue(it.npc) {
                when (p.stage(player)) {
                    0 -> amikStart()
                    1 -> amikInProgress()
                    2 -> amikReport()
                    3 -> amikReward()
                    else -> amikPostQuest()
                }
            }
        }
        onOpHeld1(p.DOSSIER) { readDossier() }
        onOpHeld1(LAMP) { rubLamp() }
        onOpLoc1("loc.witchgrill") { listen() }
        onOpLocU("loc.blackknighthole") { useOnHole(it.objType.internalName) }
    }

    private suspend fun Dialogue.amikStart() {
        chatNpc(
            quiz,
            "I am the leader of the White Knights of Falador. Why do you seek my audience?",
        )
        if (!choice2("I seek a quest!", true, "I don't, I'm just looking around.", false)) {
            chatPlayer(neutral, "I don't, I'm just looking around.")
            chatNpc(neutral, "Ok. Please don't break anything.")
            return
        }
        chatPlayer(neutral, "I seek a quest.")
        if (vars["varp.qp"] < p.REQUIRED_QP) {
            chatNpc(
                neutral,
                "Well I do have a task, but it is very dangerous and it's critical to us that no " +
                    "mistakes are made. I couldn't possibly let an unexperienced quester like " +
                    "yourself go.",
            )
            access.mes("You need at least 12 quest points before you may attempt this quest.")
            return
        }
        chatNpc(
            neutral,
            "Well, I need some spy work doing but it's quite dangerous. It will involve going " +
                "into the Black Knights' fortress.",
        )
        val brave =
            choice2(
                "I laugh in the face of danger!",
                true,
                "I go and cower in a corner at the first sign of danger!",
                false,
            )
        if (brave) {
            chatPlayer(happy, "I laugh in the face of danger!")
            chatNpc(neutral, "Well that's good. Don't get too overconfident though.")
        } else {
            chatPlayer(quiz, "I go and cower in a corner at the first sign of danger!")
            chatNpc(shocked, "Err....")
            chatNpc(confused, "Well.")
            chatNpc(quiz, "I... suppose spy work DOES involve a little hiding in corners.")
            val giveItAGo =
                choice2(
                    "Oh. I suppose I'll give it a go then.",
                    true,
                    "No, I'm not ready to do that.",
                    false,
                )
            if (!giveItAGo) {
                declineMission()
                return
            }
            chatPlayer(neutral, "Oh. I suppose I'll give it a go then.")
        }
        missionBriefing()
        if (!startQuestPrompt(quest)) {
            declineMission()
            return
        }
        chatPlayer(happy, "Ok, I'll do my best.")
        chatNpc(
            happy,
            "Good luck! Let me know how you get on. Here's the dossier for the case, I've " +
                "already given you the details.",
        )
        if (!p.dossier(access)) {
            chatNpc(
                neutral,
                "Oh. You don't appear to have any room for the dossier in your inventory. Come " +
                    "back when you do.",
            )
        }
    }

    private suspend fun Dialogue.missionBriefing() {
        chatNpc(
            neutral,
            "You've come along at just the right time actually. All of my knights are already " +
                "known to the Black Knights.",
        )
        chatNpc(sad, "Subtlety isn't exactly our strong point.")
        chatPlayer(
            quiz,
            "Can't you just take your White Knights' armour off? They wouldn't recognise you then!",
        )
        chatNpc(
            neutral,
            "I am afraid our charter prevents us using espionage in any form, that is the domain " +
                "of the Temple Knights.",
        )
        chatPlayer(quiz, "Temple Knights? Who are they?")
        chatNpc(neutral, "That information is classified. I am forbidden to share it with outsiders.")
        chatPlayer(quiz, "So... what do you need doing?")
        chatNpc(
            angry,
            "Well, the Black Knights have started making strange threats to us; demanding large " +
                "amounts of money and land, and threatening to invade Falador if we don't pay them.",
        )
        chatNpc(neutral, "Now, NORMALLY this wouldn't be a problem...")
        chatNpc(angry, "But they claim to have a powerful new secret weapon.")
        chatNpc(
            neutral,
            "Your mission, should you decide to accept it, is to infiltrate their fortress, find " +
                "out what their secret weapon is, and then sabotage it.",
        )
    }

    private suspend fun Dialogue.declineMission() {
        chatPlayer(neutral, "No, I'm not ready to do that.")
        chatNpc(neutral, "Come see me again if you change your mind.")
    }

    private suspend fun Dialogue.amikInProgress() {
        chatNpc(quiz, "How's the mission going?")
        chatPlayer(sad, "I haven't managed to find what the secret weapon is yet...")
        chatNpc(neutral, "Well, keep at it! Falador's future is at stake!")
        if (p.owns(player, p.DOSSIER)) return
        chatNpc(neutral, "Here's the dossier on the case.")
        if (!p.dossier(access)) {
            for (count in listOf(3, 2, 1)) mesbox(selfDestruct(count))
        }
    }

    private suspend fun Dialogue.amikReport() {
        chatNpc(quiz, "How's the mission going?")
        chatPlayer(
            neutral,
            "I've found out what the Black Knight's secret weapon is. It's a potion of " +
                "invincibility.",
        )
        chatNpc(
            angry,
            "A potion of invincibility? That is grave news indeed. If you can sabotage it " +
                "somehow, you will be very well paid.",
        )
        chatPlayer(
            quiz,
            "So when I finish this mission for you can I be a white knight? Can I wear your " +
                "armour too?",
        )
        chatNpc(
            neutral,
            "I am afraid I cannot authorise you to become a white knight unless under a situation " +
                "of dire circumstance. Assisting us on a freelance basis will be well worth your " +
                "time however and you will have my personal gratitude.",
        )
        chatPlayer(sad, "I can't buy stuff with personal gratitude though...")
        chatNpc(neutral, "There is of course also the financial recompense as I said.")
        chatPlayer(happy, "Ok! I'll get on to sabotaging that potion.")
    }

    private suspend fun Dialogue.amikReward() {
        chatPlayer(
            happy,
            "I have ruined the Black Knights' invincibility potion. That should put a stop to " +
                "your problem and an end to their little schemes.",
        )
        chatNpc(
            neutral,
            "Yes, we have just received a message from the Black Knights saying they withdraw " +
                "their demands, which would seem to confirm your story.",
        )
        chatPlayer(quiz, "Now I believe there was some talk of a cash reward...")
        chatNpc(happy, "Absolutely right. Please accept this reward.")
        if (!p.hasRoomForReward(player)) {
            mesbox("You don't have enough inventory space.")
            return
        }
        mesbox("Sir Amik hands you 2500 coins.")
        p.finish(access)
    }

    private suspend fun Dialogue.amikPostQuest() {
        chatPlayer(happy, "Hello Sir Amik.")
        chatNpc(happy, "Hello, friend!")
    }

    private suspend fun ProtectedAccess.readDossier() {
        startDialogue {
            for (count in listOf(3, 2, 1)) mesbox(selfDestruct(count))
        }
        p.destroyDossier(this)
    }

    private suspend fun ProtectedAccess.listen() {
        arriveDelay()
        val stage = p.stage(player)
        if (stage != 1 && stage < 3) {
            mes("I can't hear much right now.")
            return
        }
        anim("seq.dttd_bend_to_listen_at_door")
        delay(2)
        anim("seq.bkf_bent_to_listen_at_door_idle")
        startDialogue { if (stage == 1) plotOverheard() else potionRuined() }
        if (stage == 1) p.hear(this)
        anim("seq.dttd_standing_after_listen_at_door")
    }

    private suspend fun Dialogue.plotOverheard() {
        captain(quiz, "So... how's the secret weapon coming along?")
        witch(happy, "The invincibility potion is almost ready...")
        witch(happy, "It's taken me FIVE YEARS, but it's almost ready.")
        witch(neutral, "Greldo the Goblin here is just going to fetch the last ingredient for me.")
        witch(
            neutral,
            "It's a specially grown cabbage grown by my cousin Helda who lives in Draynor Manor.",
        )
        witch(
            neutral,
            "The soil there is slightly magical and it gives the cabbages slight magical " +
                "properties....",
        )
        witch(shocked, "...not to merntion the trees!")
        witch(
            neutral,
            "Now remember Greldo, only a Draynor Manor cabbage will do! Don't get lazy and bring " +
                "any old cabbage, THAT would ENTIRELY wreck the potion!",
        )
        chatNpcSpecific("Greldo", "npc.greldo", neutral, "Yeth, Mithreth.")
    }

    private suspend fun Dialogue.potionRuined() {
        witch(
            angry,
            "It's RUINED! All that work, FIVE years down the drain, who was it! I'll find them " +
                "and when I do....",
        )
        captain(worried, "Erm.. maybe we can save some of it?")
        witch(
            angry,
            "SAVE some of it? Are you mad!? That cabbage was a normal cabbage, it spoilt the " +
                "whole thing and now I have to start all over again!",
        )
        captain(worried, "No need to... get upset... you're scaring the cat.")
        witch(angry, "'The CAT'? She's not 'THE CAT'! ")
        witch(neutral, "She's Maemi... aren't you dear....")
        chatNpcSpecific("Black Cat", "npc.bkf_cat", happy, "Purrr....")
    }

    private suspend fun Dialogue.witch(mesanim: MesAnimType, text: String) =
        chatNpcSpecific("Witch", "npc.fortwitch", mesanim, text)

    private suspend fun Dialogue.captain(mesanim: MesAnimType, text: String) =
        chatNpcSpecific("Black Knight Captain", "npc.grillknight", mesanim, text)

    private suspend fun ProtectedAccess.useOnHole(item: String) {
        val stage = p.stage(player)
        if (stage == 2 && item == "obj.cabbage") {
            if (scenes.sabotage(this, item)) return
        }
        startDialogue {
            if (stage == 2 && item == "obj.magic_cabbage") {
                mesbox("This is the wrong sort of cabbage!")
                chatPlayer(angry, "I'm not supposed to be HELPING the witch you know...")
                return@startDialogue
            }
            chatPlayer(confused, "Why exactly would I want to do that?")
        }
    }

    private suspend fun ProtectedAccess.rubLamp() {
        val stat = chooseLampSkill(LAMP_TITLE, stats = LAMP_STATS) ?: return
        if (invDel(inv, LAMP).failure) return
        statAdvance(stat, LAMP_XP)
        mes("Your wish has been granted!")
    }

    private fun selfDestruct(count: Int) =
        "Infiltrate fortress... sabotage secret weapon... self destruct in $count..."

    override fun subTitle() =
        "talking to <col=800000>Sir Amik Varze</col> on the second floor of " +
            "<col=800000>White Knights' Castle</col> in Falador, with 12 quest points."

    override fun questLog(player: ProtectedAccess) =
        questJournal(player) {
            when (p.stage(player.player)) {
                1 -> {
                    line(
                        "Sir Amik Varze asked me to infiltrate the Black Knights' Fortress and " +
                            "destroy their secret weapon."
                    )
                    line("I need to discover what the Black Knights are planning.")
                }
                2 ->
                    listOf(
                            "<str>Sir Amik Varze asked me to investigate the Black Knights'",
                            "<str>Fortress. I sneaked inside disguised as a Guard.",
                            "<col=000080>I eavesdropped on a Witch and the Black Knight Captain and",
                            "<col=000080>discovered that their <col=800000>invincibility potion" +
                                "<col=000080> can be destroyed",
                            "<col=000080>with a normal <col=800000>cabbage<col=000080>.",
                        )
                        .forEach { addRawLine(it) }
                3 ->
                    listOf(
                            "<str>Sir Amik Varze asked me to investigate the Black Knights'",
                            "<str>Fortress. I sneaked inside disguised as a Guard.",
                            "<str>I eavesdropped on a Witch and the Black Knight Captain and",
                            "<str>discovered that their invincibility potion could be destroyed",
                            "<str>with a normal cabbage.",
                            "<col=000080>Now that I have sabotaged the witch's potion, I can claim my",
                            "<col=000080><col=800000>reward<col=000080> from <col=800000>Sir Amik " +
                                "Varze<col=000080> in <col=800000>Falador Castle<col=000080>.",
                        )
                        .forEach { addRawLine(it) }
            }
        }

    override fun completedLog(player: ProtectedAccess) =
        completionJournal(player) {
            line("Sir Amik Varze asked me to destroy the Black Knights' secret weapon.")
            line(
                "I infiltrated their fortress disguised as a guard and overheard the witch's plan."
            )
            line("I dropped an ordinary cabbage into her invincibility potion and ruined it.")
            line("I reported back to Sir Amik Varze and received my reward.")
        }

    private companion object {
        const val COINS = "obj.coins"
        const val LAMP = "obj.bkf_lamp"
        const val LAMP_XP = 1_000.0
        const val LAMP_TITLE = "Choose the stat you wish to be advanced!"
        val LAMP_STATS =
            listOf(
                "stat.attack",
                "stat.strength",
                "stat.defence",
                "stat.ranged",
                "stat.magic",
                "stat.hitpoints",
                "stat.prayer",
            )
    }
}

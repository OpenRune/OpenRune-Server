package org.rsmod.content.minigames.gotr.quest

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.stat.baseRunecraftingLvl
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.quest.manager.menu
import org.rsmod.content.quest.manager.startQuestPrompt
import org.rsmod.content.skills.runecrafting.essence.teleportByWizard
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Wizard Persten in Al Kharid, up to the incantation she copies.
 *
 * UNVERIFIED: what she says about lost items, a full inventory, unmet requirements and after a
 * refusal is the wiki's, so the expressions of those lines are guesses.
 */
class PerstenInAlKharid @Inject constructor(private val eye: TempleOfTheEye) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.tote_persten_alkharid_parent") { startDialogue(it.npc) { talk() } }
    }

    private suspend fun Dialogue.talk() {
        when (val stage = eye.stage(player)) {
            0 -> if (player.metPersten) reconsider() else introduce()
            EyeStage.STARTED -> handOverAgain()
            in EyeStage.SHOW_AMULET_TO_MAGE until EyeStage.BRING_INCANTATION -> askAboutAmulet()
            EyeStage.BRING_INCANTATION -> readIncantation()
            EyeStage.INCANTATION_COPIED -> returnAmulet()
            EyeStage.AMULET_RETURNED -> explainPlan()
            in EyeStage.SEE_SEDRIDOR until EyeStage.SEDRIDOR_HAS_INCANTATION -> urgeOn()
            else -> error("Persten has left Al Kharid at stage $stage.")
        }
    }

    private suspend fun Dialogue.introduce() {
        chatNpc(happy, "Hello!")
        chatPlayer(neutral, "Hey there.")
        when (menu("Who are you?" to 0, "What's a wizard doing in Al Kharid?" to 1, GOODBYE to 2)) {
            0 -> {
                boast()
                if (!menu("So what are you doing in Al Kharid?" to true, GOODBYE to false)) {
                    chatPlayer(happy, GOODBYE)
                    return
                }
                chatPlayer(quiz, "So what are you doing in Al Kharid?")
                chatNpc(quiz, "Should I not be in Al Kharid?")
                chatPlayer(
                    confused,
                    "Er... good question. I guess I just haven't seen a wizard around here " +
                        "before.",
                )
                chatNpc(
                    laugh,
                    "Well, maybe you should start expecting the unexpected! That way you can " +
                        "spend less time worrying about why I'm here, and more time asking " +
                        "life's real questions.",
                )
            }
            1 -> {
                chatPlayer(quiz, "What's a wizard doing in Al Kharid?")
                chatNpc(quiz, "Why shouldn't a wizard be in Al Kharid?")
                chatPlayer(
                    confused,
                    "Er... good question. I guess I just haven't seen a wizard around here " +
                        "before.",
                )
                chatNpc(
                    happy,
                    "Well for a start, I'm not just any wizard. The name's Mia Persten. I'm " +
                        "the leading researcher in teleportation magic for the Order of " +
                        "Wizards.",
                )
                chatPlayer(neutral, "Pleased to meet you. I'm ${player.displayName}.")
                chatNpc(
                    laugh,
                    "Now as for your question, maybe you should start expecting the " +
                        "unexpected! That way you can spend less time worrying about why I'm " +
                        "here, and more time asking life's real questions.",
                )
            }
            else -> {
                chatPlayer(happy, GOODBYE)
                return
            }
        }
        chatPlayer(confused, "Right... and what kind of questions are you referring to?")
        chatNpc(
            happy,
            "Well, that's the thing. It's different for everyone! Why do trees grow from " +
                "stumps substantially faster than from seeds? Where do meteorites come from? " +
                "Why do we have to hold our arms out to teleport successfully?",
        )
        chatPlayer(quiz, "I don't know. What are the answers?")
        chatNpc(laugh, "I don't know either!")
        chatPlayer(confused, "So you're in Al Kharid to work out how trees grow?")
        chatNpc(laugh, "No, silly! I came here to buy something.")
        chatPlayer(quiz, "Something?")
        if (!knowsEnough()) return
        chatPlayer(quiz, "The Abyss? I know all about the Abyss.")
        chatNpc(
            quiz,
            "Really? It's quite unusual for an adventurer like yourself to have knowledge in " +
                "that area.",
        )
        chatPlayer(
            happy,
            "Well I recently helped a group of Zamorakian wizards gain access to the Rune " +
                "Essence Mine. In return, they gave me access to the Abyss.",
        )
        chatNpc(
            shocked,
            "Zamorakian wizards? You do realise that the Z.M.I. are enemies to the Order of " +
                "Wizards, right?",
        )
        chatPlayer(confused, "Maybe I shouldn't have mentioned that...")
        chatNpc(
            happy,
            "Oh, don't worry about it. The Order of Wizards may be a Saradominist group, but " +
                "I've never personally had much time for gods. I prefer knowledge to religion.",
        )
        chatNpc(
            shifty,
            "Still, it's maybe best you don't tell anyone else. I can't imagine my fellow " +
                "wizards will be happy to know that you gave away details on their secret " +
                "mine.",
        )
        chatNpc(
            happy,
            "Enough about them though. You've just shared quite the revelation with me! Is it " +
                "really true that the Z.M.I. have found a way to access the Abyss?",
        )
        chatPlayer(neutral, "That's right.")
        chatNpc(
            happy,
            "Well in that case, I think you might be the perfect person to aid me in a little " +
                "task.",
        )
        if (QuestRequirements.hasCompleted(player, "quest_onesmallfavour")) {
            chatPlayer(
                worried,
                "A little task? This sounds like the time someone asked me for one small favour. " +
                    "I'm not sure if I'm ready for that again.",
            )
            chatNpc(laugh, "Oh, don't be silly! This will be fun!")
            chatPlayer(quiz, "Alright, what kind of task is it?")
        } else {
            chatPlayer(confused, "What kind of task?")
        }
        chatNpc(
            happy,
            "Well I can't go telling you that until you agree, can I? Wouldn't want you " +
                "sharing my secrets.",
        )
        chatPlayer(confused, "You're not giving me much to go on here.")
        chatNpc(happy, "There'll be quite the reward for you at the end!")
        player.metPersten = true
        offerQuest()
    }

    private suspend fun Dialogue.boast() {
        chatPlayer(quiz, "Who are you?")
        chatNpc(
            shocked,
            "What? You haven't heard of me? The great Mia Persten of the Order of Wizards? The " +
                "leading researcher in teleportation magic? The creator of the Home Teleport " +
                "spell?",
        )
        chatPlayer(sad, "Oh, I'm sorry. I didn't mean to offend you. I'm ${player.displayName}.")
        chatNpc(
            happy,
            "No offence taken! My research tends to take me far from the Wizards' Tower. I've " +
                "been all across Gielinor and even to some other planes of existence!",
        )
        chatPlayer(happy, "Other planes of existence? Sounds exciting!")
        chatNpc(happy, "Exciting and terrifying! Brilliant, right?")
    }

    private suspend fun Dialogue.knowsEnough(): Boolean {
        if (player.baseRunecraftingLvl < REQUIRED_RUNECRAFT) {
            chatNpc(
                quiz,
                "That's right! Something! Tell me, what do you know of runecrafting?",
            )
            chatPlayer(confused, "Not a lot really.")
            chatNpc(
                sad,
                "A shame. Unfortunately, this something requires some understanding in that area.",
            )
        } else {
            chatNpc(quiz, "That's right! Something! Tell me, what do you know of the Abyss?")
            if (QuestRequirements.hasCompleted(player, "miniquest_entertheabyss")) return true
            chatPlayer(confused, "Not a lot really.")
            chatNpc(
                sad,
                "A shame. Unfortunately, this something requires somewhat of an abyssal " +
                    "understanding.",
            )
        }
        mesbox(
            "You do not meet all of the requirements to start the Temple of the Eye quest."
        )
        return false
    }

    private suspend fun Dialogue.reconsider() {
        chatNpc(
            happy,
            "Hello again! Have you changed your mind about helping me with that little task?",
        )
        offerQuest()
    }

    private suspend fun Dialogue.offerQuest() {
        if (!startQuestPrompt(eye.quest)) {
            chatPlayer(neutral, "I'd rather not get involved.")
            chatNpc(sad, "That's a shame. Well, you just let me know if you reconsider.")
            return
        }
        eye.quest.setQuestStage(access, EyeStage.STARTED)
        chatPlayer(quiz, "Alright, what do you need from me?")
        chatNpc(
            happy,
            "You'll help? Great! Well first, a question for you: you say the Z.M.I. have " +
                "gained access to the Abyss? By any chance, are they using it to gain quick " +
                "access to the runic altars for runecrafting purposes?",
        )
        chatPlayer(confused, "Yes, but how did you...")
        chatNpc(
            happy,
            "I knew it! I've been wondering for some time how they've been creating so many " +
                "runes. I'd never considered that they'd somehow gained access to the Abyss, " +
                "but I now realise it was the obvious explanation.",
        )
        chatPlayer(confused, "So is that what you're after? You want access to the Abyss as well?")
        chatNpc(
            happy,
            "Well, yes, but actually, no. It seems we've jumped ahead a bit. Let's go back to " +
                "why I'm here.",
        )
        chatPlayer(confused, "The 'something' you bought?")
        chatNpc(happy, "The 'something' I bought! Here, take a look.")
        objbox("obj.tote_amulet", "Persten shows you an amulet.")
        chatNpc(
            happy,
            "A foolish archaeologist by the name of Asgarnia Smith recently found this washed " +
                "up near the Ruins of Uzer. Despite his apparent archaeological credentials, " +
                "he dismissed it as junk.",
        )
        chatNpc(
            happy,
            "Luckily, I was able to buy it from him before he disposed of it. Can you believe " +
                "he thought the 100 coins I paid was too much? If only he knew the true value " +
                "of something like this...",
        )
        chatPlayer(confused, "Why is it so valuable?")
        chatNpc(
            happy,
            "You see that eye on it? That is the symbol of both the Order of Wizards and our " +
                "home, the Wizards' Tower. Thing is, that's only the start.",
        )
        chatNpc(
            happy,
            "From what I can tell, this amulet is thousands of years old, but our order was " +
                "only formed at the dawn of the Fifth Age. That wasn't even two hundred years " +
                "ago!",
        )
        chatPlayer(confused, "But how...")
        chatNpc(
            happy,
            "Hang on! I'm not done yet. I also inspected the amulet for magical energies and " +
                "found something fascinating! I recognised two distinct magical signatures.",
        )
        chatNpc(
            happy,
            "The first is the same magic found in rune essence. That's already pretty " +
                "exciting, but it's the second that will blow your mind!",
        )
        chatPlayer(quiz, "What was it?")
        chatNpc(
            happy,
            "I'm getting to that! My, you do like interrupting, don't you? Don't worry, I " +
                "understand. I get quite excited about these things as well!",
        )
        chatNpc(
            happy,
            "Anyway, here's the big reveal for you: the second signature was energy from the " +
                "Abyss!",
        )
        chatPlayer(
            quiz,
            "So you have an amulet with the symbol of your order on it, but it predates your " +
                "order by thousands of years?",
        )
        chatPlayer(
            quiz,
            "It also turned up miles from where your order is based, and is filled with " +
                "energy from a dimension that until recently, no one had even been to?",
        )
        chatNpc(happy, "Now you see why this is so exciting!")
        chatPlayer(quiz, "So what do you need from me?")
        chatNpc(
            happy,
            "I need to find out where this amulet came from. It should be possible to trace " +
                "it using the abyssal energy it still contains.",
        )
        chatNpc(happy, "This is where you ask 'What's the catch?'")
        chatPlayer(confused, "*sigh* What's the catch?")
        chatNpc(
            happy,
            "I'm glad you asked, ${player.displayName}! Unfortunately, the spell needed to " +
                "trace the amulet will only work properly from inside the Abyss.",
        )
        chatPlayer(
            quiz,
            "Oh I see where this is going. You don't have access to the Abyss, but I do.",
        )
        chatNpc(
            happy,
            "Precisely! While I don't care about the religious squabbling between the Z.M.I. " +
                "and my order, I still can't see them wanting to work with me any time soon.",
        )
        chatPlayer(
            quiz,
            "So I need to take this amulet to the Abyss and work out where it came from?",
        )
        chatNpc(happy, "Correct! I imagine you'll need the help of your Z.M.I. friends.")
        chatNpc(shifty, "Just maybe don't tell them who gave it to you.")
        chatPlayer(
            neutral,
            "I'll visit the Mage of Zamorak in Varrock. He should be able to help me.",
        )
        chatNpc(happy, "Return to me once you are done. Oh, and don't forget the amulet!")
        handOverAmulet("Persten hands you the amulet.", "the amulet")
    }

    private suspend fun Dialogue.handOverAgain() {
        chatNpc(
            happy,
            "Hello again! Here, take this amulet to your Z.M.I. friend in Varrock. Hopefully he " +
                "can tell us where it came from.",
        )
        handOverAmulet("Persten hands you an amulet.", "an amulet")
    }

    private suspend fun Dialogue.handOverAmulet(text: String, amulet: String) {
        if (access.invAdd(access.inv, EyeItems.AMULET).failure) {
            objbox(
                EyeItems.AMULET,
                "Persten tries to hand you $amulet, but you don't have enough room to take it.",
            )
            return
        }
        player.receivedEyeAmulet = true
        eye.reach(access, EyeStage.SHOW_AMULET_TO_MAGE)
        objbox(EyeItems.AMULET, text)
    }

    private suspend fun Dialogue.askAboutAmulet() {
        chatNpc(happy, "Hello again! Any luck with that amulet?")
        if (eye.owns(access, EyeItems.AMULET)) {
            chatPlayer(neutral, "Not yet.")
            chatNpc(
                happy,
                "You should take it to your Z.M.I. friend in Varrock. Hopefully he can tell us " +
                    "where it came from.",
            )
            return
        }
        chatPlayer(sad, "Sorry, but I lost it.")
        chatNpc(shocked, "You lost a one of a kind ancient artefact?")
        chatPlayer(sad, "Yes...")
        chatNpc(
            happy,
            "Well, good job I found it again. Here you go. Take it to your Z.M.I. friend in " +
                "Varrock. Hopefully he can tell us where it came from.",
        )
        handOverAmulet("Persten hands you an amulet.", "an amulet")
    }

    /** UNVERIFIED: that he who lost the incantation is sent back like with the amulet. */
    private suspend fun Dialogue.readIncantation() {
        if (EyeItems.INCANTATION !in access.inv) {
            chatNpc(happy, "Hello again! Any luck with that amulet?")
            chatPlayer(neutral, "Not yet.")
            return
        }
        chatNpc(happy, "Hello again! Any luck with that amulet?")
        chatPlayer(happy, "Yes! I have an incantation that could lead us to wherever it came from.")
        chatNpc(happy, "Brilliant! Let's have a look.")
        eye.reach(access, EyeStage.INCANTATION_COPIED)
        objbox(
            "obj.tote_incantation",
            "You show the incantation to Persten and she quickly makes a copy for herself.",
        )
        returnAmulet()
    }

    private suspend fun Dialogue.returnAmulet() {
        chatNpc(happy, "Oh, fascinating! Hmm... But that would mean...")
        chatPlayer(quiz, "That would mean what?")
        chatNpc(angry, "Shhh! I'm thinking.")
        chatPlayer(silent, "...")
        chatNpc(quiz, "Yes... Two... no three more! Silly me! Counted myself didn't I.")
        chatNpc(
            quiz,
            "Well it should be fine. I can't see them saying no. After all, it's their symbol " +
                "as well...",
        )
        chatPlayer(confused, "What are you on about?")
        chatNpc(
            happy,
            "Oh yes, you're here! Brilliant! You'll be pleased to know that I've worked out " +
                "what we must do next.",
        )
        chatPlayer(quiz, "And that is?")
        chatNpc(
            happy,
            "Patience, young adventurer. Before we get to that, let me share with you my " +
                "theory on where this amulet came from.",
        )
        chatNpc(
            happy,
            "While you were gone, I was thinking about why the amulet would have magical " +
                "energy from both rune essence and the Abyss. All of a sudden, it hit me!",
        )
        chatPlayer(confused, "Ouch?")
        chatNpc(
            happy,
            "Quite the opposite! The source of this amulet must be an ancient teleportation " +
                "matrix to the runic altars, just like the one the Z.M.I. have in the Abyss!",
        )
        chatNpc(
            happy,
            "This is good news, in case you were wondering! Access to a teleportation matrix " +
                "like that will be life changing when it comes to my work!",
        )
        chatNpc(
            happy,
            "Of course, the rest of my order will be very happy as well. It'll completely " +
                "remove the advantage the Z.M.I. currently have. Now there's a balance that " +
                "Guthix himself would love!",
        )
        if (EyeItems.AMULET in access.inv) {
            chatNpc(
                happy,
                "Ah, but this talk of the Z.M.I. has reminded me of something. Could I have " +
                    "that amulet back?",
            )
            chatPlayer(neutral, "Here you go.")
            if (access.invDel(access.inv, EyeItems.AMULET).failure) return
            eye.reach(access, EyeStage.AMULET_RETURNED)
            objbox("obj.tote_amulet", "You give the amulet back to Persten.")
        } else {
            chatNpc(
                happy,
                "Ah, but this talk of the Z.M.I. has reminded me of something. You lost that " +
                    "amulet didn't you?",
            )
            chatPlayer(shifty, "Maybe...")
            chatNpc(happy, "Don't worry, I found it for you. I'll keep hold of it for now.")
            eye.reach(access, EyeStage.AMULET_RETURNED)
        }
        explainPlan()
    }

    private suspend fun Dialogue.explainPlan() {
        chatNpc(happy, "Now, just give me a moment...")
        access.soundSynth("synth.enchant_emerald_amulet")
        objbox("obj.tote_amulet", "Persten casts a spell on the amulet.")
        chatNpc(happy, "Ah, yes. Well, that's not surprising.")
        chatPlayer(confused, "What is it?")
        chatNpc(
            happy,
            "Your Z.M.I. friends cast a transmission spell on the amulet. Had we taken it " +
                "with us, it would have transmitted all sorts of information back to them " +
                "about the origin.",
        )
        chatNpc(
            happy,
            "It's not a problem. I suspected they might do something like this. The good news " +
                "is that this means they have no intention of using that incantation " +
                "themselves.",
        )
        chatNpc(
            happy,
            "Again, as expected. They prefer to lurk in the shadows. To be honest, I totally " +
                "understand. I've been known to do the same from time to time.",
        )
        chatNpc(
            happy,
            "Anyway, I've modified their spell to send false information to them. They'll be " +
                "none the wiser.",
        )
        chatPlayer(
            confused,
            "I thought you didn't care about religion? Why don't you want the Z.M.I. getting " +
                "that information?",
        )
        chatNpc(
            happy,
            "Oh, my friend, you misunderstand. I have no issues with the Z.M.I. having the " +
                "information, but I don't want them getting it before I've even had a chance " +
                "to determine what it is!",
        )
        chatPlayer(confused, "I see. So what now?")
        chatNpc(
            happy,
            "Yes, back to business! The incantation is quite complex, so we will need the " +
                "help of three other wizards to perform it. I'm afraid I'm not including you " +
                "in that, although you are very talented!",
        )
        chatPlayer(confused, "Thanks, I think... so where do we get these other wizards?")
        chatNpc(
            happy,
            "From the Wizards' Tower of course! My fellow wizards won't be able to resist " +
                "getting their hands on a teleportation matrix, especially one that may be " +
                "connected to the history of our order!",
        )
        chatNpc(
            happy,
            "Now, you head to the Wizards' Tower and show that incantation to Sedridor. I " +
                "have a couple of things to prepare first, but I will join you there soon.",
        )
        eye.reach(access, EyeStage.SEE_SEDRIDOR)
        chatNpc(shifty, "Oh, and whatever you do, don't mention the Z.M.I. while you're there.")
        chatPlayer(happy, "Alright, I'll see you soon.")
        chatNpc(
            happy,
            "Hey, if you want, I can teleport you to the Wizards' Tower. Consider it a " +
                "one-time gift from me.",
        )
        offerTeleport()
    }

    private suspend fun Dialogue.urgeOn() {
        chatNpc(quiz, "Hello again! Did you take that incantation to Sedridor?")
        val isLost = !eye.owns(access, EyeItems.INCANTATION)
        if (isLost) {
            chatPlayer(sad, "I may have lost it.")
            chatNpc(
                happy,
                "No matter, I can give you a copy of mine. Try not to lose it this time!",
            )
            if (access.invAdd(access.inv, EyeItems.INCANTATION).failure) {
                objbox(
                    EyeItems.INCANTATION,
                    "Persten tries to hand you a copy of the incantation, but you don't have " +
                        "enough room to take it.",
                )
                return
            }
            objbox(EyeItems.INCANTATION, "Persten hands you a copy of the incantation.")
        } else {
            chatPlayer(neutral, "Not yet.")
        }
        when {
            player.usedEyeTowerTeleport && isLost ->
                chatNpc(happy, "Now quickly! Time is of the essence!")
            player.usedEyeTowerTeleport ->
                chatNpc(
                    happy,
                    "Well hurry up! This could be the biggest discovery of our lifetimes!",
                )
            else -> {
                val urge =
                    if (isLost) "Now quickly! Time is of the essence!" else "Well hurry up!"
                chatNpc(
                    happy,
                    "$urge If you want, I can teleport you to the Wizards' Tower. Consider it a " +
                        "one-time gift from me.",
                )
                offerTeleport()
            }
        }
    }

    private suspend fun Dialogue.offerTeleport() {
        val accepts =
            menu(
                "Yes." to true,
                "No." to false,
                title = "Teleport to the Wizards' Tower? You can only use this teleport once.",
            )
        if (!accepts) {
            chatPlayer(neutral, "I think I'll walk.")
            chatNpc(happy, "Well let me know if you change your mind.")
            return
        }
        access.ifClose()
        access.teleportByWizard(checkNotNull(npc), WIZARDS_TOWER) {
            player.usedEyeTowerTeleport = true
        }
    }

    private companion object {
        const val GOODBYE = "See you around."
        const val REQUIRED_RUNECRAFT = 10
        val WIZARDS_TOWER = CoordGrid(3114, 3170)
    }
}

package org.rsmod.content.quest.area.morytania.priestinperil

import dev.openrune.types.MesAnimType
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.script.onApNpc1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpcU
import org.rsmod.content.quest.manager.ItemRewardDisplay
import org.rsmod.content.quest.manager.QuestClose
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.quest.manager.QuestScript
import org.rsmod.content.quest.manager.menu
import org.rsmod.content.quest.manager.rewards
import org.rsmod.content.quest.manager.startQuestPrompt
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.ScriptContext

class PriestInPeril :
    QuestScript(
        QUEST,
        "varp.priestperil",
        rewards {
            extra("Access to Morytania", beforeRewards = true)
            xp("stat.prayer", 1406.0)
            item(WOLFBANE, label = "The Wolfbane Dagger")
        },
        ItemRewardDisplay(WOLFBANE, zoom = 400),
        questVarbit = PROGRESS,
        closeDialogue = QuestClose.Never,
    ) {
    override fun ScriptContext.init() {
        check(quest.maxSteps == COMPLETE)
        onOpNpc1(CELL_DREZEL) { startDialogue(it.npc) { cellDrezel(it.npc) } }
        onApNpc1(CELL_DREZEL) {
            if (isWithinApRange(it.npc, CELL_TALK_RANGE)) {
                startDialogue(it.npc) { cellDrezel(it.npc) }
            } else {
                apRange(CELL_TALK_RANGE)
            }
        }
        onOpNpc1(MAUSOLEUM_DREZEL) { startDialogue(it.npc) { mausoleumDrezel(it.npc) } }
        onOpNpcU(MAUSOLEUM_DREZEL) {
            val obj = it.objType.internalName
            startDialogue(it.npc) { useOnMausoleumDrezel(obj) }
        }
    }

    fun stage(player: Player): Int = quest.getQuestStage(player)

    fun canPassBarrier(player: Player): Boolean {
        val stage = stage(player)
        if (stage >= BLESSED) return true
        return stage < COMPLETE && QuestRequirements.hasCompleted(player, quest.key)
    }

    fun canEnterTemple(player: Player): Boolean {
        val stage = stage(player)
        return stage >= ROALD_ANGRY || stage == 0 && QuestRequirements.hasCompleted(player, quest.key)
    }

    fun roaldOption(player: Player): String =
        when {
            stage(player) == 0 -> "I'm looking for a quest!"
            quest.isQuestCompleted(player) -> "About that job you gave me..."
            else -> "About that job I'm doing..."
        }

    suspend fun Dialogue.roaldTopic() {
        when (val stage = stage(player)) {
            0 -> roaldStart()
            STARTED -> roaldStarted()
            DOG_REQUESTED -> roaldDogRequested()
            DOG_KILLED -> roaldDogKilled()
            ROALD_ANGRY -> roaldAngry()
            MET_DREZEL -> roaldDrezelImprisoned()
            CELL_UNLOCKED,
            COFFIN_SEALED -> roaldWorkingOnIt(stage)
            else ->
                if (quest.isQuestCompleted(player)) {
                    roaldComplete()
                } else {
                    roaldWorkingOnIt(stage)
                }
        }
    }

    private suspend fun Dialogue.roaldStart() {
        chatPlayer(neutral, "I'm looking for a quest!")
        chatNpc(
            neutral,
            "A quest you say? Hmm... What an odd request to make of the King. It's funny you " +
                "should mention it though, as there is something you can do for me.",
        )
        chatNpc(
            quiz,
            "Are you aware of Paterdomus? It's a temple east of here. It stands on the holy River " +
                "Salve and guards the only passage into the deadly vampyre-infested lands of " +
                "Morytania.",
        )
        val heardOfIt =
            choice2("Yes, I think I've heard of it.", true, "No, I don't think I know it...", false)
        if (!heardOfIt) {
            // TODO(content): Roald's reply when the player has not heard of Paterdomus.
            chatPlayer(neutral, "No, I don't think I know it...")
            return
        }
        chatPlayer(neutral, "Yes, I think I've heard of it.")
        chatNpc(
            neutral,
            "Very good. Well, it has been some days since last I heard from Drezel, the priest " +
                "who lives there. Be a sport and go check in on the silly old codger for me, " +
                "would you?",
        )
        if (player.combatLevel < RECOMMENDED_COMBAT) {
            mesbox(
                "Before starting this quest, be aware that your combat level is lower than the " +
                    "recommended level of $RECOMMENDED_COMBAT."
            )
        }
        if (!startQuestPrompt(quest)) {
            chatPlayer(neutral, "No. That sounds boring.")
            chatNpc(
                neutral,
                "Yes, I dare say it does. I wouldn't even have mentioned it had you not seemed to " +
                    "be looking for something to do anyway.",
            )
            return
        }
        quest.setQuestStage(access, STARTED)
        chatPlayer(neutral, "Sure. I don't have anything better to do right now.")
        chatNpc(
            happy,
            "Many thanks, adventurer! I would have sent one of the squires, but they wanted " +
                "payment for it!",
        )
        roaldQuestions(farewell = "I'll get going.", withDirections = false)
    }

    private suspend fun Dialogue.roaldStarted() {
        chatPlayer(quiz, "About that job I'm doing...")
        chatNpc(neutral, "You have news of Drezel for me?")
        roaldQuestions(farewell = "I have to go.", withDirections = true)
    }

    private suspend fun Dialogue.roaldQuestions(farewell: String, withDirections: Boolean) {
        while (true) {
            val options = buildList {
                if (withDirections) add("Where am I supposed to go again?" to RoaldQuestion.Where)
                add("Why do you care about Drezel anyway?" to RoaldQuestion.Why)
                add("Do I get a reward for this?" to RoaldQuestion.Reward)
                add(farewell to RoaldQuestion.Leave)
            }
            when (menu(options)) {
                RoaldQuestion.Where -> roaldDirections()
                RoaldQuestion.Why -> roaldWhyDrezel()
                RoaldQuestion.Reward -> roaldReward()
                RoaldQuestion.Leave -> {
                    chatPlayer(neutral, farewell)
                    return
                }
            }
        }
    }

    private suspend fun Dialogue.roaldDirections() {
        chatPlayer(quiz, "Where am I supposed to go again?")
        chatNpc(
            neutral,
            "The temple of Paterdomus where Drezel lives. It is but a short journey east from " +
                "here. It lies at the source of the River Salve. Don't worry, you can't miss it.",
        )
    }

    private suspend fun Dialogue.roaldWhyDrezel() {
        chatPlayer(quiz, "Why do you care about Drezel anyway?")
        chatNpc(
            neutral,
            "Well, that is a slightly impertinent question to ask of your King, but I shall " +
                "overlook it this time.",
        )
        chatNpc(
            neutral,
            "As you are no doubt aware, this kingdom worships Saradomin, the god of wisdom and " +
                "order. As such, it is a peaceful place to live and prosper.",
        )
        chatNpc(
            neutral,
            "Paterdomus, the temple where Drezel lives, stands on the eastern border of " +
                "Misthalin. It guards the only passage into the evil lands of Morytania.",
        )
        chatPlayer(quiz, "Evil?")
        chatNpc(
            neutral,
            "Oh yes. Morytania is a fearful place, filled to the brim with accursed servants of " +
                "the chaos god Zamorak. All of them are terrible, but none more so than the " +
                "rulers of the region, the vampyres.",
        )
        chatNpc(
            neutral,
            "Thankfully, the sacred River Salve marks a natural border between Misthalin and " +
                "Morytania. The waters of the river have been blessed with Saradomin's almighty " +
                "power, preventing any invasion by the vampyres.",
        )
        chatNpc(
            neutral,
            "Drezel is descended from one of the original Saradominist priests who first blessed " +
                "the river. His job is to ensure nothing happens to the river that might allow " +
                "the evil of Morytania to invade this land.",
        )
        chatNpc(
            neutral,
            "This is the reason why the lack of communication from him bothers me somewhat, " +
                "although I am sure it's nothing too serious. Nobody would dare to try and attack " +
                "our kingdom!",
        )
    }

    private suspend fun Dialogue.roaldReward() {
        chatPlayer(quiz, "Do I get a reward for this?")
        chatNpc(
            neutral,
            "You will be rewarded with the knowledge that you have done the right thing and " +
                "assisted the King of Misthalin.",
        )
        chatPlayer(confused, "So... that would be a 'no' then?")
        chatNpc(neutral, "That is correct.")
    }

    private suspend fun Dialogue.roaldDogRequested() {
        chatPlayer(quiz, "About that job I'm doing...")
        chatNpc(neutral, "You have news of Drezel for me?")
        chatPlayer(
            confused,
            "Well... I went to the temple like you asked me to... and I spoke to someone inside...",
        )
        chatNpc(neutral, "Ah, well that must have been Drezel then. What did he say?")
        chatPlayer(
            confused,
            "Well... he seemed to be having some kind of trouble. He asked for my help.",
        )
        VarPlayerIntMapSetter.set(player, RETURNED_TO_ROALD, 1)
        chatNpc(
            neutral,
            "Well, I expect you to offer him your full assistance in whatever he needs.",
        )
        chatPlayer(confused, "But-")
        chatNpc(
            neutral,
            "Now, run along. I have a lot to do and it sounds like Drezel needs you.",
        )
        chatPlayer(confused, "Well... okay then.")
    }

    private suspend fun Dialogue.roaldDogKilled() {
        chatPlayer(quiz, "About that job I'm doing...")
        chatNpc(neutral, "You have news of Drezel for me?")
        chatPlayer(
            neutral,
            "Well, I went to the temple and spoke to... Drezel. He asked me to kill a dog in the " +
                "mausoleum.",
        )
        chatNpc(shocked, "A dog? Tell me you didn't do it?!")
        chatPlayer(confused, "Well...")
        chatNpc(angry, "Are you a complete imbecile?")
        if (vars[RETURNED_TO_ROALD] == 1) {
            chatPlayer(
                confused,
                "I tried to tell you it was a bit suspicious, but you told me to help Drezel!",
            )
        } else {
            chatPlayer(confused, "Well, it was a bit suspicious, but you told me to help Drezel!")
        }
        chatNpc(
            angry,
            "Do you even realise what you've done? That mausoleum contains the only passage " +
                "between Morytania and Misthalin! Not only that, it's built right over the source " +
                "of the River Salve!",
        )
        chatNpc(
            angry,
            "That 'dog' was responsible for guarding the entrance to the mausoleum! With it " +
                "gone, there's nothing to stop someone from sabotaging the blessings on the " +
                "river. Thanks to you, all of Misthalin is now at risk!",
        )
        chatPlayer(sad, "But Drezel...")
        chatNpc(
            angry,
            "Do you not see what's happened here, you absolute cretin! Obviously some fiend has " +
                "done something to Drezel and tricked your feeble intellect into helping them!",
        )
        quest.setQuestStage(access, ROALD_ANGRY)
        VarPlayerIntMapSetter.set(player, MONK_HUNT, HUNT_ALL)
        chatNpc(
            angry,
            "Now you get back there and get this mess sorted out. If you don't do whatever is " +
                "necessary to safeguard this kingdom from attack, I will see you beheaded for " +
                "high treason!",
        )
        chatPlayer(sad, "Y-yes, your highness.")
    }

    private suspend fun Dialogue.roaldAngry() {
        chatPlayer(quiz, "About that job I'm doing...")
        chatNpc(angry, "Why haven't you ensured the border with Morytania is secure yet?")
        chatPlayer(
            confused,
            "Okay, okay... I'm going, I'm going... There's no need to shout...",
        )
        chatNpc(
            angry,
            "No need to shout?! Listen, and listen well, and see if your puny mind can " +
                "comprehend this: if the border is not protected, then we are all at the mercy " +
                "of the vampyres!",
        )
        chatNpc(
            angry,
            "I would say that me shouting at you for your incompetence is the least of your " +
                "worries right now. Now get yourself back to Paterdomus! At once!",
        )
    }

    private suspend fun Dialogue.roaldDrezelImprisoned() {
        chatPlayer(quiz, "About that job I'm doing...")
        chatNpc(quiz, "Is the border with Morytania secure yet?")
        chatPlayer(
            neutral,
            "Not yet, but I'm working on it. First I need to free Drezel. He's been imprisoned by " +
                "some Zamorakian monks.",
        )
        chatNpc(
            angry,
            "What? This is wholly unacceptable! I order you to do all that you can to free Drezel " +
                "immediately!",
        )
        chatPlayer(neutral, "Yes, as I said, that's what I'm working on.")
        chatNpc(happy, "Good work! Always a place for quick thinkers in my kingdom!")
    }

    private suspend fun Dialogue.roaldWorkingOnIt(stage: Int) {
        chatPlayer(quiz, "About that job I'm doing...")
        chatNpc(quiz, "Is the border with Morytania secure yet?")
        chatPlayer(neutral, "Not yet, but Drezel and I are working on it.")
        if (stage < MEET_UNDERGROUND) {
            chatNpc(
                neutral,
                "Well, best you get back to it then. This is a matter of national security and " +
                    "if I find out we are vulnerable I will hold you personally responsible!",
            )
            chatPlayer(neutral, "Yes, your highness.")
        } else {
            chatNpc(happy, "Good, good. Keep up the good work.")
        }
    }

    private suspend fun Dialogue.roaldComplete() {
        chatPlayer(neutral, "About that job you gave me...")
        chatNpc(
            happy,
            "Ah, yes, we recieved word from Drezel. I hear the Salve is safe once more. Very " +
                "good work!",
        )
        chatPlayer(
            quiz,
            "Thank you. Will you be sending some soldiers over to sort out those Zamorakians?",
        )
        chatNpc(
            neutral,
            "Yes, yes, we'll make sure they're dealt with. Might take a little while, mind you. " +
                "Lots of priorities to balance around here. I'm sure we'll have them gone before " +
                "the end of the year though.",
        )
        chatPlayer(confused, "Right...")
    }

    suspend fun Dialogue.cellDrezel(npc: Npc) {
        when (stage(player)) {
            ROALD_ANGRY -> cellDrezelIntro()
            MET_DREZEL -> cellDrezelWaiting()
            CELL_UNLOCKED -> {
                chatPlayer(happy, "The key fit the lock!")
                cellDrezelFreed(npc)
            }
            COFFIN_SEALED -> {
                chatPlayer(
                    happy,
                    "I poured the blessed water over the coffin. That vampyre shouldn't cause " +
                        "us any trouble now.",
                )
                quest.setQuestStage(access, MEET_UNDERGROUND)
                chatNpc(
                    neutral,
                    "Excellent work, adventurer! Now, meet me down in the mausoleum. We need to " +
                        "revert the damage those Zamorakians did as soon as possible!",
                )
            }
            else -> {
                chatNpc(
                    neutral,
                    "Meet me down in the mausoleum. We need to revert the damage those " +
                        "Zamorakians did as soon as possible!",
                )
                chatPlayer(neutral, "Okay.")
            }
        }
    }

    private suspend fun Dialogue.cellDrezelIntro() {
        chatPlayer(neutral, "Hello.")
        chatNpc(
            shocked,
            "Oh! You do not appear to be one of those Zamorakians who imprisoned me! Who are you " +
                "and why are you here?",
        )
        chatPlayer(
            neutral,
            "My name's ${player.displayName}. King Roald sent me to find out what was going on " +
                "at the temple. I take it you're Drezel?",
        )
        chatNpc(
            happy,
            "That's right! Oh, praise be to Saradomin! I feared that when those Zamorakians " +
                "attacked this place, Misthalin would be doomed!",
        )
        chatPlayer(quiz, "Why? What are they planning to do?")
        chatNpc(
            neutral,
            "I believe they aim to desecrate the blessings placed upon the holy River Salve by " +
                "the Seven Priestly Warriors themselves! We'd be left defenceless against the " +
                "vampyres of Morytania!",
        )
        if (choice2("Seven Priestly Warriors?", true, "What do we do?", false)) {
            chatPlayer(neutral, "Seven Priestly Warriors?")
            chatNpc(
                neutral,
                "Indeed. While this isn't the... ideal time for a history lesson, this knowledge " +
                    "may help you with our next steps, so allow me to explain...",
            )
            templeHistory()
            chatPlayer(
                quiz,
                "I see. And you think those Zamorakians are going to try and remove the " +
                    "blessings on the river?",
            )
            chatNpc(sad, "I fear that is almost certainly their goal.")
            chatPlayer(quiz, "So what do we do?")
        } else {
            chatPlayer(quiz, "What do we do?")
        }
        if (player.inv.contains(GOLDEN_KEY) || player.inv.contains(IRON_KEY)) {
            chatNpc(
                neutral,
                "First, we need to get me out of this cell. The leader of those Zamorakians " +
                    "probably has the key.",
            )
            chatPlayer(happy, "Yes, I think I might have it here.")
            chatNpc(neutral, "Excellent work! However, that isn't our only problem.")
            chatPlayer(quiz, "What do you mean?")
            chatNpc(
                neutral,
                "When the Salve was first blessed, a small number of vampyres were left trapped " +
                    "on this side of it. They were heavily weakened, but still posed a dangerous " +
                    "threat.",
            )
        } else {
            chatNpc(
                neutral,
                "First, we need to get me out of this cell. The leader of those Zamorakians " +
                    "probably has the key. I believe he's the one in the hood.",
            )
            chatPlayer(
                quiz,
                "So I need to go and find this key. Anything else I should be aware of?",
            )
            chatNpc(
                neutral,
                "I'm afraid so. When the Salve was first blessed, a small number of vampyres " +
                    "were left trapped on this side of it. They were heavily weakened, but still " +
                    "posed a dangerous threat.",
            )
        }
        chatNpc(
            neutral,
            "Even with them weakened, the brave Saradominists who built this temple were unable " +
                "to kill them. Instead, they trapped them in coffins and buried them outside the " +
                "temple.",
        )
        chatNpc(
            neutral,
            "This coffin here contains one of those vampyres. The Zamorakians must have dug it " +
                "up and brought it in here with them.",
        )
        chatPlayer(confused, "But why?")
        chatNpc(
            neutral,
            "Well, as those fiends pointed out to me with delight, as I am the descendant of one " +
                "of the Seven Priestly Warriors who blessed the river, it will likely recognise " +
                "the smell of my blood.",
        )
        chatNpc(
            neutral,
            "If I get too close, it will probably wake up and kill me, very slowly and painfully.",
        )
        chatPlayer(quiz, "Maybe I could kill it somehow?")
        chatNpc(
            neutral,
            "I would not risk waking it. Even now, it could pose a huge threat. The priests of " +
                "old would incapacitate trapped vampyres with the blessings of Saradomin. Perhaps " +
                "there's a way for you do the same.",
        )
        quest.setQuestStage(access, MET_DREZEL)
        VarPlayerIntMapSetter.set(player, MONK_HUNT, HUNT_LEADER)
        chatPlayer(
            neutral,
            "Right. So, I need to find the key to your cell and do something about the vampyre. " +
                "Got it.",
        )
        chatNpc(neutral, "Good luck.")
    }

    private suspend fun Dialogue.templeHistory() {
        chatNpc(
            neutral,
            "It is said that many years ago, the land that is now Morytania was a peaceful " +
                "Saradominist kingdom. Alas, all that ended when the vampyres invaded, claiming " +
                "the land as their own.",
        )
        chatNpc(
            neutral,
            "Morytania wasn't enough for them though. Soon, they set their sights on these lands " +
                "as well. Misthalin would have quickly fallen to the vampyres, were it not for " +
                "the bravery of the Seven Priestly Warriors.",
        )
        chatNpc(
            neutral,
            "They led the armies of Misthalin against the vampyres, with the war culminating in " +
                "a great battle that took place right where this temple stands.",
        )
        chatNpc(
            neutral,
            "For ten days and nights they fought, never sleeping, never eating, fuelled only by " +
                "their faith in Saradomin.",
        )
        chatNpc(
            neutral,
            "On the eleventh day, reinforcements arrived, but when they did, they found the Seven " +
                "Priestly Warriors had been slain by the vampyres, along with most of their " +
                "forces.",
        )
        chatNpc(
            neutral,
            "However, their sacrifice was not in vain. Before they were defeated, the Seven " +
                "Priestly Warriors managed to bless the Salve with the holy power of Saradomin.",
        )
        chatNpc(
            neutral,
            "Those blessings remain to this day, ensuring no vampyre can cross the river. The " +
                "temple here was built soon after. It guards the source of the River Salve, and " +
                "acts as the only passage into Morytania.",
        )
        chatPlayer(quiz, "And what about the mausoleum below?")
        chatNpc(
            neutral,
            "That is the most important part of the temple, for it is where the passage into " +
                "Morytania is found. It is also the final resting place of the Seven Priestly " +
                "Warriors.",
        )
        chatNpc(
            neutral,
            "Their tombs are built around the well that provides direct access to the source of " +
                "the Salve, with a golden gift placed upon each of the tombs as a mark of respect.",
        )
    }

    private suspend fun Dialogue.cellDrezelWaiting() {
        chatNpc(
            quiz,
            "How goes it, adventurer? Any luck in finding the key to the cell or a way of " +
                "stopping the vampyre yet?",
        )
        when {
            player.inv.contains(IRON_KEY) -> {
                chatPlayer(neutral, "I have this key I found down in the mausoleum.")
                chatNpc(
                    happy,
                    "Excellent work! Quickly, try it on the gate, and see if it will free me!",
                )
            }
            player.inv.contains(GOLDEN_KEY) -> {
                chatPlayer(
                    confused,
                    "I have this key I took from the leader of the Zamorakians, but it doesn't " +
                        "seem to fit the lock on the gate.",
                )
                chatNpc(
                    confused,
                    "Strange... The right key must be nearby. Maybe they hid it somewhere...",
                )
            }
            player.inv.contains(MURKY_WATER) -> {
                chatPlayer(
                    quiz,
                    "I have some water from the Salve. Do you think we could use this to deal " +
                        "with the vampyre?",
                )
                chatNpc(
                    neutral,
                    "Hmm... Yes, that could work. However, I'll first need to see if it's " +
                        "already been desecrated by those Zamorakians.",
                )
                chatPlayer(neutral, "Which means I'm going to need to get this gate open first.")
                chatNpc(neutral, "Indeed.")
            }
            else -> {
                chatPlayer(sad, "No, not yet...")
                chatNpc(
                    neutral,
                    "Well, don't give up adventurer! The key must be nearby. Most likely the " +
                        "leader of those Zamorakians has it. I believe he's the one in the hood.",
                )
                chatNpc(
                    neutral,
                    "As for the vampyre, the priests of old would incapacitate the ones they'd " +
                        "trapped with the blessings of Saradomin. Perhaps there's a way for you " +
                        "do the same.",
                )
            }
        }
        if (choice2("Could you tell me more about this temple?", true, "I'll get going.", false)) {
            chatPlayer(quiz, "Could you tell me more about this temple?")
            templeHistory()
            chatPlayer(neutral, "I see. Thanks for the information. I'll get going.")
        } else {
            chatPlayer(neutral, "I'll get going.")
        }
    }

    suspend fun Dialogue.cellDrezelFreed(npc: Npc) {
        if (player.inv.contains(BLESSED_WATER)) {
            chatNpc(
                happy,
                "Excellent work getting the cell unlocked! Now we just need the vampyre dealing " +
                    "with. That water I blessed for you should do it. Pour it on the coffin, " +
                    "quickly!",
            )
            return
        }
        if (!player.inv.contains(MURKY_WATER)) {
            chatNpc(
                happy,
                "Excellent work! Now we just need the vampyre dealing with. The priests of old " +
                    "would incapacitate the ones they'd trapped with the blessings of Saradomin.",
            )
            chatPlayer(quiz, "Blessings of Saradomin? How did they do that?")
            chatNpc(neutral, "The most common way was with holy water.")
            chatPlayer(quiz, "Like the water of the Salve perhaps?")
            chatNpc(
                neutral,
                "Well, that may well depend on if the Zamorakians have already desecrated it. " +
                    "One step at a time though. First, why don't you try and get hold of some?",
            )
            return
        }
        chatNpc(happy, "Excellent work! Now we just need the vampyre dealing with.")
        chatPlayer(quiz, "Well, I have some water from the Salve here.")
        chatNpc(happy, "Very good. Let me have a look at it.")
        if (!blessWater(access, npc)) {
            return
        }
        val firstBlessing = vars[SALVE_DIALOGUE] == 0
        VarPlayerIntMapSetter.set(player, SALVE_DIALOGUE, 1)
        objbox(
            BLESSED_WATER,
            ZOOM,
            "Drezel inspects the water. He then says some sort of prayer.",
        )
        if (firstBlessing) {
            chatNpc(
                concerned,
                "It's as I feared. Those Zamorakians have already desecrated the Salve. However, " +
                    "I've managed to purify this water again with the blessings of Saradomin. You " +
                    "should be able to use it against the vampyre now.",
            )
            chatPlayer(neutral, "I'll do that right away.")
        }
    }

    private fun blessWater(access: ProtectedAccess, npc: Npc): Boolean {
        if (access.invReplace(access.inv, MURKY_WATER, 1, BLESSED_WATER).failure) {
            return false
        }
        blessingEffect(access, npc)
        return true
    }

    private fun blessingEffect(access: ProtectedAccess, npc: Npc) {
        npc.facePlayer(access.player)
        npc.anim(BLESSING_SEQ)
        access.spotanim(BLESSING_SPOTANIM, height = BLESSING_HEIGHT)
        access.soundSynth(BLESSING_SYNTH)
    }

    suspend fun Dialogue.mausoleumDrezel(npc: Npc) {
        val stage = stage(player)
        when {
            stage == MEET_UNDERGROUND -> mausoleumIntro()
            stage < COMPLETE && vars[ALL_ESSENCE_DELIVERED] == 0 -> essenceTalk()
            stage <= COMPLETE -> {
                if (stage < COMPLETE && !quest.completeQuest(access)) return
                if (vars[ENDING_DIALOGUE] == 0) {
                    zamorakiansUpstairs()
                } else {
                    chatPlayer(quiz, "So can I pass through that barrier now?")
                }
                blessPlayer(npc)
            }
            else -> postQuestDrezel()
        }
    }

    private suspend fun Dialogue.zamorakiansUpstairs() {
        chatPlayer(quiz, "What's going to happen with those Zamorakians upstairs?")
        zamorakiansReply()
        chatPlayer(
            quiz,
            "I see. But everything else is sorted now? Does that mean I can pass through that " +
                "barrier?",
        )
    }

    private suspend fun Dialogue.zamorakiansReply() {
        chatNpc(
            neutral,
            "They hopefully shouldn't be too much trouble now that their leader is dead, but I " +
                "will write to the King and ask him to make sure they're dealt with properly.",
        )
        VarPlayerIntMapSetter.set(player, ENDING_DIALOGUE, 1)
    }

    private suspend fun Dialogue.mausoleumIntro() {
        chatNpc(
            neutral,
            "Ah, ${player.displayName}. Glad you made it. Things are worse than I feared down " +
                "here. I'm not sure if I will be able to repair the damage.",
        )
        chatPlayer(quiz, "How bad is it?")
        chatNpc(
            sad,
            "From what I can tell, those Zamorakians used some kind of potion to pollute the " +
                "Salve. With this being the source, it has already started to spread down the " +
                "river.",
        )
        chatNpc(
            sad,
            "Before long, the blessings placed upon the river will be irreversably damaged. " +
                "There will be nothing to stop the vampyres from invading Misthalin at their " +
                "leisure.",
        )
        chatPlayer(quiz, "Could you not bless the river like you did with that water earlier?")
        chatNpc(
            sad,
            "I'm afraid not. Blessing a small bucket is one thing, but the power I have from " +
                "Saradomin is nowhere near enough to cleanse an entire river.",
        )
        chatNpc(
            neutral,
            "However, I believe there might still be a way to undo this, but I'm going to need " +
                "your help. This passage is the only route between Morytania and Misthalin. The " +
                "barrier here draws power from the river.",
        )
        chatNpc(
            neutral,
            "I have managed to reinforce the barrier, but I must continue focussing on it to " +
                "keep it intact. While I do that, I will need you to soak up the evil magic that " +
                "potion has released into the river.",
        )
        chatPlayer(quiz, "Soak up the magic? How?")
        chatNpc(
            neutral,
            "I'm sure you know of runes, used by mages to power their spells. The essence used " +
                "to create them absorbs magical potential from runic altars to be released later.",
        )
        chatPlayer(
            quiz,
            "Ah, I see where this is going. You think we can use some rune essence to absorb the " +
                "magic that potion released into the Salve?",
        )
        quest.setQuestStage(access, ESSENCE_START)
        chatNpc(
            neutral,
            "Exactly. If you could bring me fifty essence, I should be able to reverse the " +
                "damage done. Be quick though. The longer we wait, the worse things will get.",
        )
    }

    private suspend fun Dialogue.essenceTalk() {
        val held = ESSENCE.sumOf { player.inv.count(it) }
        if (held == 0) {
            if (NOTED_ESSENCE.any { player.inv.contains(it) }) {
                chatPlayer(happy, "I brought you some rune essence.")
                chatNpc(
                    confused,
                    "You have brought me notes saying 'I promise to pay the bearer on demand the " +
                        "listed number of Rune Essence.' How is that supposed to help me?",
                )
            } else if (stage(player) == ESSENCE_START) {
                chatPlayer(quiz, "What am I supposed to do again?")
                chatNpc(
                    neutral,
                    "Bring me fifty rune essence so that I can undo the damage done by those " +
                        "Zamorakians.",
                )
            } else {
                chatPlayer(quiz, "How much more essence do I need to bring you?")
                chatNpc(neutral, "I need ${essenceRemaining(player)} more.")
            }
            return
        }
        if (stage(player) == ESSENCE_START) {
            chatPlayer(happy, "I brought you some rune essence.")
        } else {
            chatPlayer(happy, "I brought you some more essence.")
        }
        if (giveEssence(access, held) == 0) {
            return
        }
        if (vars[ALL_ESSENCE_DELIVERED] == 1) {
            finalDelivery()
        } else {
            chatNpc(neutral, "Thank you. I need ${essenceRemaining(player)} more.")
        }
    }

    private suspend fun Dialogue.useOnMausoleumDrezel(obj: String) {
        if (
            obj !in ESSENCE ||
                stage(player) !in ESSENCE_START until COMPLETE ||
                vars[ALL_ESSENCE_DELIVERED] == 1
        ) {
            access.mes("Nothing interesting happens.")
            return
        }
        if (giveEssence(access, 1) == 0) {
            return
        }
        if (vars[ALL_ESSENCE_DELIVERED] == 1) {
            finalDelivery()
        }
    }

    private suspend fun Dialogue.giveEssence(access: ProtectedAccess, max: Int): Int {
        val given = takeEssence(access, max)
        if (given != 0) {
            objbox(ESSENCE_ICON, ZOOM, "You give Drezel some essence.")
        }
        return given
    }

    fun takeEssence(access: ProtectedAccess, max: Int): Int {
        val stage = stage(access.player)
        if (stage !in ESSENCE_START until COMPLETE || access.vars[ALL_ESSENCE_DELIVERED] == 1) {
            return 0
        }
        var remaining = minOf(max, essenceRemaining(access.player))
        var given = 0
        for (essence in ESSENCE) {
            if (remaining == 0) break
            val count = minOf(remaining, access.inv.count(essence))
            if (count == 0) continue
            if (access.invDel(access.inv, essence, count).failure) continue
            given += count
            remaining -= count
        }
        if (given == 0) {
            return 0
        }
        val target = stage + given
        quest.setQuestStage(access, minOf(target, COMPLETE - 1))
        if (target >= COMPLETE) {
            VarPlayerIntMapSetter.set(access.player, ALL_ESSENCE_DELIVERED, 1)
        }
        return given
    }

    fun essenceRemaining(player: Player): Int =
        if (player.vars[ALL_ESSENCE_DELIVERED] == 1) 0
        else (COMPLETE - stage(player)).coerceAtLeast(0)

    private suspend fun Dialogue.finalDelivery() {
        val drezel = npc ?: return
        chatNpc(
            neutral,
            "Excellent! That should do it! I will bless these stones and place them within the " +
                "well so they can soak up the magic from that potion. Misthalin will be safe " +
                "from the vampyres once more!",
        )
        chatPlayer(quiz, "What about the Zamorakians upstairs?")
        zamorakiansReply()
        chatNpc(
            neutral,
            "For now though, please take this dagger. It has been handed down within my family " +
                "for generations and is filled with the power of Saradomin. Consider it a small " +
                "thank you for your help here.",
        )
        if (!quest.completeQuest(access)) return
        chatPlayer(quiz, "So can I pass through that barrier now?")
        blessPlayer(drezel)
    }

    private suspend fun Dialogue.blessPlayer(npc: Npc) {
        chatNpc(
            neutral,
            "Into Morytania? Yes, you can. The barrier will prevent the servants of Zamorak from " +
                "entering Misthalin, but it is safe for those blessed by Saradomin.",
        )
        chatNpc(
            neutral,
            "I must warn you though, Morytania is an evil land. The region is filled with " +
                "creatures and monsters more terrifying than any you'll find on this side of the " +
                "Salve.",
        )
        chatNpc(
            neutral,
            "Worst of all are the vampyres, the rulers of Morytania. Be very cautious of their " +
                "kind. Many are completely immune to human weaponry. Those that aren't, are still " +
                "very hard to kill.",
        )
        chatPlayer(quiz, "I'll be careful. Anything else I should know?")
        chatNpc(
            neutral,
            "The first settlement you'll likely come across is Canifis, a town of werewolves. " +
                "They probably won't attack you unless provoked, but you should still be " +
                "cautious.",
        )
        chatNpc(
            neutral,
            "You should keep that dagger I gave you to hand. Its magic will prevent them from " +
                "taking on their wolf form.",
        )
        chatPlayer(neutral, "I see. Thanks.")
        chatNpc(
            neutral,
            "One last thing. While in Morytania, stay alert for any mention of the Myreque.",
        )
        chatPlayer(quiz, "The Myreque?")
        chatNpc(
            neutral,
            "Yes. They're a band of freedom fighters. They fight to protect the humans trapped in " +
                "Morytania from the tyranny of the vampyres. Their hope is to one day rid the " +
                "region of all evil.",
        )
        chatNpc(
            neutral,
            "Veliaf, the leader of their Mort Myre group, is an old friend. I imagine they'd " +
                "appreciate the help of someone like you, if you can find them.",
        )
        chatPlayer(neutral, "I'll keep an eye out for them.")
        chatNpc(
            neutral,
            "Right, I think that's everything. Just the blessing itself now. Hold still a moment.",
        )
        VarPlayerIntMapSetter.set(player, PROGRESS, BLESSED)
        blessingEffect(access, npc)
        mesbox("Drezel blesses you, allowing you to pass through the barrier into Morytania.")
        chatNpc(neutral, "Good luck out there. Stay safe.")
        if (
            choice2(
                "Is there anything else I can do to help you out?",
                true,
                "And you. See you later.",
                false,
            )
        ) {
            askForWork()
        } else {
            chatPlayer(neutral, "And you. See you later.")
        }
    }

    private suspend fun Dialogue.postQuestDrezel() {
        if (!ownsWolfbane(player)) {
            chatPlayer(sad, "I've lost my wolfbane dagger.")
            if (player.inv.isFull()) {
                chatNpc(
                    neutral,
                    "Yes I know, but you have no space for a it at the moment so I can't return " +
                        "it to you.",
                )
                return
            }
            if (access.invAdd(access.inv, WOLFBANE).failure) {
                return
            }
            chatNpc(
                happy,
                "Yes I know! Luckily for you it washed up on the banks of the Salve earlier! " +
                    "Here, take it again, but please try and be more careful this time. It's a " +
                    "family heirloom after all!",
            )
            chatPlayer(happy, "Thanks for that!")
            return
        }
        askForWork()
    }

    private suspend fun Dialogue.askForWork() {
        chatPlayer(
            quiz,
            "Hello again, Drezel. Is there anything that I can help you out with around here?",
        )
        // TODO(content): [quest:nature_spirit] offer the quest once it is implemented.
        chatNpc(neutral, "Well... I don't think so. There's not much to do in that place.")
    }

    fun ownsWolfbane(player: Player): Boolean =
        player.inv.contains(WOLFBANE) ||
            player.worn.contains(WOLFBANE) ||
            player.invMap.getOrPut(BANK).contains(WOLFBANE)

    private val Dialogue.concerned: MesAnimType
        get() = mesanim(CONCERNED)

    override fun subTitle() =
        "talking to <col=800000>King Roald</col> in <col=800000>Varrock Palace</col>."

    override fun questLog(player: ProtectedAccess) = questJournal(player) {
        PriestInPerilJournal.progress(stage(player.player), essenceRemaining(player.player))
            .forEach { addRawLine(it) }
    }

    override fun completedLog(player: ProtectedAccess) = questJournal(player) {
        PriestInPerilJournal.completed(stage(player.player) >= BLESSED).forEach { addRawLine(it) }
    }

    private enum class RoaldQuestion {
        Where,
        Why,
        Reward,
        Leave,
    }

    companion object {
        const val QUEST = "quest_priestinperil"
        const val PROGRESS = "varbit.priest_peril_progress"

        const val STARTED = 1
        const val DOG_REQUESTED = 2
        const val DOG_KILLED = 3
        const val ROALD_ANGRY = 4
        const val MET_DREZEL = 5
        const val CELL_UNLOCKED = 6
        const val COFFIN_SEALED = 7
        const val MEET_UNDERGROUND = 8
        const val ESSENCE_START = 10
        const val COMPLETE = 60
        const val BLESSED = 61

        const val RETURNED_TO_ROALD = "varbit.priestperil_returned_to_roald"
        const val RETURNED_TO_FAKE_DREZEL = "varbit.priestperil_returned_to_fake_drezel"
        const val MONK_HUNT = "varbit.priestperilevilmonk_hunt"
        const val MONK_DEAD = "varbit.priestperilevilmonk_dead"
        const val TRIED_FAKE_KEY = "varbit.priestperil_tried_fake_key"
        const val ENDING_DIALOGUE = "varbit.priestperil_ending_dialogue"
        const val SALVE_DIALOGUE = "varbit.priestperil_salve_dialogue"
        const val ALL_ESSENCE_DELIVERED = "varbit.priestperil_all_essence_delivered"
        const val HUNT_ALL = 1
        const val HUNT_LEADER = 2

        const val GOLDEN_KEY = "obj.pipkey_gold"
        const val IRON_KEY = "obj.pipkey_iron"
        const val MURKY_WATER = "obj.bucket_murkywater"
        const val BLESSED_WATER = "obj.bucket_blessedwater"
        const val EMPTY_BUCKET = "obj.bucket_empty"
        const val WOLFBANE = "obj.dagger_wolfbane"
        const val ZOOM = 400

        const val CELL_DREZEL = "npc.priestperiltrappedmonk"
        const val MAUSOLEUM_DREZEL = "npc.priestperiltrappedmonk2"

        private const val RECOMMENDED_COMBAT = 15
        private const val CELL_TALK_RANGE = 3
        private const val BANK = "inv.bank"
        private const val CONCERNED = "mesanim.priest_peril_concerned"
        private const val ESSENCE_ICON = "obj.blankrune_high"
        private const val BLESSING_SEQ = "seq.human_castentangle"
        private const val BLESSING_SPOTANIM = "spotanim.heal_casting"
        private const val BLESSING_SYNTH = "synth.heal"
        private const val BLESSING_HEIGHT = 120
        private val ESSENCE = listOf("obj.blankrune", "obj.blankrune_high")
        private val NOTED_ESSENCE = listOf("obj.cert_blankrune", "obj.cert_blankrune_high")
    }
}

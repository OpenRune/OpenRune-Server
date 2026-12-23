package org.rsmod.content.minigames.gotr.quest

import dev.openrune.types.MesAnimType
import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.dialogue.DialogueTopic
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.manager.menu
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * What the people of the Wizards' Tower have to say about the incantation.
 *
 * UNVERIFIED: asking anyone a second time or before they can help, wrong guesses and turning the
 * incantation down are the wiki's, so the expressions of those lines are guesses.
 */
class TowerTalks
@Inject
constructor(private val eye: TempleOfTheEye, private val scenes: EyeScenes) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.tote_persten_tower_parent") { startDialogue(it.npc) { persten() } }
        onOpNpc1("npc.tote_tamara_wizard_tower_parent") { startDialogue(it.npc) { tamara() } }
        onOpNpc1("npc.tote_cordelia_wizard_tower_parent") { startDialogue(it.npc) { cordelia() } }
        onOpNpc1("npc.tote_felix_wizard_tower_parent") { startDialogue(it.npc) { felix() } }
    }

    /** Has Sedridor skip his usual greeting. Returns whether he did. */
    suspend fun Dialogue.interruptSedridor(): Boolean {
        when (eye.stage(player)) {
            EyeStage.RIDDLE_SOLVED -> prepareIncantation()
            EyeStage.REPORT_TO_SEDRIDOR -> reportTo(access)
            else -> {
                with(eye) { handOverOwedPouch() }
                return false
            }
        }
        return true
    }

    fun sedridorTopic(player: Player): DialogueTopic? =
        when (eye.stage(player)) {
            EyeStage.SEE_SEDRIDOR ->
                DialogueTopic("I need your help with an incantation.") { showIncantation() }
            // UNVERIFIED: he never got interrupted here; he picks up where he stopped.
            EyeStage.SEDRIDOR_HAS_INCANTATION ->
                DialogueTopic("I need your help with an incantation.") {
                    chatPlayer(quiz, "I need your help with an incantation.")
                    judgeIncantation()
                }
            in EyeStage.SEE_TRAIBORN until EyeStage.RIDDLE_SOLVED ->
                DialogueTopic("Can you help me with that incantation?") {
                    chatPlayer(quiz, "Can you help me with that incantation?")
                    chatNpc(
                        neutral,
                        "I haven't finished my analysis of it yet. While you wait, I suggest you " +
                            "speak with Traiborn. He has three new apprentices who could help " +
                            "you, assuming I agree to let things go ahead.",
                    )
                    THANKS
                }
            EyeStage.READY_TO_CAST ->
                DialogueTopic("So we're ready to perform the incantation?") {
                    chatPlayer(quiz, "So we're ready to perform the incantation?")
                    chatNpc(neutral, "It seems so, assuming you are ready yourself?")
                    if (!castIncantation()) chatNpc(neutral, "We will be here once you are.")
                    null
                }
            in EyeStage.PORTAL_OPEN until EyeStage.VISION_SEEN ->
                DialogueTopic("Are the others through the portal?") {
                    chatPlayer(quiz, "Are the others through the portal?")
                    chatNpc(
                        neutral,
                        "I assume so. You should probably go through and join them.",
                    )
                    null
                }
            in EyeStage.VISION_SEEN until EyeStage.REPORT_TO_SEDRIDOR ->
                DialogueTopic("Sedridor! Something's gone wrong!") {
                    chatPlayer(shocked, "Sedridor! Something's gone wrong!")
                    chatNpc(confused, "What do you mean?")
                    chatPlayer(
                        shocked,
                        "Through the portal! We've opened some sort of rift to the Abyss!",
                    )
                    chatNpc(shocked, "Well you'd better get back there and fix it!")
                    null
                }
            EyeStage.COMPLETE ->
                DialogueTopic("How are things at the Temple of the Eye?") { askAboutTemple() }
            else -> null
        }

    /** What the player adds to Sedridor's story of the old tower after hearing the other side. */
    suspend fun Dialogue.doubtOldTowerStory() {
        if (!player.discussedRiftWithMage) return
        chatPlayer(
            quiz,
            "I've heard a different take on how the tower burnt down. Something about a ritual " +
                "gone wrong?",
        )
        chatNpc(
            angry,
            "Nothing more than Zamorakian hearsay! They burnt the tower down and are now too " +
                "cowardly to even admit it!",
        )
        chatPlayer(neutral, "Fair enough.")
    }

    fun traibornTopic(player: Player): DialogueTopic? =
        when (eye.stage(player)) {
            EyeStage.SEE_TRAIBORN ->
                DialogueTopic("I need your apprentices to help with an incantation.") {
                    askForApprentices()
                    null
                }
            EyeStage.COLLECT_RIDDLES ->
                DialogueTopic("I think I know what a thingummywut is!") {
                    guessWildly()
                    null
                }
            EyeStage.ANSWER_RIDDLE ->
                DialogueTopic("I think I know what a thingummywut is!") {
                    answerRiddle()
                    null
                }
            in EyeStage.RIDDLE_SOLVED until EyeStage.PORTAL_OPEN ->
                DialogueTopic("So your apprentices can help with the incantation?") {
                    chatPlayer(quiz, "So your apprentices can help with the incantation?")
                    chatNpc(
                        happy,
                        "That's right, young thingummywut. Now, don't keep Sedridor waiting!",
                    )
                    null
                }
            else -> null
        }

    private suspend fun Dialogue.showIncantation(): String? {
        chatPlayer(quiz, "I need your help with an incantation.")
        chatNpc(quiz, "An incantation, hmm? What incantation?")
        chatPlayer(
            neutral,
            "A teleport that could potentially take us to an ancient teleportation matrix. " +
                "Persten reckons you might be able to use it to gain easier access to the " +
                "runic altars.",
        )
        chatNpc(quiz, "Wait... Persten sent you?")
        chatPlayer(
            happy,
            "That's right. Oh, I should also mention that this teleportation matrix seems to " +
                "have some connection to your order, despite predating it by thousands of " +
                "years.",
        )
        chatNpc(
            quiz,
            "So Persten disappears for all this time, and then shows up again with knowledge " +
                "on an ancient teleportation matrix? I suppose I shouldn't be surprised. It's " +
                "probably not the strangest thing she's done.",
        )
        chatNpc(quiz, "Anyway, what do you need my help with exactly?")
        chatPlayer(quiz, "Persten needs three other wizards to be able to perform the incantation.")
        chatNpc(quiz, "Hmm... can I see it?")
        if (EyeItems.INCANTATION !in access.inv) {
            chatPlayer(sad, "Oh, I don't have it with me.")
            chatNpc(
                neutral,
                "I'd very much like to see it. Come back to me when you have it.",
            )
            return null
        }
        chatPlayer(neutral, "Sure.")
        if (access.invDel(access.inv, EyeItems.INCANTATION).failure) return null
        eye.reach(access, EyeStage.SEDRIDOR_HAS_INCANTATION)
        objbox("obj.tote_incantation", "You give the incantation to Sedridor.")
        return judgeIncantation()
    }

    private suspend fun Dialogue.judgeIncantation(): String {
        chatNpc(
            quiz,
            "Hmm... this scroll is very interesting. Did you get it from a Zamorakian wizard, " +
                "perhaps? Don't lie to me, ${player.displayName}.",
        )
        chatPlayer(shifty, "Well since you asked... I... well...")
        chatNpc(
            neutral,
            "It's clear from your response that my suspicions are correct. This incantation " +
                "is written on very thin flesh rather than parchment, a horrific practice " +
                "only used by Zamorakians.",
        )
        chatNpc(
            quiz,
            "Need I remind you that it was the Zamorakians who burnt down the first Wizards' " +
                "Tower?",
        )
        chatPlayer(confused, "Er...")
        chatNpc(
            neutral,
            "${player.displayName}, I'm going to be frank with you. Persten hasn't been seen " +
                "here for almost a year. My last meeting with her was to discuss changing her " +
                "line of study due to her lack of results.",
        )
        chatNpc(
            neutral,
            "She was given one more year to produce something of note. Now, with time almost " +
                "up, she sends you here with Zamorakian incantations and odd claims about an " +
                "ancient teleportation matrix.",
        )
        chatPlayer(
            shocked,
            "But what if it's true? That teleportation matrix could change everything!",
        )
        chatPlayer(
            neutral,
            "Okay, I admit we went to some Zamorakians for help with the incantation, but " +
                "they've had no other involvement. Persten has even made sure they won't get " +
                "anything beneficial out of this.",
        )
        chatNpc(
            neutral,
            "Hmm... You have been a great help to us in the past. For that, I will consider " +
                "it. First though, I will do a thorough arcane analysis of this incantation " +
                "to determine if it is safe to cast.",
        )
        chatNpc(
            neutral,
            "Now, as for your three wizards, I can't be wasting the others' time with this " +
                "sort of thing, especially when I haven't even agreed to allow it yet.",
        )
        eye.reach(access, EyeStage.SEE_TRAIBORN)
        chatNpc(
            neutral,
            "However, Traiborn has three new apprentices who could help. This might be a good " +
                "learning opportunity for them. Speak to him while I inspect this incantation.",
        )
        return THANKS
    }

    private suspend fun Dialogue.askForApprentices() {
        chatPlayer(quiz, "I need your apprentices to help with an incantation.")
        chatNpc(quiz, "Right now? But we're having a party!")
        chatPlayer(confused, "A party?")
        chatNpc(quiz, "Party? What party?")
        chatPlayer(confused, "You said you were having a party?")
        chatNpc(
            happy,
            "Well I suppose it is a party of sorts. A study party! Would you like to join in? " +
                "You look like you could use one!",
        )
        chatPlayer(
            confused,
            "I'll pass... Anyway, Sedridor said your apprentices could help me with an " +
                "incantation.",
        )
        chatNpc(quiz, "What kind of incantation?")
        chatPlayer(neutral, "One that could lead us to an ancient teleportation matrix.")
        chatNpc(
            quiz,
            "Teleportation matrix? Doesn't sound like the most comfortable place for a " +
                "party... I bet it's full of thingummywuts as well!",
        )
        chatPlayer(
            neutral,
            "I'm not suggesting we move the party there. I'm suggesting that we cancel the " +
                "party and discover the secrets of this teleportation matrix instead.",
        )
        chatNpc(shocked, "Cancel the party? You're certainly a party pooper!")
        chatPlayer(
            neutral,
            "Alright, how about instead of cancelling the party, we finish it with a bang? " +
                "What's currently on the agenda?",
        )
        chatNpc(
            happy,
            "Finish it with a bang? Sedridor won't be happy if we burn the place down again, " +
                "will he? Still, I like it!",
        )
        chatNpc(
            happy,
            "I've currently tasked each of the apprentices with solving a problem. If they " +
                "all solve it, we can celebrate together!",
        )
        chatPlayer(neutral, "Sounds good. So, what's the problem?")
        chatNpc(
            confused,
            "Problem? There's no problem! Everything is fine here. We're having a party!",
        )
        chatPlayer(confused, "I mean what's the problem they have to solve?")
        chatNpc(happy, "Oh! It's trivial! They just have to figure out what a thingummywut is!")
        chatPlayer(confused, "A thingummy... what?")
        chatNpc(happy, "Precisely!")
        eye.reach(access, EyeStage.COLLECT_RIDDLES)
        chatPlayer(
            confused,
            "Right... I'll speak to the apprentices. Perhaps together we can figure this out.",
        )
        chatNpc(happy, "Good luck!")
    }

    private suspend fun Dialogue.guessWildly() {
        chatPlayer(happy, "I think I know what a thingummywut is!")
        chatNpc(quiz, "Oh? Do tell.")
        when (
            menu(
                "A slayer creature!" to 0,
                "A great wizard, lost to history!" to 1,
                "You!" to 2,
                "I don't know." to 3,
            )
        ) {
            0 -> {
                chatPlayer(happy, "A slayer creature!")
                chatNpc(
                    confused,
                    "A slayer creature? That doesn't make any sense at all! Besides, not even " +
                        "the slayer masters know how to kill a thingummywut!",
                )
            }
            1 -> {
                chatPlayer(happy, "A great wizard, lost to history!")
                chatNpc(
                    confused,
                    "Lost to history? That doesn't make any sense at all! Besides, a " +
                        "thingummywut is not lost to history. It's very well documented inside " +
                        "my head!",
                )
            }
            2 -> {
                chatPlayer(happy, "You!")
                chatNpc(
                    confused,
                    "Me? That doesn't make any sense at all! If I were a thingummywut, I " +
                        "wouldn't be stood here teaching!",
                )
            }
            else -> {
                chatPlayer(sad, "I don't know.")
                chatNpc(
                    confused,
                    "Oh dear, how embarrassing. Perhaps my apprentices could teach you a thing " +
                        "or three. You should talk to them.",
                )
                return
            }
        }
        chatNpc(
            happy,
            "Perhaps my apprentices could teach you a thing or three. You should talk to them.",
        )
    }

    private suspend fun Dialogue.answerRiddle() {
        chatPlayer(happy, "I think I know what a thingummywut is!")
        chatNpc(quiz, "Oh? Do tell.")
        val answer = access.countDialog("What is a thingummywut?")
        chatPlayer(happy, "$answer!")
        if (answer != THINGUMMYWUT) {
            chatNpc(confused, "No, that's not right at all. You should think harder about this!")
            return
        }
        chatNpc(happy, "Well done! That's correct!")
        chatNpc(
            happy,
            "See, it's easier to solve problems when you put aside what's best for you and " +
                "instead focus on what's best for the team!",
        )
        chatNpc(happy, "Congratulations, you all pass!")
        cordelia(angry, "But you said that only the first of us to solve it would pass!")
        chatNpc(
            quiz,
            "Oh? Did I? I forgot. Either way, I hope you've all now learnt a valuable lesson " +
                "in teamwork! You have this adventurer here to thank for that.",
        )
        tamara(confused, "Wait, but we all had different puzzles written down?")
        felix(
            happy,
            "Of course! We needed to combine our puzzles to solve it. Wow, that's genius! " +
                "What a great way to teach us all teamwork!",
        )
        chatNpc(laugh, "Now, finish with a bang did you say?")
        setOffFireworks()
        chatPlayer(shocked, "What the - what was that for?!")
        eye.reach(access, EyeStage.RIDDLE_SOLVED)
        chatNpc(
            laugh,
            "Well, it was your idea after all. Now why don't you go tell Sedridor that my " +
                "apprentices are free to help?",
        )
    }

    private suspend fun Dialogue.setOffFireworks() {
        mesboxNp(FIREWORKS)
        repeat(3) {
            access.soundSynth("synth.firework")
            access.soundSynth("synth.burst", delay = 25)
            delay(2)
        }
        delay(2)
        mesbox(FIREWORKS)
    }

    private suspend fun Dialogue.cordelia() {
        when (eye.stage(player)) {
            in 0..EyeStage.SEE_TRAIBORN -> {
                chatNpc(confused, "Thingummywut. Thin... gummy... what?")
                chatPlayer(quiz, BEFORE_TRAIBORN)
                chatNpc(
                    angry,
                    "I'm a little busy trying to solve that mad wizard's puzzle. If you have any " +
                        "questions, ask him instead.",
                )
            }
            in EyeStage.COLLECT_RIDDLES..EyeStage.ANSWER_RIDDLE -> {
                if (player.sawCordeliasRiddle) {
                    chatPlayer(quiz, SEE_AGAIN)
                } else {
                    chatNpc(confused, "Thingummywut. Thin... gummy... what?")
                    chatPlayer(
                        quiz,
                        "Traiborn said you're trying to solve a puzzle? Maybe I could help?",
                    )
                    chatNpc(
                        angry,
                        "Why? Do you think I need your help to solve this? I'll prove I'm " +
                            "smarter than these two!",
                    )
                    chatPlayer(
                        shifty,
                        "Oh, I don't doubt you're smart enough to solve this on your own. I'd " +
                            "just like to see the puzzle to further my own knowledge and " +
                            "understanding.",
                    )
                    chatNpc(
                        laugh,
                        "You think I'll be persuaded that easily? I'm not as easy to fool as " +
                            "the others, but I admire your efforts nonetheless.",
                    )
                    chatPlayer(
                        neutral,
                        "I'll be honest then. In truth, I don't care about this puzzle at " +
                            "all. I'm actually looking to recruit some talented wizards to " +
                            "help uncover a long-lost teleportation matrix.",
                    )
                    chatPlayer(
                        neutral,
                        "The hope is to use it to gain easy access to the runic altars for " +
                            "runecrafting purposes.",
                    )
                    chatNpc(
                        happy,
                        "Well that's infinitely more interesting! In that case, why do you " +
                            "care about the puzzle?",
                    )
                    chatPlayer(
                        neutral,
                        "Traiborn said that he wouldn't give his permission for you to join " +
                            "me until the puzzle is solved, so I thought I'd lend a hand.",
                    )
                    chatNpc(
                        quiz,
                        "Very well, you appear to be telling the truth, and I'd rather be " +
                            "uncovering a teleportation matrix than doing this.",
                    )
                    player.sawCordeliasRiddle = true
                }
                chatNpc(neutral, "Here it is.")
                showRiddle(
                    "Fire is four and Body is seven.",
                    "A thingummywut is less than three Water and more",
                    "than three Air.",
                )
            }
            else ->
                chatNpc(
                    happy,
                    "Traiborn says I'm allowed to help you with this teleportation matrix. You " +
                        "should speak to Sedridor in the basement.",
                )
        }
    }

    private suspend fun Dialogue.tamara() {
        when (eye.stage(player)) {
            in 0..EyeStage.SEE_TRAIBORN -> {
                chatNpc(
                    quiz,
                    "Air and earth? What about water and fire? Is this an elemental problem, " +
                        "or are they completely irrelevant?",
                )
                chatPlayer(quiz, BEFORE_TRAIBORN)
                chatNpc(
                    shocked,
                    "Oh, didn't see you there. I'm a little busy trying to solve the puzzle " +
                        "Traiborn gave us. If you have any questions, you should ask him instead.",
                )
            }
            in EyeStage.COLLECT_RIDDLES..EyeStage.ANSWER_RIDDLE -> {
                if (player.sawTamarasRiddle) {
                    chatPlayer(quiz, SEE_AGAIN)
                } else {
                    chatNpc(
                        quiz,
                        "Air and earth? What about water and fire? Is this an elemental " +
                            "problem, or are they completely irrelevant?",
                    )
                    chatPlayer(quiz, "What appears to be the problem?")
                    chatNpc(shocked, "Oh, sorry! Didn't see you there.")
                    chatPlayer(
                        neutral,
                        "Don't worry. What were you muttering about with air and earth? Is it " +
                            "related to the puzzle Traiborn gave you all?",
                    )
                    chatNpc(
                        neutral,
                        "Yes, I just can't wrap my head around it. It feels like there are " +
                            "too many unknown variables. Besides, how does all this relate to " +
                            "a thingummywut in the first place? Whatever that actually is.",
                    )
                    chatNpc(
                        neutral,
                        "Perhaps it's a slayer creature? Or a person? Is this a logical " +
                            "puzzle, a riddle or a mathematical problem?",
                    )
                    chatPlayer(quiz, "I see. Perhaps I could take a look and help you out?")
                    chatNpc(
                        confused,
                        "I'm not sure... It sounds like cheating, but I really do want to " +
                            "beat Cordelia. She's always one step ahead of me, so it would be " +
                            "nice to finally win for a change.",
                    )
                    chatPlayer(
                        neutral,
                        "Well, I'm actually here to recruit the three of you to help uncover " +
                            "an old teleportation matrix. The only issue is that Traiborn " +
                            "won't let you leave until the puzzle is solved.",
                    )
                    chatNpc(
                        happy,
                        "Ooh! Did you say a teleportation matrix? Teleportation magic is my " +
                            "specialty! I'd love to help!",
                    )
                    chatPlayer(
                        happy,
                        "Well, I'd be glad to have you along! So, will you show me the puzzle?",
                    )
                    player.sawTamarasRiddle = true
                }
                chatNpc(happy, "Sure! Just please don't tell the others you helped me.")
                showRiddle(
                    "Earth is five and Air is three.",
                    "A thingummywut is less than three Fire and more than",
                    "one Mind.",
                )
            }
            else ->
                chatNpc(
                    happy,
                    "Traiborn says I'm allowed to help you now. Let's find this teleportation " +
                        "matrix! I think you need to speak to Sedridor in the basement first " +
                        "though.",
                )
        }
    }

    private suspend fun Dialogue.felix() {
        when (eye.stage(player)) {
            in 0..EyeStage.SEE_TRAIBORN -> {
                chatNpc(
                    confused,
                    "So, if that's six and this is eight, then if we multiply... No, divide? " +
                        "No, that's not it either.",
                )
                chatPlayer(quiz, BEFORE_TRAIBORN)
                chatNpc(
                    shocked,
                    "Oh, didn't see you there! I'm a little busy trying to solve a puzzle set by " +
                        "the great Traiborn. If you have any questions, could you ask him instead?",
                )
            }
            in EyeStage.COLLECT_RIDDLES..EyeStage.ANSWER_RIDDLE -> {
                if (player.sawFelixsRiddle) {
                    chatPlayer(quiz, SEE_AGAIN)
                    chatNpc(happy, "Okay. Here you go!")
                } else {
                    chatNpc(
                        confused,
                        "So, if that's six and this is eight, then if we multiply... No, " +
                            "divide? No, that's not it either.",
                    )
                    chatPlayer(
                        quiz,
                        "Sounds like you're trying to solve a puzzle. Perhaps I could help?",
                    )
                    chatNpc(
                        happy,
                        "Oh, hey there! Yes, I'm trying to solve a puzzle set by the " +
                            "world-renowned Traiborn himself! It truly is an honour to have " +
                            "someone like him take the time to teach an up-and-coming wizard " +
                            "such as myself.",
                    )
                    chatPlayer(quiz, "Why do you think so highly of him?")
                    chatNpc(
                        happy,
                        "Oh, so many reasons! But the biggest is that amongst all of the " +
                            "wizards, he is the foremost expert in extra- planar magic!",
                    )
                    chatNpc(
                        quiz,
                        "Why else do you think he has the smallest room in the tower? Because " +
                            "he doesn't need the space! He can just open a portal to create " +
                            "more!",
                    )
                    chatPlayer(
                        neutral,
                        "I see, and is this the branch of magic you want to specialise in?",
                    )
                    chatNpc(
                        happy,
                        "Oh absolutely! That's why I'm here. I need to solve this puzzle to " +
                            "prove that I'm ready to learn all that he has to teach.",
                    )
                    chatPlayer(
                        happy,
                        "Well that's actually not too different to the reason I'm here. I'm " +
                            "currently helping a wizard called Persten, and she seems to be " +
                            "quite knowledgeable on different planes.",
                    )
                    chatPlayer(
                        neutral,
                        "She's tasked me with recruiting some wizards to help her uncover a " +
                            "teleportation matrix. Would you like to join us?",
                    )
                    chatNpc(
                        shocked,
                        "You've met Persten? She studied directly under Traiborn for multiple " +
                            "years! I'd love to meet her, but she's hard to track down. Could " +
                            "you introduce us?",
                    )
                    chatPlayer(
                        neutral,
                        "Sure, I can do that. We need to solve this puzzle first though. " +
                            "Traiborn won't let you three leave until you do. Perhaps I could " +
                            "help you solve it?",
                    )
                    chatNpc(
                        confused,
                        "I'm not sure. I wouldn't want Traiborn to think poorly of me if I've " +
                            "cheated and asked for help... but I do want to work with " +
                            "Persten...",
                    )
                    player.sawFelixsRiddle = true
                    chatNpc(happy, "Okay, I'll show you the puzzle.")
                }
                showRiddle(
                    "Water is six and Mind is eight.",
                    "A thingummywut is less than two Body and more than",
                    "two Earth.",
                )
            }
            else ->
                chatNpc(
                    happy,
                    "I think I'm ready to meet Persten! You should go to the basement and let " +
                        "Sedridor know we're all ready.",
                )
        }
    }

    private fun Dialogue.showRiddle(values: String, question: String, questionEnd: String) {
        if (player.sawTamarasRiddle && player.sawCordeliasRiddle && player.sawFelixsRiddle) {
            eye.reach(access, EyeStage.ANSWER_RIDDLE)
        }
        access.ifOpenMainModal("interface.note")
        for (line in RIDDLE_LINES) access.ifSetText(line, "")
        access.ifSetText("component.note:line4", values)
        access.ifSetText("component.note:line6", question)
        access.ifSetText("component.note:line7", questionEnd)
        access.ifSetText("component.note:line9", "What is a thingummywut?")
    }

    private suspend fun Dialogue.persten() {
        if (eye.stage(player) < EyeStage.READY_TO_CAST) {
            prepareIncantation()
            return
        }
        chatNpc(happy, "Ready to begin the incantation?")
        if (!castIncantation()) persten(happy, "Don't take too long.")
    }

    private suspend fun Dialogue.prepareIncantation() {
        persten(
            happy,
            "Hello again! Ready to uncover a magical secret that could change the world " +
                "forever?",
        )
        sedridor(angry, "Slow down, Persten! I am still inspecting this amulet of yours.")
        chatPlayer(
            quiz,
            "You're inspecting the amulet now? Does that mean the incantation is safe?",
        )
        persten(
            happy,
            "That's right! The amulet is as well, of course, but Sedridor here likes to be " +
                "careful.",
        )
        sedridor(
            neutral,
            "Not all of us are so carefree when it comes to the rules of our order, Persten. " +
                "I mean really, Zamorakian incantations! Be glad I've even let you back in " +
                "the tower!",
        )
        persten(happy, "The unfortunate price of progress, Sedridor.")
        sedridor(confused, "I can think of a few other unfortunate things...")
        sedridor(
            neutral,
            "Anyway, the amulet seems to be safe, and as much as I hate to admit it, your " +
                "assessment seems to be correct.",
        )
        chatPlayer(quiz, "So we can go ahead?")
        sedridor(
            neutral,
            "Yes. I'm still not happy about this, but we can't throw away this chance. I " +
                "assume Traiborn's apprentices are ready?",
        )
        chatPlayer(neutral, "That's right.")
        eye.reach(access, EyeStage.READY_TO_CAST)
        persten(happy, "Well then what are we waiting for? Let's do this!")
        sedridor(neutral, "${player.displayName}, are you ready?")
        if (!castIncantation()) persten(happy, "Don't take too long.")
    }

    private suspend fun Dialogue.castIncantation(): Boolean {
        val isReady = menu("Let's do it." to true, "Not yet." to false)
        if (!isReady) {
            chatPlayer(neutral, "Not yet.")
            return false
        }
        chatPlayer(happy, "Let's do it.")
        scenes.castIncantation(access)
        return true
    }

    /** Also starts on its own once the Great Guardian has sent the player back. */
    internal suspend fun reportTo(access: ProtectedAccess) {
        access.startDialogue {
            chatPlayer(shocked, "Sedridor! It all went wrong!")
            sedridor(confused, "What do you mean? Was there no teleportation matrix?")
            chatPlayer(
                sad,
                "Kind of, but not really. The portal took us to the Temple of the Eye, an " +
                    "ancient Saradominist temple built to house a powerful artefact.",
            )
            chatPlayer(
                sad,
                "Long ago, a rift to the Abyss was created in the temple, but it was sealed. " +
                    "At least it was, until Persten accidentally opened it again...",
            )
            chatPlayer(
                sad,
                "She was sucked into the Abyss, and all these abyssal creatures came out!",
            )
            sedridor(shocked, "Abyssal creatures? We have to get in there and stop this!")
            chatPlayer(
                sad,
                "It's okay again, for now. Some rune guardians called the Guardians of the " +
                    "Rift were built to protect the temple from the Abyss. They helped us " +
                    "close the rift again, but they say it will soon reopen.",
            )
            sedridor(
                sad,
                "This is a disaster! I knew that teleportation matrix was too good to be " +
                    "true. I should have stopped this, but I was blinded by my own desires " +
                    "for that matrix!",
            )
            sedridor(sad, "What of Traiborn's apprentices?")
            chatPlayer(
                sad,
                "They're safe. They chose to stay and help the Guardians of the Rift keep the " +
                    "rift closed.",
            )
            sedridor(
                sad,
                "Then I will ensure they have all the help they need. I will also begin " +
                    "researching this rift at once. Maybe we can still find a way to close it " +
                    "permanently.",
            )
            sedridor(
                sad,
                "In the meantime, I suggest you do what you can to help them as well. After " +
                    "all, this is partially your doing.",
            )
            chatPlayer(sad, "I know. I'll help wherever I'm needed.")
            sedridor(
                sad,
                "Thank you, ${player.displayName}. I appreciate that you did not mean for " +
                    "things to go this way. You should have this. It belonged to Persten. I " +
                    "don't want to think about where she got it.",
            )
            objbox("obj.rcu_pouch_medium", "Sedridor shows you a pouch.")
            chatPlayer(sad, "Do you think she's still alive?")
            sedridor(
                sad,
                "Sadly, that seems unlikely. Still, if anyone can survive the Abyss, it's her.",
            )
            sedridor(neutral, "Now, we'd better get to work.")
        }
        eye.complete(access)
    }

    private suspend fun Dialogue.persten(mesanim: MesAnimType, text: String) =
        chatNpcSpecific("Wizard Persten", "npc.tote_persten_tower_parent", mesanim, text)

    private suspend fun Dialogue.sedridor(mesanim: MesAnimType, text: String) =
        chatNpcSpecific("Archmage Sedridor", "npc.head_wizard", mesanim, text)

    private suspend fun Dialogue.askAboutTemple(): String {
        chatPlayer(quiz, "How are things at the Temple of the Eye?")
        chatNpc(
            neutral,
            "Between the Guardians of the Rift and ourselves, we are managing to keep the Abyss " +
                "at bay.",
        )
        chatNpc(
            sad,
            "However, despite all our research, we are no closer to working out how to close the " +
                "rift permanently.",
        )
        chatNpc(
            neutral,
            "Gaining a better understanding of the artefact that was once there is key, but we " +
                "have found little mention of this 'Eye'.",
        )
        chatNpc(
            neutral,
            "I'm sure the wizards of the first tower had plenty of research on it. After all, " +
                "they knew enough about it to use its symbol as the symbol for our order.",
        )
        chatNpc(angry, "All that knowledge lost because of those accursed Zamorakians!")
        chatNpc(
            neutral,
            "Anyway, if you wish to help defend the temple, just head through the portal.",
        )
        return THANKS
    }

    private companion object {
        const val THANKS = "Okay, thanks."
        const val BEFORE_TRAIBORN = "What are you talking about?"
        const val SEE_AGAIN = "Could I see that puzzle again?"
        const val FIREWORKS = "Traiborn suddenly sets off some fireworks!"
        const val THINGUMMYWUT = 11

        val RIDDLE_LINES =
            listOf(
                "component.note:line1",
                "component.note:line2",
                "component.note:line3",
                "component.note:line4",
                "component.note:line5",
                "component.note:line6",
                "component.note:line7",
                "component.note:line8",
                "component.note:line9",
                "component.note:line10",
                "component.note:line11",
                "component.note:line12",
            )
    }
}

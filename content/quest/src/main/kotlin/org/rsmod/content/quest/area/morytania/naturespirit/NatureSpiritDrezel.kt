package org.rsmod.content.quest.area.morytania.naturespirit

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.BLESSED
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.COMPLETE
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.ENTERED_GROTTO
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.FUNGUS_SHOWN
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.ONE_GHAST
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.SICKLE
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.SPELL_CAST
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.SPELL_GIVEN
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.STARTED
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.TOLD_HE_IS_DEAD
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.TRANSFORMED
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.TWO_GHASTS
import org.rsmod.content.quest.area.morytania.priestinperil.PriestInPeril
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.quest.manager.startQuestPrompt
import org.rsmod.game.entity.Player
import org.rsmod.game.proj.ProjAnim

private val Player.heardWailing by boolVarBit(NatureSpirit.HEARD_WAILING)

/** What Drezel has to say in the mausoleum once the Salve is safe. */
class NatureSpiritDrezel
@Inject
constructor(
    private val nature: NatureSpirit,
    private val objRepo: ObjRepository,
    private val world: WorldRepository,
) {
    suspend fun Dialogue.talk() {
        when (val stage = nature.stage(player)) {
            0 -> askForWork()
            in STARTED until TOLD_HE_IS_DEAD ->
                if (player.heardWailing) sadNews() else stillLooking()
            // UNVERIFIED: neither source has him between the first talk and the blessing.
            in TOLD_HE_IS_DEAD until SPELL_GIVEN -> stillLooking()
            SPELL_GIVEN -> askForBlessing()
            SPELL_CAST -> {
                chatPlayer(
                    neutral,
                    "Hey again.. I've cast the spell in the swamp, but I'm not too sure what to " +
                        "do now.",
                )
                chatNpc(
                    neutral,
                    "Well, did anything happen when you cast the spell? If there was no effect I " +
                        "would keep trying. I know that Filliman always used to be able to " +
                        "survive in the swamp by collecting things that grow there.",
                )
            }
            FUNGUS_SHOWN -> {
                chatPlayer(
                    neutral,
                    "I've shown Filliman the fungus, but I'm not sure what to do now?",
                )
                chatNpc(
                    neutral,
                    "Well, what does he need now? Has he asked for any other things? What does " +
                        "it take to become a Nature Spirit?",
                )
            }
            ENTERED_GROTTO -> {
                chatPlayer(
                    neutral,
                    "I've entered Fillimans underground grotto, but I'm not sure what to do.",
                )
                chatNpc(
                    neutral,
                    "Well, is there anything down there that might relate to Filliman? Perhaps " +
                        "if you search around you can contact him.",
                )
            }
            TRANSFORMED -> if (SICKLE in player.inv) carryingSickle() else smallTalk()
            in ONE_GHAST until COMPLETE -> mightyGhastKiller(stage)
            COMPLETE -> {
                chatPlayer(happy, "Hi there! Filliman says I've completed the quest!")
                chatNpc(happy, "That's fantastic, well done!")
            }
            else -> smallTalk()
        }
    }

    private suspend fun Dialogue.askForWork() {
        chatPlayer(
            quiz,
            "Hello again, Drezel. Is there anything that I can help you out with around here?",
        )
        val eligible = REQUIRED_QUESTS.all { QuestRequirements.hasCompleted(player, it) }
        if (!eligible) {
            chatNpc(neutral, "Well... I don't think so. There's not much to do in that place.")
            mesbox("You do not meet all of the requirements to start the Nature Spirit quest.")
            return
        }
        chatNpc(
            neutral,
            "Well... there is something you could do for me if you're interested. Though it is " +
                "quite dangerous.",
        )
        val interested =
            choice2(
                "Well, what is it, I may be able to help?",
                true,
                "Sorry, not interested.",
                false,
            )
        if (!interested) {
            chatPlayer(neutral, "Sorry, not interested.")
            chatNpc(neutral, "Of course. I understand.")
            return
        }
        chatPlayer(neutral, "Well, what is it, I may be able to help?")
        chatNpc(
            quiz,
            "There's a man called Filliman who lives in Mort Myre. He comes by the temple from " +
                "time to time but I haven't seen him recently. I was wondering if you could " +
                "check in on him?",
        )
        chatNpc(
            neutral,
            "I must warn you, it could be dangerous. Mort Myre is filled with ghasts!",
        )
        if (player.combatLevel < RECOMMENDED_COMBAT) {
            mesbox(
                "Before starting this quest, be aware that your combat level is lower than the " +
                    "recommended level of $RECOMMENDED_COMBAT."
            )
        }
        if (!startQuestPrompt(nature.quest)) {
            chatPlayer(neutral, "Sorry, I don't think I can help.")
            chatNpc(
                neutral,
                "That's fine, I'm sure someone else will be along shortly who can. Now, if you " +
                    "will excuse me, I do have some things to be getting on with.",
            )
            return
        }
        acceptQuest()
    }

    private suspend fun Dialogue.acceptQuest() {
        chatPlayer(neutral, "Yes, I'll go and look for him.")
        chatNpc(neutral, "That's great! Many thanks!")
        chatNpc(
            neutral,
            "Now, please be aware of the ghasts, you cannot attack them, only Filliman knew how " +
                "to take them on. Just run from them if you can. If you get lost, try to make " +
                "your way back to the temple.",
        )
        if (nature.stage(player) != 0) {
            return
        }
        nature.quest.setQuestStage(access, STARTED)
        // UNVERIFIED: nobody was recorded accepting the food without room for it.
        for (pie in listOf(MEAT_PIE, APPLE_PIE)) {
            repeat(PIES) { access.invAddOrDrop(objRepo, pie) }
        }
        doubleobjbox(MEAT_PIE, FOOD_ZOOM, APPLE_PIE, FOOD_ZOOM, "Drezel hands you some food.")
        chatNpc(
            neutral,
            "Please take this food to Filliman, he'll likely appreciate it. His home is " +
                "somewhere in the southern end of Mort Myre. I don't know the exact location " +
                "I'm afraid.",
        )
        chatPlayer(neutral, "Don't worry, if he's there and he's still alive, I'll find him.")
        firstQuestions()
    }

    private suspend fun Dialogue.firstQuestions() {
        while (true) {
            when (
                choice4(
                    "Who exactly is this Filliman?",
                    1,
                    "Where's Mort Myre?",
                    2,
                    "What's a ghast?",
                    3,
                    "I'd better get going.",
                    4,
                )
            ) {
                1 -> {
                    chatPlayer(quiz, "Who exactly is this Filliman?")
                    chatNpc(
                        neutral,
                        "Filliman Tarlock is his full name and he's a druid. He lives in Mort " +
                            "Myre much like a hermit, but there's many a traveller who he's " +
                            "helped.",
                    )
                    chatNpc(
                        neutral,
                        "Most people that come this way tell stories of when they were lost and " +
                            "paths that just seemed to 'open up' before them! I think it was " +
                            "Filliman Tarlock helping out.",
                    )
                }
                2 -> {
                    chatPlayer(quiz, "Where's Mort Myre?")
                    chatNpc(
                        neutral,
                        "Mort Myre is a decayed and dangerous swamp to the south east of here. " +
                            "Legend says it was once a beautiful forest called Humblethorn. Now, " +
                            "it's filled with vile emanations from within Morytania.",
                    )
                    chatNpc(
                        neutral,
                        "The swamp decays everything. We put a fence around it to stop unwary " +
                            "travellers going in. Anyone who dies in the swamp is forever cursed " +
                            "to haunt it as a ghast.",
                    )
                    chatNpc(neutral, "Ghasts attack travellers, turning food to rotten filth.")
                }
                3 -> {
                    chatPlayer(quiz, "What's a ghast?")
                    chatNpc(
                        neutral,
                        "A Ghast is a poor soul who died in Mort Myre. They're undead of a " +
                            "special class and they're untouchable as far as I'm aware! Filliman " +
                            "knows how to tackle them though.",
                    )
                    chatNpc(
                        neutral,
                        "When they attack, ghasts will devour any food you have. If you have no " +
                            "food, they'll draw their nourishment from you!",
                    )
                }
                else -> {
                    chatPlayer(neutral, "I'd better get going.")
                    return
                }
            }
        }
    }

    private suspend fun Dialogue.stillLooking() {
        chatPlayer(neutral, "Hello again!")
        chatNpc(neutral, "Have you managed to find Filliman yet?")
        chatPlayer(neutral, "No not yet.")
        chatNpc(neutral, "Please go and look for him, I would appreciate it!")
        while (true) {
            when (
                choice5(
                    "Where should I look for Filliman Tarlock again?",
                    1,
                    "Explain to me what a Ghast is again.",
                    2,
                    "What's the story with Mort Myre?",
                    3,
                    "What's the story with Filliman Tarlock?",
                    4,
                    "Ok, thanks.",
                    5,
                )
            ) {
                1 -> {
                    chatPlayer(quiz, "Where should I look for Filliman Tarlock again?")
                    chatNpc(
                        neutral,
                        "Search to the south of Mort Myre. Remember that he's a druid so he can " +
                            "conceal himself within nature quite well. My guess is that he lives " +
                            "in the southern area of the swamp, though he could be anywhere.",
                    )
                }
                2 -> {
                    chatPlayer(neutral, "Explain to me what a Ghast is again.")
                    chatNpc(
                        neutral,
                        "A Ghast is a poor soul who died in Mort Myre. They're undead of a " +
                            "special class, they're untouchable apart from with special druidic " +
                            "items.",
                    )
                    chatNpc(
                        neutral,
                        "Filliman knew how to tackle them, but I've not heard from him in a long " +
                            "time. Ghasts, when they attack, will devour any food you have. If " +
                            "you have no food, they'll draw their nourishment from you!",
                    )
                }
                3 -> {
                    chatPlayer(quiz, "What's the story with Mort Myre?")
                    chatNpc(
                        neutral,
                        "Mort Myre was once a beautiful forest by the name of Humblethorn until " +
                            "the evil denizens of Morytania descended. Now their evil emanations " +
                            "have putrified and diseased the forest into a decaying swamp of " +
                            "death.",
                    )
                }
                4 -> {
                    chatPlayer(quiz, "What's the story with Filliman Tarlock?")
                    filliman()
                }
                else -> {
                    chatPlayer(neutral, "Ok, thanks.")
                    chatNpc(neutral, "Many thanks to you, ${player.displayName}!")
                    return
                }
            }
        }
    }

    private suspend fun Dialogue.filliman() {
        chatNpc(
            neutral,
            "Filliman is a druid of some considerable power. He helped many people in Morytania " +
                "escape when the evil descended upon the land. His knowledge of plants and " +
                "nature was exceptional.",
        )
        chatNpc(
            neutral,
            "But one day, he was betrayed by some of the people who he had tried to help. This " +
                "naturally made him more careful when dealing with strangers again and so, " +
                "instead of showing himself, he would follow them.",
        )
        chatNpc(
            neutral,
            "He would follow them at a distance and make the path clear for them, showing them " +
                "to the temple and to salvation. Saradomin bless him! He is a good man.",
        )
    }

    private suspend fun Dialogue.sadNews() {
        chatPlayer(sad, "I've found Filliman and you should prepare for some sad news.")
        chatNpc(shocked, "You mean... he's dead?")
        chatPlayer(
            neutral,
            "Well, er sort of. I got to his camp and I encountered a spirit of some kind. I " +
                "don't think it was a Ghast, it tried to communicate with me, but made no " +
                "sense, it was all 'ooooh' this and 'oooh' that.",
        )
        chatNpc(
            neutral,
            "Hmmm, that's very interesting, I seem to remember Father Aereck in Lumbridge and " +
                "his predecessor Father Urhney having a similar issue. Though this is probably " +
                "not related to your problem.",
        )
        chatNpc(
            neutral,
            "I will pray that it wasn't the spirit of my friend Filliman, but some lost soul who " +
                "needs some help. Please do let me know how you get on with it.",
        )
    }

    private suspend fun Dialogue.askForBlessing() {
        val drezel = checkNotNull(npc)
        chatPlayer(
            neutral,
            "Hello again! I'm helping Filliman, he plans to become a nature spirit. I have a " +
                "spell to cast but first I need to be blessed. Can you bless me?",
        )
        chatNpc(laugh, "But you haven't sneezed!")
        chatPlayer(laugh, "You're so funny!")
        chatPlayer(angry, "But can you bless me?")
        chatNpc(
            neutral,
            "Very well my friend, prepare yourself for the blessings of Saradomin. Here we go!",
        )
        access.ifClose()
        drezel.say("Ashustru, blessidium, adverturasi, fidum!")
        drezel.anim("seq.human_casting", delay = 30)
        access.anim("seq.human_pray", delay = 30)
        delay(1)
        val star = "spotanim.druid_shooting_star".asRSCM(RSCMType.SPOTANIM)
        world.projAnim(
            ProjAnim.fromCoordToPlayer(drezel.coords, player, star, "projanim.drezel_blessing")
        )
        access.soundSynth("synth.prayer_recharge", delay = 30)
        delay(1)
        access.spotanim("spotanim.druidicspirit_priest_bless", delay = 30)
        delay(1)
        nature.advance(player, SPELL_GIVEN..SPELL_GIVEN, BLESSED)
        chatNpc(
            neutral,
            "There you go my friend, you're now blessed. It's funny, now I look at you, there " +
                "seems to be something of the faith about you. Anyway, good luck with your quest!",
        )
        chatPlayer(happy, "Many thanks!")
    }

    private suspend fun Dialogue.smallTalk() {
        chatNpc(happy, "How's life been treating you since you got blessed?")
        chatPlayer(neutral, "Not so bad!")
        chatNpc(
            happy,
            "It's funny, because when I look at you, there does seem to be something of the " +
                "faith about you. Have you considered a life of service to Saradomin?",
        )
        chatPlayer(neutral, "I serve Saradomin in other ways.")
        chatNpc(happy, "Fair enough!")
    }

    private suspend fun Dialogue.carryingSickle() {
        chatPlayer(
            happy,
            "Hi again. Filliman has turned into the Nature Spirit. I've just gotten the Silver " +
                "sickle that he asked me to get. He says he's going to bless it!",
        )
        chatNpc(
            happy,
            "Well, that's great! You'd best take it to him then with all haste!",
        )
    }

    private suspend fun Dialogue.mightyGhastKiller(stage: Int) {
        val killed =
            when (stage) {
                ONE_GHAST -> 1
                TWO_GHASTS -> 2
                else -> 3
            }
        chatPlayer(happy, "Hiya, I'm a mighty Ghast killer! I've killed $killed so far!")
        chatNpc(happy, "That's great! How many did Filliman ask you kill?")
        chatPlayer(neutral, "He asked me to kill 3!")
        chatNpc(
            neutral,
            when (killed) {
                1 -> "So, you've got two more to kill then!"
                2 -> "So, you've got one more to kill then!"
                else ->
                    "So, you've killed them all then! Go and tell him, I'll bet he'll be pleased."
            },
        )
    }

    private companion object {
        val REQUIRED_QUESTS = listOf(PriestInPeril.QUEST, "quest_restlessghost")
        const val RECOMMENDED_COMBAT = 20

        const val MEAT_PIE = "obj.meat_pie"
        const val APPLE_PIE = "obj.apple_pie"
        const val PIES = 3
        const val FOOD_ZOOM = 400
    }
}

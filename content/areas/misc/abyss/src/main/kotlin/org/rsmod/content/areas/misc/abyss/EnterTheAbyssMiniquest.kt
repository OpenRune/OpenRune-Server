package org.rsmod.content.areas.misc.abyss

import jakarta.inject.Inject
import org.rsmod.api.invtx.invAddOrDrop
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.dialogue.DialogueTopic
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.minigames.gotr.quest.AmuletTrace
import org.rsmod.content.quest.manager.ItemRewardDisplay
import org.rsmod.content.quest.manager.QuestScript
import org.rsmod.content.quest.manager.menu
import org.rsmod.content.quest.manager.rewards
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.ScriptContext

/**
 * The Mage of Zamorak in Varrock's Chaos Temple. The path through the miniquest that asks for a
 * deal and brings the orb straight back is recorded, as are his answers afterwards.
 *
 * UNVERIFIED: the other branches are the wiki's, so their expressions are guesses.
 */
class EnterTheAbyssMiniquest
@Inject
constructor(private val objRepo: ObjRepository, private val amulet: AmuletTrace) :
    QuestScript(
        questKey = ENTER_THE_ABYSS,
        questVarp = ABYSS_STAGE_VARP,
        rewards = rewards {},
        completedQuestItemDisplay = ItemRewardDisplay(SMALL_POUCH),
        questVarbit = ABYSS_STAGE_VARP,
    ) {
    private var Player.heardOffer by boolVarBit("varbit.abyssal_miniquest_choice")
    private var Player.warnedOfAbyss by boolVarBit("varbit.rcu_abyssal_warning")
    private var Player.miniquestsCompleted by intVarBit("varbit.miniquests_completed_count")

    override fun ScriptContext.init() {
        onOpNpc1("npc.rcu_zammy_mage1_edge") { startDialogue(it.npc) { talk() } }
    }

    override fun subTitle(): String =
        "talking to the <col=800000>Mage of Zamorak</col> in the <col=800000>Wilderness</col>, " +
            "north of <col=800000>Edgeville</col>."

    // UNVERIFIED: no recording opens this journal, so its wording is a plain summary.
    override fun questLog(player: ProtectedAccess): String =
        questJournal(player) {
            description("The <red>Mage of Zamorak</red> wants to talk somewhere safer.")
            objective("I should meet him in <red>Varrock's Chaos Temple</red>, by the rune shop.") {
                visibleWhen { access.player.abyssStage == STAGE_INVITED }
            }
            objective(
                "I should carry his <red>scrying orb</red> while I teleport to the " +
                    "<red>Rune Essence Mine</red> from three different locations."
            ) {
                visibleWhen { access.player.abyssStage == STAGE_ORB }
            }
            objective("He owes me the secrets I was promised.") {
                visibleWhen { access.player.abyssStage == STAGE_ORB_DELIVERED }
            }
        }

    override fun completedLog(player: ProtectedAccess): String =
        completionJournal(player) {
            line("I helped the Mage of Zamorak reach the Rune Essence Mine.")
            line("In return he shared the secret of the Abyss with me.")
            line("He can teleport me there from the Wilderness.")
        }

    private suspend fun Dialogue.talk() {
        if (player.wearsSaradominItem() || player.wearsGuthixItem()) {
            chatNpc(angry, "How dare you wear such disrespectful attire in this holy place? Remove those immediately if you wish to speak to me.")
            return
        }
        when {
            player.abyssStage == STAGE_ORB -> askForOrb()
            // UNVERIFIED: he never got interrupted here; he picks up where he stopped.
            player.abyssStage == STAGE_ORB_DELIVERED -> shareSecrets()
            player.abyssStage == STAGE_COMPLETE || amulet.mageTopic(player) != null -> {
                chatNpc(neutral, "Ah, you again. What do you want?")
                answerQuestions(NOTHING)
            }
            player.heardOffer -> reconsiderOffer()
            else -> askAboutBusiness()
        }
    }

    private suspend fun Dialogue.askAboutBusiness() {
        chatNpc(neutral, "Ah, you again. The Wilderness is hardly the appropriate place for a conversation now, is it? What was it you wanted?")
        chatPlayer(confused, "Err... I didn't really want anything.")
        chatNpc(confused, "So why did you approach me?")
        // UNVERIFIED: only the longer version is recorded, by a player who had not seen the shop.
        if (player.seenBattleRunes) {
            chatPlayer(confused, "I was just wondering why you sell runes in the Wilderness?")
        } else {
            chatPlayer(confused, "I was just wondering what you were doing.")
            chatNpc(confused, "I was conducting business.")
            chatPlayer(confused, "What business?")
            chatNpc(confused, "I sell runes.")
            chatPlayer(confused, "In the Wilderness? Why?")
        }
        chatNpc(angry, "Well I can't go doing it in the middle of Varrock, can I? In case you hadn't noticed, I'm a servant of Zamorak. The Saradominists have made sure that people like me are not welcome in these parts.")
        if (!choice2("Where do you get your runes from?", true, "Interesting. Thanks for the information.", false)) {
            chatPlayer(neutral, "Interesting. Thanks for the information.")
            return
        }
        chatPlayer(quiz, "Where do you get your runes from?")
        chatNpc(confused, "Well we craft them of course.")
        chatPlayer(quiz, "We?")
        chatNpc(angry, "My associates and I. Despite the best attempts of the Saradominists, there's still more of us around than they'd like.")
        chatPlayer(quiz, "I can't imagine they like you crafting runes much. Do they not try and stop you?")
        chatNpc(laugh, "Ha! I'm sure they'd love to, but we have methods of runecrafting that they can only dream of!")
        chatPlayer(quiz, "Care to share?")
        chatNpc(confused, "Why would I? You are not a member of our institute. How do I know you won't just go and share all of our secrets with those Saradominist fools in the Order of Wizards.")
        pickAllegiance()
    }

    private suspend fun Dialogue.pickAllegiance() {
        when (
            choice4(
                "Maybe I could make it worth your while?", Allegiance.Mercenary,
                "But I'm a loyal servant of Zamorak as well!", Allegiance.Zamorak,
                "You're right. I'm a faithful follower of Saradomin.", Allegiance.Saradomin,
                "Actually, I'm not interested.", Allegiance.None,
            )
        ) {
            Allegiance.Mercenary -> {
                chatPlayer(quiz, "Maybe I could make it worth your while?")
                chatNpc(quiz, "How? What do you have to offer?")
                chatPlayer(quiz, "Well what is it you want?")
                explainProblem()
                chatNpc(angry, "You did what? You helped the Order of Wizards?")
                chatPlayer(confused, "Err...")
                excuseMercenary()
            }
            Allegiance.Zamorak -> {
                chatPlayer(neutral, "But I'm a loyal servant of Zamorak as well!")
                chatNpc(neutral, "Even if you speak the truth, it takes more than just being a follower of Zamorak to gain the secrets of the institute. You would need to offer something in return.")
                chatPlayer(quiz, "Like what?")
                explainProblem()
                chatNpc(angry, "You did what? You helped the Order of Wizards? I thought you claimed to be a servant of Zamorak?")
                chatPlayer(confused, "Err...")
                excuseServant()
            }
            Allegiance.Saradomin -> {
                chatPlayer(neutral, "You're right. I'm a faithful follower of Saradomin.")
                chatNpc(angry, "Then you have no place here! Leave, before I make you!")
            }
            Allegiance.None -> {
                chatPlayer(neutral, "Actually, I'm not interested.")
                chatNpc(neutral, "Then you should be gone, for I am very busy.")
            }
        }
    }

    private suspend fun Dialogue.explainProblem() {
        chatNpc(angry, "Until recently, our runecrafting secrets allowed us to produce runes at a far superior rate compared to the inept Order of Wizards, but something has changed.")
        chatNpc(angry, "From what we can gather, they've somehow rediscovered how to access the lost Rune Essence Mine.")
        chatPlayer(happy, "Ah, well I know all about that. I was actually the one to help them do it!")
    }

    private suspend fun Dialogue.excuseMercenary() {
        when (
            choice3(
                "Yes, but I can still help you as well.", Excuse.HelpBoth,
                "I did it so that I could then steal their secrets.", Excuse.StealSecrets,
                "Sorry, I just remembered that I have to take my pet rat for a walk.", Excuse.PetRat,
            )
        ) {
            Excuse.HelpBoth -> {
                chatPlayer(neutral, "Yes, but I can still help you as well.")
                chatNpc(angry, "So you're a mercenary with no allegiance? Not the type I like working with, but if you have knowledge of the Rune Essence Mine, I seemingly have little choice.")
                offerDeal()
            }
            Excuse.StealSecrets -> claimTheft()
            Excuse.PetRat -> walkRat()
        }
    }

    private suspend fun Dialogue.excuseServant() {
        when (
            choice3(
                "I did it so that I could then steal their secrets.", 1,
                "Okay, fine. I don't really serve Zamorak.", 2,
                "Sorry, I just remembered that I have to take my pet rat for a walk.", 3,
            )
        ) {
            1 -> claimTheft()
            2 -> admitLie()
            else -> walkRat()
        }
    }

    private suspend fun Dialogue.claimTheft() {
        chatPlayer(neutral, "I did it so that I could then steal their secrets.")
        chatNpc(neutral, "You did? Perhaps I underestimated you.")
        offerDeal()
    }

    private suspend fun Dialogue.admitLie() {
        chatPlayer(neutral, "Okay, fine. I don't really serve Zamorak.")
        chatNpc(angry, "Then give me one good reason why I shouldn't have you teleported into the depths of a volcano!")
        if (!choice2("Because I can still help you.", true, "Alright, I'll leave. Just don't go teleporting me anywhere.", false)) {
            chatPlayer(neutral, "Alright, I'll leave. Just don't go teleporting me anywhere.")
            chatNpc(angry, "Be glad that I am merciful! Now go!")
            return
        }
        chatPlayer(neutral, "Because I can still help you.")
        chatNpc(angry, "You would help both sides for your own gain? I suppose as a Zamorakian, I can respect that, even if I don't like it.")
        offerDeal()
    }

    private suspend fun Dialogue.walkRat() {
        chatPlayer(neutral, "Sorry, I just remembered that I have to take my pet rat for a walk.")
        chatNpc(confused, "What?")
        chatPlayer(happy, "Yup! Got to go!")
    }

    private suspend fun Dialogue.offerDeal() {
        player.heardOffer = true
        chatNpc(confused, "Alright, if you help us access the Rune Essence Mine, we will share our runecrafting secrets with you in return.")
        answerOffer()
    }

    private suspend fun Dialogue.reconsiderOffer() {
        chatNpc(quiz, "You again. Have you considered my offer? If you help us access the Rune Essence Mine, we will share our runecrafting secrets with you in return.")
        answerOffer()
    }

    private suspend fun Dialogue.answerOffer() {
        when (choice3("Deal.", 1, "No deal.", 2, "I need to think about it.", 3)) {
            1 -> acceptDeal()
            2 -> {
                chatPlayer(neutral, "No deal.")
                chatNpc(angry, "Fine. I will find another way.")
            }
            else -> {
                chatPlayer(neutral, "I need to think about it.")
                chatNpc(neutral, "I will be here once you have decided.")
            }
        }
    }

    private suspend fun Dialogue.acceptDeal() {
        chatPlayer(neutral, "Deal.")
        chatNpc(neutral, "Good. Now, all I need from you is the spell that will teleport me to the Rune Essence Mine.")
        chatPlayer(confused, "Err... I don't actually know the spell.")
        chatNpc(confused, "What? Then how do you get there.")
        chatPlayer(neutral, "Oh, well the people who do know the spell just teleport me there directly.")
        chatNpc(neutral, "Hmm... I see. That makes this slightly more complex, but no matter. You can still help us.")
        chatPlayer(quiz, "How?")
        chatNpc(neutral, "I'll give you a scrying orb with a standard cypher spell cast upon it. The orb will absorb mystical energies that it is exposed to.")
        chatNpc(neutral, "If you teleport to the Rune Essence Mine from three different locations, the orb will absorb the energies of the spell and allow us to reverse-engineer the magic behind it.")
        chatNpc(quiz, "Do you know of three different people who can teleport you there?")
        chatPlayer(confused, "Maybe?")
        chatNpc(neutral, "Well if not, I'm sure one of those fools in the Order of Wizards can tell you. Now, here's the orb.")
        handOverOrb()
    }

    private suspend fun Dialogue.handOverOrb() {
        if (access.invAdd(access.inv, EMPTY_ORB, 1).failure) {
            objbox(EMPTY_ORB, "The Mage of Zamorak tries to hand you an orb, but you don't have enough room to take it.")
            return
        }
        player.abyssStage = STAGE_ORB
        objbox(EMPTY_ORB, "The Mage of Zamorak hands you an orb.")
    }

    private suspend fun Dialogue.askForOrb() {
        chatNpc(quiz, "You again. Have you managed to use that scrying orb to obtain the information I need?")
        when {
            FULL_ORB in access.inv -> {
                chatPlayer(neutral, "Here you go.")
                if (access.invDel(access.inv, FULL_ORB).failure) return
                player.abyssStage = STAGE_ORB_DELIVERED
                objbox(FULL_ORB, "You hand the orb to the Mage of Zamorak.")
                chatNpc(neutral, "Right, let's take a look at this orb...")
                chatNpc(happy, "Yes, this will do nicely. Once again, the Zamorak Magical Institute has overcome the Order of Wizards!")
                shareSecrets()
            }
            FULL_ORB in access.bank -> {
                chatPlayer(neutral, "Yes, but it's in my bank.")
                chatNpc(neutral, "Well it is of no use there. Bring it to me.")
            }
            EMPTY_ORB in access.inv || EMPTY_ORB in access.bank -> {
                chatPlayer(neutral, "Not yet.")
                chatNpc(neutral, "You must carry it with you and teleport to the Rune Essence Mine from three different locations. Return to me once you have done so.")
            }
            else -> {
                chatPlayer(sad, "I lost it. Could I have another?")
                chatNpc(angry, "Fool! Take this, and don't lose it this time!")
                handOverOrb()
            }
        }
    }

    private suspend fun Dialogue.shareSecrets() {
        chatNpc(happy, "You have done well. Now, time for us to uphold our end of the bargin.")
        chatNpc(neutral, "The reason we are able to craft so many runes is because we do not visit the runic altars in the traditional way. Instead, we have found a way to teleport to them directly.")
        chatPlayer(quiz, "How?")
        chatNpc(neutral, "Via another plane known as the Abyss. It is a complex place that cannot be easily explained, but I will share our research notes with you so you may better understand it.")
        chatPlayer(quiz, "So can I use the Abyss?")
        chatNpc(neutral, "Yes. Visit me in the Wilderness whenever you wish to be teleported there. Just be careful, for it is a dangerous place. Still, I'm sure you'll agree that the risk is worth the reward.")
        chatPlayer(quiz, "How is it dangerous?")
        chatNpc(neutral, "There are creatures there that will hunt and attack any visitors on sight. The magic we use for teleporting there can also be a bit... unstable.")
        chatPlayer(quiz, "What do you mean?")
        chatNpc(shifty, "Just don't expect to be using any prayers in there.")
        chatNpc(neutral, "Anyway, you may also have this pouch as well. I'm sure you will find it useful. Now, we're done here.")
        if (!complete()) return
        doubleobjbox(BOOK, SMALL_POUCH, "The Mage of Zamorak hands you a book and a pouch.")
        answerQuestions("I'd better be off.")
    }

    private fun Dialogue.complete(): Boolean {
        if (player.abyssStage != STAGE_ORB_DELIVERED) return false
        player.abyssStage = STAGE_COMPLETE
        player.warnedOfAbyss = true
        player.miniquestsCompleted++
        access.invAddOrDrop(objRepo, BOOK)
        access.invAddOrDrop(objRepo, SMALL_POUCH)
        access.statAdvance("stat.runecrafting", REWARD_XP)
        return true
    }

    /** Once he has answered something, the question he just answered is left out. */
    private suspend fun Dialogue.answerQuestions(goodbye: String) {
        var closing = goodbye
        var amuletTopic = amulet.mageTopic(player)
        var answered: DialogueTopic? = null
        while (true) {
            val topics = listOfNotNull(amuletTopic) + questions.filter { it !== answered }
            val topic = menu(topics.map { it.question to it } + (closing to null))
            if (topic == null) {
                chatPlayer(neutral, closing)
                if (closing in repliedTo) chatNpc(neutral, "Very well.")
                return
            }
            closing = topic.talk(this) ?: return
            if (topic === amuletTopic) amuletTopic = null else answered = topic
        }
    }

    private val questions =
        listOf(
            DialogueTopic("Can you tell me more about the Abyss?") {
                describeAbyss()
                offerMoreAnswers()
            },
            DialogueTopic("Can you tell me more about your group?") {
                describeInstitute()
                offerMoreAnswers()
            },
        )

    private suspend fun Dialogue.offerMoreAnswers(): String {
        chatNpc(quiz, "Now, did you want something else?")
        return NO_THANKS
    }

    private suspend fun Dialogue.describeAbyss() {
        chatPlayer(quiz, "Can you tell me more about the Abyss?")
        chatNpc(neutral, "It is a hard place to describe. We often refer to it as another plane, but that isn't quite accurate. If anything, it is more like a plane that sits between all other planes.")
        chatPlayer(confused, "Right... And what does it have to do with runecrafting?")
        chatNpc(neutral, "In truth, nothing at all. However, it has everything to do with teleportation. You see, time and space work differently in the Abyss.")
        chatNpc(neutral, "For example, you can travel to the Abyss, walk a few steps and then exit, only to find yourself somewhere completely different from where you entered. You might even find yourself on a different plane.")
        chatNpc(neutral, "You can also enter the Abyss and spend days there, but on your return, only moments have passed.")
        chatNpc(neutral, "This is why the Abyss is so useful. It can be used as an effective hub for teleportation. In fact, all teleportation that we know of uses the Abyss, you just don't realise it.")
        chatPlayer(quiz, "Wait... So when I teleport, I'm actually travelling through the Abyss?")
        chatNpc(neutral, "In some ways, I suppose you are. Whenever you use a teleport spell, that spell is actually travelling through the Abyss and using it to link two places together.")
        chatPlayer(quiz, "So did you discover the Abyss?")
        chatNpc(neutral, "No. Knowledge of the Abyss has existed for a long time, hence it being used for teleportation. However, we believe we may be the first to have properly gained access in centuries.")
        chatPlayer(quiz, "How did you manage it?")
        chatNpc(neutral, "By complete accident. One of our initiates was performing a routine teleportation experiment when something went wrong. Instead of ending up at their destination, they found themselves in the Abyss.")
    }

    private suspend fun Dialogue.describeInstitute() {
        chatPlayer(quiz, "Can you tell me more about your group?")
        chatNpc(neutral, "We are a group of mages in service to Zamorak. Our group is called the Zamorak Magical Institute, or Z.M.I. for short.")
        chatNpc(angry, "Few actually know of us. Saradominist groups like the Order of Wizards hold sway over these lands, so we are forced to work in the shadows. However, make no mistake, our power far exceeds theirs.")
        chatPlayer(quiz, "You don't seem to like the Order of Wizards very much.")
        chatNpc(angry, "And why would we? Did you know that the Order of Wizards wasn't always a Saradominist group? Once they allowed mages of all faiths to study with them, but they became greedy.")
        chatPlayer(quiz, "What happened?")
        chatNpc(angry, "They started to desire more control. They banned Zamorakian wizards from certain areas of study, claiming them to be too dangerous. In reality, they just wanted that knowledge for themselves.")
        chatNpc(angry, "It all went wrong for them, of course. A Zamorakian wizard made a great breakthrough in teleportation magic, but the Saradominists stole his research.")
        chatNpc(angry, "They used it to perform a ritual, but their lack of understanding caused it to go wrong. The entire Wizards' Tower burnt down. Many were killed, and years of research was destroyed.")
        chatNpc(angry, "Naturally, they blamed the Zamorakians. Claimed we intentionally burnt the tower down. After the tower was rebuilt, we were banished from the Order of Wizards and forced underground.")
        chatPlayer(quiz, "And that's how the Z.M.I. was formed?")
        chatNpc(neutral, "Exactly.")
    }

    private enum class Allegiance {
        Mercenary,
        Zamorak,
        Saradomin,
        None,
    }

    private enum class Excuse {
        HelpBoth,
        StealSecrets,
        PetRat,
    }

    private companion object {
        const val EMPTY_ORB = "obj.scrying_orb_empty"
        const val FULL_ORB = "obj.scrying_orb_full"
        const val BOOK = "obj.rcu_instruction_book"
        const val SMALL_POUCH = "obj.rcu_pouch_small"
        const val REWARD_XP = 1000.0

        const val NOTHING = "Nothing. I'm just looking around."
        const val NO_THANKS = "No thanks."
        val repliedTo = setOf(NOTHING, NO_THANKS)
    }
}

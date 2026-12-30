package org.rsmod.content.minigames.valetotems

import dev.openrune.types.MesAnimType
import org.rsmod.api.player.dialogue.Dialogue

const val RANULPH = "npc.ent_totems_intro_ranulph"
const val ISADORA = "npc.ent_totems_intro_child"

private suspend fun Dialogue.ranulph(anim: MesAnimType, text: String) =
    chatNpcSpecific("Ranulph", RANULPH, anim, text)

private suspend fun Dialogue.isadora(anim: MesAnimType, text: String) =
    chatNpcSpecific("Isadora", ISADORA, anim, text)

internal suspend fun Dialogue.greetRanulph() {
    chatPlayer(happy, "Hello.")
    ranulph(shocked, "Oh, sorry! I was lost in thought. You gave me quite the start!")
}

internal suspend fun Dialogue.leaveRanulph() {
    // UNVERIFIED: chatheads, the recording accepts the miniquest.
    chatPlayer(neutral, "Ah, sorry to have disturbed you then.")
    ranulph(happy, "Not a problem.")
}

internal suspend fun Dialogue.pointsOutEnt() {
    ranulph(
        happy,
        "Yes! It's these ents you see! I'd never seen anything like them until I came here. " +
            "Look, here comes one now...",
    )
}

internal suspend fun Dialogue.discussRitual() {
    chatPlayer(confused, "Interesting... It's like some sort of ritual.")
    ranulph(
        happy,
        "Exactly! These totems are dotted all around here. They seem to be very important to the " +
            "ents, but I don't know why.",
    )
    chatPlayer(quiz, "Have you asked around?")
    ranulph(
        happy,
        "Yes, but the locals didn't really give me much to go on. All they told me is that the " +
            "ents, totems and spirits are all part of the natural cycle here in the valley.",
    )
    chatPlayer(quiz, "Hmm... Well, why don't we take a closer look at this totem?")
    ranulph(
        happy,
        "Good idea. If nothing else, it will be useful to document the carvings on it. Come, " +
            "let's have a look...",
    )
}

internal suspend fun Dialogue.isadoraAppears() {
    isadora(happy, "Uh oh! The funny man broke the totem!")
    ranulph(confused, "Oh... There's a child.")
    isadora(
        happy,
        "Excuse me? I have a name! I'm Isadora, and you're the funny man who gets confused by " +
            "ents! I've been watching you.",
    )
    ranulph(confused, "Well, actually my name is Ranulph, not funny man...")
    isadora(happy, "Funny man Ranulph broke the totem! Ents won't be happy with you!")
    ranulph(
        confused,
        "Hmm... I think the child's assessment is correct. The ents probably won't be happy " +
            "about what we've done.",
    )
    chatPlayer(confused, "I'm not sure 'we' is the right word...")
    isadora(
        happy,
        "It's okay, funny man. The totems always end up breaking. The ents get sad for a while, " +
            "but if you fix them, they end up all happy again!",
    )
    chatPlayer(quiz, "So we need to fix the totem. How?")
    ranulph(
        neutral,
        "Let's see... First, we'll need some lumber to rebuild the pole. I reckon one set of " +
            "logs will do it.",
    )
    chatPlayer(quiz, "Any specific type?")
    ranulph(
        neutral,
        "It looked like it was made from oak, so presumably oak logs should be enough. However, " +
            "I do wonder if using better wood would help it survive the elements better...",
    )
    chatPlayer(quiz, "Or survive interference from... you know... us.")
    ranulph(
        neutral,
        "Hmm... The pole is only going to be the beginning though. We're going to need to carve " +
            "it... I really should have made more notes on the carvings...",
    )
    isadora(happy, "Notes? Notes are boring! I know how to carve them! Daddy showed me!")
    player.toldToRebuild = true
    chatPlayer(
        quiz,
        "Well, I guess you can consult with Isadora on how to carve the totem. While you do " +
            "that, I'll get to work on rebuilding the pole.",
    )
}

// UNVERIFIED: chatheads of every reminder below; the recording never talks to them twice.
internal suspend fun Dialogue.remindToRebuild() {
    ranulph(quiz, "Any luck getting that totem rebuilt?")
    chatPlayer(neutral, "I'm still working on it.")
    isadora(happy, "Hurry up! You don't want the ents to stay sad, do you?")
    ranulph(
        neutral,
        "I reckon you'll just need one set of logs. Oak logs should be enough, but I do wonder " +
            "if using better wood would help it survive the elements better...",
    )
}

internal suspend fun Dialogue.explainCarving() {
    ranulph(happy, "That's a good start.")
    chatPlayer(neutral, "What's next?")
    isadora(happy, "Now you need to carve the animals!")
    ranulph(
        neutral,
        "Yes, according to Isadora, the carvings that were on the totem represented the animal " +
            "spirits around it. However, the animals were disturbed when the totem fell. Some " +
            "left, but new ones arrived.",
    )
    chatPlayer(quiz, "Meaning?")
    isadora(happy, "Meaning you need to carve the right ones, silly.")
    ranulph(neutral, "The right ones being the animals that are currently in this area.")
    player.toldToCarve = true
    chatPlayer(neutral, "I suppose that makes sense. I'll give it a go.")
}

internal suspend fun Dialogue.remindToCarve() {
    isadora(quiz, "Have you carved the animals yet?")
    chatPlayer(neutral, "I'm still working on it.")
    ranulph(
        neutral,
        "Don't forget, you'll need to make carvings of the animal spirits that are currently in " +
            "this area.",
    )
    if (KNIVES.any { it in access.inv || it in player.worn }) return
    if (access.inv.freeSpace() == 0) {
        isadora(
            happy,
            "But you won't be able to do it without a knife! Make some space and I'll give you one!",
        )
        return
    }
    isadora(happy, "But you won't be able to do it without a knife! Here!")
    if (access.invAdd(access.inv, "obj.knife").success) {
        objbox("obj.knife", "Isadora gives you a knife.")
    }
}

internal suspend fun Dialogue.wrongSpirit() {
    isadora(angry, "That's not right!")
    ranulph(
        neutral,
        "Remember, you need to make carvings of the animal spirits that are currently in this " +
            "area.",
    )
}

internal suspend fun Dialogue.explainDecorating() {
    ranulph(happy, "You've quite the hand at carving, my friend.")
    chatPlayer(happy, "Thank you.")
    ranulph(
        neutral,
        "Now, the finishing touches. Apparently, the ents appreciate it when wooden items are " +
            "returned to the forest.",
    )
    isadora(happy, "Yes! You need to help them finish the cycle!")
    chatPlayer(confused, "Cycle?")
    ranulph(neutral, "The cycle of life, death and decay, I suppose.")
    isadora(happy, "Funny man Ranulph is learning!")
    chatPlayer(quiz, "Okay then. So, wooden items? You mean things like bows and shields?")
    ranulph(
        happy,
        "Exactly! Try decorating the totem with those kinds of items. I reckon four should do. " +
            "Oh, and be sure to use the same wood that you used for the totem itself.",
    )
    player.toldToDecorate = true
    chatPlayer(neutral, "Okay, I'll be back once I've done that.")
}

internal suspend fun Dialogue.remindToDecorate() {
    ranulph(quiz, "How's the decorating of that totem going?")
    chatPlayer(neutral, "I'm still working on it.")
    isadora(happy, "You need to use the wooden things. Bows! Shields!")
    ranulph(
        neutral,
        "What Isadora said basically. I reckon four should do. Oh, and be sure to use the same " +
            "wood you used for the totem itself.",
    )
}

internal suspend fun Dialogue.admireTotem() {
    ranulph(happy, "Look at that! I think it looks even better than it did before!")
    isadora(happy, "You did a good job! Now we have to see if you've made the ents happy again!")
}

internal suspend fun Dialogue.pointOutOfferings() {
    ranulph(
        happy,
        "I couldn't have imagined a better outcome! Not only have the ents accepted our new " +
            "totem, but they've also left something behind!",
    )
    isadora(
        happy,
        "It's a gift! The ents are happy again! They're saying thank you for helping! Go on, " +
            "take it!",
    )
}

internal suspend fun Dialogue.lookBack() {
    ranulph(
        happy,
        "Well, this is definitely the most 'dialogue' I've had with the ents. Isadora here has " +
            "been a great help as well!",
    )
    isadora(happy, "Thanks, funny man Ranulph. You're not so bad yourself!")
    chatPlayer(quiz, "So what now?")
    ranulph(
        happy,
        "It seems the ents are very appreciative of those who maintain their totems. Given you " +
            "seem to have a knack for it, you might want to keep helping them. They have plenty " +
            "of other totem sites in the valley.",
    )
    isadora(happy, "Yes! The ents like it when you help! They'll give you more gifts!")
    ranulph(
        happy,
        "As for me, I'm going to keep studying them. I've learnt so much today, both from " +
            "Isadora and from the ents themselves. I've already documented it all, but I'm sure " +
            "there's more to discover!",
    )
    ranulph(
        happy,
        "Speaking of which, here, take a notebook for yourself. I've left a copy of my notes in " +
            "it, but you can also use it to document your own findings.",
    )
}

internal suspend fun Dialogue.sayGoodbye() {
    ranulph(
        happy,
        "Be sure to check in once in a while to compare findings. I'll happily trade items I " +
            "find around the valley in exchange for your research assistance!",
    )
    chatPlayer(happy, "Sounds great, thanks!")
    isadora(happy, "Goodbye, other funny person. You did great!")
    chatPlayer(happy, "Thanks, Isadora.")
    ranulph(happy, "Until next time, friend.")
}

// UNVERIFIED: chatheads; there is no recording of Isadora after the miniquest.
// TODO: add what the player says after helping a lot of ents, the wiki transcript lacks it.
internal suspend fun Dialogue.chatWithIsadora() {
    chatPlayer(happy, "Hello, Isadora.")
    isadora(happy, "Hello again, funny person. Have you been helping the ents?")
    if (player.totemsBuilt <= TOTEMS_IN_MINIQUEST) {
        chatPlayer(neutral, "Not yet, but I suppose I probably should.")
    } else {
        chatPlayer(happy, "A little bit, yes.")
    }
    isadora(happy, "The ents like it when you help. They'll give you more gifts!")
    chatPlayer(
        quiz,
        "Well, I do always like a gift. I was wondering though, do you know why these totems are " +
            "so important to the ents?",
    )
    isadora(confused, "Oh... er...")
    isadora(neutral, "No.")
    chatPlayer(neutral, "Oh...")
    isadora(
        neutral,
        "But daddy says they're very important. He says the ents need the totems. Without them, " +
            "the ents would be all sad, and then the whole valley would be all dead and sad!",
    )
    isadora(
        neutral,
        "That's why we have to help them! Daddy lets me help them sometimes, but I'm only " +
            "allowed to help them here. Mummy says it's too dangerous for me to go out into the " +
            "valley on my own. She says there are monsters!",
    )
    isadora(
        neutral,
        "I don't know if that's true... I think the ents would stop any monsters! But mummy and " +
            "daddy get all grumpy if I don't listen.",
    )
    chatPlayer(happy, "And I'm sure nobody wants mummy and daddy to be grumpy!")
    isadora(happy, "Too right. Anyway, goodbye, funny person. Don't forget to help the ents!")
}

private const val TOTEMS_IN_MINIQUEST = 1

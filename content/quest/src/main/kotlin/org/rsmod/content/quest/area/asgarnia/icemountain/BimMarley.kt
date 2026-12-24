package org.rsmod.content.quest.area.asgarnia.icemountain

import org.rsmod.api.config.constants
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.game.entity.Player

val Player.wantsMarley: Boolean
    get() = bimStage >= BimStage.RECRUITING && bimMarley < BimMarley.SANDWICH_REQUESTED

internal suspend fun Dialogue.marleyEdgeville() {
    when {
        player.bimStage < BimStage.RECRUITING -> {
            chatPlayer(happy, "Hello there!")
            mesbox("He doesn't seem too interested in talking to you.")
        }
        player.bimMarley == BimMarley.SANDWICH_GIVEN -> marleySetsOff()
        player.bimMarley == BimMarley.NOT_STARTED -> marleyRequest()
        SANDWICH in access.inv -> marleyHandIn()
        player.bimMarley == BimMarley.RECIPE_KNOWN -> marleyRecipe()
        else -> marleyWaiting()
    }
}

internal suspend fun Dialogue.charlieMarley() {
    chatPlayer(quiz, "I'm looking for a man named Marley. Have you seen him?")
    chatNpc(neutral, "Ah Marley, my cousin. He's always getting himself into trouble!")
    chatPlayer(quiz, "Oh really? Do you know where I could find him?")
    chatNpc(
        neutral,
        "Hmm... it's been a while since I've seen him. Last I heard he got caught in the middle " +
            "of a robbery and had to flee Varrock.",
    )
    chatNpc(
        neutral,
        "Something to do with trying to steal a set of Wizard robes from the museum.",
    )
    chatPlayer(angry, "Great, so I'm dealing with a criminal!")
    chatNpc(
        neutral,
        "Afraid so. Marley is no stranger to the authorities... Knowing him, he's probably " +
            "hanging out in Edgeville ruins till the attention dies down. I'd try there.",
    )
    chatPlayer(happy, "Perfect. I'll go look for him.")
}

internal suspend fun Dialogue.marleyEntrance() {
    chatPlayer(neutral, "Hello again Marley.")
    chatNpc(happy, "Ah, my new favourite chef. Have you got another sandwich for me?")
    chatPlayer(angry, "No!")
    chatNpc(shocked, "Woah! Alright there, calm down. Was only a joke.")
    chatPlayer(angry, "I don't find being your errand boy very funny.")
    chatNpc(laugh, "You need to lighten up a little, my friend.")
}

internal suspend fun Dialogue.marleyPostquest() {
    chatPlayer(happy, "Wow, the desert really suits you Marley.")
    chatNpc(happy, "${player.displayName} my old pal! How are you doing?")
    chatPlayer(neutral, "Better now I don't have to deal with you. Enjoying life in the desert?")
    chatNpc(
        sad,
        "Not really. I'm not suited to such harsh climates. No steak sandwiches here either...",
    )
    chatPlayer(
        laugh,
        "Oh what a shame! Poor Marley's going to starve as he doesn't have anyone to make his " +
            "sandwiches... So sad.",
    )
}

private suspend fun Dialogue.marleyRequest() {
    chatPlayer(neutral, "Hey there. Would you happen to be Marley?")
    chatNpc(
        shifty,
        "I could be. Depends on who's asking? If you're with the Varrock City Guard, I had " +
            "nothing to do with the robbery at the museum. I don't even know what I'd do with " +
            "some Wizard robes.",
    )
    chatPlayer(quiz, "Uhm, no? What robbery? Wizard robes?")
    chatNpc(shifty, "Robbery? Sorry, pal, first I've heard of a robbery.")
    chatPlayer(
        neutral,
        "Look, I'm not here with the city guard, Willow sent me to find you. She needs your help.",
    )
    chatNpc(quiz, "Willow? Hmm... I'm afraid I don't recall a Willow.")
    chatPlayer(neutral, "Are you sure? She said you were old pals.")
    chatNpc(neutral, "Nope, I'm sure. Only Willow I know of is a type of tree.")
    chatNpc(quiz, "But, then again, my memory is a bit hazy, due to how hungry I am.")
    chatPlayer(neutral, "You're too hungry... to remember your friend?")
    chatNpc(neutral, "Yep... been a while since I had a nice hot meal.")
    chatPlayer(
        angry,
        "*Sighs*... would you like me to get you something to eat, to help jog your memory?",
    )
    chatNpc(happy, "Oh what a kind offer! I couldn't say no.")
    chatPlayer(angry, "Fine, I'll be back in a...")
    chatNpc(
        happy,
        "Woah woah woah, hold your horses there friend! I can't just eat anything. I have very " +
            "specific dietary requirements.",
    )
    chatPlayer(angry, "...")
    chatNpc(
        happy,
        "Don't be like that! I don't want nothing fancy, just a Steak sandwich from the Blue " +
            "Moon Inn, in Varrock.",
    )
    player.bimMarley = BimMarley.SANDWICH_REQUESTED
    chatPlayer(angry, "Why don't you go and get one then?")
    chatNpc(
        happy,
        "Slight problem there, friend. I've been barred and the chef won't make me another one. " +
            "Something about stealing from punters. I can't remember...",
    )
    chatPlayer(angry, "*Sighs*... Fine. If I go get you this sandwich, will you help Willow?")
    chatNpc(
        happy,
        "Of course! Oh, by the way, don't bother with the bartender. Just talk to the chef. " +
            "Trust me.",
    )
    chatPlayer(angry, "Alright. I'll be back momentarily with your sandwich.")
}

private suspend fun Dialogue.marleyWaiting() {
    chatNpc(quiz, "Have you got the sandwich yet?")
    chatPlayer(quiz, "I'm still working on it. Where did you say you got them from?")
    chatNpc(happy, "The Blue Moon Inn, in Varrock. They have the best cook around!")
    chatPlayer(neutral, "I'll go speak to them, then.")
}

private suspend fun Dialogue.marleyRecipe() {
    chatPlayer(neutral, "So I spoke with the Chef.")
    chatNpc(happy, "Excellent! So you have my sandwich? Pass it over.")
    chatPlayer(
        neutral,
        "Well, slight issue there... He said he'll never make you another sandwich again.",
    )
    chatNpc(sad, "Oh... bit of an overreaction, in my opinion.")
    chatPlayer(neutral, "But he did give me the recipe to make them.")
    chatNpc(happy, "Well what are you waiting for? Go and make one then!")
}

private suspend fun Dialogue.marleyHandIn() {
    chatPlayer(happy, "Hey Marley. I've managed to get your Steak sandwich.")
    chatNpc(happy, "Ah, just in time for my afternoon snack. Pass it over.")
    if (!BimRecruiting.swap(player, take = listOf(SANDWICH))) {
        return
    }
    player.bimMarley = BimMarley.SANDWICH_GIVEN
    objbox(SANDWICH, "You give the steak sandwich to Marley.")
    with(access) {
        emptyBox()
        repeat(SANDWICH_BITES) {
            npc?.anim("seq.human_eat")
            soundSynth("synth.eat")
            delay(2)
        }
    }
    marleySetsOff()
}

private suspend fun Dialogue.marleySetsOff() {
    chatNpc(happy, "Aaah... not quite as good as the usual, but it hit the spot.")
    chatPlayer(angry, "Are you finally done?")
    chatNpc(
        happy,
        "Yes ${gendered("sir", "miss")} I am. I'll honour my side of the deal and head off to " +
            "find Willow.",
    )
    chatPlayer(neutral, "Finally! You can find her on the west side of Ice Mountain.")
    chatNpc(happy, "Excellent! I'll be on my way then.")
    leaveForEntrance(
        BimRecruiting.MARLEY_FADE,
        "Marley is certainly an interesting character. Hopefully the next team member is more " +
            "respectable.",
    ) {
        player.bimMarley = BimMarley.RECRUITED
    }
}

const val SANDWICH = "obj.bim_steak_sandwich"

private const val SANDWICH_BITES = 3

internal fun ProtectedAccess.makeSandwich() {
    val made =
        player.bimMarley >= BimMarley.RECIPE_KNOWN &&
            BimRecruiting.swap(
                player,
                take = listOf("obj.bread", "obj.cooked_meat"),
                give = SANDWICH,
            )
    if (!made) {
        mes(constants.dm_default)
        return
    }
    anim("seq.bim_sandwich_make")
    mes("You combine the cooked meat and bread to make a Steak sandwich!")
}

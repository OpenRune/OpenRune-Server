package org.rsmod.content.quest.area.asgarnia.icemountain

import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.content.quest.manager.menu

internal suspend fun Dialogue.blueMoonCook() {
    val sandwich =
        when {
            player.bimMarley == BimMarley.SANDWICH_REQUESTED ->
                "I was wondering if you'd be able to make me a Steak sandwich?" to Topic.Recipe
            player.bimMarley != BimMarley.RECIPE_KNOWN -> null
            SANDWICH in access.inv ->
                "I've managed to make myself a Steak sandwich." to Topic.ShowSandwich
            else -> "I forgot the recipe to make a Steak sandwich." to Topic.ForgotRecipe
        }
    val topic =
        menu(
            listOfNotNull(
                sandwich,
                "Can you sell me any food?" to Topic.Buy,
                "Can you give me any free food?" to Topic.Free,
                "I don't want anything from this horrible kitchen." to Topic.Insult,
            ),
        )
    when (topic) {
        Topic.Recipe -> cookGivesRecipe()
        Topic.ForgotRecipe -> cookRepeatsRecipe()
        Topic.ShowSandwich -> cookJudgesSandwich()
        Topic.Buy -> cookSellsCabbage()
        Topic.Free -> {
            chatPlayer(quiz, "Can you give me any free food?")
            chatNpc(angry, "Can you give me any free money?")
            chatPlayer(quiz, "Why should I give you free money?")
            chatNpc(angry, "Why should I give you free food?")
            chatPlayer(sad, "Oh, forget it.")
        }
        Topic.Insult -> {
            chatPlayer(angry, "I don't want anything from this horrible kitchen.")
            chatNpc(
                angry,
                "How dare you? I put a lot of effort into cleaning this kitchen. My daily sweat " +
                    "and elbow-grease keep this kitchen clean!",
            )
            chatPlayer(shocked, "Ewww!")
            chatNpc(sad, "Oh, just leave me alone.")
        }
    }
}

private suspend fun Dialogue.cookGivesRecipe() {
    chatPlayer(quiz, "I was wondering if you'd be able to make me a Steak sandwich?")
    chatNpc(
        quiz,
        "Hmm... we don't get many food orders in 'ere. Last person to order one of them was " +
            "barred for thievin'.",
    )
    chatPlayer(shifty, "Oh... uhm... no. It's for me?")
    chatNpc(quiz, "Really?")
    chatPlayer(sad, "No... it's for Marley...")
    chatNpc(angry, "I knew it! I'm not making another meal for that thievin' git! Clear off.")
    chatPlayer(quiz, "At least tell me why you hate him so much?")
    chatNpc(
        sad,
        "I know what it's like, not knowin' where your next meals going to come from, so I let " +
            "him eat 'ere for free.",
    )
    chatNpc(
        angry,
        "The minute I turn my back, he's caught red-handed trying to pickpocket one of our " +
            "patrons. We gave him the boot there 'n' then.",
    )
    chatPlayer(
        neutral,
        "Well, fair enough, but it's just one sandwich. He's not even in Varrock anymore. He's " +
            "moved off to Edgeville.",
    )
    chatNpc(
        angry,
        "No chance mate, it's the principle. I won't make food for such a low class criminal...",
    )
    chatPlayer(
        neutral,
        "Please, I really need Marley's help and he'll only offer it if I get him a Steak " +
            "sandwich.",
    )
    chatNpc(quiz, "Well, I suppose if I give you the recipe, you can make it yourself.")
    chatPlayer(happy, "Great! I can't imagine it's that hard to make.")
    chatNpc(angry, "Watch your mouth! Making a Steak sandwich is a delicate art!")
    chatPlayer(sad, "Sorry! Of course it is. What's the recipe then?")
    chatNpc(
        neutral,
        "To start, you need to get some prime beef from a cow. The fields around Lumbridge are a " +
            "great source. Cook it up - medium rare is perfect. Don't cook it for too long or " +
            "you'll burn it...",
    )
    chatNpc(
        neutral,
        "Then, you take some bread. I recommend making it fresh, but to each their own. Slice it " +
            "in half and slide the beautifully cooked beef between the two halves...",
    )
    player.bimMarley = BimMarley.RECIPE_KNOWN
    chatNpc(
        neutral,
        "And hey presto, you've got yourself a delicious, perfectly made Steak sandwich.",
    )
    chatPlayer(shocked, "Wow... is that it? Some beef between a loaf of bread?")
    chatNpc(
        angry,
        "It's harder to make than it sounds! Now get out before I whack you one for being so rude.",
    )
}

private suspend fun Dialogue.cookRepeatsRecipe() {
    chatPlayer(quiz, "I forgot the recipe to make a Steak sandwich.")
    chatNpc(
        angry,
        "For Saradomin's sake! Take some bread, cut it in half and stick some cooked Steak " +
            "inside, done.",
    )
    chatPlayer(happy, "Oh yeah, thank you!")
}

private suspend fun Dialogue.cookJudgesSandwich() {
    chatPlayer(happy, "I've managed to make myself a Steak sandwich.")
    chatNpc(neutral, "Let me take a look at it.")
    objbox(SANDWICH, "You show your Steak sandwich to the cook.")
    chatNpc(laugh, "Ha ha ha, you call this a sandwich!?")
    chatPlayer(sad, "Well, I tried my best...")
    chatNpc(neutral, "I'm sure you did. It'll be enough for Marley, anyway.")
}

private suspend fun Dialogue.cookSellsCabbage() {
    chatPlayer(quiz, "Can you sell me any food?")
    chatNpc(
        neutral,
        "I suppose I could sell you some cabbage, if you're willing to pay for it. Cabbage is " +
            "good for you.",
    )
    if ("obj.coins" !in access.inv) {
        chatPlayer(sad, "Oh, I haven't got any money.")
        chatNpc(
            angry,
            "Why are you asking me to sell you food if you haven't got any money? Go away!",
        )
        return
    }
    if (access.inv.isFull()) {
        cabbageWontFit()
        return
    }
    val buy =
        menu("Alright, I'll buy a cabbage." to true, "No thanks, I don't like cabbage." to false)
    if (!buy) {
        chatPlayer(sad, "No thanks, I don't like cabbage.")
        chatNpc(angry, "Bah! People these days only appreciate junk food.")
        return
    }
    chatPlayer(happy, "Alright, I'll buy a cabbage.")
    if (BimRecruiting.swap(player, take = listOf("obj.coins"), give = "obj.cabbage")) {
        chatNpc(happy, "It's a deal. Now, make sure you eat it all up. Cabbage is good for you.")
    } else {
        cabbageWontFit()
    }
}

private suspend fun Dialogue.cabbageWontFit() {
    chatPlayer(sad, "Oh, I haven't got enough space to carry it.")
    chatNpc(angry, "Why are you asking me to sell you food if you can't carry it? Go away!")
}

private enum class Topic {
    Recipe,
    ForgotRecipe,
    ShowSandwich,
    Buy,
    Free,
    Insult,
}

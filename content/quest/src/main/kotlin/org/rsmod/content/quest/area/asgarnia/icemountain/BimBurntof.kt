package org.rsmod.content.quest.area.asgarnia.icemountain

import org.rsmod.api.player.dialogue.Dialogue

internal suspend fun Dialogue.burntofPub(rps: BimRps) {
    if (player.bimStage < BimStage.RECRUITING) {
        mesbox("He doesn't seem too interested in talking to you.")
        return
    }
    when (player.bimBurntof) {
        BimBurntof.NOT_STARTED -> if (!burntofFirstMeeting()) return
        BimBurntof.DRINK_REQUESTED -> if (!burntofWantsDrink()) return
    }
    if (player.bimBurntof == BimBurntof.DRINK_GIVEN) {
        burntofHearsOffer()
    }
    chatNpc(drunk, "*Whispers* We'll have the game upshtairs away from everyone.")
    rps.play(access)
}

internal suspend fun Dialogue.burntofEntrance() {
    chatPlayer(neutral, "You managed to make your way over to the ruins then?")
    chatNpc(drunk, "Yush, I did, why's that shuch a *hic* shurprise?")
    chatPlayer(quiz, "I thought you would pass out on your way.")
    chatNpc(
        drunk,
        "Dwarshves have a very good shense of direction and we can *hic* hold our beer very well.",
    )
    chatPlayer(quiz, "Are you sure you'll be able to handle the dynamite in your current state?")
    chatNpc(laugh, "Hah! I could blow thish rubble away with one hand and me eyesh closed.")
}

internal suspend fun Dialogue.burntofPostquest() {
    chatPlayer(
        quiz,
        "How you holding up Burntof? Must have had quite the fright when you woke that monster.",
    )
    chatNpc(neutral, "You're right ${gendered("lad", "lass")}. It did give me a little fright.")
    chatNpc(neutral, "But I saw some interesting things down in the ruins...")
    chatPlayer(quiz, "What do you mean?")
    chatNpc(
        neutral,
        "Some of the markings on the wall look very familiar to me. I've seen them before.",
    )
    chatPlayer(
        neutral,
        "Well, when I defeated the monster, an Imcando dwarf opened the barred door...",
    )
    chatNpc(
        shocked,
        "An Imcando dwarf! I thought they were all but extinct! You've found something truly " +
            "amazing ${player.displayName}!",
    )
    chatNpc(sad, "I wish I had a drink to celebrate, but this desert is bone dry.")
}

private suspend fun Dialogue.burntofFirstMeeting(): Boolean {
    chatNpc(drunk, "Buy ush a drink.")
    chatPlayer(quiz, "Are you Burntof?")
    player.bimBurntof = BimBurntof.DRINK_REQUESTED
    chatNpc(drunk, "I might be, I might not. Buy ush a drink and find out *hic*.")
    val drink = heldDrink()
    if (drink == null) {
        chatPlayer(neutral, "Fine... I'll get you a beer.")
        chatNpc(drunk, "Thanksh a bunch.")
        return false
    }
    chatPlayer(happy, "It just so happens I've got a drink you can have.")
    chatNpc(drunk, "Giv' it 'ere then.")
    return giveDrink(drink)
}

private suspend fun Dialogue.burntofWantsDrink(): Boolean {
    chatNpc(drunk, "Where'sh my beer?")
    val drink = heldDrink()
    if (drink == null) {
        chatPlayer(neutral, "I'll get right on it.")
        return false
    }
    chatPlayer(happy, "Here you go.")
    return giveDrink(drink)
}

private fun Dialogue.heldDrink(): String? = DRINKS.firstOrNull { it in access.inv }

private suspend fun Dialogue.giveDrink(drink: String): Boolean {
    if (!BimRecruiting.swap(player, take = listOf(drink))) {
        return false
    }
    player.bimBurntof = BimBurntof.DRINK_GIVEN
    objbox(drink, "You give Burntof the drink.")
    chatNpc(
        drunk,
        when (drink) {
            "obj.dwarven_stout" ->
                "Ah! A ${gendered("lad", "lass")} of fhine taste *hic*. I love Dwarven shtout!"
            "obj.wizards_mind_bomb" ->
                "No messhing around with you! Only the strong stuff, I like it!"
            else -> "That'sh good shtuff."
        },
    )
    return true
}

private suspend fun Dialogue.burntofHearsOffer() {
    chatPlayer(quiz, "So, are you Burntof?")
    chatNpc(drunk, "Yesh I am *hic*. What can thish dwarf do for you?")
    chatPlayer(neutral, "Willow sent me. She needs your help with a job.")
    chatNpc(drunk, "Willow? Now that'sh a name I drink to forget!")
    chatPlayer(quiz, "What do you mean?")
    chatNpc(
        drunk,
        "Willow alwaysh insishted on changing me waysh. I knows explosivesh. Just because I lost " +
            "a couple of me fingersh a few yearsh back doesn't mean I'll do it again *hic*.",
    )
    chatNpc(
        drunk,
        "I knew the exhact amount of dyn*hic*amite needed to blow that rich fool's shafe. We " +
            "woulda been shet for life!",
    )
    chatPlayer(quiz, "I thought you were a team of archaeologists?")
    chatNpc(drunk, "Archaeologishts? Shure, if that's what you want to call ush?!")
    chatPlayer(
        neutral,
        "Willow sent me to get you. She's found a new digsite and needs your expert knowledge on " +
            "explosives.",
    )
    chatNpc(drunk, "Hmmm... *hic*")
    player.bimBurntof = BimBurntof.RPS_ACCEPTED
    chatNpc(
        drunk,
        "Tell you what. If you beat me in a friendly game of rock paper s*hic*cissorsh, I'll " +
            "join the team.",
    )
}

private val DRINKS =
    listOf("obj.beer", "obj.asgarnian_ale", "obj.dwarven_stout", "obj.wizards_mind_bomb")

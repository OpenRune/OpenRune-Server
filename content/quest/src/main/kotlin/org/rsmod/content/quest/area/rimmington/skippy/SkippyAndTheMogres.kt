package org.rsmod.content.quest.area.rimmington.skippy

import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpcU
import org.rsmod.content.quest.manager.ItemRewardDisplay
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.quest.manager.QuestScript
import org.rsmod.content.quest.manager.rewards
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.ScriptContext

/**
 * The scenes that use an item on Skippy are recorded. The wording of everything he says when merely
 * talked to before he is cured comes from the wiki, so those expressions are UNVERIFIED.
 */
class SkippyAndTheMogres :
    QuestScript(
        questKey = SKIPPY_MINIQUEST,
        questVarp = "varp.rimmington_extras_var",
        rewards = rewards {},
        completedQuestItemDisplay = ItemRewardDisplay("obj.fishing_explosive"),
        questVarbit = "varbit.skippy_state",
    ) {
    private var Player.miniquestsCompleted by intVarBit("varbit.miniquests_completed_count")

    override fun ScriptContext.init() {
        onOpNpc1(DRUNK) { startDialogue(it.npc) { ramble() } }
        onOpNpc3(DRUNK) { startDialogue(it.npc) { considerWater(it.npc) } }
        onOpNpcU(DRUNK, WATER) { startDialogue(it.npc) { throwWater(it.npc) } }

        onOpNpc1(DAMP) { startDialogue(it.npc) { talkWhileDamp() } }
        onOpNpcU(DAMP, TEA) { startDialogue(it.npc) { giveTea() } }

        onOpNpc1(HUNGOVER) { startDialogue(it.npc) { talkWhileHungover() } }
        onOpNpcU(HUNGOVER, CURE) { startDialogue(it.npc) { giveCure() } }

        onOpNpc1(SOBER) { startDialogue(it.npc) { catchUp() } }
        onOpNpc3(SOBER) { startDialogue(it.npc) { leaveSober() } }
        for (skippy in listOf(DRUNK, DAMP, HUNGOVER, SOBER)) {
            onOpNpcU(skippy, "obj.forlorn_boot") {
                startDialogue(it.npc) { chatNpc(happy, "Thanks! Now I have two right boots!") }
            }
        }
    }

    override fun subTitle(): String =
        "talking to <col=800000>Skippy</col>, south-east of <col=800000>Rimmington</col>."

    // UNVERIFIED: no recording opens this journal, so its wording is a plain summary.
    override fun questLog(player: ProtectedAccess): String =
        questJournal(player) {
            description("<red>Skippy</red> knows something about the creatures in the sea.")
            objective("He wants a bowl of hot <red>nettle tea</red> to warm himself up.") {
                visibleWhen { stage(access.player) == STAGE_DAMP }
            }
            objective(
                "He wants a <red>hangover cure</red>: a bucket of milk with chocolate dust and " +
                    "snape grass."
            ) {
                visibleWhen { stage(access.player) == STAGE_HUNGOVER }
            }
        }

    override fun completedLog(player: ProtectedAccess): String =
        completionJournal(player) {
            line("I sobered Skippy up and cured his hangover.")
            line("He told me that a fishing explosive will scare the Mogres out of the sea at Mudskipper Point.")
        }

    private fun stage(player: Player): Int = quest.getQuestStage(player)

    private fun Dialogue.advanceTo(stage: Int) {
        VarPlayerIntMapSetter.set(player, "varbit.skippy_state", stage)
        if (stage == STAGE_SOBER) player.miniquestsCompleted++
    }

    private suspend fun Dialogue.ramble() {
        chatPlayer(quiz, "Are you all right? You seem a little...incoherent.")
        chatNpc(drunk, "Inc'hearnt? Inc'herant! You...you...with yer fancy book-lernin' words. You'd be more than inc'herant if youd seen...")
        chatNpc(drunk, "(Dramatic pause)")
        chatNpc(drunk, "THEM!")
        if (choice2("I'm sure I would as well.", true, "Who are (Dramatic pause) THEY?", false)) {
            chatPlayer(neutral, "I'm sure I would as well.")
            chatPlayer(neutral, "I'm going over here to talk to non-crazy people now.")
            chatNpc(drunk, "Yeah? Yeah? Well when THEY come floppin' into your house and eat your furniture you'll be sorry!")
            return
        }
        chatPlayer(quiz, "Who are")
        chatPlayer(quiz, "(Dramatic pause)")
        chatPlayer(quiz, "THEY?")
        chatNpc(drunk, "They! Those bloodthirsty, flesh-tearing devils! They are the reason I'm out here every day hurlin' bottles into the sea!")
        chatNpc(drunk, "They are the reason I've lost everything, except the horrifying memory of what THEY look like...")
        chatPlayer(quiz, "And what do THEY look like?")
        chatNpc(drunk, "Mudskippers!")
        chatPlayer(quiz, "Mudskippers?")
        chatNpc(drunk, "Aye, Mudskippers! Those ferocious, ravening, evil, beady-eyed terrors of the deep!")
        chatPlayer(confused, "I...see...")
        chatNpc(drunk, "I was ambushed by them way back, see. They got the drop on me...I can't remember where, somewhere around here though.")
        chatPlayer(quiz, "These would be the mudskippers, right?")
        chatNpc(drunk, "Aye! The mudskippers! Huge they were! Ten feet of glistening, muddy flesh floppin' towards me with white foam flying from their gnashing fangs!")
        chatNpc(drunk, "I fought them up and down the beach, with the tide rising and more of them leaping towards me with cutlasses drawn!")
        chatPlayer(bored, "This is fascinating, but I have to be...")
        chatNpc(drunk, "Shut yer' word-hole and listen! I can't remember all the details, as I'm sure they must have hit me quite hard, but the last thing I remember before it all went black...")
        chatNpc(drunk, "...was one of those devils rearing over me, its eyes glowin' red with the fires of hell!")
        chatPlayer(confused, "Fires of hell...right. I believe you.")
        chatNpc(drunk, "No you don't! You think I'm crazy, like all the rest! Well, if I'm crazy, how did I get these?")
        chatPlayer(quiz, "Get what?")
        mesbox("Skippy shows you what appears to be massive bite scars on his legs. You're no expert, but they look like... giant mudskipper bites!")
        chatPlayer(shocked, "Giant mudskipper bites! Where did you get those?")
        chatNpc(drunk, "I can't remember... I've been drinking to forget the horror, and all I seem to have forgotten is where it all happened...")
        chatPlayer(neutral, "Hmmm...I suppose if I sober you up you may well start to recall.")
        chatNpc(drunk, "You'll have a job. I've been drinking this for a week.")
        chatPlayer(quiz, "'Captain Braindeath's Extra Strength Rum/Drain Cleaner. Now 50% more debilitating'?")
        chatNpc(drunk, "It's the extra sheep tranquilizers that gives it that added kick!")
        chatPlayer(neutral, "Stay here and I'll be right back. Try not to move. Or go near any open flames.")
    }

    private suspend fun Dialogue.considerWater(skippy: Npc) {
        if (WATER !in player.inv) {
            chatPlayer(neutral, "You know, I could shock him out of it if I could find some cold water...")
            return
        }
        chatPlayer(neutral, "Well, I could dump this bucket of water over him. That would sober him up a little...")
        if (choice2("Throw the water!", true, "I think I'll leave it for now.", false)) {
            throwWater(skippy)
        } else {
            chatPlayer(neutral, "I think I'll leave it for now.")
        }
    }

    // UNVERIFIED: the wiki says he can be "moving too fast" for this, but recorded throws land while
    // he walks, so nothing here refuses it.
    private suspend fun Dialogue.throwWater(skippy: Npc) {
        chatPlayer(happy, "Hey, Skippy!")
        chatNpc(quiz, "What?")
        if (access.invReplace(access.inv, WATER, 1, "obj.bucket_empty").failure) return
        advanceTo(STAGE_DAMP)
        access.ifClose()
        access.anim("seq.skip_throw_bucketofwater", delay = 2)
        skippy.spotanim("spotanim.skip_water_splash", delay = 3, height = 50)
        access.delay(2)
        chatNpc(angry, "Ahhhhhhhhhhgh! That's cold! Are you trying to kill me?")
        chatPlayer(happy, "Nope, just sober you up. Memory coming back yet?")
        chatNpc(angry, "No. But I could do with a bowl of tea to warm myself up a bit. Go grab me one and we'll talk.")
        chatPlayer(neutral, "Any particular type of tea?")
        chatNpc(neutral, "Nettle for preference. Just make sure it's hot.")
        chatNpc(angry, "And don't throw it at me!")
        chatPlayer(quiz, "What's your problem? You're all clean now.")
    }

    private suspend fun Dialogue.talkWhileDamp() {
        chatPlayer(happy, "Hey, Skippy!")
        chatNpc(angry, "Gaah! Don't drench me again!")
        chatPlayer(neutral, "Hey! I only did that once! Try not to be such a big baby!")
        chatNpc(quiz, "So what are you here for then?")
        if (TEA in player.inv) {
            giveTea()
            return
        }
        chatPlayer(neutral, "No real reason. I just thought I would check up on you is all.")
        chatNpc(sad, "Well, I'm still wet, still cold and still waiting on that nettle tea.")
    }

    private suspend fun Dialogue.giveTea() {
        chatPlayer(neutral, "I've come to give you your tea.")
        chatNpc(happy, "Excellent! I was thinking I was going to freeze out here!")
        objbox(TEA, zoom = 400, "Skippy drinks the tea and clutches his forehead in pain.")
        if (access.invDel(access.inv, TEA).failure) return
        advanceTo(STAGE_HUNGOVER)
        chatNpc(sad, "Ohhhhh...")
        chatPlayer(quiz, "What? What's wrong?")
        chatNpc(sad, "Not so loud...I think I have a hangover...")
        chatPlayer(neutral, "Great...Well, I doubt you can remember anything through a hangover. What a waste of nettle tea...")
        chatNpc(angry, "Hey! A little sympathy here?")
        chatNpc(sad, "Owwowwoww... must remember not to shout...")
        chatNpc(sad, "Look, I do know a hangover cure. If you can get me a bucket of the stuff I think I'll be ok.")
        if (QuestRequirements.hasCompleted(player, "quest_plaguecity")) {
            chatPlayer(quiz, "Wait... is this cure a bucket of chocolate milk and snape grass?")
            chatNpc(happy, "Yes! That's the stuff!")
            chatPlayer(neutral, "Ahhh. Yes, I've made some of that stuff before. I should be able to get you some, no problem.")
            return
        }
        chatPlayer(quiz, "So what is it you need?")
        chatNpc(sad, "A bucket of milk with chocolate ground into it, with a handful of snape grass thrown in on top.")
        chatPlayer(quiz, "What? Run that past me again?")
        chatNpc(sad, "Take a bucket of milk, a bar of chocolate and some snape grass.")
        chatNpc(sad, "Grind the chocolate with a mortar and pestle.")
        chatNpc(sad, "Add the chocolate powder to the milk, then add the snape grass.")
        chatNpc(sad, "Then bring it here and I will drink it.")
        chatNpc(sad, "The end, and we all live happily ever after. Got it?")
    }

    private suspend fun Dialogue.talkWhileHungover() {
        chatPlayer(happy, "Hey, Skippy!")
        chatNpc(sad, "Egad! Don't you know not to shout around a guy with a hangover?")
        chatNpc(sad, "Ahhhhhg...No more shouting for me...")
        chatNpc(sad, "What is it anyway?")
        if (CURE in player.inv) {
            giveCure()
            return
        }
        chatPlayer(neutral, "I just came back to ask you something.")
        chatNpc(sad, "What?")
        if (choice2("How do I make that hangover cure again?", true, "Why do they call you 'Skippy'?", false)) {
            chatPlayer(quiz, "How do I make that hangover cure again?")
            chatNpc(sad, "Give me strength...Here's what you do. Pay attention!")
            chatNpc(sad, "You take a bucket of milk, a bar of chocolate and some snape grass.")
            chatNpc(sad, "Grind the chocolate with a pestle and mortar.")
            chatNpc(sad, "Add the chocolate powder to the milk, then add the snape grass.")
            chatNpc(sad, "Then bring it here and I will drink it.")
            chatNpc(sad, "Are you likely to remember that or should I go get some crayons and draw you a picture?")
            chatPlayer(angry, "Hey! I remember it now, ok! See you in a bit.")
        } else {
            chatPlayer(quiz, "Why do they call you Skippy?")
            chatNpc(sad, "I think it may have something to do with my near-constant raving about mudskippers.")
            chatNpc(sad, "That or it's something to do with that time with the dress and the field full of daisies...")
        }
    }

    private suspend fun Dialogue.giveCure() {
        if (access.invDel(access.inv, CURE).failure) return
        advanceTo(STAGE_SOBER)
        chatPlayer(happy, "Well Skippy, you will no doubt be glad to hear that I got you your hangover cure!")
        chatNpc(happy, "Gimme!")
        mesbox("Skippy chugs the hangover cure... very impressive.")
        chatNpc(happy, "Ahhhhhhhhhhhhhhh...")
        chatNpc(happy, "Much better...")
        chatPlayer(quiz, "Feeling better?")
        chatNpc(happy, "Considerably.")
        chatPlayer(quiz, "Then tell me where the mudskippers are!")
        chatNpc(sad, "I wish you wouldn't go looking for them. Those vicious killers will tear you apart.")
        chatNpc(sad, "It's all becoming clear to me now...")
        chatNpc(sad, "I was fishing using a Fishing Explosive...")
        chatPlayer(quiz, "A Fishing Explosive?")
        chatNpc(neutral, "Well, Slayer Masters sell these highly volatile potions for killing underwater creatures.")
        chatNpc(shifty, "If you don't feel like lobbing a net about all day you can use them to fish with...")
        chatNpc(sad, "But this time I was startled by what I thought was a giant mudskipper.")
        chatNpc(sad, "What it was, infact, was a...")
        chatNpc(neutral, "Dramatic Pause...")
        chatNpc(worried, "A Mogre!")
        chatPlayer(quiz, "What exactly is a Mogre?")
        chatNpc(sad, "A Mogre is a type of Ogre that spends most of its time underwater.")
        chatNpc(sad, "They hunt giant mudskippers by wearing their skins and swimming close until they can attack them.")
        chatNpc(sad, "When I used the Fishing Explosive I scared off all the fish, and so the Mogre got out of the water to express its extreme displeasure.")
        chatNpc(sad, "With an iron mace.")
        chatPlayer(quiz, "I take it the head injury is responsible for the staggering and yelling?")
        chatNpc(happy, "No, no.")
        chatNpc(happy, "My addiction to almost-lethal alcohol did that.")
        chatNpc(sad, "But if you are set on finding these Mogres just head south from here until you find Mudskipper Point.")
        chatPlayer(neutral, "The mudskipper-eating monsters are to be found at Mudskipper point?")
        chatPlayer(shocked, "Shock!")
        chatPlayer(neutral, "Thanks. I'll be careful.")
    }

    private suspend fun Dialogue.catchUp() {
        chatPlayer(happy, "Hey, Skippy.")
        chatNpc(happy, "Hey you!")
        chatPlayer(quiz, "How do I annoy the Mogres again?")
        chatNpc(neutral, "Go south to Mudskipper Point and lob a Fishing Explosive into the sea. You can grab them from the Slayer masters.")
        chatPlayer(neutral, "Thanks! So, what are you going to do now?")
        chatNpc(happy, "Well, I was planning on continuing my hobby of wandering up and down this bit of coastline, bellowing random threats and throwing bottles.")
        chatNpc(happy, "And you?")
        chatPlayer(happy, "I was planning on wandering up and down the landscape, bugging people to see if they had mindblowingly dangerous quests for me to undertake.")
        chatNpc(happy, "Well, good luck with that!")
        chatPlayer(happy, "You too!")
        chatNpc(shifty, "Weirdo...")
        chatPlayer(shifty, "Loony...")
    }

    private suspend fun Dialogue.leaveSober() {
        chatPlayer(neutral, "I think he's sober enough. And I don't want to use another bucket of water.")
    }

    internal companion object {
        const val DRUNK = "npc.skippy"
        const val DAMP = "npc.damp_skippy"
        const val HUNGOVER = "npc.hungover_skippy"
        const val SOBER = "npc.sober_skippy"
        const val WATER = "obj.bucket_water"
        const val TEA = "obj.bowl_nettletea"
        const val CURE = "obj.hangover_cure"
        const val STAGE_DAMP = 1
        const val STAGE_HUNGOVER = 2
        const val STAGE_SOBER = 3
    }
}

internal const val SKIPPY_MINIQUEST = "miniquest_skippyandthemogres"

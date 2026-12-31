package org.rsmod.content.quest.area.kourend.queenofthieves

import dev.openrune.types.MesAnimType
import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.area.kourend.queenofthieves.QueenOfThievesQuest.Companion.STAGE_CONRAD_DEAD
import org.rsmod.content.quest.area.kourend.queenofthieves.QueenOfThievesQuest.Companion.STAGE_FIND_PROOF
import org.rsmod.content.quest.area.kourend.queenofthieves.QueenOfThievesQuest.Companion.STAGE_FIND_WARRENS
import org.rsmod.content.quest.area.kourend.queenofthieves.QueenOfThievesQuest.Companion.STAGE_IN_WARRENS
import org.rsmod.content.quest.area.kourend.queenofthieves.QueenOfThievesQuest.Companion.STAGE_KILL_CONRAD
import org.rsmod.content.quest.area.kourend.queenofthieves.QueenOfThievesQuest.Companion.STAGE_LETTER_GIVEN
import org.rsmod.content.quest.area.kourend.queenofthieves.QueenOfThievesQuest.Companion.STAGE_MEET_QUEEN
import org.rsmod.content.quest.area.kourend.queenofthieves.QueenOfThievesQuest.Companion.STAGE_PROOF_FOUND
import org.rsmod.content.quest.area.kourend.queenofthieves.QueenOfThievesQuest.Companion.STAGE_QUEEN_REVEALED
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class Warrens
@Inject
constructor(private val quest: QueenOfThievesQuest, private val locRepo: LocRepository) :
    PluginScript() {

    override fun ScriptContext.startup() {
        onOpLoc1(MANHOLE_CLOSED) { openManhole(it.loc) }
        onOpLoc1(MANHOLE_OPEN) { climbDown() }
        onOpLoc2(MANHOLE_OPEN) { closeManhole(it.loc) }
        onOpLoc1("loc.piscquest_manhole_ladder") { climbUp() }
        onOpLoc1("loc.piscquest_tentdoor") { passTentDoor(it.loc) }
        onOpNpc1(DEVAN) { startDialogue(it.npc) { devan() } }
        onOpNpc1("npc.piscquest_queen") { startDialogue(it.npc) { queen() } }
    }

    private fun ProtectedAccess.openManhole(manhole: BoundLocInfo) {
        spam("You pull back the cover from over the manhole.")
        soundSynth("synth.coffin_open")
        locRepo.change(manhole, MANHOLE_OPEN, MANHOLE_TICKS)
    }

    private fun ProtectedAccess.closeManhole(manhole: BoundLocInfo) {
        // UNVERIFIED: the message and the sound.
        spam("You place the cover back over the manhole.")
        soundSynth("synth.coffin_close")
        locRepo.change(manhole, MANHOLE_CLOSED, MANHOLE_TICKS)
    }

    private suspend fun ProtectedAccess.climbDown() {
        spam("You climb down through the manhole.")
        anim("seq.human_pickupfloor")
        if (quest.stage(player) == STAGE_FIND_WARRENS) {
            quest.advance(player, STAGE_IN_WARRENS)
        }
        delay(1)
        telejump(FOOT_OF_LADDER, TeleportType.Exempt)
    }

    private suspend fun ProtectedAccess.climbUp() {
        arriveDelay()
        spam("You climb up the ladder.")
        anim("seq.human_reachforladder")
        delay(1)
        telejump(BESIDE_MANHOLE, TeleportType.Exempt)
    }

    private suspend fun ProtectedAccess.passTentDoor(door: BoundLocInfo) {
        if (coords.z > door.coords.z) {
            spam("You exit the tent.")
            forcedWalk(door.coords, 1)
            return
        }
        if (!quest.hasReached(player, STAGE_MEET_QUEEN)) {
            // UNVERIFIED: that Devan also speaks up before Conrad King is dead.
            startDialogue { devan() }
            if (!quest.hasReached(player, STAGE_MEET_QUEEN)) return
        }
        spam("You enter the tent.")
        forcedWalk(door.coords.translateZ(1), 1)
    }

    private suspend fun Dialogue.devan() {
        val stage = quest.stage(player)
        when {
            quest.hasReached(player, STAGE_MEET_QUEEN) -> {
                chatPlayer(quiz, "So can I go in now?")
                devanSays(angry, "Yes! Now get out of my sight!")
            }
            stage == STAGE_CONRAD_DEAD -> {
                quest.advance(player, STAGE_MEET_QUEEN)
                devanSays(
                    shifty,
                    "Word on the streets is that Conrad King has met his maker. The Queen is " +
                        "impressed. You should head on in and speak to her.",
                )
            }
            stage == STAGE_KILL_CONRAD ->
                devanSays(
                    angry,
                    "Conrad King is still alive so I don't know what you're doing here. Go get " +
                        "the job done. He can be found south of the Piscarilius Foodhall.",
                )
            stage == STAGE_IN_WARRENS -> askToJoin()
            // UNVERIFIED: what he says to players who are not looking for him yet.
            else -> devanSays(angry, "We don't just let anyone join our gang.")
        }
    }

    private suspend fun Dialogue.askToJoin() {
        chatPlayer(
            quiz,
            "Hello. I'm looking for the Saviours of Kourend. Do you know where I could find them?",
        )
        devanSays(
            angry,
            "Right here is where you'll find them. What business do you have with the Saviours?",
        )
        chatPlayer(neutral, "I was hoping I could join the gang.")
        devanSays(laugh, "Join the gang? Do you think this is a game?")
        devanSays(
            neutral,
            "We don't just let anyone join our gang. If you want in, you'll need to prove your " +
                "worth.",
        )
        chatPlayer(quiz, "And how can I do that?")
        devanSays(
            neutral,
            "Since our formation, many of the other gangs in Kourend have joined our cause. " +
                "However, some still choose to resist.",
        )
        devanSays(neutral, "Our largest rivals are the Vipers and our leader...")
        chatPlayer(quiz, "The Queen of Thieves?")
        devanSays(angry, "Let me finish!")
        devanSays(
            neutral,
            "Our leader has had enough of the Vipers and wants to make an example of them.",
        )
        devanSays(
            neutral,
            "We need to send a message to the Vipers to let them know that their days are done.",
        )
        devanSays(
            neutral,
            "We'd like you to kill Conrad King, one of their senior members. The man has been a " +
                "thorn in our side for far too long. Besides, his murderous ways make us look " +
                "like paragons of virtue in comparison.",
        )
        chatPlayer(quiz, "So you want me to kill someone?")
        devanSays(neutral, "Yes.")
        chatPlayer(quiz, "As in, kill them, kill them?")
        devanSays(neutral, "Yes.")
        chatPlayer(quiz, "So like, kill them dead?")
        devanSays(angry, "Yes!")
        devanSays(quiz, "Is this going to be a problem?")
        val accepts = choice2(ACCEPT, true, DECLINE, false)
        chatPlayer(if (accepts) happy else sad, if (accepts) ACCEPT else DECLINE)
        // UNVERIFIED: that Conrad King can also be killed after turning Devan down.
        quest.advance(player, STAGE_KILL_CONRAD)
        val reply =
            if (accepts) "Good. You'll find"
            else "Well then we have nothing to discuss. If you change your mind, you'll find"
        devanSays(
            neutral,
            "$reply Conrad King south of the Piscarilius Foodhall. News travels fast around here " +
                "so we'll know when the deed is done.",
        )
        if (accepts) chatPlayer(happy, "Great. I'll be back soon.")
    }

    private suspend fun Dialogue.devanSays(mesanim: MesAnimType, text: String) =
        chatNpcSpecific("Devan Rutter", DEVAN, mesanim, text)

    private suspend fun Dialogue.queen() {
        when (quest.stage(player)) {
            STAGE_MEET_QUEEN -> meetQueen()
            STAGE_QUEEN_REVEALED -> {
                chatNpc(
                    angry,
                    "Oh it's you. Are you going to actually let me finish what I'm saying this " +
                        "time or are you just going to walk off again.",
                )
                chatPlayer(neutral, "I'll let you finish this time.")
                chatNpc(neutral, "Good. In future you should try not to be so rude.")
                accuseCouncil("Anyway, you are")
            }
            STAGE_FIND_PROOF,
            STAGE_PROOF_FOUND ->
                chatNpc(
                    neutral,
                    "Whatever you want I don't care. Come back to me when you've completed your " +
                        "task.",
                )
            STAGE_LETTER_GIVEN -> reward()
            else -> {
                if (quest.isOwedReward(player)) {
                    chatNpc(angry, "Looking for your reward, idiot? Take it and get lost.")
                    if (!quest.claimReward(access)) {
                        // UNVERIFIED: the message without enough room.
                        access.mes("You do not have enough inventory space for the full reward.")
                    }
                    return
                }
                askAway()
            }
        }
    }

    private suspend fun Dialogue.meetQueen() {
        chatNpc(
            neutral,
            "So you're the one who killed Conrad King. Not bad, but you don't look like much to " +
                "me.",
        )
        chatPlayer(neutral, "You'd be surprised.")
        chatNpc(
            neutral,
            "No I wouldn't. I've seen hundreds of fools like you and you're all the same. I " +
                "doubt you'll be sticking around here very long.",
        )
        chatPlayer(
            neutral,
            "And neither will you. On behalf of the Kourend Council, I'm bringing you in.",
        )
        chatNpc(neutral, "Wow.")
        chatNpc(laugh, "You truly are a complete and utter idiot.")
        chatNpc(
            neutral,
            "Allow me to enlighten you. While you may have been told that the Saviours of " +
                "Kourend are evil, the truth is quite the opposite. Before we came along, " +
                "Kourend was filled with violent gangs who cared little for their victims.",
        )
        chatPlayer(neutral, "Let me guess, you're different.")
        chatNpc(angry, "Shut up and let me speak!")
        chatNpc(
            neutral,
            "Yes the Saviours of Kourend are thieves, the Saviours of Kourend are murderers. " +
                "However, we do not randomly pick our targets. Everything we do has a purpose.",
        )
        chatPlayer(quiz, "Which is?")
        chatNpc(
            neutral,
            "The name isn't a joke. We're here to save Kourend. To save it from the corruption " +
                "that has tainted this once great kingdom.",
        )
        chatNpc(
            neutral,
            "We do that by taking from those who would lord themselves over the people. We " +
                "remove their power and give it back to those who keep this kingdom alive.",
        )
        chatPlayer(quiz, "Yet you call yourself a queen. Bit ironic don't you think?")
        chatNpc(
            neutral,
            "The irony isn't lost on me. In truth I didn't want to lead at all, but it fell to " +
                "me because I'm the best at it. Being born a Piscarilius means that you have to " +
                "be.",
        )
        chatPlayer(quiz, "Hang on... you're part of the Piscarilius family?")
        chatNpc(
            neutral,
            "I am the Piscarilius family. Of course Lady Shauna Piscarilius couldn't well take " +
                "charge of a gang, so I took on a different name, one that the rich and " +
                "degenerate are already starting to fear.",
        )
        quest.revealQueen(player)
        chatPlayer(
            quiz,
            "Okay, you've got my attention. But how do I know you're telling the truth?",
        )
        accuseCouncil("You are")
    }

    private suspend fun Dialogue.accuseCouncil(opening: String) {
        chatNpc(
            neutral,
            "$opening clearly fairly new to Kourend, so you might not be fully aware of our " +
                "current leadership situation. After the last King died, rulership should have " +
                "passed on to his daughter. However, she was declared mad.",
        )
        chatNpc(
            neutral,
            "It was the King's closest advisors that made this declaration. They took over and " +
                "became the Kourend Council. They've ruled the kingdom ever since.",
        )
        chatNpc(
            neutral,
            "Now, the councillors are supposedly voted for by the people. However, the seats " +
                "have been held by the same four people since the start. Pretty suspicious don't " +
                "you think?",
        )
        chatPlayer(neutral, "That does sound odd.")
        chatNpc(
            neutral,
            "Exactly. The Council is clearly corrupt, and we intend to bring that to light. " +
                "Councillor Hughes is our first target. We have reason to believe that she may " +
                "be in league with the Disciples of Yama.",
        )
        chatPlayer(quiz, "Disciples of Yama?")
        chatNpc(neutral, "A cult of Zamorakians who supposedly serve a demon called Yama.")
        chatNpc(
            neutral,
            "They've been a problem for a while, but they haven't been deemed dangerous enough " +
                "to be properly dealt with. Councillor Hughes' influence, no doubt.",
        )
        chatNpc(
            neutral,
            "Anyway, go to her home and find proof of her corruption. If you find it, you will " +
                "know I'm telling the truth. If you don't... well don't pretend you care about " +
                "breaking and entering anyway.",
        )
        chatPlayer(
            neutral,
            "Fine, I'll give you benefit of the doubt. But if you're wrong, I'm coming straight " +
                "back here to apprehend you.",
        )
        chatNpc(
            neutral,
            "I'll pretend I didn't hear that. Councillor Hughes' home is on the northern side of " +
                "Kingstown. Even a fool like you should be able to find it. Don't worry, she's " +
                "never in.",
        )
        quest.advance(player, STAGE_FIND_PROOF)
        chatNpc(
            neutral,
            "Once you have the evidence, give it to that Lawry fellow. Provided he's not as " +
                "useless as you, he'll make sure that she's dealt with.",
        )
        chatNpc(angry, "Now get lost.")
    }

    private suspend fun Dialogue.reward() {
        chatNpc(
            neutral,
            "I hear Councillor Hughes has been arrested. Perhaps you're not totally useless " +
                "after all.",
        )
        chatPlayer(neutral, "You know, you're really not a nice person.")
        chatNpc(neutral, "Oh give me a break. You think I care what you think?")
        chatNpc(quiz, "Anyway, I guess this is the part where you expect a reward?")
        chatPlayer(neutral, "Well I wouldn't complain.")
        chatNpc(
            neutral,
            "Fine. As much as I hate to admit it, you've done alright. The arrest of Councillor " +
                "Hughes can only mean good things for Kourend and her people.",
        )
        chatNpc(
            neutral,
            "This is only the beginning though. There's much work to still be done. I may well " +
                "call on your help again. Or maybe I won't, who knows. Now take these and go.",
        )
        val queen = npc
        quest.complete(access) {
            if (queen != null) {
                startDialogue(queen) { chatNpc(angry, "Why are you still here?") }
            }
        }
    }

    private suspend fun Dialogue.askAway() {
        chatNpc(quiz, "What do you want?")
        while (true) {
            when (
                choice5(ABOUT_YOURSELF, 1, ABOUT_SAVIOURS, 2, ABOUT_PORT, 3, ABOUT_PLANS, 4, NOTHING, 5)
            ) {
                1 -> {
                    chatPlayer(quiz, ABOUT_YOURSELF)
                    chatNpc(
                        neutral,
                        "If this is an attempt to make friends then you're wasting your time.",
                    )
                    chatNpc(
                        neutral,
                        "Fine. I was born into the Piscarilius family as the only child of Lord " +
                            "Dalton Piscarilius. After my fool of a father got himself killed on " +
                            "a fishing trip, leadership fell to me.",
                    )
                    chatNpc(
                        neutral,
                        "My father never cared about anyone. He was far more interested in " +
                            "increasing his own wealth at the cost of his people. Once I took " +
                            "over, I vowed to fight for them in a way he never did.",
                    )
                    chatNpc(
                        neutral,
                        "Despite my best efforts, the Kourend Council, in all their corruption, " +
                            "never cared to help me return my home to glory. In the end I gave " +
                            "up, or at least, they think I did.",
                    )
                    chatNpc(
                        neutral,
                        "To the people of Kourend it appeared that I had followed in my fathers " +
                            "gluttonous footsteps. However, I instead came here and began a new " +
                            "fight, one where I made the rules.",
                    )
                }
                2 -> {
                    chatPlayer(quiz, ABOUT_SAVIOURS)
                    chatNpc(
                        neutral,
                        "For many years I used my position to fight against the crime and " +
                            "corruption in this city. No matter what I did it was never enough " +
                            "though. I realised that to defeat my enemies I needed to act as " +
                            "they do.",
                    )
                    chatNpc(
                        neutral,
                        "That's why I formed the Saviours of Kourend. We take the laws into our " +
                            "own hands and fight against all who would damage this city, no " +
                            "matter who they are.",
                    )
                }
                3 -> {
                    chatPlayer(quiz, ABOUT_PORT)
                    chatNpc(
                        angry,
                        "You've been here how long? You should know what we do by now.",
                    )
                    chatNpc(
                        neutral,
                        "Port Piscarilius is home to Kourend's fishermen and traders. We are the " +
                            "first port of call for any visitors to Kourend which means Port " +
                            "Piscarilius is home to a wide variety of individuals.",
                    )
                    chatNpc(
                        neutral,
                        "All people and goods coming to or from Kourend go through Port " +
                            "Piscarilius. This unfortunatly means that we are a centre point for " +
                            "the majority of crime within the city.",
                    )
                    chatNpc(
                        neutral,
                        "For many years I appealed to the Kourend Council for help in fighting " +
                            "this crime, but they cared little for us. Instead, I decided to " +
                            "beat them at their own game and fight fire with fire.",
                    )
                }
                4 -> {
                    chatPlayer(quiz, ABOUT_PLANS)
                    chatNpc(angry, "No.")
                }
                else -> {
                    chatPlayer(neutral, NOTHING)
                    chatNpc(angry, "How about you go away then?")
                    return
                }
            }
            chatNpc(quiz, "What else do you want?")
        }
    }

    private companion object {
        const val MANHOLE_CLOSED = "loc.piscquest_manhole_closed"
        const val MANHOLE_OPEN = "loc.piscquest_manhole_open"
        const val MANHOLE_TICKS = 500
        const val DEVAN = "npc.piscquest_thug"

        const val ACCEPT = "Nope, sounds good to me."
        const val DECLINE = "I don't think I can do it."
        const val ABOUT_YOURSELF = "Tell me about yourself."
        const val ABOUT_SAVIOURS = "Tell me about the Saviours of Kourend."
        const val ABOUT_PORT = "Tell me about Port Piscarilius."
        const val ABOUT_PLANS = "Tell me about your plans."
        const val NOTHING = "Nothing."

        val FOOT_OF_LADDER = CoordGrid(1813, 10145)
        val BESIDE_MANHOLE = CoordGrid(1812, 3745)
    }
}

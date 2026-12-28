package org.rsmod.content.minigames.roguesden

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.other.pets.PetFollowers
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

internal const val BRIAN = "npc.roguesden_mazemaster"

class MazeEntranceScript
@Inject
constructor(private val locRepo: LocRepository, private val pets: PetFollowers) : PluginScript() {
    private var Player.mazeAccess by boolVarBit("varbit.roguesden_maze_access")

    override fun ScriptContext.startup() {
        onOpNpc1(BRIAN) {
            startDialogue(it.npc) { if (player.mazeAccess) welcomeBack() else introduction() }
        }
        onOpLoc1("loc.roguesden_mazeentrance") { enter(it.loc) }
    }

    private suspend fun Dialogue.introduction() {
        chatNpc(quiz, "Hi there, looking for a challenge are you?")
        when (choice3(CHALLENGE, 1, WHAT_IS_THIS, 2, "No thanks.", 3)) {
            1 -> {
                chatPlayer(quiz, CHALLENGE)
                offerChallenge()
            }
            2 -> {
                describePlace()
                chatNpc(quiz, "So are you interested in a challenge?")
                challengeOrLeave()
            }
            else -> chatPlayer(neutral, "No thanks.")
        }
    }

    private suspend fun Dialogue.challengeOrLeave() {
        if (choice2(CHALLENGE, true, "No thanks.", false)) {
            chatPlayer(quiz, CHALLENGE)
            offerChallenge()
        } else {
            chatPlayer(neutral, "No thanks.")
        }
    }

    private suspend fun Dialogue.offerChallenge() {
        val lacking =
            when {
                player.statBase(THIEVING) < RoguesDen.LEVEL -> "Thieving"
                player.statBase(AGILITY) < RoguesDen.LEVEL -> "Agility"
                else -> null
            }
        if (lacking != null) {
            chatNpc(
                sad,
                "Shame, I don't think I have anything for you. Train up your $lacking skill to " +
                    "at least ${RoguesDen.LEVEL} and I might be able to help you out.",
            )
            return
        }
        chatNpc(
            happy,
            "Aha, I have the perfect thing for you! See if you can get to the centre of my maze, " +
                "the further you get the greater the rewards. There's even some special prizes " +
                "if you make it right to the end.",
        )
        when (choice3(ACCEPT, 1, WHAT_IS_THIS, 2, DECLINE, 3)) {
            1 -> grantAccess()
            2 -> {
                describePlace()
                chatNpc(quiz, "So are you interested in a challenge?")
                challengeOrLeave()
            }
            else -> chatPlayer(neutral, DECLINE)
        }
    }

    private suspend fun Dialogue.grantAccess() {
        chatPlayer(happy, ACCEPT)
        player.mazeAccess = true
        chatNpc(
            happy,
            "Great! When you enter the maze, I'll give you a jewel - it'll allow you to get out " +
                "of the maze at any time. However that's all you're allowed to take in with " +
                "you, no cheating!",
        )
        chatNpc(
            neutral,
            "Oh one last thing, if you happen to see my harmonica I'd really like to have it back.",
        )
    }

    private suspend fun Dialogue.describePlace() {
        chatPlayer(quiz, WHAT_IS_THIS)
        chatNpc(
            happy,
            "Ah welcome to my humble home, well actually it belongs to mummsie but she's getting " +
                "on a bit so I look after the place for her.",
        )
    }

    private suspend fun Dialogue.welcomeBack() {
        chatNpc(happy, "Hi again, what can I do for you?")
        when (choice3(TRY_AGAIN, 1, WHAT_IS_THIS, 2, "Nothing thanks.", 3)) {
            1 -> {
                chatPlayer(happy, TRY_AGAIN)
                if (RoguesDen.JEWEL in player.inv) {
                    chatNpc(happy, "Great, well you've already got a jewel so away you go!")
                } else {
                    chatNpc(
                        happy,
                        "Certainly, when you enter the maze I'll give you another jewel. Good luck!",
                    )
                }
            }
            2 -> describePlace()
            else -> chatPlayer(neutral, "Nothing thanks.")
        }
    }

    private suspend fun ProtectedAccess.enter(door: BoundLocInfo) {
        arriveDelay()
        val refusal =
            when {
                !player.mazeAccess ->
                    "And where do you think you're going? A little too eager I think. Come and " +
                        "talk to me before you go wandering around in there."
                carriesAnything() ->
                    "Tut tut tut, now you know you're not allowed to take anything except that " +
                        "jewel in with you."
                pets.hasFollower(player) ->
                    "Sorry but I can't allow you to take your follower in there, never know what " +
                        "trouble they might cause."
                else -> null
            }
        if (refusal != null) {
            startDialogue { brian(neutral, refusal) }
            return
        }
        player.prepareForMaze()
        if (RoguesDen.JEWEL !in inv) {
            invAdd(inv, RoguesDen.JEWEL)
            mes("Brian O'Richard gives you a jewel as you enter the maze.")
        }
        locRepo.change(door, OPEN_GRILL, OPEN_TICKS)
        soundSynth("synth.iron_door_open")
        forcedWalk(door.coords.translateZ(1), crossTiles = 1)
    }

    private fun ProtectedAccess.carriesAnything(): Boolean =
        player.worn.isNotEmpty() || inv.occupiedSpace() > inv.count(RoguesDen.JEWEL)

    private companion object {
        const val CHALLENGE = "Yes actually, what've you got?"
        const val WHAT_IS_THIS = "What is this place?"
        const val ACCEPT = "Ok that sounds good!"
        const val DECLINE = "Actually I think I'll pass thanks."
        const val TRY_AGAIN = "I want to try the maze again!"
        // UNVERIFIED: the wiki covers the conversations and the rules, not how the door looks or
        // sounds.
        const val OPEN_GRILL = "loc.roguesden_obstacle_blocking_door_noentry"
        const val OPEN_TICKS = 2
    }
}

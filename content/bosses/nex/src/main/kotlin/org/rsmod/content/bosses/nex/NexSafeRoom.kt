package org.rsmod.content.bosses.nex

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpc4
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.content.interfaces.bank.openCollectionBox
import org.rsmod.content.interfaces.bank.tryOpenBank
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class NexSafeRoom
@Inject
constructor(private val locRepo: LocRepository, private val worldRepo: WorldRepository) :
    PluginScript() {
    private var Player.zarosEssence by intVarBit("varbit.godwars_counter_zaros")
    private var Player.storyNpc by intVarBit("varbit.nex_story_npc")
    private var Player.skipDoorWarning by boolVarBit("varbit.nex_prison_door_warning_hidden")
    private var Player.frozenDoor by intVarBit("varbit.frozen_door")

    override fun ScriptContext.startup() {
        onPlayerLogin { syncFrozenDoor(player) }
        onOpLoc1("loc.nex_outer_prison_door") { outerDoor(it.loc) }
        onOpLoc1("loc.nex_inner_prison_door") { innerDoor(it.loc) }
        onOpNpc1("npc.nex_story_npc_1op") { meetAshuelot(it.npc) }
        onOpNpc1("npc.nex_story_npc_3op") { startDialogue(it.npc) { ashuelot() } }
        onOpNpc3("npc.nex_story_npc_3op") { tryOpenBank() }
        onOpNpc4("npc.nex_story_npc_3op") { openCollectionBox() }
    }

    private suspend fun ProtectedAccess.outerDoor(door: BoundLocInfo) {
        val entering = player.coords.x < door.coords.x
        if (entering && !player.skipDoorWarning) {
            val choice =
                startDialogueChoice(
                    "Go through the door? It could be dangerous.",
                    "Yes.",
                    "Yes, and don't ask again.",
                    "No.",
                ) ?: return
            if (choice == DONT_ASK_AGAIN) player.skipDoorWarning = true
        }
        walkThrough(door, if (entering) CROSS_TILES else -CROSS_TILES)
    }

    private suspend fun ProtectedAccess.startDialogueChoice(
        title: String,
        yes: String,
        always: String,
        no: String,
    ): Int? {
        var picked: Int? = null
        startDialogue { picked = choice3(yes, YES, always, DONT_ASK_AGAIN, no, NO, title = title) }
        return picked?.takeIf { it != NO }
    }

    private suspend fun ProtectedAccess.innerDoor(door: BoundLocInfo) {
        val entering = player.coords.x < door.coords.x
        if (!entering) {
            walkThrough(door, -CROSS_TILES)
            return
        }
        when {
            player.zarosEssence >= ESSENCE_REQUIRED -> player.zarosEssence -= ESSENCE_REQUIRED
            invDel(inv, ECUMENICAL_KEY, 1).success -> mes("Your ecumenical key melts into the door.")
            else -> {
                mes(
                    "This door is locked by an ancient power!<br>You need to collect at least " +
                        "$ESSENCE_REQUIRED Ancient essence before it will open."
                )
                return
            }
        }
        walkThrough(door, CROSS_TILES)
    }

    private suspend fun ProtectedAccess.walkThrough(door: BoundLocInfo, dx: Int) {
        if (player.storyNpc < STORY_BANKER) player.storyNpc = STORY_BANKER
        val dest = player.coords.translateX(dx)
        faceSquare(door.coords)
        delay(1)
        swing(door)
        delay(1)
        forcedWalk(dest, CROSS_TILES)
    }

    private fun swing(door: BoundLocInfo) {
        locRepo.change(door, OPEN_DOOR, DOOR_OPEN_TICKS)
        locRepo.add(
            door.coords,
            OPEN_DOOR_WALL,
            DOOR_OPEN_TICKS,
            LocAngle[(door.angle.id + 1) and 0x3],
            LocShape.WallStraight,
        )
        worldRepo.soundArea(door.coords, "synth.iron_door_open", radius = DOOR_SOUND_RADIUS)
        worldRepo.soundArea(door.coords, "synth.iron_door_close", radius = DOOR_SOUND_RADIUS)
    }

    private suspend fun ProtectedAccess.meetAshuelot(npc: Npc) {
        startDialogue(npc) {
            chatNpc(
                quiz,
                "I'm... Ashuelot... Ashuelot Reis. But I don't understand... How are you here?",
            )
            chatNpc(
                neutral,
                "This place is a prison. Here, a being of incomprehensible power was sealed away.",
            )
            chatNpc(
                neutral,
                "Nex can be found in the inner section of the prison. Join me there. But be " +
                    "warned, Nex was not imprisoned alone.",
            )
        }
        player.storyNpc = STORY_BANKER
    }

    private suspend fun Dialogue.ashuelot() {
        chatNpc(neutral, "Hello, ${player.displayName}.")
        while (true) {
            val option =
                choice4(
                    "Tell me more about Nex.",
                    1,
                    "Can I access my bank?",
                    2,
                    "I'd like to collect some items.",
                    3,
                    "I need to go.",
                    4,
                )
            when (option) {
                1 -> aboutNex()
                2 -> {
                    chatPlayer(quiz, "Can I access my bank?")
                    chatNpc(neutral, "Of course.")
                    access.tryOpenBank()
                    return
                }
                3 -> {
                    chatPlayer(quiz, "I'd like to collect some items.")
                    chatNpc(neutral, "Of course.")
                    access.openCollectionBox()
                    return
                }
                else -> {
                    chatPlayer(neutral, "I need to go.")
                    chatNpc(neutral, "Good luck out there.")
                    return
                }
            }
        }
    }

    private suspend fun Dialogue.aboutNex() {
        chatPlayer(quiz, "Tell me more about Nex.")
        chatNpc(
            neutral,
            "Long ago, these lands were dominated by a great empire, ruled over by an ancient " +
                "god. The Empty Lord is what they often called him, but his true name was Zaros.",
        )
        chatPlayer(neutral, "Zaros? I've heard of him.")
        chatNpc(
            neutral,
            "At the height of his power, Zaros seemed untouchable, but he was eventually " +
                "defeated by those he trusted the most. With him gone, the empire collapsed. " +
                "War broke out soon after.",
        )
        chatNpc(
            neutral,
            "Although their god was gone, many Zarosians fought to keep his empire alive. Among " +
                "them was Nex. She was Zaros' most powerful weapon, and she led a great army to " +
                "try and restore his empire.",
        )
        chatNpc(
            neutral,
            "Not that she needed an army of course. Nex alone was powerful enough to hold back " +
                "hundreds of lesser beings.",
        )
        chatPlayer(quiz, "So how did she end up here?")
        chatNpc(
            neutral,
            "The forces of Saradomin knew that Nex needed to be dealt with. They were able to " +
                "lure her into these caverns.",
        )
        chatNpc(
            neutral,
            "After great effort and sacrifice, they managed to place Nex and her followers into " +
                "a frozen, enchanted sleep.",
        )
        chatNpc(
            neutral,
            "Once Nex was no longer an immediate threat, they built the Temple of Lost Ancients " +
                "around her. Most of the temple has since fallen to ruin, but you can still see " +
                "some of the remains.",
        )
        chatPlayer(
            quiz,
            "But she wasn't frozen forever, was she? You said you were fooled into freeing her.",
        )
        chatNpc(
            sad,
            "Yes. Later in the war, a great battle broke out in the Temple of Lost Ancients. I " +
                "was a Saradominist soldier at the time, and I was among those who fought for " +
                "him in that battle.",
        )
        chatNpc(
            sad,
            "By then, many of us had grown tired of war. One of our priests discovered this. He " +
                "came to us and revealed that he felt the same way, and that he had secretly " +
                "converted to Guthix. He encouraged us to join him.",
        )
        chatNpc(
            sad,
            "We abandoned the cause of Saradomin and became followers of Guthix. Our new leader " +
                "taught us the ways of the druids, including an ancient ritual that had the " +
                "power to awaken Guthix himself.",
        )
        chatNpc(sad, "We believed this ritual to be the only way to end the war.")
        chatPlayer(quiz, "But I'm guessing that's not how things went?")
        chatNpc(
            sad,
            "No... When our leader led us to perform the ritual, it was not Guthix we woke, but " +
                "Nex and her forces. The ritual also destroyed the protective enchantments on " +
                "their prison.",
        )
        chatPlayer(quiz, "And that was exactly what your leader wanted?")
        chatNpc(
            sad,
            "It was. He had never been a follower of Guthix, or Saradomin. His real goal had " +
                "always been to free Nex.",
        )
        chatNpc(
            sad,
            "The rest is as I already told you. Nex posed such a danger, that the four armies " +
                "temporarily joined forces to drive her back into the prison. They resealed it, " +
                "but were unable to fix the enchantments we destroyed.",
        )
        chatNpc(
            sad,
            "As for me, I was one of the first to fall after Nex was freed, but I didn't truly " +
                "die. Something about our ritual tied me to this place. I've been trapped here " +
                "ever since. Not dead, but not really alive either.",
        )
        chatPlayer(sad, "I'm sorry.")
        chatNpc(sad, "Don't be. This is the punishment for my sins.")
        chatPlayer(quiz, "What of the one that led the ritual. What came of him?")
        chatNpc(neutral, "He'd achieved his goal, so he left. I never saw him again.")
        chatPlayer(quiz, "But who was he really?")
        chatNpc(neutral, "He never gave us his true name, but as Nex was freed, she spoke to him.")
        chatPlayer(quiz, "She knew him?")
        chatNpc(
            neutral,
            "It seemed that way. I heard little of what they said, but I did hear what she " +
                "called him.",
        )
        chatPlayer(quiz, "What was it?")
        chatNpc(neutral, "Sliske.")
        chatNpc(
            sad,
            "Forgive me, but this conversation has brought back many memories. Let us speak no " +
                "more of this.",
        )
        chatPlayer(neutral, "Of course.")
    }

    private fun syncFrozenDoor(player: Player) {
        if (player.frozenDoor >= FROZEN_DOOR_COMPLETE) return
        if (QuestRequirements.hasCompleted(player, FROZEN_DOOR_QUEST)) {
            player.frozenDoor = FROZEN_DOOR_COMPLETE
        }
    }

    private companion object {
        const val FROZEN_DOOR_QUEST = "miniquest_frozendoor"
        const val FROZEN_DOOR_COMPLETE = 10
        const val ESSENCE_REQUIRED = 40
        const val ECUMENICAL_KEY = "obj.ecumenical_key"
        const val OPEN_DOOR = "loc.godwars_dungeon_door_open"
        const val OPEN_DOOR_WALL = "loc.godwars_dungeon_door_open_visible"
        const val DOOR_OPEN_TICKS = 3
        const val DOOR_SOUND_RADIUS = 5
        const val CROSS_TILES = 2
        const val STORY_BANKER = 2
        const val YES = 1
        const val DONT_ASK_AGAIN = 2
        const val NO = 3
    }
}

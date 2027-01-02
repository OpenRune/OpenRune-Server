package org.rsmod.content.quest.area.kandarin.treegnomevillage

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.config.constants
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onApNpc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageItems.LOGS
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageItems.LOGS_NEEDED
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageQuest.Companion.STAGE_BREACHED
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageQuest.Companion.STAGE_FETCH_LOGS
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageQuest.Companion.STAGE_FIND_TRACKERS
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageQuest.Companion.STAGE_LOGS_GIVEN
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageQuest.Companion.STAGE_ORB_FOUND
import org.rsmod.content.quest.area.kandarin.treegnomevillage.TreeGnomeVillageQuest.Companion.STAGE_STARTED
import org.rsmod.content.quest.manager.menu
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.proj.ProjAnim
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Commander Montai, his three tracker gnomes and the ballista. */
// TODO(content): the catapult beside Montai and the fighting between gnomes and Khazard troops.
class GnomeBattlefield
@Inject
constructor(private val quest: TreeGnomeVillageQuest, private val worldRepo: WorldRepository) :
    PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.commander_montai") { startDialogue(it.npc) { montai() } }
        onOpNpc1("npc.tracker1") { startDialogue(it.npc) { firstTracker() } }
        onOpNpc1("npc.tracker2") { startDialogue(it.npc) { secondTracker() } }
        onApNpc1("npc.tracker2") { talkThroughBars(it.npc) }
        onOpNpc1("npc.tracker3") { startDialogue(it.npc) { thirdTracker() } }
        onOpLoc2("loc.catabow") { useBallista(it.loc) }
    }

    private suspend fun Dialogue.montai() {
        when (quest.stage(player)) {
            0 -> {
                chatPlayer(neutral, "Hello.")
                chatNpc(
                    sad,
                    "I can't talk now. Can't you see we're trying to win a battle here? If " +
                        "we can't hold back Khazard's men we're all doomed.",
                )
            }
            STAGE_STARTED -> askToHelp()
            STAGE_FETCH_LOGS -> collectLogs()
            STAGE_LOGS_GIVEN -> explainBallista()
            STAGE_FIND_TRACKERS -> {
                chatPlayer(neutral, "Hello.")
                chatNpc(
                    neutral,
                    "Hello warrior. We need the coordinates for a direct hit from the " +
                        "ballista. Once you have a direct hit you will be able to enter the " +
                        "stronghold and retrieve the orb.",
                )
            }
            STAGE_BREACHED -> {
                chatPlayer(happy, "I've breached the stronghold.")
                chatNpc(
                    happy,
                    "I saw, that was a beautiful sight. The Khazard troops didn't know what " +
                        "hit them.",
                )
                chatNpc(
                    neutral,
                    "Now is the time to retrieve the orb. It's all in your hands. I'll be " +
                        "praying for you.",
                )
            }
            STAGE_ORB_FOUND -> {
                chatPlayer(happy, "I have the orb of protection.")
                chatNpc(happy, "Incredible, for a human you really are something.")
                chatPlayer(confused, "Thanks... I think!")
                chatNpc(
                    neutral,
                    "I'll stay here with my troops and try and hold Khazard's men back. You " +
                        "return the orb to the gnome village. Go as quick as you can, the " +
                        "village is still unprotected.",
                )
            }
            else -> {
                chatPlayer(happy, "Hello Montai, how are you?")
                chatNpc(
                    sad,
                    "I'm ok, this battle is going to take longer to win than I expected. The " +
                        "Khazard troops won't give up even without the orb.",
                )
                chatPlayer(neutral, "Hang in there.")
            }
        }
    }

    private suspend fun Dialogue.askToHelp() {
        chatPlayer(neutral, "Hello.")
        chatNpc(neutral, "Hello traveller, are you here to help or just to watch?")
        chatPlayer(neutral, "I've been sent by King Bolren to retrieve the orb of protection.")
        chatNpc(happy, "Excellent we need all the help we can get.")
        chatNpc(
            neutral,
            "I'm commander Montai. The orb is in the Khazard stronghold to the north, but " +
                "until we weaken their defences we can't get close.",
        )
        chatPlayer(quiz, "What can I do?")
        chatNpc(
            neutral,
            "Firstly we need to strengthen our own defences. We desperately need wood to " +
                "make more battlements, once the battlements are gone it's all over. Six loads " +
                "of normal logs should do it.",
        )
        val agreed =
            choice2(
                "Ok, I'll gather some wood.",
                true,
                "Sorry, I no longer want to be involved.",
                false,
            )
        if (!agreed) {
            chatPlayer(sad, "Sorry I no longer want to be involved.")
            chatNpc(sad, "That's a shame, we could have done with your help.")
            return
        }
        chatPlayer(neutral, "Ok, I'll gather some wood.")
        if (quest.stage(player) == STAGE_STARTED) quest.setStage(access, STAGE_FETCH_LOGS)
        chatNpc(
            neutral,
            "Please be as quick as you can, I don't know how much longer we can hold out.",
        )
    }

    private suspend fun Dialogue.collectLogs() {
        chatPlayer(neutral, "Hello.")
        if (player.inv.count(LOGS) < LOGS_NEEDED) {
            chatNpc(
                neutral,
                "Hello again, we're still desperate for wood soldier. We need six loads of " +
                    "normal logs.",
            )
            chatPlayer(neutral, "I'll see what I can do.")
            chatNpc(neutral, "Thank you.")
            return
        }
        chatNpc(neutral, "Hello again, we're still desperate for wood soldier.")
        if (quest.stage(player) != STAGE_FETCH_LOGS || !TreeGnomeVillageItems.giveLogs(player)) {
            return
        }
        quest.setStage(access, STAGE_LOGS_GIVEN)
        chatPlayer(
            happy,
            "I have some here.<br><col=ffffff>(You give six loads of logs to the commander.)",
        )
        chatNpc(
            happy,
            "That's excellent, now we can make more defensive battlements.  Give me a moment " +
                "to organise the troops and then come speak to me. I'll inform you of our next " +
                "phase of attack.",
        )
    }

    private suspend fun Dialogue.explainBallista() {
        chatPlayer(neutral, "How are you doing Montai?")
        chatNpc(
            bored,
            "We're hanging in there soldier. For the next phase of our attack we need to " +
                "breach their stronghold.",
        )
        chatNpc(
            bored,
            "The ballista can break through the stronghold wall, and then we can advance and " +
                "seize back the orb.",
        )
        chatPlayer(quiz, "So what's the problem?")
        chatNpc(
            bored,
            "From this distance we can't get an accurate enough shot.  We need the correct " +
                "coordinates of the stronghold for a direct hit.  I've sent out three tracker " +
                "gnomes to gather them.",
        )
        chatPlayer(quiz, "Have they returned?")
        chatNpc(
            sad,
            "I'm afraid not, and we're running out of time. I need you to go into the heart " +
                "of the battlefield, find the trackers, and bring back the coordinates.",
        )
        chatNpc(quiz, "Do you think you can do it?")
        if (choice2("No, I've had enough of your battle.", true, "I'll try my best.", false)) {
            chatPlayer(angry, "No, I've had enough of your battle.")
            chatNpc(sad, "I understand, this isn't your fight.")
            return
        }
        chatPlayer(neutral, "I'll try my best.")
        chatNpc(happy, "Thank you, you're braver than most.")
        if (quest.stage(player) == STAGE_LOGS_GIVEN) {
            player.strongholdX = access.random.of(COORDINATES.size)
            quest.setStage(access, STAGE_FIND_TRACKERS)
        }
        chatNpc(
            bored,
            "I don't know how long I will be able to hold out. Once you have the coordinates " +
                "come back and fire the ballista right into those monsters.",
        )
        chatNpc(
            bored,
            "If you can retrieve the orb and bring safety back to my people, none of the " +
                "blood spilled on this field will be in vain.",
        )
    }

    private suspend fun Dialogue.firstTracker() {
        when (quest.stage(player)) {
            in 0 until STAGE_FIND_TRACKERS -> {
                chatPlayer(neutral, "Hello.")
                chatNpc(sad, "I can't talk now. Can't you see we're trying to win a battle here?")
            }
            STAGE_FIND_TRACKERS -> {
                chatPlayer(quiz, "Do you know the coordinates of the Khazard stronghold?")
                chatNpc(happy, "I managed to get one, although it wasn't easy.")
                player.knowsHeight = true
                mesbox("The gnome tells you the <col=000080>height<col=000000> coordinate.")
                chatPlayer(happy, "Well done.")
                chatNpc(
                    neutral,
                    "The other two tracker gnomes should have the other coordinates if " +
                        "they're still alive.",
                )
                chatPlayer(neutral, "OK, take care.")
            }
            STAGE_BREACHED -> {
                chatPlayer(happy, "Hello again.")
                chatNpc(
                    happy,
                    "Well done, you've broken down their defences. This battle must be ours.",
                )
            }
            STAGE_ORB_FOUND -> {
                chatPlayer(quiz, "How are you tracker?")
                chatNpc(
                    happy,
                    "Now we have the orb I'm much better. They won't stand a chance without " +
                        "it.",
                )
            }
            else -> {
                chatPlayer(neutral, "Hello.")
                chatNpc(sad, "When will this battle end? I feel like I've been fighting forever.")
            }
        }
    }

    private suspend fun ProtectedAccess.talkThroughBars(tracker: Npc) {
        if (!isWithinDistance(tracker, BARS_RANGE)) {
            apRange(BARS_RANGE)
            return
        }
        startDialogue(tracker) { secondTracker() }
    }

    private suspend fun Dialogue.secondTracker() {
        when (quest.stage(player)) {
            0 -> {
                chatPlayer(neutral, "Hello.")
                chatNpc(sad, "I can't talk now. If the guards catch me I'll be dead gnome meat.")
            }
            in STAGE_STARTED until STAGE_FIND_TRACKERS -> {
                chatPlayer(neutral, "Hi there.")
                chatNpc(
                    sad,
                    "The battle is far from over. If you have a pure heart you will help us " +
                        "win.",
                )
            }
            STAGE_FIND_TRACKERS -> {
                chatPlayer(quiz, "Are you OK?")
                chatNpc(
                    bored,
                    "They caught me spying on the stronghold. They beat and tortured me.",
                )
                chatNpc(angry, "But I didn't crack. I told them nothing. They can't break me!")
                chatPlayer(sad, "I'm sorry little man.")
                chatNpc(shifty, "Don't be. I have the position of the stronghold!")
                player.knowsY = true
                mesbox("The gnome tells you the <col=000080>y coordinate.<col=000000>")
                chatPlayer(happy, "Well done.")
                chatNpc(shifty, "Now leave before they find you and all is lost.")
                chatPlayer(neutral, "Hang in there.")
                chatNpc(angry, "Go!")
            }
            STAGE_BREACHED -> {
                chatPlayer(happy, "Hello again.")
                chatNpc(
                    happy,
                    "Well done, you've broken down their defences. This battle must be ours.",
                )
            }
            STAGE_ORB_FOUND -> {
                chatPlayer(quiz, "How are you tracker?")
                chatNpc(
                    happy,
                    "Now we have the orb I'm much better. Soon my comrades will come and " +
                        "free me.",
                )
            }
            else -> {
                chatPlayer(neutral, "Hello.")
                chatNpc(
                    sad,
                    "When will this battle end? I feel like I've been locked up my whole " +
                        "life.",
                )
            }
        }
    }

    private suspend fun Dialogue.thirdTracker() {
        when (quest.stage(player)) {
            0 -> {
                chatPlayer(neutral, "Hello.")
                chatNpc(sad, "I can't talk now. Can't you see we're trying to win a battle here?")
            }
            in STAGE_STARTED until STAGE_FIND_TRACKERS -> {
                chatPlayer(neutral, "Hi there.")
                chatNpc(
                    confused,
                    "I can't stand this war. The misery, the pain, it's driving me crazy! " +
                        "When will it end?",
                )
            }
            STAGE_FIND_TRACKERS -> solveRiddle()
            in STAGE_BREACHED..STAGE_ORB_FOUND -> {
                chatPlayer(happy, "Hello again.")
                chatNpc(
                    confused,
                    "Don't talk to me, you can't see me. No one can, just the demons.",
                )
            }
            else -> {
                chatPlayer(neutral, "Hello.")
                chatNpc(confused, "I feel dizzy, where am I? Oh dear, oh dear I need some rest.")
                chatPlayer(neutral, "I think you do.")
            }
        }
    }

    private suspend fun Dialogue.solveRiddle() {
        player.knowsX = true
        chatPlayer(quiz, "Are you OK?")
        chatNpc(confused, "OK? Who's OK? Not me! Hee hee!")
        chatPlayer(quiz, "What's wrong?")
        chatNpc(confused, "You can't see me, no one can. Monsters, demons, they're all around me!")
        chatPlayer(quiz, "What do you mean?")
        chatNpc(confused, "They're dancing, all of them, hee hee.")
        mesbox("He's clearly lost the plot.")
        chatPlayer(quiz, "Do you have the coordinate for the Khazard stronghold?")
        chatNpc(confused, "Who holds the stronghold?")
        chatPlayer(confused, "What?")
        val hint =
            when (player.strongholdX) {
                0 -> "Less than my hands."
                1 -> "More than my head, less than my fingers."
                2 -> "More than we, less than our feet."
                else -> "My legs and your legs, ha ha ha!"
            }
        chatNpc(confused, hint)
        chatPlayer(confused, "You're mad.")
        chatNpc(confused, "Dance with me, and Khazard's men are beat.")
        mesbox("The toll of war has affected his mind.")
        chatPlayer(sad, "I'll pray for you little man.")
        chatNpc(confused, "All day we pray in the hay, hee hee.")
    }

    private suspend fun ProtectedAccess.useBallista(ballista: BoundLocInfo) {
        arriveDelay()
        val stage = quest.stage(player)
        when {
            stage < STAGE_FIND_TRACKERS -> mesbox(
                "The ballista is damaged. It cannot be used until the gnomes have finished " +
                    "their repairs."
            )
            stage > STAGE_FIND_TRACKERS -> mesbox(
                "The Khazard stronghold has already been breached."
            )
            // UNVERIFIED: the ballista does nothing until all three trackers were asked (guess).
            !player.askedTrackers() -> mes(constants.dm_default)
            else -> aimBallista(ballista)
        }
    }

    private fun Player.askedTrackers(): Boolean = knowsHeight && knowsY && knowsX

    private suspend fun ProtectedAccess.aimBallista(ballista: BoundLocInfo) {
        var guess = 0
        startDialogue {
            chatPlayer(
                neutral,
                "That tracker gnome was a bit vague about the x coordinate! What could it be?",
            )
            guess =
                menu(
                    COORDINATES.mapIndexed { x, label -> label to x },
                    title = "Enter the x-coordinate of the stronghold",
                )
        }
        mesbox("You enter the height and y coordinates you got from the tracker gnomes.")
        fireBallista(ballista)
        delay(2)
        soundSynth("synth.treevillage_catabow_hit")
        if (guess == player.strongholdX) {
            mesbox(
                "The huge spear flies through the air and screams down directly into the " +
                    "Khazard stronghold. A deafening crash echoes over the battlefield as the " +
                    "front entrance is reduced to rubble."
            )
            if (quest.stage(player) == STAGE_FIND_TRACKERS) quest.setStage(this, STAGE_BREACHED)
            return
        }
        mesbox("The huge spear completely misses the Khazard stronghold!")
        startDialogue { chatPlayer(sad, "Evidently that wasn't the right x coordinate.") }
    }

    // UNVERIFIED: a miss looks and sounds like a hit (guess).
    private fun ProtectedAccess.fireBallista(ballista: BoundLocInfo) {
        locAnim(worldRepo, ballista, "seq.catabow_launch")
        worldRepo.projAnim(
            ProjAnim(
                spotanim = "spotanim.ballista_travel".asRSCM(RSCMType.SPOTANIM),
                startHeight = 95,
                endHeight = 0,
                startTime = 110,
                endTime = 375,
                angle = 7,
                progress = 0,
                sourceIndex = 0,
                targetIndex = 0,
                startCoord = SPEAR_START,
                endCoord = SPEAR_END,
            )
        )
        soundSynth("synth.treevillage_catabow_launch")
    }

    private companion object {
        const val BARS_RANGE = 2
        val COORDINATES = listOf("0001", "0002", "0003", "0004")
        val SPEAR_START = CoordGrid(2509, 3213, 0)
        val SPEAR_END = CoordGrid(2509, 3254, 0)
    }
}

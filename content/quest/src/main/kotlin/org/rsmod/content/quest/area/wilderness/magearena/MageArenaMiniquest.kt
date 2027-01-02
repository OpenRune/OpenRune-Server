package org.rsmod.content.quest.area.wilderness.magearena

import dev.openrune.types.MesAnimType
import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.table.TeleportLeverRow
import org.rsmod.content.quest.manager.ItemRewardDisplay
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.content.quest.manager.QuestScript
import org.rsmod.content.quest.manager.rewards
import org.rsmod.content.travel.maptransports.LeverTeleport
import org.rsmod.game.entity.Npc
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Kolodion's introduction, the duel's first talk afterwards and the pull of the lever are recorded.
 * Everything else he says comes from the wiki, so those expressions are UNVERIFIED.
 */
class MageArenaMiniquest
@Inject
constructor(private val duel: KolodionDuel, private val levers: LeverTeleport) :
    QuestScript(
        questKey = MAGE_ARENA_MINIQUEST,
        questVarp = MAGE_ARENA_VARP,
        rewards = rewards {},
        completedQuestItemDisplay = ItemRewardDisplay("obj.saradomin_cape"),
        questVarbit = MAGE_ARENA_VARP,
    ) {
    override fun ScriptContext.init() {
        onOpNpc1("npc.arenamage1") { startDialogue(it.npc) { talk(it.npc) } }
        onOpLoc1("loc.magearena_lever_in") { pullLever(it.loc) }
    }

    override fun subTitle(): String =
        "talking to <col=800000>Kolodion</col> in the cellar of the <col=800000>Mage Arena</col>."

    // UNVERIFIED: no recording opens this journal, so its wording is a plain summary.
    override fun questLog(player: ProtectedAccess): String =
        questJournal(player) {
            description("<red>Kolodion</red> runs an arena for the most powerful wizards.")
            objective("I have to beat him in a duel before I can use it.") {
                visibleWhen { access.player.mageArenaStage < STAGE_DUEL_WON }
            }
            objective("I should step into the <red>magic pool</red> and choose a god to represent.") {
                visibleWhen { access.player.mageArenaStage == STAGE_DUEL_WON }
            }
            objective("I should show my cape to the <red>Chamber guardian</red>.") {
                visibleWhen { access.player.mageArenaStage == STAGE_CAPE_CHOSEN }
            }
        }

    override fun completedLog(player: ProtectedAccess): String =
        completionJournal(player) {
            line("I beat Kolodion and may now use his arena.")
            line("I chose a god to represent, who gave me a cape.")
            line("The Chamber guardian gave me a staff to go with it.")
            for (god in ArenaGod.entries.filterNot { it.isMastered(player.player) }) {
                line("I still need to learn how to cast ${god.spellName} outside of the arena.")
            }
        }

    private suspend fun ProtectedAccess.pullLever(lever: BoundLocInfo) {
        val invited =
            QuestRequirements.hasReached(
                player,
                MAGE_ARENA_MINIQUEST,
                MAGE_ARENA_VARP,
                STAGE_DUEL_ACCEPTED,
            )
        if (!invited) {
            startDialogue {
                chatNpcSpecific(
                    "Kolodion",
                    "npc.arenamage1",
                    angry,
                    "You're not allowed in there. Come downstairs if you want to enter my arena.",
                )
            }
            return
        }
        with(levers) { pull(lever, TeleportLeverRow.getRow(LEVER), LEVER_ARRIVAL) }
    }

    private suspend fun Dialogue.talk(kolodion: Npc) {
        when (player.mageArenaStage) {
            0 -> introduction(kolodion)
            // UNVERIFIED: he was never talked to during the duel; this repeats his challenge.
            in STAGE_DUEL_ACCEPTED until STAGE_DUEL_WON -> offerDuel(kolodion)
            STAGE_DUEL_WON -> {
                chatPlayer(neutral, "Hello, Kolodion.")
                chatNpc(happy, "Hello, young mage. You're a tough one.")
                pointToPool()
            }
            else -> catchUp()
        }
    }

    private suspend fun Dialogue.introduction(kolodion: Npc) {
        chatPlayer(neutral, "Hello there. What is this place?")
        if (player.statBase("stat.magic") < REQUIRED_MAGIC) {
            chatNpc(angry, "Do not waste my time with trivial questions. I am the Great Kolodion, master of battle magic. I have an arena to run.")
            chatPlayer(quiz, "Can I enter?")
            chatNpc(laugh, "Hah! A wizard of your level? Don't be absurd.")
            return
        }
        chatNpc(shifty, "I am the great Kolodion, master of battle magic, and this is my battle arena. Top wizards travel from all over Gielinor to fight here.")
        while (true) {
            when (
                choice3(
                    "Can I fight here?", Question.Fight,
                    "What's the point of that?", Question.Point,
                    "That's barbaric!", Question.Barbaric,
                )
            ) {
                Question.Fight -> {
                    chatPlayer(quiz, "Can I fight here?")
                    chatNpc(shifty, "My arena is open to any high level wizard, but this is no game. Many wizards fall in this arena, never to rise again. The strongest mages have been destroyed.")
                    chatNpc(quiz, "If you're sure you want in?")
                    return askIfSure(kolodion)
                }
                Question.Point -> {
                    chatPlayer(quiz, "What's the point of that?")
                    chatNpc(shifty, "We learn how to use our magic to its fullest and how to channel the forces of the cosmos into our world...")
                    chatNpc(happy, "But mainly, I just like blasting people into dust.")
                }
                Question.Barbaric -> {
                    chatPlayer(angry, "That's barbaric!")
                    chatNpc(quiz, "Nope, it's magic. But I know what you mean. So do you want to join us?")
                    return askIfSure(kolodion)
                }
            }
        }
    }

    private suspend fun Dialogue.askIfSure(kolodion: Npc) {
        if (!choice2("Yes indeedy.", true, "No I don't.", false)) {
            chatPlayer(neutral, "No I don't.")
            chatNpc(neutral, "Your loss.")
            return
        }
        chatPlayer(happy, "Yes indeedy.")
        chatNpc(happy, "Good, good. You have a healthy sense of competition.")
        chatNpc(neutral, "Remember, traveller - in my arena, hand-to-hand combat is useless. Your strength will diminish as you enter the arena, but the spells you can learn are amongst the most powerful in all of Gielinor.")
        offerDuel(kolodion)
    }

    private suspend fun Dialogue.offerDuel(kolodion: Npc) {
        chatNpc(neutral, "Before I can accept you in, we must duel.")
        if (!choice2("Okay, let's fight.", true, "No thanks.", false)) {
            chatPlayer(neutral, "No thanks.")
            return
        }
        if (player.mageArenaStage == 0) player.mageArenaStage = STAGE_DUEL_ACCEPTED
        chatPlayer(happy, "Okay, let's fight.")
        chatNpc(neutral, "I must first check that you are up to scratch.")
        chatPlayer(happy, "You don't need to worry about that.")
        chatNpc(neutral, "Not just any magician can enter - only the most powerful and most feared. Before you can use the power of this arena, you must prove yourself against me.")
        access.ifClose()
        duel.sendToArena(access, kolodion)
    }

    private suspend fun Dialogue.catchUp() {
        chatPlayer(neutral, "Hello, Kolodion.")
        chatNpc(quiz, "Hey there, how are you? Are you enjoying the bloodshed?")
        when (
            choice3(
                "I think I've had enough for now.", 1,
                "How can I use my new spells outside of the arena?", 2,
                "Are there any more challenges available?", 3,
            )
        ) {
            1 -> {
                chatPlayer(neutral, "I think I've had enough for now.")
                chatNpc(sad, "A shame. You're a good battle mage. I hope to see you soon.")
            }
            2 -> reviewTraining()
            else -> askForChallenges()
        }
    }

    private suspend fun Dialogue.reviewTraining() {
        chatPlayer(quiz, "How can I use my new spells outside of the arena?")
        chatNpc(shifty, "Experience, my friend, experience. Once you've used the spell enough times in the arena, you'll be able to use them in the rest of Gielinor.")
        chatPlayer(happy, "Good stuff.")
        chatNpc(shifty, "Not so good for the citizens; they won't stand a chance.")
        chatPlayer(quiz, "How am I doing so far?")
        for (god in ArenaGod.entries) {
            chatNpc(neutral, god.trainingProgress(god.casts(player)))
        }
    }

    // UNVERIFIED: the wiki lists these answers without the number of casts at which they change.
    private fun ArenaGod.trainingProgress(casts: Int): String =
        when {
            casts >= ArenaGod.CASTS_TO_MASTER ->
                "You're experienced enough to use the $spellNickname spell anywhere."
            casts >= ALMOST_MASTERED ->
                "You are almost ready to use the $spellNickname spell outside of the arena."
            casts > ArenaGod.CASTS_TO_MASTER / 2 ->
                "You have completed over half of the training needed to use the $spellNickname " +
                    "spell outside of the arena."
            else ->
                "You still need to train with the $spellNickname spell inside the arena before " +
                    "you can use it outside."
        }

    /** His last answer leads into the second miniquest, which does not exist here yet. */
    private suspend fun Dialogue.askForChallenges() {
        chatPlayer(quiz, "Are there any more challenges available?")
        if (ArenaGod.entries.any { !it.isMastered(player) }) {
            chatNpc(neutral, "You still need to learn how to cast all god spells outside of the arena.")
            chatNpc(neutral, "I've made a note of the spells you still need to learn in your journal.")
            return
        }
        if (player.statBase("stat.magic") >= CHALLENGE_MAGIC) {
            chatNpc(neutral, "I am one of the most powerful mages in existence. But even my power has limitations. There are some beings however that have power exceeding even my own.")
            return
        }
        chatNpc(neutral, "You have indeed shown potential, ${player.displayName}.")
        chatNpc(neutral, "However, a wizard of your level wouldn't stand a chance.")
    }

    private enum class Question {
        Fight,
        Point,
        Barbaric,
    }

    private companion object {
        const val REQUIRED_MAGIC = 60
        const val CHALLENGE_MAGIC = 75
        const val ALMOST_MASTERED = 90
        const val LEVER = "dbrow.teleport_lever_mage_arena_in"
        val LEVER_ARRIVAL = CoordGrid(3105, 3951, 0)
    }
}

internal suspend fun Dialogue.congratulate() {
    kolodion(happy, "Well done, young adventurer; you truly are a worthy battle mage.")
    pointToPool()
}

private suspend fun Dialogue.kolodion(mesanim: MesAnimType, text: String) {
    chatNpcSpecific("Kolodion", "npc.arenamage1", mesanim, text)
}

private suspend fun Dialogue.pointToPool() {
    chatPlayer(quiz, "What now?")
    kolodion(shifty, "Step into the magic pool. It will take you to a chamber. There, you must decide which god you will represent in the arena.")
    chatPlayer(happy, "Thanks, Kolodion.")
    kolodion(happy, "That's what I'm here for.")
}

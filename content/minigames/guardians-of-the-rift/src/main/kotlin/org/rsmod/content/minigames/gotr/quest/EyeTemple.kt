package org.rsmod.content.minigames.gotr.quest

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.area.misthalin.SceneRegion
import org.rsmod.game.entity.Npc
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * The portal below the Wizards' Tower while the quest goes on, and the people behind it.
 *
 * UNVERIFIED: asking anyone again is the wiki's, so the expressions of those lines are guesses.
 */
class EyeTemple
@Inject
constructor(
    private val eye: TempleOfTheEye,
    private val scenes: EyeScenes,
    private val regions: EyeRegions,
    private val lesson: TempleLesson,
    private val talks: LessonTalks,
    private val tower: TowerTalks,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.tote_felix_temple") {
            talk(it.npc, explore = { felix() }, defend = { with(talks) { felix() } })
        }
        onOpNpc1("npc.tote_tamara_temple") {
            talk(it.npc, explore = { tamara() }, defend = { with(talks) { tamara() } })
        }
        onOpNpc1("npc.tote_cordelia_temple") {
            talk(it.npc, explore = { cordelia() }, defend = { with(talks) { cordelia() } })
        }
        onOpNpc1("npc.tote_persten_temple") { talkToPersten(it.npc) }
    }

    /** Returns whether the portal led to the quest instead of the minigame. */
    suspend fun enter(access: ProtectedAccess, travel: suspend (CoordGrid) -> Unit): Boolean {
        when (eye.stage(access.player)) {
            EyeStage.PORTAL_OPEN -> scenes.arrive(access)
            in EyeStage.EXPLORE_TEMPLE until EyeStage.RIFT_OPEN ->
                regions.withCopies(access, EyeMap.QUIET_TEMPLE) { copies ->
                    val temple = SceneRegion(copies.single())
                    scenes.openTemple(access, temple)
                    travel(temple[EyeMap.QUIET_TEMPLE_ENTRANCE])
                }
            EyeStage.RIFT_OPEN -> lesson.enter(access, travel)
            EyeStage.GUARDIAN_CHARGED -> lesson.closeRift(access)
            EyeStage.REPORT_TO_SEDRIDOR -> tower.reportTo(access)
            else -> return false
        }
        return true
    }

    private suspend fun ProtectedAccess.talk(
        npc: Npc,
        explore: suspend Dialogue.() -> Unit,
        defend: suspend Dialogue.() -> Unit,
    ) = startDialogue(npc) { if (lesson.isRunning(player)) defend() else explore() }

    private suspend fun Dialogue.felix() {
        if (player.askedFelixInTemple) {
            chatPlayer(quiz, "Still looking at that statue?")
            chatNpc(
                happy,
                "Isn't it brilliant? A statue of a justiciar! I wish I could have met her!",
            )
            return
        }
        chatPlayer(quiz, "That's an interesting statue.")
        chatNpc(
            happy,
            "See the plaque on it? It reads: 'Aliya, Justiciar of the Lion and guardian of " +
                "the Temple of the Eye.'",
        )
        chatPlayer(quiz, "Temple of the Eye?")
        chatNpc(
            happy,
            "That must be where we are right now! I've read about the justiciars before, in a " +
                "book back at the Wizards' Tower.",
        )
        chatPlayer(quiz, "What did the book say?")
        chatNpc(
            happy,
            "They were powerful warriors in service to Saradomin himself, back when the gods " +
                "still walked among us! This temple must be ancient. Imagine if Saradomin " +
                "himself once stood here!",
        )
        player.askedFelixInTemple = true
        noteWhatOthersFound()
    }

    private suspend fun Dialogue.tamara() {
        if (player.askedTamaraInTemple) {
            chatPlayer(quiz, "Discovered anything more about these rune guardians?")
            chatNpc(happy, "Not yet, but their mere presence here is an amazing discovery!")
            return
        }
        chatPlayer(quiz, "What are you looking at?")
        chatNpc(
            happy,
            "Look! Rune guardians, like the ones at the Mage Training Arena! If this place " +
                "was once a teleportation matrix, these rune guardians might have helped the " +
                "wizards that used it.",
        )
        chatPlayer(quiz, "Anything different about them?")
        chatNpc(
            happy,
            "Well, despite their age, they're actually of a remarkably similar design to the " +
                "ones used by modern wizards. Isn't that amazing?",
        )
        player.askedTamaraInTemple = true
        noteWhatOthersFound()
    }

    private suspend fun Dialogue.cordelia() {
        if (player.askedCordeliaInTemple) {
            chatPlayer(quiz, "Any luck with this hole?")
            chatNpc(
                angry,
                "Don't disturb me! I'll need absolute silence if I'm to work out what this " +
                    "mysterious energy is.",
            )
            return
        }
        chatPlayer(quiz, "Found anything interesting?")
        chatNpc(
            confused,
            "There's something strange about this big hole here. It's giving out the tiniest " +
                "amount of magical energy. I can't work out what it is though.",
        )
        chatPlayer(quiz, "You know, those plants look similar to stuff I've seen in the...")
        chatNpc(
            angry,
            "Quiet! I'm more than capable of working this out. Maybe you should go help the " +
                "others instead.",
        )
        player.askedCordeliaInTemple = true
        noteWhatOthersFound()
    }

    private fun Dialogue.noteWhatOthersFound() {
        val hasAskedAll =
            player.askedFelixInTemple && player.askedTamaraInTemple && player.askedCordeliaInTemple
        if (hasAskedAll) eye.reach(access, EyeStage.TEMPLE_EXPLORED)
    }

    private suspend fun ProtectedAccess.talkToPersten(npc: Npc) {
        when (eye.stage(player)) {
            EyeStage.TEMPLE_EXPLORED -> {
                startDialogue(npc) {
                    chatPlayer(happy, "Hey!")
                    chatNpc(silent, "...")
                    chatPlayer(confused, "Hello?")
                    chatNpc(happy, "Oh, sorry, I didn't see you there. I was lost in thought!")
                    chatPlayer(quiz, "What were you thinking about?")
                    chatNpc(
                        happy,
                        "Hmm? Oh, I was looking at these markings here. They're very " +
                            "interesting! They seem to be radiating a magical energy I've " +
                            "never encountered before!",
                    )
                    chatNpc(happy, "Take a closer look! Maybe you'll feel the energy as well!")
                    mesbox("You look at the markings...")
                }
                if (scenes.seeVision(this)) lesson.begin(this)
            }
            EyeStage.VISION_SEEN -> {
                startDialogue(npc) { chatNpc(happy, "Hey! Let's see what the others have found!") }
                if (scenes.openRift(this)) lesson.begin(this)
            }
            else ->
                startDialogue(npc) {
                    chatNpc(
                        happy,
                        "This place is brilliant! The apprentices are looking around to see what " +
                            "they can discover. You should join them!",
                    )
                }
        }
    }
}

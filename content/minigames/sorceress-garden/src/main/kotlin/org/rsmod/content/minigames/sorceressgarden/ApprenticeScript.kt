package org.rsmod.content.minigames.sorceressgarden

import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc4
import org.rsmod.content.other.pets.PetFollowers
import org.rsmod.content.quest.area.alkharid.princealirescue.npcs.isAfterSqirks
import org.rsmod.content.quest.manager.menu
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Whether the apprentice cast the spell before, and does so without being talked into it. */
private var Player.knowsApprentice by boolVarBit("varbit.osman_apprentice")

// UNVERIFIED: most chatheads and "You wouldn't mind?" were only seen on a Leagues world.
class ApprenticeScript
@Inject
constructor(private val followers: PetFollowers, private val worldRepo: WorldRepository) :
    PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(APPRENTICE) {
            startDialogue(it.npc) { if (player.knowsApprentice) askAgain() else meet() }
        }
        onOpNpc4(APPRENTICE) {
            startDialogue(it.npc) { if (player.knowsApprentice) teleport() else refuse() }
        }
    }

    private suspend fun Dialogue.meet() {
        chatPlayer(neutral, "Hello. What are you doing?")
        chatNpc(
            sad,
            "Cleaning, cleaning, always cleaning. This apprenticeship isn't all that it was " +
                "cracked up to be.",
        )
        chatPlayer(quiz, "Whose apprentice are you?")
        chatNpc(
            neutral,
            "Oh, Aadeela, the sorceress upstairs, said she'd teach me magic, she did. And here I " +
                "am scrubbing floors without a spell to help me.",
        )
        val offerSpell =
            menu(
                "I could cast a Water Blast or a Wind Blast spell?" to true,
                "Surely there must be upsides to the task?" to false,
            )
        if (offerSpell) offerSpell() else askForUpsides()
    }

    private suspend fun Dialogue.offerSpell() {
        chatPlayer(
            quiz,
            "I could cast a Water Blast or a Wind Blast spell to hurry things along if you'd like?",
        )
        chatNpc(
            worried,
            "No, no, she'd kill me or worse if she knew I was using Magic to do chores. Her last " +
                "apprentice - well I'd rather not say.",
        )
        chatPlayer(quiz, "Oh go on, what happened to them?")
        chatNpc(worried, "They say she turned them into little spiders.")
        chatPlayer(sad, "Oh, that's too bad. I had better leave you to it.")
    }

    private suspend fun Dialogue.askForUpsides() {
        chatPlayer(quiz, "Surely there must be upsides to the task?")
        chatNpc(
            neutral,
            "Nope. Clean this, clean that. When I'm finished cleaning here I have to go help out " +
                "in the garden.",
        )
        chatPlayer(quiz, "What garden?")
        chatNpc(worried, "Oh, I shouldn't have told you.")
        val listen =
            menu(
                YOU_ARE_RIGHT to false,
                "Oh, you can talk to me. I can see you're having a bad day." to true,
            )
        if (!listen) {
            chatPlayer(neutral, YOU_ARE_RIGHT)
            chatNpc(
                neutral,
                "Well, if you don't mind then, I'm busy and have to get back to work.",
            )
            chatPlayer(neutral, "Don't let me keep you.")
            return
        }
        chatPlayer(neutral, "Oh, you can talk to me. I can see you're having a bad day.")
        chatNpc(sad, "You know you're right. Nobody listens to me.")
        val sympathise = menu(WHINER to false, SYMPATHETIC_EAR to true)
        if (sympathise) hearOut() else hurt(WHINER)
    }

    private suspend fun Dialogue.hearOut() {
        chatPlayer(neutral, SYMPATHETIC_EAR)
        chatNpc(
            happy,
            "Yes, if I just let my frustrations out, I'd feel a lot better. Now what was I saying?",
        )
        val answer =
            menu(
                "I don't know. You were whining about something or other." to
                    "I don't know. You were whining about something or other. $NOT_LISTENING",
                NOT_LISTENING to NOT_LISTENING,
                ABOUT_THE_GARDEN to ABOUT_THE_GARDEN,
            )
        if (answer == ABOUT_THE_GARDEN) askAboutGarden() else hurt(answer)
    }

    private suspend fun Dialogue.hurt(remark: String) {
        chatPlayer(bored, remark)
        mesbox("The apprentice is clearly hurt and ignores you.")
    }

    private suspend fun Dialogue.askAboutGarden() {
        chatPlayer(neutral, ABOUT_THE_GARDEN)
        chatNpc(neutral, "Oh yeah, that dreadful garden of hers.")
        chatPlayer(neutral, "Where is it?")
        chatNpc(neutral, "Oh, it's nowhere.")
        chatPlayer(neutral, "What do you mean?")
        chatNpc(
            neutral,
            "Well it's here, but not really. You see the sorceress is trying out some new type of " +
                "compression magic.",
        )
        chatPlayer(neutral, "Oh, that sounds interesting - so how does it work?")
        chatNpc(
            neutral,
            "It would take too long to explain and, to be honest, I don't really understand how " +
                "it works.",
        )
        chatPlayer(neutral, "Fair enough, but tell me, how do you get to the garden?")
        chatNpc(neutral, "By magic! The sorceress did teach me one spell.")
        val volunteer = menu(CAST_ON_ME to true, NICE_TALK to false)
        if (!volunteer) {
            chatPlayer(neutral, NICE_TALK)
            return
        }
        chatPlayer(happy, CAST_ON_ME)
        if (!player.isAfterSqirks) {
            refuse()
            return
        }
        chatNpc(quiz, "You wouldn't mind?")
        chatPlayer(neutral, "Of course not. I'd be glad to help.")
        chatNpc(neutral, "Okay, here goes! Remember, to return, just drink from the fountain.")
        teleport()
    }

    private suspend fun Dialogue.refuse() {
        chatNpc(neutral, "I can't do that now, I'm far too busy sweeping.")
    }

    private suspend fun Dialogue.askAgain() {
        chatPlayer(quiz, "Hey apprentice, do you want to try out your teleport skills again?")
        chatNpc(
            happy,
            "Okay, here goes - and remember, to return just drink from the fountain.",
        )
        teleport()
    }

    // UNVERIFIED: the spelling of the spell, the effects and their timing were only seen on a Leagues
    // world.
    private suspend fun Dialogue.teleport() {
        val apprentice = checkNotNull(npc)
        if (followers.hasFollower(player)) {
            chatNpc(
                sad,
                "Oh, I'm sorry, could you pick up your follower first? I'm really not sure that I " +
                    "could teleport the both of you.",
            )
            return
        }
        access.ifClose()
        apprentice.say("Senventior Disthinte Molesko!")
        player.knowsApprentice = true
        delay(1)
        apprentice.spotanim("spotanim.curse_casting", height = 92)
        worldRepo.soundArea(apprentice, "synth.curse_cast_and_fire", radius = SOUND_RADIUS)
        val impact =
            worldRepo.curse(apprentice, player, "projanim.sorceress_garden_apprentice_curse")
        worldRepo.soundArea(player, "synth.curse_hit", delay = impact, radius = SOUND_RADIUS)
        delay(3)
        access.telejump(CENTRAL_GARDEN, TeleportType.Exempt)
    }

    private companion object {
        const val APPRENTICE = "npc.arabian_sorceress_apprentice"
        const val SOUND_RADIUS = 10
        const val YOU_ARE_RIGHT = "You're right, you shouldn't have."
        const val WHINER = "I can't blame them, all you do is whine."
        const val SYMPATHETIC_EAR = "A sympathetic ear can do wonders."
        const val NOT_LISTENING = "To tell you the truth, I wasn't really listening."
        const val ABOUT_THE_GARDEN = "You mentioned something about the garden."
        const val CAST_ON_ME =
            "Wow, cast the spell on me. It will be good Magic training for you."
        const val NICE_TALK = "Oh, that's nice. Well it's been great talking to you."
        val CENTRAL_GARDEN = CoordGrid(2912, 5474)
    }
}

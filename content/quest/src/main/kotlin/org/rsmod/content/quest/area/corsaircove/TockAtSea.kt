package org.rsmod.content.quest.area.corsaircove

import jakarta.inject.Inject
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.music.MusicPlayer
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.content.quest.manager.afterQuestScroll
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Captain Tock aboard his ship, and Colin, who takes the helm once the crew has recovered. */
class TockAtSea
@Inject
constructor(
    private val quest: CorsairCurse,
    private val ferry: CorsairFerry,
    private val ashore: CaptainTock,
    private val music: MusicPlayer,
) : PluginScript() {
    override fun ScriptContext.startup() {
        for (helmsman in HELMSMEN) {
            onOpNpc1(helmsman) { startDialogue(it.npc) { helmsman() } }
            onOpNpc3(helmsman) {
                if (player.curseStage >= CurseStage.AT_THE_COVE) {
                    with(ferry) { sail() }
                } else {
                    startDialogue(it.npc) { helmsman() }
                }
            }
        }
    }

    /** Before he sails ahead, the Captain Tock at the crossroads is the same npc type as this. */
    private suspend fun Dialogue.helmsman() {
        val stage = player.curseStage
        when {
            stage >= CurseStage.COMPLETE -> colinAtTheHelm()
            stage >= CurseStage.ITHOI_SLAIN -> tockFinale()
            stage >= CurseStage.ITHOI_EXPOSED -> tockOrdersTheKill()
            stage >= CurseStage.ITHOI_CONFESSED -> tockIthoiConfessed()
            stage >= CurseStage.BOTH_CREWMATES_REPORTED -> tockFiringIthoi()
            stage >= CurseStage.HEARD_OF_DINNER -> tockRepeatsDinner()
            stage >= CurseStage.THEORIES_RULED_OUT -> tockHearsTheories()
            stage >= CurseStage.AT_THE_COVE -> tockInvestigation()
            stage >= CurseStage.TOCK_SAILED_AHEAD -> tockFirstBoarding()
            else -> with(ashore) { crossroads() }
        }
    }

    private suspend fun Dialogue.tockFirstBoarding() {
        tockChat(
            happy,
            "Arrr, ye've found my ship - good stuff. I used to command a much larger vessel, " +
                "sailing the seas with my crew of Corsairs, but now we be settled in Corsair Cove.",
        )
        tockChat(
            sad,
            "My Corsairs be a good crew, but this curse has laid them low, all except me. " +
                "Sickly, they be. Too weak to stand. Ye'll see fer yerself soon enough.",
        )
        tockChat(
            neutral,
            "There be four of 'em afflicted by the curse - Gnocci, Ithoi, Arsen and young Colin. " +
                "All taken to their beds, a- mewlin' and a-pukin' like so many babbies.",
        )
        tockChat(
            worried,
            "I've another crewman, Francois, but he be away on a mission. I hope he be spared!",
        )
        tockChat(
            quiz,
            "Now be ye ready to voyage to Corsair Cove to help 'em? I can sail ye back here any " +
                "time ye likes.",
        )

        val sail = choice2(READY_TO_SAIL, true, "Not just now, thanks.", false)
        if (!sail) {
            chatPlayer(neutral, "Not just now, thanks.")
            tockChat(
                neutral,
                "That's fair enough, young $ladOrLass, but perhaps ye'll return to help me soon...",
            )
            return
        }

        chatPlayer(happy, READY_TO_SAIL)

        player.curseStage = CurseStage.AT_THE_COVE
        with(ferry) { access.sail() }
    }

    private suspend fun Dialogue.tockInvestigation() {
        while (true) {
            tockChat(quiz, ANY_IDEA)
            val relicDue =
                player.curseArsen == CurseArsen.INTERVIEWED ||
                    player.curseArsen == CurseArsen.RELIC_TAKEN && !player.ownsRelic()
            val heardTheories =
                player.curseArsen > 0 || player.curseColin > 0 || player.curseGnocci > 0
            val lead =
                when {
                    relicDue -> ASK_FOR_RELIC
                    heardTheories -> THEORIES_HINT
                    else -> SPOKEN_TO_SOME
                }
            if (!pursues(lead)) {
                return
            }
            when (lead) {
                ASK_FOR_RELIC -> return tockHandsOverRelic()
                THEORIES_HINT -> return tockTheoriesHint()
                else -> tockSpeakToAll()
            }
        }
    }

    /** Offers [lead] next to the ferry, and sees to it if the player would rather sail or go. */
    private suspend fun Dialogue.pursues(lead: String): Boolean {
        when (choice3(lead, 1, sailLine, 2, TALK_LATER, 3)) {
            1 -> return true
            2 -> {
                chatPlayer(neutral, sailLine)
                with(ferry) { access.sail() }
            }
            else -> chatPlayer(neutral, TALK_LATER)
        }
        return false
    }

    private suspend fun Dialogue.tockTheoriesHint() {
        chatPlayer(quiz, THEORIES_HINT)
        tockChat(
            neutral,
            "Arrr, that be likely enough. Ithoi tells me there be many things in this world that " +
                "can bring a curse upon an unwary seafarer.",
        )
        tockChat(
            sad,
            "Ye can maybe solve the problem fer each victim, an' see if it lifts the curse.",
        )
    }

    private suspend fun Dialogue.tockSpeakToAll() {
        chatPlayer(quiz, SPOKEN_TO_SOME)
        tockChat(
            happy,
            "Arrr! Make sure ye speaks to 'em all. They'll be in their huts, over to the west. " +
                "Four of them, there are - Gnocci, Ithoi, Arsen and young Colin.",
        )
    }

    private suspend fun Dialogue.tockRepeatsDinner() {
        tockChat(quiz, ANY_IDEA)
        if (!pursues(DINNER_LEAD)) {
            return
        }
        chatPlayer(quiz, DINNER_LEAD)
        tockChat(
            quiz,
            "Arrr. I'd gone away for a parlay with Ithoi; we came back ter find the crew " +
                "all a-pukin' up their dinner. Then Ithoi felt ill too, though he'd not " +
                "eaten with 'em, so it can't be the food.",
        )
        chatPlayer(
            neutral,
            "I see. You're saying it began after they'd all eaten, but Ithoi felt ill even " +
                "though he'd not had any of the food.",
        )
        tockChat(sad, "Arrr, that be right.")
        chatPlayer(quiz, "That meal must have been interesting...")
    }

    private suspend fun Dialogue.tockFiringIthoi() {
        tockChat(quiz, ANY_IDEA)
        if (!pursues(FIRING_ITHOI)) {
            return
        }
        chatPlayer(quiz, FIRING_ITHOI)
        tockChat(
            neutral,
            "Arrr, maybe I am, but I'm sure that be nothing to do wi' the curse. Ithoi's " +
                "afflicted by it too.",
        )
    }

    private suspend fun Dialogue.tockIthoiConfessed() {
        tockChat(quiz, ANY_IDEA)
        if (!pursues(ITHOI_POISONED_THEM)) {
            return
        }
        chatPlayer(angry, "Ithoi admits he poisoned the crew! He's faked this whole curse!")
        tockChat(
            shocked,
            "That can't be! Ithoi's sick, an' he may be babbling madness from his fevered " +
                "brain. Ye'll have to prove he's not really sick.",
        )
    }

    private suspend fun Dialogue.tockHandsOverRelic() {
        chatPlayer(neutral, ASK_FOR_RELIC)
        tockChat(
            sad,
            "Arrr, that he did. I'd sent him to explore the caves west of the cove, an' he " +
                "brings me back a bone lump, saying he stole it from the ogre chief.",
        )
        chatPlayer(
            neutral,
            "He thinks the ogres have cursed you all because he stole one of their sacred " +
                "relics, and he wants me to take it back to them now.",
        )
        tockChat(
            confused,
            "Arrr, I've no use fer the silly thing. If it'll get the curse lifted, ye can take " +
                "it right to that ogre chief an' give it back.",
        )

        if (!access.takeRelic()) {
            access.mes("You don't have enough inventory space.")
            return
        }
        objbox(
            OGRE_RELIC,
            "Captain Tock gives you the loot that<br>Arsen stole from the ogre chief.",
        )
    }

    private fun ProtectedAccess.takeRelic(): Boolean {
        if (invAdd(inv, OGRE_RELIC, 1).failure) {
            return false
        }
        player.curseArsen = CurseArsen.RELIC_TAKEN
        return true
    }

    private suspend fun Dialogue.tockHearsTheories() {
        tockChat(quiz, ANY_IDEA)
        if (!pursues(RULED_OUT_THEORIES)) {
            return
        }
        chatPlayer(confused, RULED_OUT_THEORIES)
        chatPlayer(
            shifty,
            "Cabin-boy Colin thought he'd upset a mermaid, but there wasn't a " +
                "mermaid, just a wet ogre.",
        )
        chatPlayer(
            confused,
            "Arsen the Thief thought he'd upset the ogre shamans by stealing a sacred ogre " +
                "relic, but it was just a tooth-pick, and the ogres didn't care.",
        )
        chatPlayer(
            bored,
            "Ithoi the Navigator said there were lots of things that could bring a curse on a " +
                "crew, and this could be any of them.",
        )
        chatPlayer(
            laugh,
            "And Gnocci the Cook thought he'd awoken a demon in a possessed doll, but it wasn't " +
                "possessed at all. It was clockwork.",
        )
        tockChat(
            sad,
            "Arrr, any sufficiently advanced technology be indistinguishable from demonic " +
                "possession, that it be.",
        )

        val ask = choice2("So what do I do now?", true, "Can I give up and go home?", false)
        if (!ask) {
            chatPlayer(quiz, "Can I give up and go home?")
            tockChat(
                neutral,
                "If ye wants a ride back to Rimmington, I'll take ye there any time, but I do " +
                    "hope ye can help my poor crew.",
            )
            return
        }

        chatPlayer(quiz, "So what do I do now?")

        player.curseStage = CurseStage.HEARD_OF_DINNER

        tockChat(
            quiz,
            "Arrr, I don't rightly know. It began when I'd gone away for a parlay with Ithoi; we " +
                "came back ter find the crew all a-pukin' up their dinner. Then Ithoi felt ill " +
                "too, though he'd not eaten with 'em, so it can't be the food.",
        )
        chatPlayer(
            neutral,
            "I see. You're saying it began after they'd all eaten, but Ithoi felt ill even " +
                "though he'd not had any of the food.",
        )
        tockChat(sad, "Arrr, that be right.")
        chatPlayer(quiz, "That meal must have been interesting...")
    }

    private suspend fun Dialogue.tockOrdersTheKill() {
        tockChat(quiz, WHATS_HAPPENING)

        if (!pursues(SEEN_ITHOI_RUNNING)) {
            return
        }

        chatPlayer(angry, SEEN_ITHOI_RUNNING)

        player.curseStage = CurseStage.KILL_ORDERED

        tockChat(
            angry,
            "Arrr! So he was never sick at all!<br>An' here's me been feeling sorry for " +
                "him.<br>A trickster he be indeed!<br>Kill him fer me.",
        )

        tockKillObjections()
    }

    private suspend fun Dialogue.tockKillObjections() {
        var choice = choice3(DO_IT_YOURSELF, 1, NO_CAPITAL_PUNISHMENT, 2, BE_BACK, 3)
        while (choice != 3) {
            if (choice == 1) {
                chatPlayer(quiz, DO_IT_YOURSELF)
                tockChat(
                    shifty,
                    "A captain shouldn't leave his ship in a time of crisis. Rule of the sea, " +
                        "that is. Even if the crisis ain't exactly on the ship.",
                )
                choice = choice2(NO_CAPITAL_PUNISHMENT, 2, BE_BACK, 3)
            } else {
                chatPlayer(quiz, NO_CAPITAL_PUNISHMENT)
                tockChat(happy, "I do.")
                choice = choice2(DO_IT_YOURSELF, 1, BE_BACK, 3)
            }
        }
        chatPlayer(angry, BE_BACK)
    }

    private suspend fun Dialogue.tockFinale() {
        tockChat(quiz, WHATS_HAPPENING)

        if (!pursues(KILLED_ITHOI)) {
            return
        }

        chatPlayer(angry, KILLED_ITHOI)
        tockChat(
            angry,
            "Thank ye fer dealing with that serpent. I suppose the rest of my crew will feel " +
                "better now ye've proven there be no curse on them.",
        )
        tockChat(shifty, "Most of them deleterious effects probably be psychosomatic anyway, arrr!")
        tockChat(
            happy,
            "Anyways, ye've been a mighty help, young $ladOrLass. Ye be brave in the heart, " +
                "strong in the arm and full in the bowels, an' I be grateful to ye.",
        )
        tockChat(
            happy,
            "Tell ye what, I'll have a word with Yusuf, in the bank.<br>Ye've earned the right " +
                "to use his services.<br>An' thanks again, very much.",
        )

        if (quest.complete(access)) {
            access.afterQuestScroll { music.resume(player) }
        }
    }

    private suspend fun Dialogue.colinAtTheHelm() {
        val inPort = CorsairFerry.isInPort(player)
        if (inPort) {
            chatNpc(quiz, "Hello again. Coming back to Corsair Cove?")
        } else {
            chatNpc(
                quiz,
                "The Captain's letting me command his boat now I'm fully recovered. Did you want " +
                    "to leave?",
            )
        }
        val accept = if (inPort) "Yes please." else sailLine
        val decline = if (inPort) NOT_NOW else TALK_LATER
        if (choice2(accept, true, decline, false)) {
            chatPlayer(neutral, accept)
            with(ferry) { access.sail() }
        } else {
            chatPlayer(neutral, decline)
        }
    }

    private val Dialogue.sailLine: String
        get() =
            if (CorsairFerry.isInPort(player)) {
                "Please take me to Corsair Cove."
            } else {
                "Please take me back to Rimmington."
            }

    private fun Player.ownsRelic(): Boolean =
        OGRE_RELIC in inv || invMap["inv.bank"]?.contains(OGRE_RELIC) == true

    private companion object {
        const val ANY_IDEA = "Have ye any idea about how to lift the curse?"
        const val READY_TO_SAIL = "Okay, I'm ready go to Corsair Cove."
        const val NOT_NOW = "Not just now, thanks."
        const val TALK_LATER = "I'll talk to you later."
        const val ASK_FOR_RELIC = "Arsen says he gave you a sacred ogre relic."
        const val THEORIES_HINT = "They all have different theories about the curse."
        const val SPOKEN_TO_SOME = "I've spoken to some of your crew."
        const val RULED_OUT_THEORIES = "I've ruled out all the Corsairs' theories..."
        const val DINNER_LEAD = "You said it began after they'd all eaten."
        const val FIRING_ITHOI = "I hear you're thinking of firing Ithoi."
        const val ITHOI_POISONED_THEM = "Ithoi admits he poisoned the crew!"
        const val WHATS_HAPPENING = "So what's happening now?"
        const val SEEN_ITHOI_RUNNING = "I've seen Ithoi running around. He's not sick at all."
        const val DO_IT_YOURSELF = "Why don't you kill him yourself?"
        const val NO_CAPITAL_PUNISHMENT = "I don't believe in capital punishment."
        const val BE_BACK = "I'll be back."
        const val KILLED_ITHOI = "I've killed Ithoi for poisoning your crew."

        val HELMSMEN =
            listOf(
                "npc.corsair_ferry_rimmington",
                "npc.corsair_ferry_covedocks",
                "npc.corsair_captain_1op",
                "npc.corsair_captain_2ops",
                "npc.corscurs_cabinboy_2ops",
            )
    }
}

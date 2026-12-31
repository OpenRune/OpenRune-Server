package org.rsmod.content.skills.sailing.scripts

import dev.openrune.types.MesAnimType
import jakarta.inject.Inject
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpc4
import org.rsmod.content.skills.sailing.BoatNames
import org.rsmod.content.skills.sailing.SailingBoats
import org.rsmod.content.skills.sailing.SailingQuests
import org.rsmod.content.skills.sailing.barracuda.BarracudaTrials
import org.rsmod.content.skills.sailing.barracuda.GwenithGlide
import org.rsmod.content.skills.sailing.barracuda.GwenithMechanic
import org.rsmod.content.skills.sailing.barracuda.ResonanceCrystals
import org.rsmod.content.skills.sailing.barracuda.TemporTantrum
import org.rsmod.content.skills.sailing.barracuda.TrialIntroTours
import org.rsmod.game.entity.Npc
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * The Gwenith Glide's trial master Gwyna, by Port Gwenith (Wiki: Gwenith Glide, Gwyna and her
 * - From land, or without Regicide, she's singing and doesn't hear ("Guess she can't hear me from
 *   over here."), with the Regicide message when it's needed.
 * - The first talk is her introduction, which unlocks Start-trial and Start-previous-rank; under 72
 *   Sailing it stops at the level message. Her transcript has only the first talk: later ones play
 *   the captured greeting ("Hello?" / "Oh! Sorry, sailor, I didn't see you there.") and her menu,
 *   its answers from the first, with tips and lost rewards.
 * - Break-crystals on a crystallised helm ([ResonanceCrystals]); the portals, motes and waves tick
 *   for every boat on the course ([GwenithMechanic]).
 */
class GwenithGlideScript
@Inject
constructor(
    private val trials: BarracudaTrials,
    private val gwenith: GwenithMechanic,
    private val resonance: ResonanceCrystals,
    private val boats: SailingBoats,
    private val controls: TrialControls,
    private val tours: TrialIntroTours,
) : PluginScript() {
    private val course = GwenithGlide.COURSE
    private var started = false

    override fun ScriptContext.startup() {
        onEvent<GameLifecycle.StartCycle> {
            if (!started) {
                started = true
                resonance.spawn()
            }
            gwenith.tick()
            resonance.tick()
        }
        onOpNpc1(GwenithGlide.MASTER_INTRO) { talk(it.npc) }
        onOpNpc1(GwenithGlide.MASTER_READY) { talk(it.npc) }
        onOpNpc3(GwenithGlide.MASTER_READY) { startTrial(it.npc, previous = false) }
        onOpNpc4(GwenithGlide.MASTER_READY) { startTrial(it.npc, previous = true) }
        for (helm in ResonanceCrystals.CRYSTALLISED_HELMS) {
            onOpLoc1(helm) {
                val boat = boats.boatAboard(player) ?: return@onOpLoc1
                resonance.strike(player, boat)
            }
        }
    }

    private fun ProtectedAccess.onLand(): Boolean = boats.boatAboard(player) == null

    private fun ProtectedAccess.regicide(): Boolean = SailingQuests.completed(player, TrialControls.REGICIDE)

    /* Start-trial */

    private suspend fun ProtectedAccess.startTrial(npc: Npc, previous: Boolean) {
        if (onLand()) {
            startDialogue(npc) { chatNpc(neutral, ON_LAND_START) }
            return
        }
        with(controls) { startTrial(course, previous) }
    }

    /* Talk-to */

    private enum class Menu {
        First,
        Main,
        More,
        Attempt,
        End,
    }

    private suspend fun ProtectedAccess.talk(npc: Npc) {
        if (onLand() || !regicide()) {
            unheard(npc)
            return
        }
        if (!with(controls) { reachShip(GwenithGlide.GWYNA.key) }) {
            return
        }
        var attempting = false
        startDialogue(npc) {
            chatNpc(neutral, SINGING)
            chatPlayer(neutral, "Hello?")
            val menu0 =
                if (!trials.introDone(access.player, course)) {
                    introduction()
                } else {
                    chatNpc(happy, "Oh! Sorry, sailor, I didn't see you there.")
                    Menu.Main
                }
            var menu = menu0
            val first = menu0 == Menu.First
            while (menu != Menu.End && menu != Menu.Attempt) {
                menu =
                    when (menu) {
                        Menu.First -> firstMenu()
                        Menu.Main -> mainMenu()
                        Menu.More -> moreMenu(if (first) Menu.First else Menu.Main)
                        else -> Menu.End
                    }
            }
            attempting = menu == Menu.Attempt
        }
        if (attempting) {
            with(controls) { attempt(course, previous = false) }
        }
    }

    /** From land, or without Regicide: she's singing and doesn't hear. */
    private suspend fun ProtectedAccess.unheard(npc: Npc) {
        val needsRegicide = !regicide()
        startDialogue(npc) {
            chatNpc(neutral, SINGING)
            chatPlayer(neutral, "Hello?")
            chatNpc(neutral, SINGING)
            chatPlayer(neutral, "Excuse me? Are you there?")
            chatNpc(neutral, SINGING)
            chatPlayer(confused, "Guess she can't hear me from over here.")
        }
        if (needsRegicide) {
            mes(controls.regicideNeeded(course))
        }
    }

    private suspend fun Dialogue.introduction(): Menu {
        chatNpc(neutral, SINGING)
        chatPlayer(neutral, "Excuse me? Are you there?")
        chatNpc(happy, "Oh! Sorry, sailor, I didn't see you there. My name is Gwyna. It's nice to meet you.")
        chatPlayer(happy, "Nice to meet you too, Gwyna. My name is ${access.player.displayName}, Captain of the ${boatName()}.")
        chatNpc(happy, "What a delightful name for a boat.")
        chatPlayer(neutral, "Thank you. If you don't mind me asking, what were you doing earlier?")
        chatNpc(
            sad,
            "I was singing for those who perished here. What surrounds you are the remains of hundreds of elven " +
                "vessels which were destroyed during the Siege of Prifddinas.",
        )
        chatNpc(
            neutral,
            "Their remains are scattered across the waters here, creating what sailors refer to as the " +
                "crystal-flecked waters.",
        )
        chatPlayer(sad, "Oh, I didn't realise that's what the crystals were.")
        chatNpc(
            neutral,
            "You've no need to feel sad here, adventurer. This is where we honour the dead by singing songs to " +
                "remember them.",
        )
        chatNpc(neutral, "That's the main objective of this Barracuda Trial, the Gwenith Glide.")
        chatPlayer(neutral, "Ah, so this is a Barracuda Trial. What do I do if I want to get involved?")
        trials.finishIntro(access.player, course)
        if (access.player.statBase(TemporTantrum.SAILING_STAT) < course.level) {
            chatNpc(
                neutral,
                "Well, unfortunately I don't think you have the Sailing experience needed to attempt this trial. " +
                    "I'd suggest sailing elsewhere until you are ready.",
            )
            chatPlayer(neutral, "Thanks for the advice. I'll bear that in mind.")
            access.mes("You require a Sailing level of ${course.level} to take on the ${course.name}.")
            return Menu.End
        }
        tours.begin(access.player, course)
        objective()
        rules()
        tours.finish(access.player)
        chatPlayer(neutral, "I see. Do you have any tips or tricks for me?")
        tips()
        chatPlayer(neutral, "Thanks for the advice. I'll bear that in mind.")
        return Menu.First
    }

    private fun Dialogue.boatName(): String =
        boats.boatAboard(access.player)?.let { boat -> BoatNames.of(access.player, boat.slot) } ?: "boat"

    /** A master's course line, which moves the intro tour along ([TrialIntroTours]). */
    private suspend fun Dialogue.tourNpc(mesanim: MesAnimType, text: String) {
        tours.line(access.player, text)
        chatNpc(mesanim, text)
    }

    private suspend fun Dialogue.objective() {
        tourNpc(
            neutral,
            "The objective of this trial is to imbue large crystals dedicated to the different elven clans. You do " +
                "that by sailing through portals linked to them. To get started, head out into the course in " +
                "search of the portals.",
        )
    }

    /** From "While you're out there..." to the ranks, as the introduction and "Can you tell me..." have it. */
    private suspend fun Dialogue.rules() {
        tourNpc(
            neutral,
            "While you're out there, keep an eye out for any lost supplies. You'll need to collect all of them to " +
                "complete the trial.",
        )
        tourNpc(
            neutral,
            "The portals you're looking for are found next to the large crystals. Once you find one, just sail " +
                "right through it. As you do, the portal will teleport you elsewhere in the crystal-flecked waters.",
        )
        tourNpc(
            neutral,
            "After being teleported, you'll need to find a second portal to return to the trial area near me, " +
                "ideally corresponding to the one you went through. The portal you choose to return through " +
                "determines which crystal",
        )
        tourNpc(neutral, "is imbued.")
        tourNpc(
            neutral,
            "As you sail around, you'll find crystal motes all across the crystal-flecked waters. If your boat is " +
                "kitted out with an activated wind catcher, you'll be able to turn their energy into wind motes, " +
                "allowing you to go even",
        )
        tourNpc(neutral, "faster.")
        tourNpc(
            neutral,
            "In order to complete the trial, a specific number of crystals will need to be imbued. Each one is " +
                "imbued in the same way - by traversing the portal linked to it.",
        )
        tourNpc(
            neutral,
            "The number of crystals that need imbuing will depend on the rank you're going for. The higher the " +
                "rank, the more you'll need to imbue.",
        )
        tourNpc(
            neutral,
            "This course will truly test your capabilities as a sailor. You'll find yourself alternating between " +
                "navigating narrow spaces and vast wide open ones with the required speed and grace.",
        )
        tourNpc(
            neutral,
            "While navigating the more narrow spaces, you should be wary of resonance crystals. These old ship " +
                "defence systems can crystallise your helm, damaging those holding it.",
        )
        tourNpc(
            neutral,
            "If your helm does get crystallised, you should be able to break the crystals with three swift strikes.",
        )
        tourNpc(
            neutral,
            "When using the portals, you'll find that each crystal near me has a pair of them near it. Both will " +
                "send you to the same location.",
        )
        tourNpc(
            neutral,
            "However, upon using a return portal, your arrival location will depend on which portal you first " +
                "picked. Choosing which portals to use and planning ahead of time are critical for overcoming " +
                "this trial.",
        )
        tourNpc(
            neutral,
            "If you can imbue all of the crystals and collect all the lost supplies in the time given, you'll be " +
                "awarded a Barracuda rank. Each trial has three ranks: Swordfish, Shark or Marlin. Each rank is " +
                "harder than the last.",
        )
        tourNpc(
            neutral,
            "For this trial you'll be asked to imbue additional crystals and collect even more lost supplies as the " +
                "rank increases.",
        )
        tourNpc(
            neutral,
            "You can't attempt the next rank until you beat the one before it. You can also try unranked if you'd " +
                "like to warm up beforehand.",
        )
    }

    private suspend fun Dialogue.tips() {
        chatNpc(happy, "Of course, that's why I'm here.")
        chatNpc(
            neutral,
            "To start, traversing the portals will reward your boat with an incredible burst of speed, so use that " +
                "to your advantage.",
        )
        chatNpc(
            neutral,
            "Additionally, be aware that the portals will both displace your boat and change which direction it is " +
                "headed for.",
        )
        chatNpc(
            neutral,
            "Aligning yourself properly before going through is not required, but you should try to anticipate " +
                "where you'll end up and react quickly.",
        )
        chatNpc(
            neutral,
            "Next, avoid the resonance crystals in the area. They will target the helm of your boat. If you do get " +
                "hit by them, make sure to break the crystals rapidly. Doing so will grant your boat a small speed " +
                "boost.",
        )
        chatNpc(
            neutral,
            "Another thing to look out for are the crystal motes. If you have a wind catcher or gale catcher " +
                "activated on your boat, they will be converted into wind motes and charge it up for you.",
        )
        chatNpc(
            neutral,
            "If you don't have a wind catcher, I'd suggest attempting the Jubbly Jive trial over in Backwater.",
        )
        chatNpc(
            neutral,
            "Finally, keep your sails trimmed and try not to get lost out there. The portals can be disorientating " +
                "at first, but I'm sure you'll learn the layout of the course over time.",
        )
    }

    private suspend fun Dialogue.firstMenu(): Menu {
        val pick =
            choice5(ATTEMPT, 0, TELL_ME, 1, "Who are you?", 2, "Who are the Barracudas?", 3, "I'd best be off.", 4)
        return when (pick) {
            0 -> attemptLine()
            1 -> tellMe(Menu.First)
            2 -> whoAreYou(Menu.First)
            3 -> barracudas(Menu.First)
            else -> bestBeOff()
        }
    }

    private suspend fun Dialogue.mainMenu(): Menu {
        val pick =
            choice5(
                ATTEMPT,
                0,
                TELL_ME,
                1,
                "Do you have any tips or tricks for me?",
                2,
                "Do I have any rewards to claim?",
                3,
                "More options...",
                4,
            )
        return when (pick) {
            0 -> attemptLine()
            1 -> tellMe(Menu.Main)
            2 -> {
                chatPlayer(neutral, "Do you have any tips or tricks for me?")
                tips()
                Menu.Main
            }
            3 -> rewards()
            else -> Menu.More
        }
    }

    private suspend fun Dialogue.moreMenu(back: Menu): Menu {
        val pick = choice4("Who are you?", 0, "Who are the Barracudas?", 1, "I'd best be off.", 2, "Previous options...", 3)
        return when (pick) {
            0 -> whoAreYou(back)
            1 -> barracudas(back)
            2 -> bestBeOff()
            else -> back
        }
    }

    private suspend fun Dialogue.attemptLine(): Menu {
        chatPlayer(neutral, ATTEMPT)
        return Menu.Attempt
    }

    private suspend fun Dialogue.tellMe(back: Menu): Menu {
        chatPlayer(neutral, TELL_ME)
        chatNpc(
            neutral,
            "Certainly. The large crystals you see around us are actually remnants of large ships that were " +
                "destroyed during the Siege of Prifddinas.",
        )
        chatNpc(
            neutral,
            "Elven ships are not constructed from wood and metal, but are instead sung and woven into life over " +
                "many moons from extraordinarily rare crystal seeds.",
        )
        chatNpc(
            neutral,
            "The process is incredibly intimate and time consuming. Each ship created represents not just our " +
                "goddess, but also the individual who brought it into existence.",
        )
        chatNpc(
            neutral,
            "Like all Barracuda Trials, the Gwenith Glide exists to push your sailing skills to the limit. However, " +
                "it also acts as an opportunity to honour not just those that died here, but also the ships " +
                "themselves.",
        )
        chatPlayer(neutral, "So what is it that I need to do within the trial?")
        objective()
        rules()
        return back
    }

    private suspend fun Dialogue.whoAreYou(back: Menu): Menu {
        chatPlayer(neutral, "Who are you?")
        chatNpc(
            neutral,
            "My name is Gwyna of the Hefin Clan. I'm a trial master for the Barracudas and I provide guidance and " +
                "counsel to those who attempt this trial, the Gwenith Glide.",
        )
        chatNpc(neutral, "It is my job to see that those who died here are honoured and that the sanctity of the course is upheld.")
        chatPlayer(
            confused,
            "Do those goals ever conflict? I'm not sure how the sanctity of the course is upheld as sailors race " +
                "around the place.",
        )
        chatNpc(
            neutral,
            "I appreciate your concern, but you need not worry. Respect for the dead can be upheld in many ways. " +
                "All who take on the trial have my blessing to proceed as they wish.",
        )
        return back
    }

    private suspend fun Dialogue.barracudas(back: Menu): Menu {
        chatPlayer(neutral, "Who are the Barracudas?")
        chatNpc(
            neutral,
            "The organisation is a collection of like-minded individuals interested in furthering their own " +
                "expertise and knowledge of sailing.",
        )
        chatNpc(neutral, "We're open to all with the spirit and patience to learn this delicate and precise skill.")
        chatPlayer(neutral, "Can I become a Barracuda?")
        chatNpc(
            neutral,
            "Of course you can, but you'll have to prove yourself first. There are other trial masters like me " +
                "across the seas. You'll need to overcome our trials to earn your place among us.",
        )
        return back
    }

    private suspend fun Dialogue.bestBeOff(): Menu {
        chatPlayer(neutral, "I'd best be off.")
        return Menu.End
    }

    private suspend fun Dialogue.rewards(): Menu {
        chatPlayer(neutral, "Do I have any rewards to claim?")
        val lost = with(controls) { access.lostRewards(course) }
        if (lost.isEmpty() && controls.paintOwed(access.player) == 0) {
            chatNpc(neutral, "Sorry, but I don't have anything for you at the moment.")
            return Menu.Main
        }
        with(controls) {
            handBack(course, lost)
            handBackPaint(course)
        }
        return Menu.Main
    }

    companion object {
        const val SINGING = "   "
        const val ATTEMPT = "I'd like to attempt the Gwenith Glide."
        const val TELL_ME = "Can you tell me about the Gwenith Glide?"
        const val ON_LAND_START = "You need to be on a boat to take part in a Barracuda Trial."
    }
}

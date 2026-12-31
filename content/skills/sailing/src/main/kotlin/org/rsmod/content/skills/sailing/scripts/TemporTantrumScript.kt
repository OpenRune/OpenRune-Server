package org.rsmod.content.skills.sailing.scripts

import dev.openrune.types.MesAnimType
import jakarta.inject.Inject
import org.rsmod.api.game.process.GameLifecycle
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessLauncher
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onIfOverlayButton
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpc4
import org.rsmod.api.script.onPlayerLogin
import org.rsmod.api.script.onPlayerLogout
import org.rsmod.content.skills.sailing.BoatLeft
import org.rsmod.content.skills.sailing.CrewManagementClosed
import org.rsmod.content.skills.sailing.barracuda.BarracudaShips
import org.rsmod.content.skills.sailing.barracuda.BarracudaTrials
import org.rsmod.content.skills.sailing.barracuda.TemporHazards
import org.rsmod.content.skills.sailing.barracuda.TemporTantrum
import org.rsmod.content.skills.sailing.barracuda.TrialCourses
import org.rsmod.content.skills.sailing.barracuda.TrialIntroTours
import org.rsmod.content.skills.sailing.crew.Crew
import org.rsmod.content.skills.sailing.hazards.SeaRapids
import org.rsmod.content.skills.sailing.setVarbit
import org.rsmod.content.skills.sailing.varbit
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * The Tempor Tantrum's trial master, Rum-dashed Ralph, and the trial's controls (Wiki: Barracuda
 * `Selection.BarracudaTrials.js` and `Run.BarracudaTrials.js`, BSD-2-Clause, see
 * - Before Pandemonium he can't stop to talk. His first talk after it is his introduction, which
 *   unlocks his Start-trial and Start-previous-rank options; later talks open his menu.
 * - "I'd like to attempt the Tempor Tantrum." and Start-trial: the helm must be manned and no
 *   crewmates aboard ("Can you help me transfer my crew away?" opens the crew management, and the
 *   attempt again once it closes), then the rank selection (932). Start-previous-rank starts the
 *   last rank tried straight away. Ours: the Sailing level, skiff and part checks there.
 * - Collect-rum on the rum boat and Deliver-rum on Ralph's, from the player's own deck.
 * - The HUD's reset button: op1 a menu (restart, exit, stay), op2 an instant restart, op3 exit.
 * - Lost rank rewards are handed back; two whirlpool surprises after the first Shark rank.
 */
class TemporTantrumScript
@Inject
constructor(
    private val trials: BarracudaTrials,
    private val hazards: TemporHazards,
    private val ships: BarracudaShips,
    private val controls: TrialControls,
    private val tours: TrialIntroTours,
    private val objRepo: ObjRepository,
    private val launcher: ProtectedAccessLauncher,
) : PluginScript() {
    private var started = false
    private val course = TemporTantrum.COURSE

    override fun ScriptContext.startup() {
        TrialCourses.load()
        SeaRapids.load()
        onEvent<GameLifecycle.StartCycle> {
            if (!started) {
                started = true
                ships.spawnAll()
                hazards.spawnClouds()
            }
            trials.tick()
            hazards.tick()
        }
        onOpNpc1(TemporTantrum.MASTER_INTRO) { talk(it.npc) }
        onOpNpc1(TemporTantrum.MASTER_READY) { talk(it.npc) }
        onOpNpc3(TemporTantrum.MASTER_READY) { with(controls) { startTrial(course, previous = false) } }
        onOpNpc4(TemporTantrum.MASTER_READY) { with(controls) { startTrial(course, previous = true) } }

        onOpLoc1(TemporTantrum.COLLECT) {
            if (with(controls) { reach(TemporTantrum.RUM_BOAT.key) }) trials.collectRum(player)
        }
        onOpLoc1(TemporTantrum.DELIVER) {
            if (with(controls) { reach(TemporTantrum.RALPH.key) }) trials.deliverRum(player)
        }

        // The selection, the HUD and the crew clearing are every trial's.
        onIfModalButton(TrialControls.SELECTION_RANK) { with(controls) { chooseRank(it) } }
        onIfModalButton(TrialControls.SELECTION_REWARD) { with(controls) { examineReward(it) } }
        onIfOverlayButton(BarracudaTrials.HUD_RESET) { with(controls) { resetButton(it.op) } }

        onEvent<CrewManagementClosed> {
            val clearing = controls.takeClearing(player) ?: return@onEvent
            launcher.launch(player) {
                delay(1)
                with(controls) {
                    if (reachShip(clearing.masterShip)) {
                        attempt(clearing, previous = false, askEffects = false)
                    }
                }
            }
        }
        onEvent<BoatLeft> { trials.left(player) }
        onPlayerLogin { trials.login(player) }
        onPlayerLogout {
            trials.logout(player)
            controls.forget(player)
        }
        onIfClose(TrialControls.SELECTION) { /* Nothing to keep: the selection is drawn from the varps. */ }
    }

    private fun ProtectedAccess.reachNpc(): Boolean = with(controls) { reachShip(TemporTantrum.RALPH.key) }

    private fun ralph(): Npc? = ships.ship(TemporTantrum.RALPH.key)?.npcs?.firstOrNull()

    /* Talk-to */

    private enum class Menu {
        First,
        Main,
        More,
        Attempt,
        End,
    }

    private suspend fun ProtectedAccess.talk(npc: Npc) {
        if (!reachNpc()) {
            return
        }
        if (!Crew.pandemoniumDone(player)) {
            startDialogue(npc) { chatNpc(happy, "Ahoy there, sailor! Can't stop to talk right now, I'm afraid. You'll need to come back later.") }
            mes(PANDEMONIUM_NEEDED)
            return
        }
        var attempting = false
        startDialogue(npc) {
            var menu =
                if (!trials.introDone(player)) {
                    introduction()
                } else {
                    chatNpc(happy, "Ahoy there, sailor, and welcome to the Storm Tempor!")
                    Menu.Main
                }
            val first = menu == Menu.First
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
            attempt(previous = false)
        }
    }

    private suspend fun Dialogue.introduction(): Menu {
        chatNpc(happy, "Ahoy there, sailor, and welcome to the Storm Tempor!")
        chatPlayer(confused, "Welcome? This place doesn't look very welcoming to me.")
        chatNpc(
            happy,
            "What do you mean? We've got the fresh sea breeze, the spray of the ocean water, a supply of the " +
                "finest rum around, and one of the fiercest storms in Gielinor to contend with.",
        )
        chatNpc(happy, "What's not to love?")
        chatPlayer(neutral, "Yeah, it's contending with that storm that worries me.")
        chatNpc(
            neutral,
            "Aye, it's true that the storm's bested many a sailor around these parts. Still, that's what makes " +
                "things so exciting! We Barracudas live for the rush, and we trust that our skills will save us " +
                "from a trip to the locker.",
        )
        chatPlayer(confused, "But why? Could you not just take the safer route around the storm?")
        chatNpc(
            neutral,
            "Well, you see, there's value in sailors with skills like ours. Most common folk would think like you " +
                "and avoid the storm, but that takes time, and as them merchants say, 'time is money.'",
        )
        chatNpc(
            happy,
            "But that's where we come in! Those merchant folk sail up to the south end of the storm, drop off " +
                "their shipments to one of our boats down there and we make sure it gets up to the Pandemonium!",
        )
        chatPlayer(neutral, "I see. That does make sense, but what's in it for you guys?")
        chatNpc(
            happy,
            "Why, the thrill of the sport! Sailing isn't just about going places, it's about mastery of the boat, " +
                "the pull of the sails, the feeling of the helm in your hand and the taste of rum in your mouth!",
        )
        chatPlayer(confused, "Sailing as a sport? How does that work? What are the rules?")
        chatNpc(
            happy,
            "Fancy getting involved, do you? Well, we Barracudas have trials set up all across the sea where you " +
                "can test your mettle against the clock. I'm in charge of this here trial, the Tempor Tantrum.",
        )
        tours.begin(access.player, TemporTantrum.COURSE)
        tourNpc(
            neutral,
            "The objective of this trial is to collect rum shipments and bring them here. To do so, work your way " +
                "around Tempoross Cove, towards our boat to the south.",
        )
        rules()
        tours.finish(access.player)
        trials.finishIntro(access.player)
        if (access.player.statBase(TemporTantrum.SAILING_STAT) < TemporTantrum.LEVEL) {
            chatNpc(
                neutral,
                "That said, with your Sailing experience I'd suggest sailing elsewhere for now and coming back " +
                    "when you've learned a thing or two.",
            )
            chatPlayer(neutral, "Thanks for the advice, I'll bear that in mind.")
            return Menu.End
        }
        chatPlayer(neutral, "I see. Do you have any tips or tricks for me?")
        tips()
        return Menu.First
    }

    /** A master's course line, which moves the intro tour along ([TrialIntroTours]). */
    private suspend fun Dialogue.tourNpc(mesanim: MesAnimType, text: String) {
        tours.line(access.player, text)
        chatNpc(mesanim, text)
    }

    /** From "While you're out there..." to the ranks, as the introduction and "Can you tell me..." have it. */
    private suspend fun Dialogue.rules() {
        tourNpc(
            neutral,
            "While you're out there, keep an eye out for any lost supplies. You'll need to collect all of them to " +
                "complete the trial.",
        )
        tourNpc(
            happy,
            "Sailing over rapids will give you a burst of speed! Try to go over as many as you can. The more " +
                "rapids you go through in quick succession, the faster you'll go!",
        )
        tourNpc(
            neutral,
            "The storm isn't going to make it easy for you. Those storm clouds are a nasty piece of work and " +
                "they'll slow your boat down if they hit you.",
        )
        tourNpc(
            neutral,
            "Keep a close eye on them. If they are growing in size, that means they are about to strike. However, " +
                "don't let your guard down once they do, as they always strike twice!",
        )
        tourNpc(
            neutral,
            "As you make your way around, don't forget your objective. You need to keep picking up lost supplies " +
                "on route to our southern boat.",
        )
        tourNpc(neutral, "Once you reach the boat, collect a shipment of rum from it and then make your way back here.")
        tourNpc(
            neutral,
            "Make sure you come back the opposite side of Tempoross Cove to the way you went, otherwise you're " +
                "going to end up missing some lost supplies.",
        )
        tourNpc(
            happy,
            "If you can deliver all the rum shipments and collect all the lost supplies in the time given, you'll " +
                "be awarded a Barracuda rank!",
        )
        tourNpc(neutral, "Each trial has three ranks: Swordfish, Shark or Marlin. Each rank is harder than the last.")
        tourNpc(
            neutral,
            "For this trial, you'll be asked to fetch additional rum shipments and collect even more lost supplies " +
                "as the rank increases.",
        )
        tourNpc(
            neutral,
            "You can't attempt the next rank until you beat the one before it. You can also try unranked if you'd " +
                "like to warm up beforehand.",
        )
    }

    private suspend fun Dialogue.tips() {
        chatNpc(happy, "Sure do, sailor!")
        chatNpc(
            neutral,
            "First up, you're going to need a boat with at least an oak mast built in order to withstand the " +
                "storm. Your boat's as good as a goner without that.",
        )
        chatNpc(
            neutral,
            "Second, your boat will also need to have at least an iron helm to withstand the rapids, but provided " +
                "you can withstand them, they'll provide a burst of speed to your boat.",
        )
        chatNpc(neutral, "Third, avoid them lightning clouds! Even with a strong mast they'll still slow you down.")
        chatNpc(
            happy,
            "Fourth, keep your sails trimmed to gain even more speed. This aint no shipwreck salvaging. Go fast or " +
                "go home!",
        )
        chatNpc(
            neutral,
            "Finally, watch out for those rocks. Hitting them will kill all of your boats momentum immediately.",
        )
        chatPlayer(neutral, "Thanks for the advice. I'll bear that in mind.")
    }

    /** The first talk's menu, after the tips. */
    private suspend fun Dialogue.firstMenu(): Menu {
        val pick =
            choice5(
                "I'd like to attempt the Tempor Tantrum.",
                0,
                "Can you tell me about the Tempor Tantrum?",
                1,
                "Who are you?",
                2,
                "Who are the Barracudas?",
                3,
                "I'd best be off.",
                4,
            )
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
                "I'd like to attempt the Tempor Tantrum.",
                0,
                "Can you tell me about the Tempor Tantrum?",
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
        val pick =
            choice4("Who are you?", 0, "Who are the Barracudas?", 1, "I'd best be off.", 2, "Previous options...", 3)
        return when (pick) {
            0 -> whoAreYou(back)
            1 -> barracudas(back)
            2 -> bestBeOff()
            else -> back
        }
    }

    private suspend fun Dialogue.attemptLine(): Menu {
        chatPlayer(neutral, "I'd like to attempt the Tempor Tantrum.")
        return Menu.Attempt
    }

    private suspend fun Dialogue.tellMe(back: Menu): Menu {
        chatPlayer(neutral, "Can you tell me about the Tempor Tantrum?")
        chatNpc(
            neutral,
            "Well, you see, there's value in sailors with skills like ours. Most common folk would avoid the storm, " +
                "but that takes time, and as them merchants say, 'time is money.'",
        )
        chatNpc(
            happy,
            "That's where we come in! Those merchant folk sail up to the south end of the storm, drop off their " +
                "shipments to one of our boats down there and we make sure it gets up to the Pandemonium!",
        )
        chatPlayer(neutral, "And what do I need to do during the trial?")
        chatNpc(
            neutral,
            "The objective of this trial is to collect rum shipments and bring them here. To do so, work your way " +
                "around Tempoross Cove, towards our boat to the south.",
        )
        rules()
        return back
    }

    private suspend fun Dialogue.whoAreYou(back: Menu): Menu {
        chatPlayer(neutral, "Who are you?")
        chatNpc(
            happy,
            "The name's Ralph, Rum-Dashed Ralph. I'm a trial master for the Barracudas and I've been tasked with " +
                "overseeing our operation over here by Storm Tempor.",
        )
        chatPlayer(neutral, "Are there any benefits to being a trial master?")
        chatNpc(
            happy,
            "Plenty! Nothing brings a smile to my face quite like seeing a young budding sailor work at their " +
                "skills and prove themselves capable of overcoming the storm.",
        )
        chatNpc(laugh, "Not to mention, the free rum recovered while doing the trial doesn't go amiss either!")
        chatPlayer(confused, "What about those that fail?")
        chatNpc(neutral, "I wish them a safe journey to the locker.")
        return back
    }

    private suspend fun Dialogue.barracudas(back: Menu): Menu {
        chatPlayer(neutral, "Who are the Barracudas?")
        chatNpc(
            happy,
            "We're only the fastest, most competent, most skilled and good looking sailors to sail the seas! Our " +
                "motto is 'Anyone from anywhere as long as they can sail.'",
        )
        chatNpc(
            neutral,
            "Our goal is to work together and teach anyone willing the skills required to be a master sailor " +
                "capable of overcoming anything.",
        )
        chatPlayer(neutral, "Can I become a Barracuda?")
        chatNpc(
            laugh,
            "Haha! That's the spirit! Of course you can, but only once you prove yourself in our trials. There's a " +
                "bunch of trial masters like me scattered across the seas. Best our trials and earn your spot in " +
                "our ranks.",
        )
        return back
    }

    private suspend fun Dialogue.bestBeOff(): Menu {
        chatPlayer(neutral, "I'd best be off.")
        return Menu.End
    }

    /* Rewards */

    private fun whirlpoolDue(player: Player): Boolean =
        trials.rankBeaten(player, SHARK) && player.varbit(BarracudaTrials.VARBIT_WHIRLPOOL) == 0

    private suspend fun Dialogue.rewards(): Menu {
        chatPlayer(neutral, "Do I have any rewards to claim?")
        val player = access.player
        if (whirlpoolDue(player)) {
            chatNpc(
                happy,
                "Woah, look at you go out there! You really surprised me with your mastery! A shark rank well earned.",
            )
            chatPlayer(happy, "Thanks! I wasn't sure I was going to make it in time.")
            chatNpc(
                happy,
                "It's not often I see a sailor come through here with such promise. Here, I'll treat you to a drink " +
                    "on me. My speciality, the whirlpool surprise!",
            )
            chatNpc(
                laugh,
                "It's made from rum, fresh bananas, more rum, some sugar cane, and here's the surprise... even more rum!",
            )
            player.setVarbit(BarracudaTrials.VARBIT_WHIRLPOOL, 1)
            access.invAddOrDrop(objRepo, WHIRLPOOL_SURPRISE, 2)
            mesbox("Ralph hands you two glasses of alcohol from below the deck of his boat.")
            chatNpc(
                happy,
                "If you fancy some more, have a word with Steve Beanie over at the Pandemonium. I'll send word to let " +
                    "you have access to his premium selection, for a price of course.",
            )
            chatPlayer(happy, "Thanks! Do I have any more rewards to claim?")
        }
        val lost = with(controls) { access.lostRewards(course) }
        val owedCoupons = controls.couponOwed(access.player)
        if (lost.isEmpty() && controls.paintOwed(access.player) == 0 && owedCoupons == 0) {
            chatNpc(neutral, "Sorry, but I don't have anything for you at the moment.")
            return Menu.Main
        }
        with(controls) {
            handBack(course, lost)
            handBackPaint(course)
            handBackCoupons(course)
        }
        if (controls.paintOwed(access.player) > 0 || controls.couponOwed(access.player) > 0) {
            return Menu.Main
        }
        chatNpc(happy, "That's everything I have for you. Good luck in future trials!")
        return Menu.Main
    }

    /** "I'd like to attempt the Tempor Tantrum." */
    private suspend fun ProtectedAccess.attempt(previous: Boolean) {
        with(controls) { attempt(course, previous) }
    }

    companion object {
        const val PANDEMONIUM_NEEDED = "You need to complete the Pandemonium quest to fully access the Sailing skill."
        const val WHIRLPOOL_SURPRISE = "obj.whirlpool_surprise"
        const val SHARK = 2
    }
}

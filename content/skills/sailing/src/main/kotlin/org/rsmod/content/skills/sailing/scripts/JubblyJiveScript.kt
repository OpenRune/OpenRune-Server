package org.rsmod.content.skills.sailing.scripts

import dev.openrune.types.MesAnimType
import dev.openrune.types.MoveRestrict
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
import org.rsmod.content.skills.sailing.SailingBoats
import org.rsmod.content.skills.sailing.barracuda.BarracudaShips
import org.rsmod.content.skills.sailing.barracuda.BarracudaTrials
import org.rsmod.content.skills.sailing.barracuda.JubblyJive
import org.rsmod.content.skills.sailing.barracuda.JubblyMechanic
import org.rsmod.content.skills.sailing.barracuda.TemporTantrum
import org.rsmod.content.skills.sailing.barracuda.TrialIntroTours
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * The Jubbly Jive's trial master Gurtob and his assistant Ros, at Backwater (Wiki: Jubbly Jive,
 * - From land: "The ogre on the boat is talking far too loudly for either of the occupants to hear
 *   you."; Start-trial from land: "You need to be on a boat to take part in a Barracuda Trial."
 * - The first talk is Gurtob's and Ros's introduction (Ros explains it in non-Gurtob terms), which
 *   unlocks Start-trial and Start-previous-rank; under 55 Sailing it stops at "Weak creature needs
 *   more boatsie skills first." Later talks open the menu, with Gurtob's tips and lost rewards.
 * - Collect-from on the toad pile and Launch-toad-at on the outcrops ([JubblyMechanic]).
 * - Ros steps between her two tiles on the boat every 8 ticks.
 */
class JubblyJiveScript
@Inject
constructor(
    private val trials: BarracudaTrials,
    private val jubbly: JubblyMechanic,
    private val ships: BarracudaShips,
    private val boats: SailingBoats,
    private val controls: TrialControls,
    private val tours: TrialIntroTours,
    private val clock: MapClock,
) : PluginScript() {
    private val course = JubblyJive.COURSE
    private var rosTile = 0

    override fun ScriptContext.startup() {
        onEvent<GameLifecycle.StartCycle> { pace() }
        onOpNpc1(JubblyJive.MASTER_INTRO) { talk(it.npc) }
        onOpNpc1(JubblyJive.MASTER_READY) { talk(it.npc) }
        onOpNpc1(JubblyJive.ROS_TALK) { talk(gurtob() ?: it.npc) }
        onOpNpc3(JubblyJive.MASTER_READY) { startTrial(previous = false) }
        onOpNpc4(JubblyJive.MASTER_READY) { startTrial(previous = true) }

        onOpLoc1(JubblyJive.TOADS) {
            if (with(controls) { reach(JubblyJive.TOAD_BOAT.key) }) jubbly.collect(player)
        }
        for ((n, pillar) in JubblyJive.PILLARS.withIndex()) {
            onOpLoc1(pillar.loc.removeSuffix("_parent")) {
                if (with(controls) { reachTile(pillar.click, JubblyMechanic.THROW_REACH) }) jubbly.throwToad(player, n)
            }
        }
    }

    /* Ros paces her deck. */

    private fun pace() {
        if (clock.cycle % JubblyJive.ROS_STEP_TICKS != 0) {
            return
        }
        val ship = ships.ship(JubblyJive.GURTOB.key) ?: return
        val ros = ship.npcs.getOrNull(1) ?: return
        if (!ros.isSlotAssigned) {
            return
        }
        rosTile = (rosTile + 1) % JubblyJive.ROS_TILES.size
        val tile = JubblyJive.ROS_TILES[rosTile]
        // The deck is the boat's own template, which nothing walks across but its crew.
        ros.moveRestrict = MoveRestrict.NoClip
        ros.walk(ship.deck(tile.x, tile.z))
    }

    private fun gurtob(): Npc? = controls.master(course)

    private fun ros(): Npc? = controls.speaker(course)

    private fun ProtectedAccess.onLand(): Boolean = boats.boatAboard(player) == null

    /* Start-trial */

    private suspend fun ProtectedAccess.startTrial(previous: Boolean) {
        if (onLand()) {
            val ros = ros()
            if (ros != null) startDialogue(ros) { chatNpc(neutral, ON_LAND_START) } else mes(ON_LAND_START)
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
        if (onLand()) {
            mes(ON_LAND)
            return
        }
        if (!with(controls) { reachShip(JubblyJive.GURTOB.key) }) {
            return
        }
        var attempting = false
        startDialogue(npc) {
            chatNpc(neutral, "Look, here come 'nother wan'be jubbly chaser.")
            ros(happy, "Be nice, Gurt, or you'll scare off another one!")
            var menu = if (!trials.introDone(player, course)) introduction() else Menu.Main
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
            with(controls) { attempt(course, previous = false) }
        }
    }

    private suspend fun Dialogue.ros(mesanim: MesAnimType, text: String) {
        // A course line moves the intro tour along ([TrialIntroTours]).
        tours.line(access.player, text)
        chatNpcSpecific(ROS, JubblyJive.ROS_TALK, mesanim, text)
    }

    private suspend fun Dialogue.introduction(): Menu {
        chatPlayer(confused, "Another what? What are you two doing here?")
        chatNpc(
            neutral,
            "Me's big boss of of dis boatsie skill test. Call it Jubbly Jive. Only best wiv boatsies can hunt da " +
                "jubblies.",
        )
        chatNpc(happy, "Gurtob is da bestest jubbly hunter in all of da seas. No one surpass Gurtob.")
        chatPlayer(confused, "Boatsies? Jubblies? Skill test? What's going on here.")
        ros(neutral, "I'll take it from here, Gurt.")
        ros(
            neutral,
            "Dis... Sorry, this corner of the Shrouded Ocean is where we Barracudas like to challenge ourselves to a " +
                "fun Barracuda Trial called the Jubbly Jive.",
        )
        ros(
            neutral,
            "While he may not look it, Gurtob here is actually an expert sailor and trial master for the Barracudas.",
        )
        chatPlayer(confused, "An ogre is a trial master for the Barracudas? That's surprising.")
        ros(
            happy,
            "Not at all! He may be rough around the edges and difficult to understand at times, but he's a " +
                "fantastic sailor and that's the only thing us Barracudas care about.",
        )
        chatPlayer(neutral, "I see. So what do I do here? What's the challenge?")
        chatNpc(
            neutral,
            "Creatures talk... talk... long. Go da fastest, grab da toadies, throw da toadies, trick da jubblies, eat " +
                "da jubblies. Dat's it.",
        )
        chatPlayer(confused, "I'm not sure I follow.")
        trials.finishIntro(access.player, course)
        if (access.player.statBase(TemporTantrum.SAILING_STAT) < course.level) {
            chatNpc(neutral, "Weak creature needs more boatsie skills first.")
            ros(
                neutral,
                "Yes, you'd probably benefit from testing your sailing skills elsewhere before attempting this trial.",
            )
            chatPlayer(neutral, "Thanks for the advice. I'll bear that in mind.")
            access.mes("You require a Sailing level of ${course.level} to take on the ${course.name}.")
            return Menu.End
        }
        tours.begin(access.player, course)
        goal()
        rules()
        tours.finish(access.player)
        chatNpc(
            neutral,
            "See, is like Gurtob said so. Go da fastest, grab da toadies, throw da toadies, trick da jubblies, eat da " +
                "jubblies. Dat's it.",
        )
        chatPlayer(neutral, "I see. Do you have any tips or tricks for me?")
        tips()
        return Menu.First
    }

    private suspend fun Dialogue.goal() {
        ros(
            neutral,
            "The goal of this trial is to use balloon toads to lure jubblies. First up, you'll want to sail west to " +
                "collect da... sorry, collect the balloon toads from a boat of ours.",
        )
    }

    /** From "On your way..." to the ranks, as the introduction and "Can you tell me..." have it. */
    private suspend fun Dialogue.rules() {
        ros(
            neutral,
            "On your way, keep an eye out for any lost supplies. You'll need to collect all of them to complete the " +
                "trial.",
        )
        ros(
            happy,
            "Sailing over rapids will give you a burst of speed! Try to go over as many as you can. The more rapids " +
                "you go through in quick succession, the faster you'll go!",
        )
        ros(
            neutral,
            "As you continue sailing west, keep an eye out for the jubblies. Remembering where they are will help " +
                "you later in the trial. They tend to be perched on top of rocky outcrops or trees growing out of " +
                "the water.",
        )
        ros(
            neutral,
            "The total number of them will depend on the rank you're going for. They're also fairly consistent, so " +
                "your experience should be the same during each trial attempt.",
        )
        ros(
            neutral,
            "Once you've sailed far enough west, you should be able to spot the boat where you can collect the " +
                "balloon toads from. The maximum amount you can collect depends on the rank you're going for.",
        )
        ros(
            neutral,
            "Once you've collected some balloon toads, you'll want to start sailing back this way so you can begin " +
                "luring the jubblies.",
        )
        ros(
            neutral,
            "As you sail, watch out for the extra thick stagnant patches of water. They'll slow down any boat, so " +
                "do your best to avoid them.",
        )
        ros(
            neutral,
            "As you keep making your way back, you'll want to start luring the jubblies back with you. The goal is " +
                "to lure all of them back to us here.",
        )
        ros(
            neutral,
            "To lure a jubbly, look out for empty outcrops similar to the ones they like to perch on. If you throw a " +
                "balloon toad at one of these outcrops, a nearby jubbly will move to it.",
        )
        ros(
            neutral,
            "It's worth noting that jubblies will only travel to the closest outcrop to them, so you'll need to lure " +
                "them one outcrop at a time. Make sure to keep track of where you've thrown toads and where the " +
                "jubblies started.",
        )
        ros(
            happy,
            "When attempting higher ranks, you may want to set up balloon toads at multiple outcrops ahead of time!",
        )
        ros(
            neutral,
            "While the jubblies are important, don't forget to keep collecting the lost supplies as you come back " +
                "as well.",
        )
        ros(
            happy,
            "If you can lure all the jubblies and collect all the lost supplies in the time given, you'll be awarded " +
                "a Barracuda rank! Each trial has three ranks: Swordfish, Shark or Marlin. Each rank is harder than " +
                "the last.",
        )
        ros(
            neutral,
            "For this trial, you'll be asked to lure additional jubblies and collect even more lost supplies as the " +
                "rank increases.",
        )
        ros(
            neutral,
            "You can't attempt the next rank until you beat the one before it. You can also try unranked if you'd " +
                "like to warm up beforehand.",
        )
    }

    private suspend fun Dialogue.tips() {
        ros(happy, "Of course!")
        ros(
            neutral,
            "First up, you're going to need a boat with at least a mithril helm in order to withstand the strong " +
                "rapids here, but don't forget, provided you can withstand them, they'll give you a burst of speed!",
        )
        ros(
            neutral,
            "Secondly, you really want to try to avoid the fetid pools around us. They won't harm you or your boat, " +
                "but they will completely kill all momentum you've built up.",
        )
        ros(
            neutral,
            "The only way to get across them is by using a wind catcher, but even then the timing is tricky, so we " +
                "only give those out to sailors who have achieved at least Shark rank here.",
        )
        ros(
            neutral,
            "Thirdly, trim your sails frequently to build up even more speed, but be careful! While it's important " +
                "to go fast, doing so can make it harder to navigate around the fetid pools.",
        )
        ros(
            neutral,
            "If I were you, I'd consider briefly lowering your speed for those tricky turns to avoid getting your " +
                "boat stuck.",
        )
        chatNpc(laugh, "Hah! Gurtob sail never go down. Only go fastest.")
        ros(
            neutral,
            "Finally, and you probably don't need to be told, but watch out for those rocks, hitting them will put " +
                "a stop to all of your momentum, just like the pools.",
        )
        chatPlayer(neutral, "Thanks for the advice. I'll bear that in mind.")
    }

    private suspend fun Dialogue.firstMenu(): Menu {
        val pick =
            choice5(
                ATTEMPT,
                0,
                TELL_ME,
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
        chatNpc(happy, "Dis wat Gurtob best at! Dancin' wif da jubblies.")
        ros(
            neutral,
            "He's right, you know. Whilst exploring the ocean, a group of Barracudas saw Gurtob 'sailing' around this " +
                "place on what could barely be described as a boat, hunting jubblies.",
        )
        chatNpc(
            neutral,
            "Dey join in and try steal Gurtob jub jubs! But creatures nice and give Gurtob strong boatsie. Now Gurtob " +
                "friends.",
        )
        ros(
            happy,
            "Gurtob friends indeed! When the Barracudas tried it themselves, they realised how much fun it was " +
                "sailing around these tight spaces. They worked with Gurtob to design this trial!",
        )
        chatNpc(
            neutral,
            "Gurtob make bestest trial back then! Now yous little creatures make it easier, but me think it still best.",
        )
        ros(
            neutral,
            "It's true that some claim the trial is easier now than before due to new pathways being carved through " +
                "the fetid pools. Still, don't let that fool you! The course is still a tricky one!",
        )
        chatPlayer(neutral, "So what do I need to do during the trial?")
        chatNpc(
            neutral,
            "Go da fastest, grab da toadies, throw da toadies, trick da jubblies, eat da jubblies. Dat's it.",
        )
        ros(neutral, "Let me explain it in non-Gurtob terms...")
        goal()
        rules()
        return back
    }

    private suspend fun Dialogue.whoAreYou(back: Menu): Menu {
        chatPlayer(neutral, "Who are you?")
        chatNpc(
            neutral,
            "Me's Gurtob. Da fastest jubbly hunter on boatsies and big boss of dis boatsie skill test.",
        )
        ros(
            happy,
            "And I'm Ros. I'm fairly new to the Barracudas and I help Gurtob out with managing this trial.",
        )
        ros(
            neutral,
            "He's not much of a speaker and is easily misunderstood, so I help translate and make sure that any up " +
                "and coming prospective Barracudas understand exactly what they need to do.",
        )
        chatPlayer(
            confused,
            "Why stay out here in this awful smelling place? Aren't there better places to be at sea?",
        )
        chatNpc(neutral, "Dis Gurtob home. Only funny smelly is you's scrawny creatures.")
        chatNpc(
            laugh,
            "Gurtob find funny when you's creatures gets stucks in bubbly watery. Gurtob also likes when you's " +
                "creatures bring da jubblies.",
        )
        chatPlayer(neutral, "I get what's in it for him, but what's in it for you, Ros?")
        ros(
            happy,
            "Well, after joining the Barracudas, I discovered a fascination for different cultures. This is just a " +
                "small step in my personal journey to understand more about the world!",
        )
        ros(laugh, "Plus da jubblies do taste good!")
        chatNpc(happy, "Da jubblies do taste da bestest.")
        return back
    }

    private suspend fun Dialogue.barracudas(back: Menu): Menu {
        chatPlayer(neutral, "Who are the Barracudas?")
        chatNpc(
            neutral,
            "Dey like da creatures which sound like da fishies but no taste like da fishes but fast like da fastest " +
                "fishies.",
        )
        chatPlayer(confused, "Erm...")
        ros(laugh, "Gurtob sure has a way with words!")
        ros(
            happy,
            "Us Barracudas are the fastest sailors across the entire ocean! Our motto is 'Anyone from anywhere as " +
                "long as they can sail.'",
        )
        ros(
            neutral,
            "We work together to help hone each other's skills and test our mettle through challenges called " +
                "Barracuda Trials.",
        )
        chatPlayer(neutral, "Can I become a Barracuda?")
        ros(
            happy,
            "Of course you can! There's a bunch of trial masters like Gurtob scattered across the seas. Best our " +
                "trials and earn your spot in our ranks.",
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
            chatNpc(neutral, "Gurtob no have re... rewa... prize for creature.")
            return Menu.Main
        }
        with(controls) {
            handBack(course, lost)
            handBackPaint(course)
        }
        if (controls.paintOwed(access.player) > 0) {
            return Menu.Main
        }
        chatNpc(neutral, "Das all re... rewa... prize Gurtob has for creature.")
        return Menu.Main
    }

    companion object {
        const val ROS = "Ros"
        const val ATTEMPT = "I'd like to attempt the Jubbly Jive."
        const val TELL_ME = "Can you tell me about the Jubbly Jive?"
        const val ON_LAND = "The ogre on the boat is talking far too loudly for either of the occupants to hear you."
        const val ON_LAND_START = "You need to be on a boat to take part in a Barracuda Trial."
    }
}

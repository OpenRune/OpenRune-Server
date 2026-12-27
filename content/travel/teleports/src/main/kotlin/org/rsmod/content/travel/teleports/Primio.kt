package org.rsmod.content.travel.teleports

import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Primio, the quetzal Regulus Cento keeps outside Varrock's eastern gate, and the pair that waits at
 * the Civitas illa Fortis landing site.
 *
 * Both pairs are multinpcs on [FIRST_TRAVEL], so nothing stands there until Children of the Sun is
 * finished. The bird is nameless until Regulus introduces it, and only grows a `Travel` op - as does
 * Regulus himself - once the escort to Fortis has been flown; the three steps are [INTRODUCED],
 * [TRAVELLED] and [SETTLED].
 */
class Primio : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.vmq2_quetzal_keeper_1op") { startDialogue(it.npc) { escortOffer() } }
        onOpNpc1("npc.vmq2_quetzal_keeper_2op") { startDialogue(it.npc) { travelOffer(FORTIS) } }
        onOpNpc1("npc.vmq2_quetzal_keeper_fortis") { startDialogue(it.npc) { travelOffer(VARROCK) } }
        onOpNpc3("npc.vmq2_quetzal_keeper_2op") { flyTo(FORTIS) }
        onOpNpc3("npc.vmq2_quetzal_keeper_fortis") { flyTo(VARROCK) }
        onOpNpc1("npc.vmq2_quetzal_op") { flyTo(FORTIS) }
        onOpNpc1("npc.vmq2_quetzal_fortis") { flyTo(VARROCK) }
    }

    private suspend fun ProtectedAccess.flyTo(destination: CoordGrid) {
        soundSynth(QUETZAL_WING_FLAP, loops = WING_FLAP_LOOPS, delay = WING_FLAP_DELAY)
        quetzalFlight(destination)
    }

    private suspend fun Dialogue.escortOffer() {
        if (access.vars[FIRST_TRAVEL] < INTRODUCED) {
            chatNpc(
                happy,
                "Nilsal, adventurer. The name is Regulus Cento, one of the quetzal keepers for " +
                    "the Royal Family of Varlamore.",
            )
            chatPlayer(confused, "Quetzal? What's a quetzal?")
            chatNpc(
                happy,
                "Well, just look here to my dear companion, Primio, and you'll have your answer. " +
                    "Varlamore is a large and diverse kingdom, but thanks to our quetzals, " +
                    "navigating it is as straightforward as can be.",
            )
            chatPlayer(happy, "Sounds exciting!")
            chatNpc(happy, "You're not wrong there. Nothing beats taking to the skies.")
            chatNpc(
                happy,
                "Speaking of which, Crown Prince Itzla Arkan has asked Primio and I to escort you " +
                    "to our capital city of Civitas illa Fortis, or Fortis as we prefer to call " +
                    "it. Is that something you'd be interested in?",
            )
            chatPlayer(happy, "Of course!")
            chatNpc(
                happy,
                "Excellent! Now, I know Prince Itzla is very keen to meet with you once we reach " +
                    "the capital, so he's sending the Tullus twins to greet you on arrival. I'll " +
                    "be sure to point them out to you once we're there.",
            )
            chatPlayer(happy, "Sounds good.")
            access.vars[FIRST_TRAVEL] = INTRODUCED
            chatNpc(happy, "So, ready for your first journey to Varlamore?")
        } else {
            chatNpc(happy, "Nilsal, adventurer. Are you ready for your first journey to Varlamore?")
        }

        val depart = choice2("Let's do it!", true, "There's something I need to do first.", false)
        if (!depart) {
            // UNVERIFIED: the refusal comes from the wiki transcript.
            chatPlayer(neutral, "There's something I need to do first.")
            chatNpc(happy, "Very well. I will wait for you here.")
            return
        }

        chatPlayer(happy, "Let's do it!")
        chatNpc(happy, "Kuani! We will depart at once.")
        escortToFortis()
    }

    /**
     * The escort flies two ticks slower than a `Travel` op and flaps a beat later, and Regulus picks
     * the conversation back up two ticks after the screen fades in.
     */
    private suspend fun Dialogue.escortToFortis() {
        access.ifCloseChat()
        access.fadeOverlay(0, 255, 0, 0, QUETZAL_FADE_CYCLES)
        delay()
        access.minimapHideMap()
        delay()
        access.soundSynth(QUETZAL_WING_FLAP, loops = WING_FLAP_LOOPS, delay = ESCORT_FLAP_DELAY)
        delay(ESCORT_FLIGHT_TICKS)
        access.telejump(FORTIS)
        delay()
        access.minimapReset()
        access.fadeOverlay(0, 0, 0, 255, QUETZAL_FADE_CYCLES)
        access.closeFadeOverlay(cycles = ESCORT_LANDED_TICKS)
        access.vars[FIRST_TRAVEL] = TRAVELLED
        delay(ESCORT_LANDED_TICKS)

        chatNpc(happy, "Well, here we are! Welcome to Fortis!")
        chatPlayer(happy, "It's beautiful!")
        chatNpc(
            happy,
            "I'm glad you think so! Now, I'm sure you're keen to get exploring, but Prince Itzla " +
                "is very keen to meet with you first.",
        )
        chatPlayer(quiz, "You mentioned he'd be sending some people to meet with me?")
        access.vars[FIRST_TRAVEL] = SETTLED
        chatNpc(
            happy,
            "Yes, the Tullus twins. That's them just to the west, by the stairs up to the palace. " +
                "Why don't you head on over and introduce yourself?",
        )
    }

    private suspend fun Dialogue.travelOffer(destination: CoordGrid) {
        if (destination == FORTIS) {
            chatNpc(happy, "Nilsal, adventurer. Do you wish to travel to Fortis?")
        } else {
            chatNpc(happy, "Nilsal, adventurer. Do you wish to return to Varrock?")
        }

        if (!choice2("Yes please.", true, "No thanks.", false)) {
            // UNVERIFIED: the refusal comes from the wiki transcript.
            chatPlayer(neutral, "No thanks.")
            chatNpc(happy, "Very well.")
            return
        }

        chatPlayer(happy, "Yes please.")
        chatNpc(happy, "Then we will depart at once.")
        access.ifCloseChat()
        access.flyTo(destination)
    }

    private companion object {
        private const val FIRST_TRAVEL = "varbit.vmq2_first_travel"

        private const val INTRODUCED = 2
        private const val TRAVELLED = 3
        private const val SETTLED = 4

        private const val WING_FLAP_LOOPS = 3
        private const val WING_FLAP_DELAY = 55
        private const val ESCORT_FLAP_DELAY = 25
        private const val ESCORT_FLIGHT_TICKS = 4
        private const val ESCORT_LANDED_TICKS = 2

        private val VARROCK = CoordGrid(3280, 3412)
        private val FORTIS = CoordGrid(1700, 3141)
    }
}

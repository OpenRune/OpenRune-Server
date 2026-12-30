package org.rsmod.content.quest.area.kourend.forsakentower

import jakarta.inject.Inject
import org.rsmod.api.combat.commons.CombatEffects
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLocU
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class Refinery
@Inject
constructor(private val quest: ForsakenTowerQuest, private val random: GameRandom) :
    PluginScript() {
    private var Player.refinery by intVarBit("varbit.lovaquest_refinery")
    private var Player.foundNotes by boolVarBit("varbit.lovaquest_foundnotes")

    override fun ScriptContext.startup() {
        onOpLoc1("loc.lovaquest_tower_shelves_notes") { searchCupboard() }
        onOpLoc1("loc.lovaquest_tower_fluid_table_op") { chooseFluid() }
        onOpLoc1("loc.lovaquest_tower_refinery_inspect") { inspect() }
        onOpLoc1("loc.lovaquest_tower_refinery_activate") {
            arriveDelay()
            activate()
        }
        onOpLoc1("loc.lovaquest_tower_refinery_cleanse") {
            arriveDelay()
            cleanse(FLUIDS.firstOrNull { it in inv })
        }
        for (fluid in FLUIDS) {
            onOpLocU("loc.lovaquest_tower_refinery_cleanse", fluid) {
                arriveDelay()
                cleanse(fluid)
            }
        }
        onOpHeld1(NOTES) { readNotes() }
    }

    private suspend fun ProtectedAccess.searchCupboard() {
        arriveDelay()
        if (player.refinery >= CLEANSED || NOTES in inv) {
            // UNVERIFIED: the message.
            mes("You search the cupboard but find nothing of interest.")
            return
        }
        if (!take(NOTES)) return
        player.foundNotes = true
        objbox(NOTES, zoom = 400, "There are some old notes in the cupboard. You take them.")
    }

    private fun ProtectedAccess.readNotes() {
        val (farLeft, left, middle, right, farRight) = fluidOrder(player.fluidOrder)
        val riddle =
            listOf(
                "$farLeft is directly left of $left.",
                "$left is next to $middle.",
                "$farRight is directly right of $right.",
                "$farLeft is opposite $farRight.",
            )
        showNote(riddle, firstLine = RIDDLE_LINE)
    }

    private suspend fun ProtectedAccess.chooseFluid() {
        arriveDelay()
        val choice = menu("Which would you like to take?", hotkeys = true, choices = TABLE)
        val fluid = FLUIDS.getOrNull(choice) ?: return
        if (!take(fluid)) return
        objbox(fluid, zoom = 400, "You take the fluid from the table.")
    }

    private suspend fun ProtectedAccess.inspect() {
        arriveDelay()
        player.refinery = INSPECTED
        mesbox("It's an old chemical refinery. It still seems to be in working order.")
        activate()
    }

    private suspend fun ProtectedAccess.activate() {
        if (!confirm("Activate the refinery?")) return
        if (player.refinery >= CLEANSED) {
            player.refinery = ACTIVATED
            quest.solvePuzzle(player)
            soundSynth("synth.found_gem")
            mesbox("You activate the refinery.")
            return
        }
        player.refinery = NEEDS_CLEANSING
        mesbox(
            "You attempt to activate the refinery but nothing happens. A warning on the control " +
                "panel reads 'Foreign objects detected, refinery must be cleansed'."
        )
        cleanse(FLUIDS.firstOrNull { it in inv })
    }

    private suspend fun ProtectedAccess.cleanse(fluid: String?) {
        if (!confirm("Cleanse the refinery?")) return
        if (fluid == null) {
            // UNVERIFIED: the message.
            mesbox("You don't have anything to cleanse the refinery with.")
            return
        }
        if (invDel(inv, fluid).failure) return
        if (FLUIDS.indexOf(fluid) != fluidOrder(player.fluidOrder).indexOf(CLEANSING_FLUID)) {
            pourWrongFluid(fluid)
            return
        }
        for (leftover in FLUIDS + NOTES) {
            invDel(inv, leftover, count = inv.count(leftover))
        }
        player.refinery = CLEANSED
        soundSynth("synth.liquid")
        objbox(
            fluid,
            zoom = 400,
            "You pour the fluid into the refinery. The warning on the control panel disappears.",
        )
        activate()
    }

    // UNVERIFIED: the damage roll, how strong the poison is and the message.
    private suspend fun ProtectedAccess.pourWrongFluid(fluid: String) {
        soundSynth("synth.liquid")
        takeInstantHit(HitType.Typeless, random.of(1..MAX_DAMAGE))
        CombatEffects.poison(player, POISON_DAMAGE)
        objbox(
            fluid,
            zoom = 400,
            "You pour the fluid into the refinery. It reacts violently and covers you in fumes.",
        )
    }

    private suspend fun ProtectedAccess.confirm(question: String): Boolean =
        choice2("Yes.", true, "No.", false, title = question)

    companion object {
        private const val INSPECTED = 1
        private const val NEEDS_CLEANSING = 2
        private const val CLEANSED = 3
        private const val ACTIVATED = 4

        private const val MAX_DAMAGE = 40
        private const val POISON_DAMAGE = 5
        private const val RIDDLE_LINE = 5
        private const val NOTES = "obj.lovaquest_fluid_note"
        private const val CLEANSING_FLUID = "Cleansing fluid"

        private val FLUIDS =
            listOf(
                "obj.lovaquest_cleansing_fluid_1",
                "obj.lovaquest_cleansing_fluid_2",
                "obj.lovaquest_cleansing_fluid_3",
                "obj.lovaquest_cleansing_fluid_4",
                "obj.lovaquest_cleansing_fluid_5",
            )

        private val TABLE =
            listOf(
                "Fluid 1 (Far Left)",
                "Fluid 2 (Middle Left)",
                "Fluid 3 (Middle)",
                "Fluid 4 (Middle Right)",
                "Fluid 5 (Far Right)",
                "(Cancel)",
            )

        private val FLUID_NAMES =
            listOf(
                CLEANSING_FLUID,
                "Hydrogen peroxide",
                "Sodium hydroxide",
                "Sulphuric acid",
                "Toadflax blend",
            )

        private const val FLUID_ORDERS = 120

        private var Player.fluidOrder by intVarp("varp.forsaken_tower_fluid_order")

        fun setUp(player: Player, random: GameRandom) {
            player.fluidOrder = random.of(0 until FLUID_ORDERS)
        }

        /** What stands on the table from left to right, for one of the [FLUID_ORDERS] numbers. */
        internal fun fluidOrder(number: Int): List<String> {
            val names = FLUID_NAMES.toMutableList()
            var rest = number
            return List(FLUID_NAMES.size) {
                val pick = rest % names.size
                rest /= names.size
                names.removeAt(pick)
            }
        }
    }
}

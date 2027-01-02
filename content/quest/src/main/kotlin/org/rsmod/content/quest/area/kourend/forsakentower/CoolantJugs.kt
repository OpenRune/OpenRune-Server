package org.rsmod.content.quest.area.kourend.forsakentower

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.config.constants
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.baseHitpointsLvl
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLocU
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.game.inv.isType
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.utils.bits.getBits
import org.rsmod.utils.bits.withBits
import org.rsmod.api.invtx.set

class CoolantJugs @Inject constructor(private val quest: ForsakenTowerQuest) : PluginScript() {
    private var Player.furnace by intVarBit("varbit.lovaquest_furnace")
    private var Player.foundJugs by boolVarBit("varbit.lovaquest_foundjugs")

    private val volumeBits =
        checkNotNull(ServerCacheManager.getVarObj("varobj.charges_16383")) { "varobj" }.bits

    override fun ScriptContext.startup() {
        onOpLoc1("loc.lovaquest_tower_shelves_jugs") { searchCupboard() }
        onOpLoc1("loc.lovaquest_tower_coolant_op") { fillJug() }
        onOpLoc1("loc.lovaquest_tower_coolant_furnace_op") { inspectContainer() }
        onOpLoc1("loc.lovaquest_tower_coolant_furnace_fill_op") { addToContainer() }
        onOpLoc1("loc.lovaquest_tower_furnace_unlit") { inspectFurnace() }
        onOpLoc1("loc.lovaquest_tower_furnace_unlit_light") { lightFurnace() }
        onOpLocU("loc.lovaquest_tower_furnace_unlit", TINDERBOX) { lightFurnace() }
        onOpLocU("loc.lovaquest_tower_furnace_unlit_light", TINDERBOX) { lightFurnace() }
        for (jug in Jug.entries) {
            onOpLocU("loc.lovaquest_tower_coolant_op", jug.obj) { offerFill(jug) }
            onOpLocU("loc.lovaquest_tower_coolant_furnace_op", jug.obj) { offerCoolant(jug) }
            onOpLocU("loc.lovaquest_tower_coolant_furnace_fill_op", jug.obj) { offerCoolant(jug) }
            onOpHeld4(jug.obj) { check(jug) }
            onOpHeldU(jug.obj) {
                val target = Jug.entries.firstOrNull { other -> other.obj == it.second.internalName }
                if (target == null || target == jug) mes(constants.dm_default) else pour(jug, target)
            }
        }
    }

    private suspend fun ProtectedAccess.searchCupboard() {
        arriveDelay()
        if (player.furnace >= COOLED) {
            // UNVERIFIED: the message.
            mes("You search the cupboard but find nothing of interest.")
            return
        }
        val jugs =
            choice4(
                "Take a 5-gallon jug.",
                listOf(Jug.Small),
                "Take an 8-gallon jug.",
                listOf(Jug.Large),
                "Take both.",
                Jug.entries,
                "Leave them.",
                emptyList(),
                title = "There are some coolant jugs in the cupboard.",
            )
        if (jugs.isEmpty()) return
        // UNVERIFIED: what the cupboard does for a player who already has a jug.
        if (jugs.any { it.obj in inv }) {
            mes("You already have a jug from the cupboard.")
            return
        }
        if (inv.freeSpace() < jugs.size) {
            mes(constants.dm_take_invspace)
            return
        }
        for (jug in jugs) {
            invAdd(inv, jug.obj)
        }
        player.foundJugs = true
        val names = jugs.joinToString(" and ") { "${it.article} ${it.label}" }
        val text = "You take $names from the cupboard."
        if (jugs.size == 1) {
            objbox(jugs.single().obj, zoom = 400, text)
        } else {
            doubleobjbox(Jug.Small.obj, 400, Jug.Large.obj, 400, text)
        }
    }

    private suspend fun ProtectedAccess.fillJug() {
        arriveDelay()
        val carried = Jug.entries.filter { it.obj in inv }
        when (carried.size) {
            // UNVERIFIED: the message.
            0 -> mes("You need a jug to hold the coolant.")
            1 -> offerFill(carried.single())
            else ->
                choice3(
                        "5-gallon jug.",
                        Jug.Small,
                        "8-gallon jug.",
                        Jug.Large,
                        "No.",
                        null,
                        title = "Would you like to fill a jug with coolant?",
                    )
                    ?.let { fill(it) }
        }
    }

    private suspend fun ProtectedAccess.offerFill(jug: Jug) {
        arriveDelay()
        if (confirm("Would you like to fill your ${jug.label} with coolant?")) fill(jug)
    }

    private suspend fun ProtectedAccess.fill(jug: Jug) {
        if (volume(jug) == jug.gallons) {
            // UNVERIFIED: the message.
            mes("Your ${jug.label} is already full.")
            return
        }
        if (!setVolume(jug, jug.gallons)) return
        anim("seq.human_pickuptable")
        soundSynth("synth.tap_fill")
        objbox(jug.obj, zoom = 400, "You fill up your ${jug.label}.")
    }

    private suspend fun ProtectedAccess.check(jug: Jug) {
        val volume = volume(jug)
        if (volume == 0) {
            objbox(jug.obj, zoom = 400, "This ${jug.label} is empty.")
            return
        }
        val empty =
            choice2(
                "Empty the jug.",
                true,
                "Do nothing.",
                false,
                title = "This ${jug.label} contains ${gallons(volume)} of coolant.",
            )
        if (!empty || !setVolume(jug, 0)) return
        soundSynth("synth.liquid")
        objbox(jug.obj, zoom = 400, "You empty the ${jug.label}.")
    }

    private suspend fun ProtectedAccess.pour(from: Jug, into: Jug) {
        val before = volume(into)
        val poured = minOf(volume(from), into.gallons - before)
        if (poured == 0) {
            // UNVERIFIED: the messages.
            val reason = if (volume(from) == 0) "${from.label} is empty" else "${into.label} is full"
            mes("Your $reason.")
            return
        }
        if (!confirm("Add ${gallons(poured)} of coolant to your ${into.label}?")) return
        val left = volume(from) - poured
        if (!setVolume(from, left) || !setVolume(into, before + poured)) return
        soundSynth("synth.liquid")
        val total = if (before == 0) "" else " It now contains ${gallons(before + poured)} of coolant."
        val rest = if (left == 0) "empty" else "with ${gallons(left)} of coolant"
        objbox(
            into.obj,
            zoom = 400,
            "You add ${gallons(poured)} of coolant to your ${into.label}.$total Your " +
                "${from.label} is left $rest.",
        )
    }

    // UNVERIFIED: the message.
    private suspend fun ProtectedAccess.inspectContainer() {
        arriveDelay()
        player.furnace = CONTAINER_INSPECTED
        mesbox("It's a container for furnace coolant. It needs exactly $REQUIRED gallons to be full.")
    }

    private suspend fun ProtectedAccess.addToContainer() {
        arriveDelay()
        val jug = Jug.entries.firstOrNull { it.obj in inv && volume(it) == REQUIRED }
        if (jug == null) tooMuchOrLittle() else offerCoolant(jug)
    }

    private suspend fun ProtectedAccess.offerCoolant(jug: Jug) {
        arriveDelay()
        player.furnace = CONTAINER_INSPECTED
        if (!confirm("Would you like to add your ${jug.label} to the container?")) return
        if (volume(jug) != REQUIRED) {
            tooMuchOrLittle()
            return
        }
        for (used in Jug.entries) {
            invDel(inv, used.obj, count = inv.count(used.obj))
        }
        player.furnace = COOLED
        anim("seq.human_pickuptable")
        soundSynth("synth.liquid")
        objbox(
            jug.obj,
            zoom = 400,
            "You add the required $REQUIRED gallons of coolant to the container.",
        )
    }

    // UNVERIFIED: the message.
    private suspend fun ProtectedAccess.tooMuchOrLittle() =
        mesbox("The container needs exactly $REQUIRED gallons of coolant.")

    // UNVERIFIED: the message.
    private suspend fun ProtectedAccess.inspectFurnace() {
        arriveDelay()
        player.furnace = FURNACE_INSPECTED
        mesbox("It's an old furnace. There's fuel in it, but its coolant container is empty.")
    }

    private suspend fun ProtectedAccess.lightFurnace() {
        arriveDelay()
        if (TINDERBOX !in inv) {
            // UNVERIFIED: the message.
            mes("You need a tinderbox to light the furnace.")
            return
        }
        if (!confirm("Light the furnace?")) return
        anim("seq.human_createfire")
        startDialogue { mesboxNp("You attempt to light the furnace...") }
        delay(LIGHT_TICKS)
        if (player.furnace < COOLED) {
            // UNVERIFIED: the message.
            takeInstantHit(HitType.Typeless, player.baseHitpointsLvl * 2 / 5)
            mesbox("Without any coolant, the furnace overheats and burns you.")
            return
        }
        player.furnace = LIT
        quest.solvePuzzle(player)
        soundSynth("synth.fire_lit")
        mesbox("You light the furnace.")
    }

    private suspend fun ProtectedAccess.confirm(question: String): Boolean =
        choice2("Yes.", true, "No.", false, title = question)

    private fun ProtectedAccess.volume(jug: Jug): Int =
        inv.firstOrNull { it.isType(jug.obj) }?.vars?.getBits(volumeBits) ?: 0

    private fun ProtectedAccess.setVolume(jug: Jug, volume: Int): Boolean {
        val slot = inv.indices.firstOrNull { inv[it].isType(jug.obj) } ?: return false
        val obj = checkNotNull(inv[slot])
        inv.set(slot, obj.copy(vars = obj.vars.withBits(volumeBits, volume)))
        return true
    }

    private fun gallons(count: Int): String = if (count == 1) "1 gallon" else "$count gallons"

    private enum class Jug(val obj: String, val gallons: Int, val article: String) {
        Small("obj.lovaquest_jug_small", 5, "a"),
        Large("obj.lovaquest_jug_large", 8, "an");

        val label: String = "$gallons-gallon jug"
    }

    private companion object {
        const val FURNACE_INSPECTED = 1
        const val CONTAINER_INSPECTED = 2
        const val COOLED = 3
        const val LIT = 4
        const val REQUIRED = 4
        const val LIGHT_TICKS = 4
        const val TINDERBOX = "obj.tinderbox"
    }
}

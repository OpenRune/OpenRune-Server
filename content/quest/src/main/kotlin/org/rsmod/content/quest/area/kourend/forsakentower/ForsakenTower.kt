package org.rsmod.content.quest.area.kourend.forsakentower

import jakarta.inject.Inject
import org.rsmod.api.config.constants
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpHeld1
import org.rsmod.api.script.onOpLoc1
import org.rsmod.content.quest.area.kourend.forsakentower.ForsakenTowerQuest.Companion.HAMMER
import org.rsmod.content.quest.area.kourend.forsakentower.ForsakenTowerQuest.Companion.STAGE_FIND_TOWER
import org.rsmod.content.quest.area.kourend.forsakentower.ForsakenTowerQuest.Companion.STAGE_HAMMER_TAKEN
import org.rsmod.content.quest.area.kourend.forsakentower.ForsakenTowerQuest.Companion.STAGE_IN_TOWER
import org.rsmod.content.quest.area.lumbridge.xmarksthespot.owns
import org.rsmod.content.quest.util.swingThrough
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class ForsakenTower
@Inject
constructor(private val quest: ForsakenTowerQuest, private val locRepo: LocRepository) :
    PluginScript() {
    private var Player.foundHammer by boolVarBit("varbit.lovaquest_foundhammer")
    private var Player.foundLetter by boolVarBit("varbit.lovaquest_hidden_note")

    override fun ScriptContext.startup() {
        onOpLoc1("loc.lovaquest_tower_entry_door") { enter(it.loc) }
        onOpLoc1("loc.lovaquest_tower_display_case_hammer_inspect") { inspectCase() }
        onOpLoc1("loc.lovaquest_tower_display_case_hammer_search") { takeHammer() }
        onOpLoc1("loc.lovaquest_tower_display_case_nohammer") { searchEmptyCase() }
        onOpLoc1("loc.lovaquest_tower_shelves_tinderbox") { takeTinderbox() }
        onOpLoc1("loc.lovaquest_tower_crate_note") { takeLetter() }
        onOpLoc1("loc.lovaquest_tower_crate") { findNothing("crate") }
        onOpLoc1("loc.lovaquest_tower_crates") { findNothing("crates") }
        onOpLoc1("loc.lovaquest_tower_shelves") { findNothing("cupboard") }
        onOpHeld1(LETTER) { showNote(LETTER_TEXT, firstLine = 1) }
    }

    private suspend fun ProtectedAccess.enter(door: BoundLocInfo) {
        arriveDelay()
        if (quest.stage(player) < STAGE_FIND_TOWER) {
            // UNVERIFIED: the message.
            mes("The door is locked.")
            return
        }
        quest.advance(player, STAGE_IN_TOWER)
        swingThrough(
            locRepo,
            door,
            "loc.lovaquest_tower_entry_door_open",
            sound = "synth.iron_door_open",
        )
    }

    private suspend fun ProtectedAccess.inspectCase() {
        arriveDelay()
        if (player.foundHammer) {
            ifOpenMainModal("interface.lovaquest_locks")
            return
        }
        player.foundHammer = true
        objbox(
            HAMMER,
            zoom = 400,
            "The display case is sealed. It contains an old ornate hammer made of some strange " +
                "metal. There's a strange panel beneath the display case with some symbols on it.",
        )
    }

    private suspend fun ProtectedAccess.takeHammer() {
        arriveDelay()
        if (!take(HAMMER)) return
        quest.advance(player, STAGE_HAMMER_TAKEN)
        soundSynth("synth.pick")
        objbox(
            HAMMER,
            zoom = 400,
            "The display case contains an old ornate hammer made of some strange metal. You take " +
                "it.",
        )
    }

    // UNVERIFIED: that a lost hammer is back in the display case.
    private suspend fun ProtectedAccess.searchEmptyCase() {
        if (quest.stage(player) == STAGE_HAMMER_TAKEN && !player.owns(HAMMER)) {
            takeHammer()
        } else {
            arriveDelay()
            mes("The display case is empty.")
        }
    }

    // UNVERIFIED: the messages of this cupboard.
    private suspend fun ProtectedAccess.takeTinderbox() {
        if (TINDERBOX in inv) {
            findNothing("cupboard")
            return
        }
        arriveDelay()
        if (!take(TINDERBOX)) return
        objbox(TINDERBOX, zoom = 400, "There is a tinderbox in the cupboard. You take it.")
    }

    // UNVERIFIED: the message when the letter is found.
    private suspend fun ProtectedAccess.takeLetter() {
        if (player.owns(LETTER)) {
            findNothing("crate")
            return
        }
        arriveDelay()
        if (!take(LETTER)) return
        player.foundLetter = true
        objbox(LETTER, zoom = 400, "There is an ancient letter in the crate. You take it.")
    }

    // UNVERIFIED: the message.
    private suspend fun ProtectedAccess.findNothing(name: String) {
        arriveDelay()
        mes("You search the $name but find nothing of interest.")
    }

    private companion object {
        const val TINDERBOX = "obj.tinderbox"
        const val LETTER = "obj.lovaquest_hidden_note"

        val LETTER_TEXT =
            listOf(
                "High Priest Nistirio",
                "",
                "Cautious of prying eyes, our lord has instructed me to",
                "investigate possible new locations for our experiments.",
                "One of the locations I have looked at is Dinh's Redoubt.",
                "While it has potential, the tower is too small for our",
                "needs. However, Dinh has left behind many useful pieces",
                "of equipment. I will have them transported to you at",
                "Quidamortem at once. Make sure they are kept safe.",
                "",
                "Xamphur",
            )
    }
}

internal fun ProtectedAccess.take(obj: String): Boolean {
    if (invAdd(inv, obj).success) return true
    mes(constants.dm_take_invspace)
    return false
}

internal fun ProtectedAccess.showNote(text: List<String>, firstLine: Int) {
    ifOpenMainModal("interface.note")
    for (line in 1..NOTE_LINES) {
        ifSetText("component.note:line$line", text.getOrElse(line - firstLine) { "" })
    }
}

private const val NOTE_LINES = 12

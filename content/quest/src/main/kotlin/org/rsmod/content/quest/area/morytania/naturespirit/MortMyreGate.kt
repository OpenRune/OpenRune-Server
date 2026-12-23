package org.rsmod.content.quest.area.morytania.naturespirit

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpNpc1
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.COMPLETE
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.ENTERED_SWAMP
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.STARTED
import org.rsmod.content.quest.util.swingDoubleThrough
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private var Player.warningCount by intVarBit("varbit.cws_warning_20")

/** Ulizius and the gate he guards, the way into the swamp from the north. */
class MortMyreGate
@Inject
constructor(
    private val quest: NatureSpirit,
    private val locRepo: LocRepository,
    private val npcRepo: NpcRepository,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.mortmyre_metalgateclosed_l") { useGate(it.loc) }
        onOpLoc1("loc.mortmyre_metalgateclosed_r") { useGate(it.loc) }
        onOpNpc1(ULIZIUS) { startDialogue(it.npc) { ulizius() } }

        onIfModalButton("component.cws_warning_20:warn1") {
            ifClose()
            enterSwamp()
        }
        onIfModalButton("component.cws_warning_20:warn2") { ifClose() }
        onIfModalButton("component.cws_warning_20:cws_toggle_button") { toggleWarning() }
    }

    private suspend fun ProtectedAccess.useGate(gate: BoundLocInfo) {
        arriveDelay()
        when {
            coords.z < GATE_Z -> leaveSwamp(gate)
            !quest.hasReached(player, STARTED) -> refuse()
            player.warningCount == WARNING_OFF -> enterSwamp()
            else -> showWarning()
        }
    }

    // UNVERIFIED: the wiki has the gate opened by the quest, but not what clicking it before says.
    private suspend fun ProtectedAccess.refuse() {
        startDialogue {
            chatNpcSpecific("Ulizius", ULIZIUS, neutral, NOT_WITHOUT_PERMISSION)
        }
    }

    private fun ProtectedAccess.showWarning() {
        val canToggle = player.warningCount == WARNING_TOGGLEABLE
        if (!canToggle) player.warningCount++
        ifOpenMainModal("interface.cws_warning_20")
        if (canToggle) ifSetHide("component.cws_warning_20:cws_warning_layer", hide = false)
    }

    private fun ProtectedAccess.toggleWarning() {
        if (player.warningCount == WARNING_OFF) {
            player.warningCount = WARNING_TOGGLEABLE
            mes("You have toggled this warning screen on. You will see this interface again.")
        } else if (player.warningCount == WARNING_TOGGLEABLE) {
            player.warningCount = WARNING_OFF
            mes(
                "You have toggled this warning screen off. You will not see this warning screen " +
                    "unless you speak to the Doomsayer in Lumbridge to turn it on again."
            )
        }
    }

    private suspend fun ProtectedAccess.enterSwamp() {
        if (coords.z < GATE_Z || coords.chebyshevDistance(LEFT_LEAF) > GATE_REACH) {
            return
        }
        val leaf = if (coords.x >= LEFT_LEAF.x) LEFT_LEAF else RIGHT_LEAF
        val gate = locRepo.findExact(leaf, LocShape.WallStraight) ?: return
        val type = ServerCacheManager.getObject(gate.id) ?: return
        mes("You walk into the gloomy atmosphere of Mort Myre.")
        quest.advance(player, STARTED..STARTED, ENTERED_SWAMP)
        swing(BoundLocInfo(gate, type))
    }

    private suspend fun ProtectedAccess.leaveSwamp(gate: BoundLocInfo) {
        mes("You skip gladly out of murky Mort Myre.")
        npcRepo
            .findAll(ZoneKey.from(coords), zoneRadius = 1)
            .firstOrNull { it.visType.gameval == ULIZIUS }
            ?.say("Oh my! You're still alive!")
        swing(gate)
    }

    private suspend fun ProtectedAccess.swing(gate: BoundLocInfo) {
        swingDoubleThrough(
            locRepo,
            left = locRepo.findExact(LEFT_LEAF, LocShape.WallStraight),
            leftOpen = "loc.inacmetalgateopenl",
            right = locRepo.findExact(RIGHT_LEAF, LocShape.WallStraight),
            rightOpen = "loc.inacmetalgateopenr",
            clicked = gate,
            sound = "synth.iron_door_open",
        )
    }

    private suspend fun Dialogue.ulizius() {
        chatPlayer(neutral, "Hello there.")
        chatNpc(
            worried,
            "What... Oh, don't creep up on me like that... I thought you were a Ghast!",
        )
        chatPlayer(quiz, "Can I go through the gate please?")
        when {
            quest.hasReached(player, COMPLETE) ->
                chatNpc(
                    happy,
                    "Yes of course my friend, you seem to be able to handle yourself with those " +
                        "ghasts really well.",
                )
            quest.hasReached(player, STARTED) -> {
                chatNpc(neutral, NOT_WITHOUT_PERMISSION)
                chatPlayer(neutral, "But I'm doing a quest for Drezel!")
                chatNpc(neutral, "Ok, on your way then!")
            }
            else -> {
                chatNpc(neutral, NOT_WITHOUT_PERMISSION)
                chatPlayer(quiz, "Where is Drezel?")
                chatNpc(
                    neutral,
                    "Oh, he's in the temple, just go back over the bridge, down the ladder and " +
                        "along the hallway, you can't miss him.",
                )
            }
        }
    }

    private companion object {
        const val ULIZIUS = "npc.mort_myre_gate_guard"

        val LEFT_LEAF = CoordGrid(3444, 3458)
        val RIGHT_LEAF = CoordGrid(3443, 3458)
        const val GATE_Z = 3458
        const val GATE_REACH = 2

        const val WARNING_TOGGLEABLE = 6
        const val WARNING_OFF = 7

        const val NOT_WITHOUT_PERMISSION =
            "Absolutely not! I've been given strict instructions not to let anyone through. It's " +
                "just too dangerous. No one gets in without Drezels say so!"
    }
}

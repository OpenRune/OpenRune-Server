package org.rsmod.content.areas.city.falador.npcs

import dev.openrune.util.Wearpos
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.ui.IfModalButton
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.script.onIfClose
import org.rsmod.api.script.onIfModalButton
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc4
import org.rsmod.api.script.onOpNpc5
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

enum class MakeoverType(
    val interfaceType: Int,
    val kitSlot: Int,
    val colourSlot: Int,
    val request: String,
    val brochure: String,
) {
    Hair(
        interfaceType = 0,
        kitSlot = 0,
        colourSlot = 0,
        request = "I'd like a haircut please.",
        brochure = "Please select the hairstyle you would like from this brochure. " +
            "I'll even throw in a free recolour.",
    ),
    FacialHair(
        interfaceType = 1,
        kitSlot = 1,
        colourSlot = 0,
        request = "I'd like a shave please.",
        brochure = "Please select the facial hair you would like from this brochure. " +
            "I'll even throw in a free recolour.",
    ),
    Shoes(
        interfaceType = 6,
        kitSlot = 6,
        colourSlot = 3,
        request = "I'd like to change my shoes.",
        brochure = "Just select the model you would like from this catalogue.",
    ),
}

class HairdresserScript : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1(HAIRDRESSER) { startDialogue(it.npc) { hairdresser() } }
        onOpNpc4(HAIRDRESSER) { openMakeover(MakeoverType.Hair) }
        onOpNpc5(HAIRDRESSER) { openMakeover(MakeoverType.FacialHair) }

        onIfModalButton("component.makeover:item_area") { previewStyle(it) }
        onIfModalButton("component.makeover:colours") { previewColour(it) }
        onIfModalButton("component.makeover:select") { applyStyle(close = false) }
        onIfModalButton("component.makeover:select_and_close") { applyStyle(close = true) }
        onIfClose("interface.makeover") { player.revertUnappliedStyle() }
    }

    private suspend fun Dialogue.hairdresser() {
        chatNpc(
            happy,
            "Good afternoon. In need of a haircut are we? Currently we're offering this service " +
                "for free!",
        )
        val type =
            choice3(
                MakeoverType.Hair.request,
                MakeoverType.Hair,
                MakeoverType.FacialHair.request,
                MakeoverType.FacialHair,
                "No thank you.",
                null,
                title = "Select an option",
            )
        if (type == null) {
            chatPlayer(neutral, "No thank you.")
            chatNpc(neutral, "Very well. Come back if you change your mind.")
            return
        }
        chatPlayer(happy, type.request)
        chatNpc(happy, type.brochure)
        if (hasHatOn()) {
            return
        }
        with(Makeover) { access.showMakeover(type) }
    }

    private suspend fun ProtectedAccess.openMakeover(type: MakeoverType) {
        startDialogue {
            if (!hasHatOn()) {
                with(Makeover) { access.showMakeover(type) }
            }
        }
    }

    private suspend fun Dialogue.hasHatOn(): Boolean {
        val hat = player.worn[Wearpos.Hat.slot] ?: return false
        objbox(hat, "You should take off your hat if you want to get a haircut!")
        return true
    }

    private fun ProtectedAccess.previewStyle(button: IfModalButton) {
        val type = player.activeMakeover() ?: return
        val style = Makeover.stylesFor(type).getOrNull(button.comsub / Makeover.SLOTS_PER_STYLE) ?: return
        vars["varp.makeover_hair"] = button.comsub - button.comsub % Makeover.SLOTS_PER_STYLE
        player.appearance.setIdentKit(type.kitSlot, style.kitFor(player))
    }

    private fun ProtectedAccess.previewColour(button: IfModalButton) {
        val type = player.activeMakeover() ?: return
        val colour = button.comsub / Makeover.SLOTS_PER_COLOUR
        vars["varp.makeover_colour"] = colour
        player.appearance.setColour(type.colourSlot, colour)
    }

    private fun ProtectedAccess.applyStyle(close: Boolean) {
        val type = player.activeMakeover() ?: return
        val appearance = player.appearance
        vars[Makeover.VAR_ORIGINAL_KIT] = appearance.identKitSnapshot()[type.kitSlot] + 1
        vars[Makeover.VAR_ORIGINAL_COLOUR] = appearance.coloursSnapshot()[type.colourSlot].toInt()
        val activity = if (type == MakeoverType.Shoes) "shoes_changed" else "haircut"
        publish(PlayerActivityEvent(player, activity))
        if (close) {
            ifClose()
        }
    }

    private fun Player.revertUnappliedStyle() {
        val type = activeMakeover() ?: return
        val kit = vars[Makeover.VAR_ORIGINAL_KIT] - 1
        if (kit >= 0) {
            appearance.setIdentKit(type.kitSlot, kit)
        }
        appearance.setColour(type.colourSlot, vars[Makeover.VAR_ORIGINAL_COLOUR])
        VarPlayerIntMapSetter.set(this, Makeover.VAR_ACTIVE, 0)
    }

    private fun Player.activeMakeover(): MakeoverType? {
        if (vars[Makeover.VAR_ACTIVE] == 0) {
            return null
        }
        val interfaceType = vars["varbit.makeover_interface_type"]
        return MakeoverType.entries.firstOrNull { it.interfaceType == interfaceType }
    }

    private companion object {
        const val HAIRDRESSER = "npc.hairdresser"
    }
}

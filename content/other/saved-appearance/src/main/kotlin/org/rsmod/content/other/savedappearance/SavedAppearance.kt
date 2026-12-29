package org.rsmod.content.other.savedappearance

import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.game.entity.Player

private var Player.lookStored: Boolean by boolVarBit("varbit.saved_look_stored")
private var Player.storedBodyType: Int by intVarBit("varbit.saved_look_body_type")

private val KIT_VARBITS =
    listOf(
        "varbit.saved_look_kit_head",
        "varbit.saved_look_kit_jaw",
        "varbit.saved_look_kit_torso",
        "varbit.saved_look_kit_arms",
        "varbit.saved_look_kit_hands",
        "varbit.saved_look_kit_legs",
        "varbit.saved_look_kit_feet",
    )

private val COLOUR_VARBITS =
    listOf(
        "varbit.saved_look_colour_hair",
        "varbit.saved_look_colour_torso",
        "varbit.saved_look_colour_legs",
        "varbit.saved_look_colour_feet",
        "varbit.saved_look_colour_skin",
    )

/** Call after every permanent change to the player's look; the look is not saved otherwise. */
fun Player.saveAppearance() {
    storedBodyType = appearance.bodyType
    for ((slot, kit) in appearance.identKitSnapshot().withIndex()) {
        VarPlayerIntMapSetter.set(this, KIT_VARBITS[slot], kit.toInt())
    }
    for ((slot, colour) in appearance.coloursSnapshot().withIndex()) {
        VarPlayerIntMapSetter.set(this, COLOUR_VARBITS[slot], colour.toInt())
    }
    lookStored = true
}

internal fun Player.restoreAppearance() {
    if (!lookStored) {
        return
    }
    appearance.bodyType = storedBodyType
    for ((slot, varbit) in KIT_VARBITS.withIndex()) {
        appearance.setIdentKit(slot, vars[varbit])
    }
    for ((slot, varbit) in COLOUR_VARBITS.withIndex()) {
        appearance.setColour(slot, vars[varbit])
    }
}

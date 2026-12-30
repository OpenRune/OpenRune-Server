package org.rsmod.content.quest.area.corsaircove

import dev.openrune.types.MesAnimType
import org.rsmod.api.player.dialogue.Dialogue

internal const val CURSED_OPENER = "I hear you've been cursed."

internal const val MET_ITHOI =
    "I've met him. He definitely thinks it's a curse, but wasn't able to say exactly what caused " +
        "it."

internal const val STILL_LOOKING = "I'm still looking into it."

internal suspend fun Dialogue.tooSickToChat() {
    chatNpc(sad, "Urgh...")
    mesbox("He looks too sick to chat.")
}

internal suspend fun Dialogue.tockChat(mood: MesAnimType, text: String) {
    chatNpcSpecific("Captain Tock", CAPTAIN_TOCK, mood, text)
}

internal val Dialogue.ladOrLass: String
    get() = if (access.isBodyTypeA()) "lad" else "lass"

internal const val CAPTAIN_TOCK = "npc.corsair_captain_1op"

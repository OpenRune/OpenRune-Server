package org.rsmod.content.skills.runecrafting.essence

import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.game.entity.Npc
import org.rsmod.map.CoordGrid

/** Has [wizard] send the player away. Tele Block doesn't stop him. */
suspend fun ProtectedAccess.teleportByWizard(
    wizard: Npc,
    dest: CoordGrid,
    words: String? = null,
    onArrival: () -> Unit = {},
) {
    wizard.anim("seq.human_teleport_other_casting")
    wizard.spotanim("spotanim.teleport_other_casting")
    if (words != null) wizard.say(words)
    soundSynth("synth.tele_other_cast")
    delay(2)
    anim("seq.human_teleport_other_impact")
    spotanim("spotanim.teleport_other_impact", height = 92)
    soundSynth("synth.teleport_all")
    delay(3)
    onArrival()
    telejump(dest, TeleportType.Exempt)
    resetAnim()
}

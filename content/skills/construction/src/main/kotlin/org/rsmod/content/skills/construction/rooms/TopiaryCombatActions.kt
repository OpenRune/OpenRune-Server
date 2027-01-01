package org.rsmod.content.skills.construction.rooms

import jakarta.inject.Inject
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.content.skills.construction.PohBossDisplays
import org.rsmod.content.skills.construction.PohInstance
import org.rsmod.content.skills.construction.PohTopiary
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class TopiaryCombatActions
@Inject
constructor(private val pohInstance: PohInstance, private val locRepo: LocRepository) :
    PluginScript() {

    override fun ScriptContext.startup() {
        val bushes = PohTopiary.shapes.mapNotNull { it.topiaryGameval } + PohTopiary.PLAIN_BUSH
        for (bush in bushes) {
            val id = PohLocResolver.requireLocId(bush, op = 4, action = "Clip topiary")
            onProtectedEvent<LocEvents.Op4>(id) { clip(it.loc) }
        }
    }

    private suspend fun ProtectedAccess.clip(bush: BoundLocInfo) {
        if (!pohInstance.isOwner(player)) {
            // UNVERIFIED: wording for guests
            mes("Only the house owner can do that.")
            return
        }
        if (SECATEURS.none { it in inv || it in player.worn }) {
            // UNVERIFIED: wording
            mes("You need a pair of secateurs to clip the bush.")
            return
        }
        val shapes = PohTopiary.shapes
        val labels =
            shapes.map {
                if (PohBossDisplays.hasDefeated(player, it)) it.name else "<str>${it.name}</str>"
            }
        // UNVERIFIED: menu title and the entry for a plain bush
        val picked = menu("Select a shape", hotkeys = true, choices = listOf("Bush") + labels)
        val shape = if (picked == 0) null else shapes.getOrNull(picked - 1) ?: return
        if (shape != null && !PohBossDisplays.hasDefeated(player, shape)) {
            // UNVERIFIED: wording
            mes("You need to defeat ${shape.name} before you can clip the bush into that shape.")
            return
        }
        // UNVERIFIED: animation and sound
        anim("seq.pruning_all")
        soundSynth("synth.farming_prune")
        PohTopiary.clip(player, shape)
        locRepo.change(bush, shape?.topiaryGameval ?: PohTopiary.PLAIN_BUSH, Int.MAX_VALUE)
    }

    private companion object {
        val SECATEURS = listOf("obj.secateurs", "obj.fairy_enchanted_secateurs")
    }
}

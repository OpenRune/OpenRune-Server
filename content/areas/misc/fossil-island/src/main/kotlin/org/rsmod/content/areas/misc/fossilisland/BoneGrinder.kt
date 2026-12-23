package org.rsmod.content.areas.misc.fossilisland

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onPlayerQueueWithArgs
import org.rsmod.api.table.FossilIslandFossilSizeRow
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The machine in the House on the Hill that grinds up enriched bones for Prayer experience. */
class BoneGrinder @Inject constructor(private val worldRepo: WorldRepository) : PluginScript() {
    private val bones: List<FossilIslandFossilSizeRow> by lazy {
        Fossils.sizes.filter { it.bone != null }
    }

    override fun ScriptContext.startup() {
        for (size in bones) {
            onOpLocU(GRINDER, checkNotNull(size.boneGameval)) {
                arriveDelay()
                feed(it.loc)
            }
        }
        onPlayerQueueWithArgs<BoundLocInfo>(GRIND_QUEUE) { grindAgain(it.args) }
    }

    private suspend fun ProtectedAccess.grindAgain(grinder: BoundLocInfo) {
        if (bones.none { checkNotNull(it.boneGameval) in inv }) {
            worldRepo.locAnim(grinder, "seq.fi_dkl_bone_machine_inactive")
            return
        }
        feed(grinder)
    }

    suspend fun ProtectedAccess.feed(grinder: BoundLocInfo) {
        val size = bones.firstOrNull { checkNotNull(it.boneGameval) in inv } ?: return
        mes("You feed the bone into the machine.")
        anim("seq.human_pickuptable")
        worldRepo.locAnim(grinder, "seq.fi_dkl_bone_machine_active")
        soundSynth("synth.curse_cast_and_fire")
        delay(1)
        if (invDel(inv, checkNotNull(size.boneGameval), 1).success) {
            statAdvance("stat.prayer", checkNotNull(size.boneXp).toDouble())
            vars["varbit.fossil_task_enriched_bone"] = 1
        }
        weakQueue(GRIND_QUEUE, 1, grinder)
    }

    private companion object {
        const val GRINDER = "loc.fossil_lab_bone_grinder"
        const val GRIND_QUEUE = "queue.fossil_bone_grinder"
    }
}

package org.rsmod.content.bosses.royaltitans

import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpHeld3
import org.rsmod.api.script.onOpHeldU
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class TwinflameStaffScript : PluginScript() {
    private val creation = TwinflameStaffCreation()

    override fun ScriptContext.startup() {
        onOpHeld3(TwinflameStaffRefs.STAFF) { inspect() }
        onOpHeldU(TwinflameStaffRefs.BATTLESTAFF, TwinflameStaffRefs.FIRE_CROWN) { create() }
        onOpHeldU(TwinflameStaffRefs.BATTLESTAFF, TwinflameStaffRefs.ICE_CROWN) { create() }
        onOpHeldU(TwinflameStaffRefs.FIRE_CROWN, TwinflameStaffRefs.ICE_CROWN) { create() }
    }

    private suspend fun ProtectedAccess.inspect() {
        objbox(TwinflameStaffRefs.STAFF, TwinflameStaffRefs.INSPECT_TEXT)
    }

    private suspend fun ProtectedAccess.create() {
        if (actionDelay > mapClock) {
            return
        }
        if (!creation.canCreate(inv)) {
            mes(NOTHING_INTERESTING)
            return
        }
        actionDelay = mapClock + CREATION_TICKS + 1
        anim(CREATION_ANIM)
        spotanim(CREATION_SPOTANIM)
        soundSynth(CREATION_SOUND_START)
        soundSynth(CREATION_SOUND_END, delay = CREATION_SOUND_END_DELAY)
        delay(CREATION_TICKS)
        if (!creation.create(inv)) {
            return
        }
        mes(CREATED_MESSAGE)
    }

    private companion object {
        const val CREATION_TICKS = 4
        const val CREATION_SOUND_END_DELAY = 70
        const val CREATION_ANIM = "seq.human_enchantamuletlvl2"
        const val CREATION_SPOTANIM = "spotanim.vfx_human_twin_flame_craft01"
        const val CREATION_SOUND_START = "synth.rt_twin_flame_create_01"
        const val CREATION_SOUND_END = "synth.rt_twin_flame_create_02"
        const val CREATED_MESSAGE =
            "You combine the battlestaff and the elemental crowns to create a twinflame staff."
        const val NOTHING_INTERESTING = "Nothing interesting happens."
    }
}

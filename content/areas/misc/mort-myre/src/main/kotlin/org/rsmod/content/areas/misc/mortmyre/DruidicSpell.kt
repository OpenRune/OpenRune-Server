package org.rsmod.content.areas.misc.mortmyre

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpHeld1
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit
import org.rsmod.game.inv.isType
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Filliman's scroll, which is only used up once a log has bloomed. */
class DruidicSpell
@Inject
constructor(private val quest: NatureSpirit, private val bloom: Bloom) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpHeld1(NatureSpirit.BLOOM_SPELL) { cast(it.slot) }
    }

    private suspend fun ProtectedAccess.cast(slot: Int) {
        if (quest.stage(player) < NatureSpirit.BLESSED) {
            objbox(NatureSpirit.BLOOM_SPELL, "You've not been told how to use this item yet.")
            return
        }
        mes("You cast the spell in the swamp.")
        delay(2)
        read(slot)
    }

    fun ProtectedAccess.read(slot: Int) {
        if (!inv[slot].isType(NatureSpirit.BLOOM_SPELL)) {
            return
        }
        anim("seq.human_casting", delay = 30)
        soundSynth("synth.cast_bloom", loops = 30)
        if (!bloom.bloomLogs(player, coords)) {
            mes("There is no suitable material to be affected in this area.")
            return
        }
        val used = checkNotNull(ServerCacheManager.getItem(NatureSpirit.USED_SPELL))
        invReplaceSlot(inv, slot, count = 1, replacement = used)
        quest.grewWithSpell(player)
    }
}

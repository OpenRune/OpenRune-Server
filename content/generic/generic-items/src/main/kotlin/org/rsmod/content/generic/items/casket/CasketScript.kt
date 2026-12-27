package org.rsmod.content.generic.items.casket

import dtx.core.ArgMap
import jakarta.inject.Inject
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.api.droptable.toDropList
import org.rsmod.api.player.events.LootSource
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpHeld1
import org.rsmod.content.drops.LootDelivery
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Caskets fished up with big nets or dropped by sea creatures. Rates are the wiki's. */
class CasketScript @Inject constructor(private val loot: LootDelivery) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpHeld1(CASKET) { open() }
    }

    private suspend fun ProtectedAccess.open() {
        if (invDel(inv, CASKET, 1).failure) {
            return
        }
        val drops = casketTable.roll(player, ArgMap()).toDropList()
        val reward = loot.give(player, LootSource.Obj(CASKET), drops).firstOrNull() ?: return
        soundSynth("synth.chest_open")
        objbox(reward.item, "You open the casket. Inside you find ${describe(reward.item)}.")
    }

    private fun describe(reward: String): String =
        when (reward) {
            "obj.coins" -> "some coins"
            "obj.uncut_sapphire" -> "an uncut sapphire"
            "obj.uncut_emerald" -> "uncut emerald"
            "obj.uncut_ruby" -> "an uncut ruby"
            "obj.uncut_diamond" -> "an uncut diamond"
            "obj.cosmic_talisman" -> "a cosmic talisman"
            else -> "half a key"
        }

    private companion object {
        const val CASKET = "obj.casket"

        val casketTable =
            rsPlayerWeightedTable(total = 128) {
                name("Casket")
                10 weight "obj.coins" count 20
                10 weight "obj.coins" count 40
                10 weight "obj.coins" count 80
                10 weight "obj.coins" count 160
                10 weight "obj.coins" count 320
                10 weight "obj.coins" count 640
                32 weight "obj.uncut_sapphire" count 1
                16 weight "obj.uncut_emerald" count 1
                8 weight "obj.uncut_ruby" count 1
                2 weight "obj.uncut_diamond" count 1
                8 weight "obj.cosmic_talisman" count 1
                1 weight "obj.keyhalf1" count 1
                1 weight "obj.keyhalf2" count 1
            }
    }
}

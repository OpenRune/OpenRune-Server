package org.rsmod.content.skills.cooking

import dev.openrune.ServerCacheManager
import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import org.rsmod.api.player.events.interact.HeldUEvents
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.cookingLvl
import org.rsmod.api.script.onOpContentMixedLocU
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onOpLocCategoryU
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import skillSuccess

class NettleTeaEvents @Inject constructor(private val xpMods: XpModifiers) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpHeldU("obj.nettles_picked", "obj.bowl_water") { addNettles(it) }

        onOpLocCategoryU("category.cooking_fire", "obj.bowl_nettlewater") {
            boil(it.invSlot, "seq.human_firecooking")
        }
        for (range in listOf("content.cooking_range_standard", "content.cooking_range_lumbridge")) {
            onOpContentMixedLocU(range, "obj.bowl_nettlewater") {
                boil(it.invSlot, "seq.human_cooking")
            }
        }
        onOpContentMixedLocU("content.cooking_range_hosidius", "obj.bowl_nettlewater") {
            boil(it.invSlot, "seq.human_cooking", low = 90, high = 424)
        }

        onOpHeldU("obj.bowl_nettletea", "obj.cup_empty") {
            pour(it, "obj.bowl_empty", "obj.cup_of_nettletea")
        }
        onOpHeldU("obj.bowl_nettletea", "obj.chinacup_empty") {
            pour(it, "obj.bowl_empty", "obj.chinacup_of_nettletea")
        }
        onOpHeldU("obj.bowl_nettletea_milky", "obj.cup_empty") {
            pour(it, "obj.bowl_empty", "obj.cup_of_nettletea_milky")
        }
        onOpHeldU("obj.bowl_nettletea_milky", "obj.chinacup_empty") {
            pour(it, "obj.bowl_empty", "obj.chinacup_of_nettletea_milky")
        }
        onOpHeldU("obj.bucket_milk", "obj.bowl_nettletea") {
            pour(it, "obj.bucket_empty", "obj.bowl_nettletea_milky")
        }
        onOpHeldU("obj.bucket_milk", "obj.cup_of_nettletea") {
            pour(it, "obj.bucket_empty", "obj.cup_of_nettletea_milky")
        }
        onOpHeldU("obj.bucket_milk", "obj.chinacup_of_nettletea") {
            pour(it, "obj.bucket_empty", "obj.chinacup_of_nettletea_milky")
        }
    }

    private suspend fun ProtectedAccess.addNettles(used: HeldUEvents.Type) {
        if (!hasLevel()) return
        delay(1)
        if (!holds(used)) return
        if (!invDel(inv, "obj.nettles_picked", 1, slot = used.firstSlot).success) return
        invReplaceSlot(inv, used.secondSlot, 1, item("obj.bowl_nettlewater"))
        spam("You place the nettles into the bowl of water.")
    }

    private fun ProtectedAccess.boil(slot: Int, seq: String, low: Int = 78, high: Int = 412) {
        if (!hasLevel()) return
        anim(seq)
        soundSynth("synth.fry")
        if (!player.skillSuccess("stat.cooking", low, high, player.cookingLvl)) {
            // UNVERIFIED: live's message for letting the water boil over.
            invReplaceSlot(inv, slot, 1, item("obj.bowl_empty"))
            return
        }
        if (!invReplaceSlot(inv, slot, 1, item("obj.bowl_nettletea")).success) return
        spam("You boil the water and make nettle tea.")
        statAdvance("stat.cooking", BOIL_XP * xpMods.get(player, "stat.cooking"))
    }

    private suspend fun ProtectedAccess.pour(
        used: HeldUEvents.Type,
        emptied: String,
        filled: String,
    ) {
        delay(1)
        if (!holds(used)) return
        if (!invReplaceSlot(inv, used.firstSlot, 1, item(emptied)).success) return
        invReplaceSlot(inv, used.secondSlot, 1, item(filled))
        soundSynth("synth.liquid")
    }

    private fun ProtectedAccess.holds(used: HeldUEvents.Type): Boolean =
        inv[used.firstSlot]?.id == used.first.id && inv[used.secondSlot]?.id == used.second.id

    private fun ProtectedAccess.hasLevel(): Boolean {
        if (player.cookingLvl >= LEVEL) return true
        // UNVERIFIED: the wording below level 20.
        mes("You need a Cooking level of $LEVEL to make nettle tea.")
        return false
    }

    private fun item(obj: String): ItemServerType = checkNotNull(ServerCacheManager.getItem(obj))

    private companion object {
        private const val LEVEL = 20
        private const val BOIL_XP = 52.0
    }
}

package org.rsmod.content.skills.cooking

import dev.openrune.ServerCacheManager
import dev.openrune.types.ItemServerType
import jakarta.inject.Inject
import org.rsmod.api.player.events.interact.HeldUEvents
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.player.stat.cookingLvl
import org.rsmod.api.script.onOpContentMixedLocU
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onOpLocCategoryU
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import skillSuccess

class TeaEvents @Inject constructor(private val xpMods: XpModifiers) : PluginScript() {
    override fun ScriptContext.startup() {
        for (tea in TEAS) {
            onOpHeldU(tea.leaves, "obj.bowl_water") { addLeaves(tea, it) }
            registerBoiling(tea)
        }

        onOpHeldU("obj.bowl_damiana_tea", "obj.cup_empty") {
            pour(it, "obj.bowl_empty", "obj.cup_damiana_tea", ticks = 0)
        }
        // UNVERIFIED: the timing of every pour below.
        onOpHeldU("obj.bowl_damiana_tea_milky", "obj.cup_empty") {
            pour(it, "obj.bowl_empty", "obj.cup_damiana_tea_milky", ticks = 0)
        }
        onOpHeldU("obj.bucket_milk", "obj.bowl_damiana_tea") {
            pour(it, "obj.bucket_empty", "obj.bowl_damiana_tea_milky", ticks = 0)
        }
        onOpHeldU("obj.bucket_milk", "obj.cup_damiana_tea") {
            pour(it, "obj.bucket_empty", "obj.cup_damiana_tea_milky", ticks = 0)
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

    private fun ScriptContext.registerBoiling(tea: Tea) {
        onOpLocCategoryU("category.cooking_fire", tea.water) {
            boil(tea, it.invSlot, "seq.human_firecooking")
        }
        for (range in listOf("content.cooking_range_standard", "content.cooking_range_lumbridge")) {
            onOpContentMixedLocU(range, tea.water) { boil(tea, it.invSlot, "seq.human_cooking") }
        }
        onOpContentMixedLocU("content.cooking_range_hosidius", tea.water) {
            boil(tea, it.invSlot, "seq.human_cooking", low = 90, high = 424)
        }
    }

    private suspend fun ProtectedAccess.addLeaves(tea: Tea, used: HeldUEvents.Type) {
        if (!hasLevel(tea)) return
        if (tea.mixTicks > 0) delay(tea.mixTicks)
        if (!holds(used)) return
        if (!invDel(inv, tea.leaves, 1, slot = used.firstSlot).success) return
        invReplaceSlot(inv, used.secondSlot, 1, item(tea.water))
        spam(tea.mixMessage)
        tea.mixSound?.let { soundSynth(it) }
    }

    private fun ProtectedAccess.boil(
        tea: Tea,
        slot: Int,
        seq: String,
        low: Int = 78,
        high: Int = 412,
    ) {
        if (!hasLevel(tea)) return
        anim(seq)
        soundSynth("synth.fry")
        if (!player.skillSuccess("stat.cooking", low, high, player.cookingLvl)) {
            // UNVERIFIED: live's message for letting the water boil over.
            invReplaceSlot(inv, slot, 1, item("obj.bowl_empty"))
            return
        }
        if (!invDel(inv, tea.water, 1, slot = slot).success) return
        invAdd(inv, tea.boiled, 1)
        spam("You boil the water and make ${tea.label}.")
        TrainingXpSource.note(player, "cooking:${tea.boiled}")
        statAdvance("stat.cooking", tea.xp * xpMods.get(player, "stat.cooking"))
    }

    private suspend fun ProtectedAccess.pour(
        used: HeldUEvents.Type,
        emptied: String,
        filled: String,
        ticks: Int = 1,
    ) {
        if (ticks > 0) delay(ticks)
        if (!holds(used)) return
        if (!invReplaceSlot(inv, used.firstSlot, 1, item(emptied)).success) return
        invReplaceSlot(inv, used.secondSlot, 1, item(filled))
        soundSynth("synth.liquid")
    }

    private fun ProtectedAccess.holds(used: HeldUEvents.Type): Boolean =
        inv[used.firstSlot]?.id == used.first.id && inv[used.secondSlot]?.id == used.second.id

    private fun ProtectedAccess.hasLevel(tea: Tea): Boolean {
        if (player.cookingLvl >= tea.level) return true
        // UNVERIFIED: the wording below the level.
        mes("You need a Cooking level of ${tea.level} to make ${tea.label}.")
        return false
    }

    private fun item(obj: String): ItemServerType = checkNotNull(ServerCacheManager.getItem(obj))

    private class Tea(
        val label: String,
        val leaves: String,
        val water: String,
        val boiled: String,
        val level: Int,
        val xp: Double,
        val mixMessage: String,
        val mixTicks: Int,
        val mixSound: String?,
    )

    private companion object {
        private val TEAS =
            listOf(
                Tea(
                    label = "nettle tea",
                    leaves = "obj.nettles_picked",
                    water = "obj.bowl_nettlewater",
                    boiled = "obj.bowl_nettletea",
                    level = 20,
                    xp = 52.0,
                    mixMessage = "You place the nettles into the bowl of water.",
                    mixTicks = 1,
                    mixSound = null,
                ),
                Tea(
                    label = "damiana tea",
                    leaves = "obj.damiana_leaves",
                    water = "obj.bowl_damiana_water",
                    boiled = "obj.bowl_damiana_tea",
                    level = 36,
                    xp = 68.0,
                    mixMessage = "You place the damiana leaves into the bowl of water.",
                    mixTicks = 0,
                    mixSound = "synth.hi_plop",
                ),
            )
    }
}

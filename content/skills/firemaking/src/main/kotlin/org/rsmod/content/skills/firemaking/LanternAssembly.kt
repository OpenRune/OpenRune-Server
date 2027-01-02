package org.rsmod.content.skills.firemaking

import dev.openrune.ServerCacheManager
import dev.openrune.types.ItemServerType
import org.rsmod.api.config.constants
import org.rsmod.api.player.events.interact.HeldUEvents
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.player.stat.baseCraftingLvl
import org.rsmod.api.player.stat.craftingLvl
import org.rsmod.api.player.stat.firemakingLvl
import org.rsmod.api.script.onOpHeldU
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

private const val LENS = "obj.bullseye_lantern_lens"
private const val SAPPHIRE = "obj.sapphire"

private const val LIT_CANDLE_LEVEL = 4
private const val OIL_LANTERN_LEVEL = 26
private const val OIL_LANTERN_XP = 50.0
private const val SAPPHIRE_LEVEL = 20
private const val LENS_LEVEL = 49

/** UNVERIFIED: every refusal, and that nothing but swapping a lens for a sapphire has a message. */
class LanternAssembly : PluginScript() {
    override fun ScriptContext.startup() {
        onCandle("obj.unlit_candle", "obj.candle_lantern_unlit", level = 1)
        onCandle("obj.unlit_black_candle", "obj.candle_lantern_black_unlit", level = 1)
        onCandle("obj.lit_candle", "obj.candle_lantern_lit", LIT_CANDLE_LEVEL)
        onCandle("obj.lit_black_candle", "obj.candle_lantern_black_lit", LIT_CANDLE_LEVEL)

        onOilLantern("obj.oil_lamp_empty", "obj.oil_lantern_empty")
        onOilLantern("obj.oil_lamp_unlit", "obj.oil_lantern_unlit")

        onSapphire("obj.bullseye_lantern_unlit", "obj.tog_sapphire_lantern_unlit", freed = LENS)
        onSapphire("obj.bullseye_lantern_empty", "obj.tog_sapphire_lantern_empty", freed = LENS)
        onSapphire("obj.bullseye_lantern_nolens", "obj.tog_sapphire_lantern_empty", freed = null)

        onLens("obj.tog_sapphire_lantern_unlit", "obj.bullseye_lantern_unlit", freed = SAPPHIRE)
        onLens("obj.tog_sapphire_lantern_empty", "obj.bullseye_lantern_empty", freed = SAPPHIRE)
        onLens("obj.bullseye_lantern_nolens", "obj.bullseye_lantern_empty", freed = null)
    }

    private fun ScriptContext.onCandle(candle: String, lantern: String, level: Int) {
        val filled = item(lantern)
        onOpHeldU(candle, "obj.candle_lantern_empty") {
            if (hasLevel(player.firemakingLvl, level)) {
                fit(it, filled, freed = null)
            }
        }
    }

    private fun ScriptContext.onOilLantern(lamp: String, lantern: String) {
        val framed = item(lantern)
        onOpHeldU(lamp, "obj.oil_lantern_frame") {
            if (hasLevel(player.craftingLvl, OIL_LANTERN_LEVEL) && fit(it, framed, freed = null)) {
                TrainingXpSource.note(player, "crafting:$lantern")
                statAdvance("stat.crafting", OIL_LANTERN_XP)
            }
        }
    }

    private fun ScriptContext.onSapphire(lantern: String, sapphireLantern: String, freed: String?) {
        val refitted = item(sapphireLantern)
        onOpHeldU(SAPPHIRE, lantern) {
            val fitted =
                hasLevel(player.craftingLvl, SAPPHIRE_LEVEL) && fit(it, refitted, freed?.let(::item))
            if (fitted && freed != null) {
                spam("You replace the lantern lens with a sapphire.")
            }
        }
    }

    private fun ScriptContext.onLens(lantern: String, bullseyeLantern: String, freed: String?) {
        val refitted = item(bullseyeLantern)
        onOpHeldU(LENS, lantern) {
            val level = if (freed == null) player.craftingLvl else player.baseCraftingLvl
            if (hasLevel(level, LENS_LEVEL)) {
                fit(it, refitted, freed?.let(::item))
            }
        }
    }

    private fun ProtectedAccess.hasLevel(level: Int, required: Int): Boolean {
        if (level < required) {
            mes(constants.dm_default)
            return false
        }
        return true
    }

    /** Puts the first obj into the second one, which leaves [freed] in the first one's slot. */
    private fun ProtectedAccess.fit(
        used: HeldUEvents.Type,
        lantern: ItemServerType,
        freed: ItemServerType?,
    ): Boolean {
        if (inv[used.firstSlot] == null || inv[used.secondSlot] == null) {
            return false
        }
        val removed =
            if (freed == null) {
                invDel(inv, used.first.internalName, count = 1, slot = used.firstSlot)
            } else {
                invReplaceSlot(inv, used.firstSlot, 1, freed)
            }
        return removed.success && invReplaceSlot(inv, used.secondSlot, 1, lantern).success
    }

    private fun item(symbol: String): ItemServerType =
        checkNotNull(ServerCacheManager.getItem(symbol)) { "Unknown obj: $symbol" }
}

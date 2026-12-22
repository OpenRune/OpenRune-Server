package org.rsmod.content.skills.farming

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.invtx.add
import org.rsmod.api.invtx.delete
import org.rsmod.api.invtx.invTransaction
import org.rsmod.api.invtx.select
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.farmingLvl
import org.rsmod.api.script.onOpHeldU
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.isType
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class FarmingScarecrowScript @Inject constructor(private val xpMods: XpModifiers) : PluginScript() {
    override fun ScriptContext.startup() {
        for (hay in HAY_LOCS) {
            onOpLocU(hay, EMPTY_SACK) { fillSack(it.invSlot) }
        }
        onOpHeldU(HAY_SACK, BRONZE_SPEAR) {
            if (!hasLevel()) return@onOpHeldU
            combine(player, it.firstSlot, HAY_SACK, it.secondSlot, BRONZE_SPEAR, SPEARED_SACK)
        }
        for (spear in OTHER_SPEARS) {
            onOpHeldU(HAY_SACK, spear) {
                mes(
                    "Waste this spear on a scarecrow? I think not - maybe I should find a bronze " +
                        "spear instead.",
                )
            }
        }
        onOpHeldU(SPEARED_SACK, WATERMELON) {
            if (!hasLevel()) return@onOpHeldU
            if (combine(player, it.firstSlot, SPEARED_SACK, it.secondSlot, WATERMELON, SCARECROW)) {
                statAdvance(STAT_FARMING, SCARECROW_XP * xpMods.get(player, STAT_FARMING))
            }
        }
    }

    private suspend fun ProtectedAccess.fillSack(slot: Int) {
        arriveDelay()
        if (inv[slot]?.isType(EMPTY_SACK) != true) return
        val filled = checkNotNull(ServerCacheManager.getItem(HAY_SACK))
        if (invReplaceSlot(inv, slot, 1, filled).failure) return
        anim("seq.human_pickupfloor")
        spam("You fill the sack with straw.")
        delay(FILL_TICKS)
    }

    private fun ProtectedAccess.hasLevel(): Boolean {
        if (player.farmingLvl >= SCARECROW_LEVEL) return true
        mes("You need a Farming level of $SCARECROW_LEVEL to make a scarecrow.")
        return false
    }

    internal companion object {
        const val SCARECROW_LEVEL = 23
        const val SCARECROW_XP = 25.0
        const val FILL_TICKS = 2

        const val EMPTY_SACK = "obj.sack_empty"
        const val HAY_SACK = "obj.scarecrow_torso"
        const val SPEARED_SACK = "obj.scarecrow_torso_spear"
        const val BRONZE_SPEAR = "obj.bronze_spear"
        const val WATERMELON = "obj.watermelon"

        val OTHER_SPEARS =
            listOf(
                "obj.iron_spear",
                "obj.steel_spear",
                "obj.black_spear",
                "obj.mithril_spear",
                "obj.adamant_spear",
                "obj.rune_spear",
                "obj.dragon_spear",
            )

        val HAY_LOCS =
            listOf(
                "loc.haystack",
                "loc.haystack2",
                "loc.haystack3",
                "loc.haybail",
                "loc.hay_bale",
                "loc.hay_bale_stack",
                "loc.hay_bale_thin",
                "loc.hay_bale_stack_thin",
            )

        fun combine(
            player: Player,
            baseSlot: Int,
            base: String,
            addedSlot: Int,
            added: String,
            product: String,
        ): Boolean =
            player
                .invTransaction(player.inv) {
                    val target = select(player.inv)
                    delete(target, base.asRSCM(RSCMType.OBJ), 1, baseSlot)
                    delete(target, added.asRSCM(RSCMType.OBJ), 1, addedSlot)
                    add(target, product.asRSCM(RSCMType.OBJ), 1, slot = baseSlot)
                }
                .success
    }
}

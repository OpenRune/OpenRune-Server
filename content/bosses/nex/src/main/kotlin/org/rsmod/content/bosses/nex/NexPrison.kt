package org.rsmod.content.bosses.nex

import dev.openrune.ServerCacheManager
import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import org.rsmod.api.player.bonus.WornBonuses
import org.rsmod.api.player.righthand
import org.rsmod.api.player.stat.statRestore
import org.rsmod.api.script.onOpLoc1
import org.rsmod.game.inv.isType
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class NexPrison
@Inject
constructor(private val specials: NexSpecials, private val bonuses: WornBonuses) : PluginScript() {

    override fun ScriptContext.startup() {
        onOpLoc1("loc.nex_icicle_2") {
            val weapon = player.righthand?.let { ServerCacheManager.getItem(it.id) }
            val twoHanded =
                weapon != null &&
                    (weapon.wearpos2 == Wearpos.LeftHand.slot || weapon.wearpos3 == Wearpos.LeftHand.slot)
            if (twoHanded) {
                mes("Your weapon is unsuitable for breaking the ice.")
                return@onOpLoc1
            }
            val bonus = maxOf(bonuses.offensiveStabBonus(player), bonuses.offensiveCrushBonus(player))
            val held = player.worn[Wearpos.RightHand.slot]
            val salamander = SALAMANDERS.any { symbol -> held.isType(symbol) }
            specials.tryBreakPrison(player, it.loc.coords, bonus, salamander)
        }
        onOpLoc1("loc.nex_zaros_altar") {
            player.statRestore("stat.prayer")
            mes("You pray at the altar and your prayer points are restored.")
        }
    }
}

private val SALAMANDERS =
    listOf(
        "obj.orange_salamander",
        "obj.red_salamander",
        "obj.black_salamander",
        "obj.green_salamander",
    )

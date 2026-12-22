package org.rsmod.content.areas.zeah.locs

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import jakarta.inject.Inject
import org.rsmod.api.invtx.InvCost
import org.rsmod.api.invtx.invConsume
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.baseConstructionLvl
import org.rsmod.api.player.stat.baseCraftingLvl
import org.rsmod.api.player.stat.constructionLvl
import org.rsmod.api.player.stat.craftingLvl
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class PiscariliusCranes @Inject constructor(private val locRepo: LocRepository) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.piscarilius_fishingcrane_broken") { repair(it.loc) }
    }

    private suspend fun ProtectedAccess.repair(crane: BoundLocInfo) {
        arriveDelay()
        if (player.baseCraftingLvl < MIN_LEVEL || player.baseConstructionLvl < MIN_LEVEL) {
            mes("You need level $MIN_LEVEL Crafting and Construction to repair this crane.")
            return
        }
        while (locRepo.findExact(crane.coords, crane.shape)?.id == crane.id) {
            val planks = PLANKS.firstOrNull { inv.count(it) >= PLANK_COUNT }
            val nails = NAILS.firstOrNull { inv.count(it) >= NAIL_COUNT }
            if ("obj.hammer" !in inv || planks == null || nails == null) {
                mes(
                    "You need a hammer, $PLANK_COUNT planks and at least $NAIL_COUNT nails to " +
                        "repair this crane."
                )
                break
            }
            anim("seq.human_hammer_hit")
            val stat =
                if (player.craftingLvl >= player.constructionLvl) "stat.crafting"
                else "stat.construction"
            if (statRandom(stat, SUCCESS_LOW, SUCCESS_HIGH, invisibleBoost = 0)) {
                finish(crane, planks, nails)
                break
            }
            if (invDel(inv, nails).failure) {
                break
            }
            mes("You accidentally bend a nail.")
            delay(RETRY_TICKS)
        }
    }

    private fun ProtectedAccess.finish(crane: BoundLocInfo, planks: String, nails: String) {
        val costs =
            listOf(
                InvCost(planks.asRSCM(RSCMType.OBJ), PLANK_COUNT),
                InvCost(nails.asRSCM(RSCMType.OBJ), NAIL_COUNT),
            )
        if (player.invConsume(inv, costs).failure) {
            return
        }
        locRepo.change(
            crane,
            "loc.piscarilius_fishingcrane_repaired",
            random.of(MIN_REPAIRED_TICKS, MAX_REPAIRED_TICKS),
        )
        mes("You successfully repair the fishing crane.")
        statAdvance("stat.crafting", player.baseCraftingLvl * XP_PER_LEVEL)
        statAdvance("stat.construction", player.baseConstructionLvl * XP_PER_LEVEL)
        publish(PlayerActivityEvent(player, "crane_repaired"))
    }

    private companion object {
        const val MIN_LEVEL = 30
        const val PLANK_COUNT = 3
        const val NAIL_COUNT = 9
        const val RETRY_TICKS = 10
        const val SUCCESS_LOW = 41
        const val SUCCESS_HIGH = 76
        const val XP_PER_LEVEL = 4.0
        const val MIN_REPAIRED_TICKS = 50
        const val MAX_REPAIRED_TICKS = 100
        val PLANKS =
            listOf("obj.woodplank", "obj.plank_oak", "obj.plank_teak", "obj.plank_mahogany")
        val NAILS =
            listOf(
                "obj.nails_bronze",
                "obj.nails_iron",
                "obj.nails",
                "obj.nails_black",
                "obj.nails_mithril",
                "obj.nails_adamant",
                "obj.nails_rune",
                "obj.nails_dragon",
            )
    }
}

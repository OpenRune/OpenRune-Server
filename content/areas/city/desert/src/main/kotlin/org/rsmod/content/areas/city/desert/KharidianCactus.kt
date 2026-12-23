package org.rsmod.content.areas.city.desert

import jakarta.inject.Inject
import org.rsmod.api.invtx.invExchange
import org.rsmod.api.player.events.PlayerActivityEvent
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Kharidian cacti top up a waterskin by one dose. Slashing weapons do not open them yet. */
class KharidianCactus @Inject constructor(private val locRepo: LocRepository) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.desert_cactus_full") { cut(it.loc) }
        onOpLoc1("loc.desert_cactus_full_alt") { cut(it.loc) }
    }

    private suspend fun ProtectedAccess.cut(cactus: BoundLocInfo) {
        arriveDelay()
        if (KNIFE !in inv) {
            mes("You need a knife to cut the cactus open.")
            return
        }
        anim("seq.human_openchest")
        delay(1)
        locRepo.change(cactus, "loc.desert_cactus_empty", REGROW_TICKS)
        if (!statRandom("stat.woodcutting", SUCCESS_LOW, SUCCESS_HIGH, invisibleBoost = 0)) {
            mes("You fail to cut the cactus correctly and it gives no water this time.")
            statAdvance("stat.woodcutting", FAIL_XP)
            return
        }
        statAdvance("stat.woodcutting", SUCCESS_XP)
        val (skin, filled) = REFILLS.firstOrNull { it.first in inv } ?: run {
            mes("You have nothing to put the water in.")
            return
        }
        if (player.invExchange(mapOf(skin to 1), filled)) {
            mes("You top up your skin with water from the cactus.")
            publish(PlayerActivityEvent(player, "cactus_water"))
        }
    }

    private companion object {
        const val KNIFE = "obj.knife"
        const val REGROW_TICKS = 50
        const val SUCCESS_LOW = 30
        const val SUCCESS_HIGH = 252
        const val SUCCESS_XP = 10.0
        const val FAIL_XP = 0.4
        val REFILLS =
            listOf(
                "obj.water_skin3" to "obj.water_skin4",
                "obj.water_skin2" to "obj.water_skin3",
                "obj.water_skin1" to "obj.water_skin2",
                "obj.water_skin0" to "obj.water_skin1",
            )
    }
}

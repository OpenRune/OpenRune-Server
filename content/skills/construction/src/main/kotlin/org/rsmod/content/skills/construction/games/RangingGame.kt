package org.rsmod.content.skills.construction.games

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import kotlin.random.Random
import org.rsmod.api.invtx.invDel
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.rangedLvl
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.script.onApLoc1
import org.rsmod.content.skills.construction.games.GamesRoom.awardPrizeKey
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class RangingGame @Inject constructor(private val objRepo: ObjRepository) : PluginScript() {

    private enum class Ammo {
        NONE,
        DART,
        ARROW,
    }

    private class Tier(val idleLoc: String, val anim: String, val ammo: Ammo, val xpMult: Double)

    override fun ScriptContext.startup() {
        for (tier in TIERS) {
            onApLoc1(tier.idleLoc) { play(tier, it.loc) }
        }
    }

    private suspend fun ProtectedAccess.play(tier: Tier, loc: BoundLocInfo) {
        if (!isWithinDistance(loc, THROW_RANGE)) {
            apRange(THROW_RANGE)
            return
        }
        clearPendingAction()
        if (!consumeAmmo(tier)) return
        faceLoc(loc)
        anim(tier.anim)
        delay(2)
        val roll = Random.nextInt(100)
        val bull = 5 + player.rangedLvl / 4
        val (zone, baseXp) =
            when {
                roll < bull -> "bull" to 15.0
                roll < bull + 25 -> "inner" to 8.0
                roll < bull + 25 + 35 -> "outer" to 4.0
                else -> "miss" to 0.0
            }
        val xp = baseXp * tier.xpMult
        if (xp > 0.0) statAdvance("stat.ranged", xp)
        when (zone) {
            "bull" -> {
                mes("Bullseye!")
                awardPrizeKey(objRepo)
            }
            "inner" -> mes("You hit the inner ring.")
            "outer" -> mes("You hit the outer ring.")
            else -> mes("You miss the target.")
        }
    }

    private fun ProtectedAccess.consumeAmmo(tier: Tier): Boolean {
        when (tier.ammo) {
            Ammo.NONE -> return true
            Ammo.DART -> {
                val dart = findAmmo("dart")
                if (dart == null) {
                    mes("You need darts to play the dartboard.")
                    return false
                }
                invDel(inv, dart, 1)
                return true
            }
            Ammo.ARROW -> {
                val arrow = findAmmo("arrow")
                if (arrow == null) {
                    mes("You need arrows to use the archery target.")
                    return false
                }
                invDel(inv, arrow, 1)
                return true
            }
        }
    }

    private fun ProtectedAccess.findAmmo(keyword: String): String? =
        inv.objs.filterNotNull().firstNotNullOfOrNull { obj ->
            val name = ServerCacheManager.getItem(obj.id)?.internalName
            if (name != null && name.contains(keyword)) name else null
        }

    private companion object {
        const val THROW_RANGE = 5

        val TIERS =
            listOf(
                Tier("loc.poh_stick+hoop1", "seq.human_throw_hoop1", Ammo.NONE, 1.0),
                Tier("loc.poh_dartboard1", "seq.human_throw_dart1", Ammo.DART, 1.5),
                Tier("loc.poh_archery_target1", "seq.human_throw_arrow1", Ammo.ARROW, 2.0),
            )
    }
}

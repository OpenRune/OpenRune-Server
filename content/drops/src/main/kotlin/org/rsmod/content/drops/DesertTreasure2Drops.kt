package org.rsmod.content.drops

import dev.openrune.ServerCacheManager
import dev.openrune.types.varp.VarpServerType
import dtx.core.ArgMap
import dtx.core.RollResult
import dtx.core.Rollable
import dtx.core.singleRollable
import dtx.rs.RSWeightedTable
import kotlin.random.Random
import org.rsmod.api.config.refs.BaseParams
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.DropWeightedTableScope
import org.rsmod.api.droptable.KillRollContext
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player

private const val VESTIGE_ROLLS_REQUIRED = 3
private const val AWAKENED_UNIQUE_MULTIPLIER = 3
private const val TABLET_ONE_IN = 25
private const val QUARTZ_ONE_IN = 200
private const val SUPPLIES_ONE_IN = 5

public fun vestigeProgressRoll(varp: String, vestigeObj: String): Rollable<Player, DropRollItem> =
    singleRollable {
        selectResult { player, _ ->
            val progress = player.vars[varp] + 1
            if (progress >= VESTIGE_ROLLS_REQUIRED) {
                VarPlayerIntMapSetter.set(player, varp, 0)
                RollResult.Single(DropRollItem(vestigeObj, 1))
            } else {
                VarPlayerIntMapSetter.set(player, varp, progress)
                RollResult.Single(DropRollItem("obj.gold_ring", progress))
            }
        }
    }

private val DT2_AWAKENED_KILLCOUNT_VARPS: List<VarpServerType> by lazy {
    listOf(
        "varp.total_duke_sucellus_awakened_kills",
        "varp.total_leviathan_awakened_kills",
        "varp.total_vardorvis_awakened_kills",
        "varp.total_whisperer_awakened_kills",
    ).map { ServerCacheManager.getVarp(it)!! }
}

public fun Npc.isDt2AwakenedEncounter(): Boolean = vars["varn.awakened_state"] == 1

public fun Npc.isDt2PerfectKill(): Boolean = vars["varn.dt2_imperfect_kill"] == 0

/** A standard drop that is half as large again when the boss dealt no avoidable damage. */
public fun dt2Drop(obj: String, regular: Int, perfect: Int): Rollable<Player, DropRollItem> =
    singleRollable {
        selectResult { _, otherArgs ->
            val perfectKill = otherArgs[KillRollContext.npc]?.isDt2PerfectKill() == true
            RollResult.Single(DropRollItem(obj, if (perfectKill) perfect else regular))
        }
    }

/** Rolls each drop in turn and stops at the first hit; [standard] is left when all of them miss. */
public fun dt2MainTable(
    uniqueOneIn: Int,
    unique: Rollable<Player, DropRollItem>,
    orbOneIn: Int,
    tablet: String,
    quartz: String,
    supplies: Rollable<Player, DropRollItem>,
    standard: Rollable<Player, DropRollItem>,
): RSWeightedTable<Player, DropRollItem> {
    val pick =
        singleRollable<Player, DropRollItem> {
            selectResult { player, otherArgs ->
                val awakened = otherArgs[KillRollContext.npc]?.isDt2AwakenedEncounter() == true
                val uniqueRolls = if (awakened) AWAKENED_UNIQUE_MULTIPLIER else 1
                when {
                    Random.nextInt(uniqueOneIn) < uniqueRolls -> unique.roll(player, otherArgs)
                    Random.nextInt(orbOneIn) == 0 ->
                        RollResult.Single(DropRollItem("obj.dt2_awakeners_orb", 1))
                    Random.nextInt(TABLET_ONE_IN) == 0 && !CollectionLog.hasObtained(player, tablet) ->
                        RollResult.Single(DropRollItem(tablet, 1))
                    Random.nextInt(QUARTZ_ONE_IN) == 0 -> RollResult.Single(DropRollItem(quartz, 1))
                    Random.nextInt(SUPPLIES_ONE_IN) == 0 -> supplies.roll(player, otherArgs)
                    else -> standard.roll(player, otherArgs)
                }
            }
        }
    return rsPlayerWeightedTable { 1 weight pick }
}

public fun DropWeightedTableScope.dt2Unique(
    numerator: Int,
    denominator: Int,
    unique: Rollable<Player, DropRollItem>,
) {
    (numerator outOf denominator) separate unique.forKill(awakened = false)
    (numerator * AWAKENED_UNIQUE_MULTIPLIER outOf denominator) separate unique.forKill(awakened = true)
}

private fun Rollable<Player, DropRollItem>.forKill(awakened: Boolean): Rollable<Player, DropRollItem> {
    val unique = this
    return object : Rollable<Player, DropRollItem> by unique {
        override fun includeInRoll(onTarget: Player, otherArgs: ArgMap): Boolean {
            val awakenedKill = otherArgs[KillRollContext.npc]?.isDt2AwakenedEncounter() == true
            return awakenedKill == awakened && unique.includeInRoll(onTarget, otherArgs)
        }
    }
}

public fun Player.shouldDropSanguineTorvaKit(npc: Npc, kitObj: String): Boolean {
    if (!npc.isDt2AwakenedEncounter()) return false
    val defeatedVarp = npc.paramOrNull(BaseParams.killcount_varp_awakened) ?: return false
    if (hasObjInInventoryOrBank(kitObj)) return false
    return DT2_AWAKENED_KILLCOUNT_VARPS.filter { it != defeatedVarp }.all { vars[it] > 0 }
}

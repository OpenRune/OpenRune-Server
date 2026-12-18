package org.rsmod.content.drops.tables.monsters

import dtx.core.ArgMap
import dtx.core.RollResult
import dtx.core.Rollable
import dtx.core.RollableHooks
import dtx.core.Single
import dtx.impl.chance.ChanceRollable
import dtx.rs.RSDropTable
import dtx.rs.npcs
import kotlin.math.floor
import org.rsmod.api.droptable.ClueTier
import org.rsmod.api.droptable.DropRateBoosts
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.RegisterDropTable
import org.rsmod.api.droptable.clue
import org.rsmod.api.droptable.rsPlayerGuaranteedTable
import org.rsmod.api.droptable.rsPlayerTertiaryTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.content.drops.brimstoneKeyRoll
import org.rsmod.content.drops.eliteClueDropDenominator
import org.rsmod.content.drops.tables.shared.SharedDropTables
import org.rsmod.game.entity.Player

internal const val GIANT_MOLE_ELITE_CLUE_DENOMINATOR = 500

internal fun giantMoleEliteClueChance(): ChanceRollable<Player, DropRollItem> =
    GiantMoleEliteClueChance()

private class GiantMoleEliteClueChance :
    ChanceRollable<Player, DropRollItem>,
    RollableHooks<Player, DropRollItem> by RollableHooks.Default() {
    private val item = Single<Player, DropRollItem>(clue(ClueTier.Elite))

    override val chance: Double = 100.0 / GIANT_MOLE_ELITE_CLUE_DENOMINATOR
    override val rollable: Rollable<Player, DropRollItem> = item

    override fun chanceFor(target: Player, otherArgs: ArgMap): Double {
        val denominator = target.eliteClueDropDenominator(GIANT_MOLE_ELITE_CLUE_DENOMINATOR)
        val boost =
            1.0 +
                DropRateBoosts.clueScrollBoostPercent(target, otherArgs).coerceAtLeast(0) / 100.0
        val adjusted = floor(denominator / boost).toInt().coerceAtLeast(1)
        return (100.0 / adjusted).coerceAtMost(100.0)
    }

    override fun includeInRoll(onTarget: Player, otherArgs: ArgMap): Boolean =
        rollable.includeInRoll(onTarget, otherArgs)

    override fun selectResult(target: Player, otherArgs: ArgMap): RollResult<DropRollItem> =
        rollable.roll(target, otherArgs)
}

internal fun notedMolePart(noted: String, hardDiary: Boolean): String? =
    if (hardDiary) noted else null

@field:RegisterDropTable
@JvmField
public val giantMoleDropTable: RSDropTable<Player, DropRollItem> =
    RSDropTable(
        tableIdentifier = "Giant Mole Drops",
        npcs = npcs("npc.mole_giant"),
        guaranteed =
            rsPlayerGuaranteedTable {
                "obj.big_bones" count 1
                "obj.mole_claw" count 1 transformObj { player ->
                    notedMolePart(
                        "obj.cert_mole_claw",
                        player.vars["varbit.falador_diary_hard_complete"] != 0,
                    )
                }
                "obj.mole_skin" count 1..3 transformObj { player ->
                    notedMolePart(
                        "obj.cert_mole_skin",
                        player.vars["varbit.falador_diary_hard_complete"] != 0,
                    )
                }
            },
        mainTable =
            rsPlayerWeightedTable(total = 131) {
                name("Giant Mole Drops")
                10 weight "obj.adamant_longsword" count 1
                9 weight "obj.mithril_platebody" count 1
                7 weight "obj.amulet_of_strength" count 1
                2 weight "obj.mithril_axe" count 1
                1 weight "obj.mithril_battleaxe" count 1
                1 weight "obj.rune_med_helm" count 1
                20 weight "obj.airrune" count 105
                19 weight "obj.bloodrune" count 15
                11 weight "obj.firerune" count 105
                10 weight "obj.iron_arrow" count 690
                5 weight "obj.lawrune" count 15
                3 weight "obj.deathrune" count 50
                10 weight "obj.cert_yew_logs" count 100
                4 weight "obj.shark" count 4
                3 weight "obj.mithril_bar" count 1
                3 weight "obj.ranarr_seed" count 1
                2 weight "obj.cert_iron_ore" count 100
                1 weight "obj.bigoysterpearls" count 1
                4 weight SharedDropTables.rareDrop
                6 weight SharedDropTables.gem
            },
        tertiaries =
            rsPlayerTertiaryTable {
                1 outOf 50 weight "obj.immaculate_mole_skin" count 1
                1 outOf 400 weight "obj.dorgesh_construction_bone" count 1
                1 outOf 3000 weight "obj.molepet" count 1
                1 outOf 5013 weight "obj.dorgesh_construction_bone_curved" count 1
                onBuilder {
                    addEntry(giantMoleEliteClueChance())
                    brimstoneKeyRoll()
                }
            },
    )

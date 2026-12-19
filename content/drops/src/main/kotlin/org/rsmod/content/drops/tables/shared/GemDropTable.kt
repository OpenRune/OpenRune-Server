package org.rsmod.content.drops.tables.shared

import dtx.rs.RSWeightedTable
import dtx.rs.rsWeightedTable
import org.rsmod.api.area.checker.AreaChecker
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.dropRollable
import org.rsmod.api.droptable.ringNothing
import org.rsmod.content.drops.hasCompletedQuest
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player

// UNVERIFIED: chaos talisman region bounds (wiki description)
private val CHAOS_TALISMAN: (Player, Npc, AreaChecker) -> Boolean = { player, _, areaChecker ->
    areaChecker.inArea("area.gem_drop_table_chaos_talisman", player.coords)
}
private val NATURE_TALISMAN: (Player, Npc, AreaChecker) -> Boolean = { player, npc, areaChecker ->
    !CHAOS_TALISMAN(player, npc, areaChecker)
}

public enum class GemTalisman {
    Location,
    Nature,
}

public fun buildGemDropTable(
    members: Boolean = true,
    talisman: GemTalisman = GemTalisman.Location,
): RSWeightedTable<Player, DropRollItem> = rsWeightedTable {
    name("Gem drop table")
    if (members) {
        63 weight ringNothing()
        32 weight DropRollItem("obj.uncut_sapphire", 1)
        16 weight DropRollItem("obj.uncut_emerald", 1)
        8 weight DropRollItem("obj.uncut_ruby", 1)
        when (talisman) {
            GemTalisman.Location -> {
                3 weight
                    dropRollable(
                        DropRollItem(
                            "obj.chaos_talisman",
                            1,
                            killCondition = CHAOS_TALISMAN,
                        ),
                    )
                3 weight
                    dropRollable(
                        DropRollItem(
                            "obj.nature_talisman",
                            1,
                            killCondition = NATURE_TALISMAN,
                        ),
                    )
            }
            GemTalisman.Nature -> 3 weight DropRollItem("obj.nature_talisman", 1)
        }
        2 weight DropRollItem("obj.uncut_diamond", 1)
        1 weight DropRollItem("obj.rune_javelin", 5)
        1 weight DropRollItem("obj.keyhalf2", 1)
        1 weight DropRollItem("obj.keyhalf1", 1)
        1 weight {
            shouldInclude { player, _ -> player.hasCompletedQuest("quest_legends") }
            selectResult { player, args -> megaRareDropTable.roll(player, args) }
        }
        when (talisman) {
            GemTalisman.Location -> {
                1 weight
                    dropRollable(
                        DropRollItem(
                            "obj.chaos_talisman",
                            1,
                            condition = { player -> !player.hasCompletedQuest("quest_legends") },
                            killCondition = CHAOS_TALISMAN,
                        ),
                    )
                1 weight
                    dropRollable(
                        DropRollItem(
                            "obj.nature_talisman",
                            1,
                            condition = { player -> !player.hasCompletedQuest("quest_legends") },
                            killCondition = NATURE_TALISMAN,
                        ),
                    )
            }
            GemTalisman.Nature -> {
                1 weight
                    dropRollable(
                        DropRollItem(
                            "obj.nature_talisman",
                            1,
                            condition = { player -> !player.hasCompletedQuest("quest_legends") },
                        ),
                    )
            }
        }
    } else {
        70 weight ringNothing()
        32 weight DropRollItem("obj.uncut_sapphire", 1)
        16 weight DropRollItem("obj.uncut_emerald", 1)
        8 weight DropRollItem("obj.uncut_ruby", 1)
        2 weight DropRollItem("obj.uncut_diamond", 1)
    }
}

public val gemDropTable: RSWeightedTable<Player, DropRollItem> = buildGemDropTable()

package org.rsmod.content.skills.hunter

import dtx.core.Single
import dtx.impl.chain.ChainEnd
import dtx.impl.chain.ChainRollable
import dtx.impl.chain.ChainRollableHooksBuilder
import dtx.impl.chain.ChainRollableImpl
import dtx.rs.RSChainedTable
import dtx.rs.RSPreRollTable
import dtx.rs.RSWeightedTable
import dtx.rs.rsChainedTable
import org.rsmod.api.droptable.DropRollItem
import org.rsmod.api.droptable.rsPlayerPrerollTable
import org.rsmod.api.droptable.rsPlayerWeightedTable
import org.rsmod.api.player.stat.stat
import org.rsmod.api.table.hunter.HunterLootSackCascadesRow
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.content.skills.hunter.GuildHunterOutfit.PIECE_NAMES
import org.rsmod.content.skills.hunter.HunterLootSackScript.Companion.BLUEPRINTS
import org.rsmod.content.skills.hunter.HunterLootSackScript.Companion.ENHANCED
import org.rsmod.content.skills.hunter.HunterLootSackScript.Companion.HUNTSMANS_KIT
import org.rsmod.content.skills.hunter.HunterLootSackScript.Companion.PERFECTED
import org.rsmod.content.skills.hunter.HunterLootSackScript.Companion.REGULAR_ENHANCED
import org.rsmod.content.skills.hunter.HunterLootSackScript.Companion.UNIQUE_DEN
import org.rsmod.game.entity.Player

internal fun Player.hadBlueprint(blueprints: Int): Boolean = vars[BLUEPRINTS] and blueprints != 0

internal object HunterLootSackDropTables {
    private const val CASCADE_ROLL = 256
    private const val CASCADE_COUNT = 4
    private const val BANK = "inv.bank"

    private val herbs = cascade("Hunters' loot sack: herbs", "dbrow.hunter_loot_sack_herbs", "stat.herblore")
    private val logs = cascade("Hunters' loot sack: logs", "dbrow.hunter_loot_sack_logs", "stat.woodcutting")

    private val basic =
        rsPlayerWeightedTable(total = 7) {
            name("Hunters' loot sack (basic)")
            1 weight "obj.hg_seedsack" count 1
            1 weight "obj.coins" count 750..1250
            1 weight "obj.hg_speartip" count 15..30
            1 weight "obj.blessed_bone_shard" count 100..200
            1 weight "obj.cert_hunting_kyatt_meat" count 2
            1 weight "obj.cert_hunting_fennecfox_meat" count 3
            1 weight logs
        }

    private val adept =
        rsPlayerWeightedTable(total = 12) {
            name("Hunters' loot sack (adept)")
            1 weight "obj.hg_seedsack" count 1
            1 weight "obj.cert_bird_nest_empty" count 1
            1 weight "obj.cert_bird_nest_empty" count 2..4
            1 weight "obj.cert_sun_kissed_bone" count 2
            1 weight "obj.blessed_bone_shard" count 100..200
            1 weight "obj.hg_speartip" count 15..30
            1 weight "obj.cert_hunting_kyatt_meat" count 2
            1 weight "obj.cert_hunting_fennecfox_meat" count 3
            1 weight "obj.cert_hunting_antelopesun_meat" count 2
            1 weight "obj.coins" count 750..1250
            1 weight herbs
            1 weight logs
        }

    private val expert =
        rsPlayerWeightedTable(total = 15) {
            name("Hunters' loot sack (expert)")
            1 weight "obj.hg_seedsack" count 1
            1 weight "obj.cert_bird_nest_empty" count 1
            1 weight "obj.cert_bird_nest_empty" count 2..4
            1 weight "obj.cert_sun_kissed_bone" count 2
            1 weight "obj.cert_sun_kissed_bone" count 3
            1 weight "obj.blessed_bone_shard" count 100..200
            1 weight "obj.hg_speartip" count 15..30
            1 weight "obj.cert_hunting_kyatt_meat" count 2
            1 weight "obj.cert_hunting_fennecfox_meat" count 3
            1 weight "obj.cert_hunting_antelopesun_meat" count 2
            1 weight "obj.cert_hunting_antelopemoon_meat" count 2
            1 weight "obj.coins" count 750..1250
            1 weight "obj.coins" count 2500..3500
            1 weight herbs
            1 weight logs
        }

    private val outfit =
        rsPlayerWeightedTable(total = PIECE_NAMES.size) {
            name("Hunters' loot sack: guild hunter outfit")
            for (piece in PIECE_NAMES) {
                1 weight piece count 1 transformObj { player ->
                    PIECE_NAMES.firstOrNull { !CollectionLog.hasObtained(player, it) }
                }
            }
        }

    val uniques: RSPreRollTable<Player, DropRollItem> = rsPlayerPrerollTable {
        1 outOf UNIQUE_DEN weight ENHANCED count 1
        1 outOf UNIQUE_DEN weight HUNTSMANS_KIT count 1 condition { player -> !player.owns(HUNTSMANS_KIT) }
        1 outOf UNIQUE_DEN rolls outfit
    }

    val expertUniques: RSPreRollTable<Player, DropRollItem> = rsPlayerPrerollTable {
        1 outOf UNIQUE_DEN weight PERFECTED count 1 condition { player -> player.hadBlueprint(REGULAR_ENHANCED) }
    }

    fun forSack(sack: String): RSWeightedTable<Player, DropRollItem> =
        when (sack) {
            "obj.hg_lootsack_t0" -> basic
            "obj.hg_lootsack_t1" -> adept
            "obj.hg_lootsack_t2",
            "obj.hg_lootsack_t3",
            HunterLootSackScript.SUPPLIES -> expert
            else -> error("No loot for $sack.")
        }

    private fun Player.owns(obj: String): Boolean = obj in inv || obj in worn || obj in invMap.getOrPut(BANK)

    private fun cascade(name: String, row: String, stat: String): RSChainedTable<Player, DropRollItem> =
        rsChainedTable {
            name(name)
            for ((obj, low, high, req) in HunterLootSackCascadesRow.getRow(row).entries) {
                addEntry(link(obj.gameval, low, high, req, stat))
            }
        }

    private fun link(obj: String, low: Int, high: Int, req: Int, stat: String): ChainRollable<Player, DropRollItem> =
        ChainRollableImpl(
            base = 0,
            rollChance = CASCADE_ROLL,
            next = ChainEnd(),
            rollable = Single(DropRollItem(obj, CASCADE_COUNT)),
            hooks =
                ChainRollableHooksBuilder<Player, DropRollItem>()
                    .skipLink { player -> player.stat(stat) < req }
                    .adjustChance { player, _, roll ->
                        HunterTrapScript.catchChance256(low, high, player.stat(stat)).coerceIn(0, roll) to roll
                    }
                    .build(),
        )
}

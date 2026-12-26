package org.rsmod.content.skills.sailing

import kotlin.random.Random
import org.rsmod.api.table.sailing.SailingBoatNameOptionsRow
import org.rsmod.game.entity.Player

/**
 * A boat's name is three words, each picked from one of the cache's `sailing_boat_name_options`
 * rows (prefix, descriptor and noun). The `sailing_boat_N_name_1..3` varbits hold each word's
 * position in its row's list, 1-based, with 0 for no word. A boat without a name is a "Boat".
 */
public object BoatNames {
    public const val UNNAMED: String = "Boat"

    private val WORD_ROWS = intArrayOf(8545, 8546, 8547)

    private val words: List<List<String>> by lazy {
        WORD_ROWS.map { row -> SailingBoatNameOptionsRow.getRow(row).option }
    }

    public fun of(player: Player, slot: Int): String {
        val parts =
            words.mapIndexedNotNull { list, options ->
                options.getOrNull(player.vars[nameVar(slot, list)] - 1)?.takeIf { it.isNotBlank() }
            }
        return if (parts.isEmpty()) UNNAMED else parts.joinToString(" ")
    }

    /** Gives a new boat a random name: one word from each list, as a newly bought boat gets. */
    public fun randomise(player: Player, slot: Int, random: Random = Random.Default) {
        words.forEachIndexed { list, options ->
            player.setVarbit(nameVar(slot, list), if (options.isEmpty()) 0 else random.nextInt(options.size) + 1)
        }
    }

    public fun clear(player: Player, slot: Int) {
        for (list in WORD_ROWS.indices) {
            player.setVarbit(nameVar(slot, list), 0)
        }
    }

    private fun nameVar(slot: Int, list: Int): String = VARBIT_BOAT_NAME.getValue("$slot|${list + 1}")
}

private val VARBIT_BOAT_NAME: Map<String, String> =
    mapOf(
        "1|1" to "varbit.sailing_boat_1_name_1",
        "1|2" to "varbit.sailing_boat_1_name_2",
        "1|3" to "varbit.sailing_boat_1_name_3",
        "2|1" to "varbit.sailing_boat_2_name_1",
        "2|2" to "varbit.sailing_boat_2_name_2",
        "2|3" to "varbit.sailing_boat_2_name_3",
        "3|1" to "varbit.sailing_boat_3_name_1",
        "3|2" to "varbit.sailing_boat_3_name_2",
        "3|3" to "varbit.sailing_boat_3_name_3",
        "4|1" to "varbit.sailing_boat_4_name_1",
        "4|2" to "varbit.sailing_boat_4_name_2",
        "4|3" to "varbit.sailing_boat_4_name_3",
        "5|1" to "varbit.sailing_boat_5_name_1",
        "5|2" to "varbit.sailing_boat_5_name_2",
        "5|3" to "varbit.sailing_boat_5_name_3",
    )
